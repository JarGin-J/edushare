package com.edushare.feature.learningpass

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.AppException
import com.edushare.domain.model.CourseMatch
import com.edushare.domain.model.ImportResult
import com.edushare.domain.model.ImportedCourse
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.LearningPassRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 课程导入页状态：草稿课程 + 导入结果 + 匹配候选 + 抓取提示。 */
data class LearningPassState(
    val loading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val draftCourses: List<ImportedCourse> = emptyList(),
    val result: ImportResult? = null,
    val matches: List<CourseMatch> = emptyList(),
    val sessionReady: Boolean = false,
    val captureLog: List<String> = emptyList(),
    val isCertified: Boolean = false   // 是否已通过学校认证（未认证禁止导入/创建课程）
)

/**
 * 课程导入 ViewModel。
 *
 * 两种录入方式共用同一份草稿与同一个 import 接口：
 * 1) 手动录入：用户逐门填六个字段；
 * 2) 后端抓取：WebView 只用于登录学习通，登录后把会话 Cookie 交给后端，
 *    由后端 Jsoup 抓取课程并通过 [fetchCourses] 解析为草稿列表（可核对后导入）。
 *
 * 安全红线：账号密码永不进入 App 或后端；只接收登录后的会话 Cookie，
 * 后端内存保存、TTL 过期、不落库不写日志。
 */
@HiltViewModel
class LearningPassViewModel @Inject constructor(
    private val repository: LearningPassRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LearningPassState())
    val state: StateFlow<LearningPassState> = _state.asStateFlow()

    init {
        // 复用 AuthRepository 获取当前用户认证状态（与 CampusCircleViewModel 一致）。
        // 默认 false：未取到用户或任何异常都按未认证处理，避免绕过前端门禁。
        viewModelScope.launch {
            // Result.getOrNull() 内部已吞掉异常返回 null，null 按未认证处理。
            val certified = authRepository.currentUser().getOrNull()?.certStatus == "CERTIFIED"
            _state.value = _state.value.copy(isCertified = certified)
        }
    }

    fun addDraft(course: ImportedCourse) {
        if (course.courseName.isBlank()) {
            _state.value = _state.value.copy(error = "课程名称不能为空")
            return
        }
        _state.value = _state.value.copy(
            draftCourses = dedupeCourses(_state.value.draftCourses + course),
            error = null, message = "已添加：${course.courseName}"
        )
    }

    fun removeDraft(index: Int) {
        val list = _state.value.draftCourses
        if (index in list.indices) {
            _state.value = _state.value.copy(draftCourses = list.filterIndexed { i, _ -> i != index })
        }
    }

    fun clearDraft() {
        _state.value = _state.value.copy(
            draftCourses = emptyList(), result = null, matches = emptyList(),
            message = "已清空草稿", error = null
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = null)
    }

    /**
     * 账号密码登录并立即抓取：登录成功后会话已存后端，直接抓课程，串行执行。
     * 密码只在内存中使用，不写入任何 state/日志。
     */
    fun loginWithPasswordAndFetch(username: String, password: String, recursive: Boolean = false) {
        if (username.isBlank() || password.isBlank()) {
            _state.value = _state.value.copy(error = "账号和密码不能为空")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.loginWithPassword(username.trim(), password)
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                    return@launch
                }
            // 登录成功，会话已就绪，抓取课程
            _state.value = _state.value.copy(sessionReady = true)
            repository.fetchCourses(recursive)
                .onSuccess { courses ->
                    if (courses.isEmpty()) {
                        _state.value = _state.value.copy(
                            loading = false,
                            error = "登录成功但未抓取到课程（会话可能失效或页面结构变化，请改用手动录入）"
                        )
                    } else {
                        _state.value = _state.value.copy(
                            loading = false,
                            draftCourses = dedupeCourses(courses),
                            message = "登录成功，已抓取 ${courses.size} 门课程（已去重），请在下方核对并导入"
                        )
                    }
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 导入学习通会话 Cookie（仅 Cookie，不含账号密码）。成功后标记会话可用。 */
    fun importSession(cookie: String, referer: String? = null) {
        if (cookie.isBlank()) {
            _state.value = _state.value.copy(error = "Cookie 不能为空")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.importSession(cookie.trim(), referer)
                .onSuccess {
                    _state.value = _state.value.copy(
                        loading = false, sessionReady = true,
                        message = "会话已导入，点「抓取课程」获取课程列表"
                    )
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /**
     * 导入会话并立即抓取：串行执行（先存会话，再抓取），避免两个 launch 并发导致抓取早于会话就绪。
     */
    fun importSessionAndFetch(cookie: String, referer: String? = null, recursive: Boolean = false) {
        if (cookie.isBlank()) {
            _state.value = _state.value.copy(error = "Cookie 不能为空")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.importSession(cookie.trim(), referer)
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                    return@launch
                }
            repository.fetchCourses(recursive)
                .onSuccess { courses ->
                    if (courses.isEmpty()) {
                        _state.value = _state.value.copy(
                            loading = false, sessionReady = true,
                            error = "未抓取到课程（会话可能失效或页面结构变化，请重新导入 Cookie 或改用手动录入）"
                        )
                    } else {
                        _state.value = _state.value.copy(
                            loading = false, sessionReady = true,
                            draftCourses = dedupeCourses(courses),
                            message = "已抓取 ${courses.size} 门课程（已去重），请在下方核对并导入"
                        )
                    }
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 清除当前用户学习通会话。 */
    fun clearSession() {
        viewModelScope.launch {
            repository.clearSession()
                .onSuccess {
                    _state.value = _state.value.copy(
                        sessionReady = false, message = "会话已清除"
                    )
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(error = readableError(throwable))
                }
        }
    }

    /** 后端抓取课程：抓取结果并入草稿，用户核对后再导入。 */
    fun fetchCourses(recursive: Boolean = false) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.fetchCourses(recursive)
                .onSuccess { courses ->
                    if (courses.isEmpty()) {
                        _state.value = _state.value.copy(
                            loading = false, error = "未抓取到课程（会话可能失效或页面结构变化，请重新导入 Cookie 或改用手动录入）"
                        )
                    } else {
                        _state.value = _state.value.copy(
                            loading = false, sessionReady = true,
                            draftCourses = dedupeCourses(courses),
                            message = "已抓取 ${courses.size} 门课程（已去重），请在下方核对并导入"
                        )
                    }
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 抓取并直接导入（不走草稿），后端按五类归集。 */
    fun fetchAndImport(recursive: Boolean = false) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.fetchAndImport(recursive)
                .onSuccess { result ->
                    _state.value = _state.value.copy(
                        loading = false, sessionReady = true, result = result,
                        message = "导入完成：新增 ${result.added.size}、已有 ${result.existing.size}、" +
                            "更新 ${result.updated.size}、无法匹配 ${result.unmatched.size}、已归档 ${result.archived.size}"
                    )
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 提交草稿导入：后端按新增/已有/更新/无法匹配/已归档五类归集。 */
    fun importCourses() {
        val courses = _state.value.draftCourses
        if (courses.isEmpty()) {
            _state.value = _state.value.copy(error = "请先添加要导入的课程")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.importCourses(courses)
                .onSuccess { result ->
                    _state.value = _state.value.copy(
                        loading = false, result = result,
                        message = "导入完成：新增 ${result.added.size}、已有 ${result.existing.size}、" +
                            "更新 ${result.updated.size}、无法匹配 ${result.unmatched.size}、已归档 ${result.archived.size}"
                    )
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 仅匹配不导入，歧义时返回候选供用户确认。 */
    fun matchCourses() {
        val courses = _state.value.draftCourses
        if (courses.isEmpty()) {
            _state.value = _state.value.copy(error = "请先添加要匹配的课程")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, message = null)
            repository.matchCourses(courses)
                .onSuccess { matches ->
                    _state.value = _state.value.copy(
                        loading = false, matches = matches,
                        message = "匹配完成：共 ${matches.size} 条候选"
                    )
                }
                .onFailure { throwable ->
                    _state.value = _state.value.copy(loading = false, error = readableError(throwable))
                }
        }
    }

    /** 追加一条抓取日志（WebView 加载/登录提示，最多 30 条）。 */
    fun log(msg: String) {
        _state.value = _state.value.copy(captureLog = (_state.value.captureLog + msg).takeLast(30))
    }

    fun clearLog() {
        _state.value = _state.value.copy(captureLog = emptyList())
    }

    private fun readableError(throwable: Throwable): String = when (throwable) {
        is AppException -> "业务错误(${throwable.code})：${throwable.message}"
        else -> throwable.message ?: "未知错误"
    }

    /**
     * 课程去重：按 courseCode（学习通 courseId）判定同一门课，合并同名不同教学班，
     * 与后端 distinctCourses 口径一致。courseCode 为空时退化为 classCode + courseName。
     * 每次抓取结果直接替换草稿（不累加历史抓取），保证重新抓取不会残留旧缓存。
     */
    private fun dedupeCourses(courses: List<ImportedCourse>): List<ImportedCourse> {
        val seen = LinkedHashSet<String>()
        return courses.filter { course ->
            val code = course.courseCode?.takeIf { it.isNotBlank() }
            val key = if (code != null) "c_$code"
                      else "n_${course.classCode ?: ""}_${course.courseName}"
            seen.add(key)
        }
    }
}
