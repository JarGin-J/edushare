package com.edushare.feature.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.Chapter
import com.edushare.domain.model.Course
import com.edushare.domain.model.Note
import com.edushare.domain.model.AiDiagnosis
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.AnalysisRepository
import com.edushare.domain.repository.UploadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 课程库状态：列表 + 当前详情（含章节、成员数）。 */
data class CourseState(
    val courses: List<Course> = emptyList(),
    val detail: Course? = null,
    val chapters: List<Chapter> = emptyList(),
    val memberCount: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val actionMessage: String? = null,
    /** 待二次确认退出的课程（null 表示不显示确认弹窗） */
    val pendingLeave: Course? = null,
    /** 操作完成后请求返回列表（退出成功后自动返回上一页） */
    val navigateBack: Boolean = false,
    /** 搜索关键词（匹配课程名或老师名，任一命中即可） */
    val searchKeyword: String = "",
    /** true=精确匹配（完全相等），false=模糊匹配（包含） */
    val exactMatch: Boolean = false,
    /** 过滤后的课程列表（供 UI 展示） */
    val filteredCourses: List<Course> = emptyList(),
    /** 仅看已加入的课程（从「我的」→课程进入） */
    val joinedOnly: Boolean = false,
    /** 课程详情关联的已审核公开笔记 */
    val relatedNotes: List<Note> = emptyList(),
    /** AI 一键总结（课程笔记） */
    val noteSummary: AiDiagnosis? = null,
    val summaryGenerating: Boolean = false
)

/** 课程库 ViewModel：FR-014 列表、FR-015 详情、FR-016 章节、FR-018 加入/退出。 */
@HiltViewModel
class CourseViewModel @Inject constructor(
    private val repository: CourseRepository,
    private val uploadRepository: UploadRepository,
    private val noteRepository: NoteRepository,
    private val analysisRepository: AnalysisRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CourseState())
    val state: StateFlow<CourseState> = _state.asStateFlow()

    init {
        load()
    }

    /** 仅看我已加入的课程 */
    fun setJoinedOnly(joined: Boolean) {
        if (_state.value.joinedOnly == joined) return
        val s = _state.value.copy(joinedOnly = joined)
        _state.value = s.copy(filteredCourses = filterCourses(s.courses, s.searchKeyword, s.exactMatch, joined))
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            // 课程库显示全部开课实例（含 joined 标记），用于绿点/红点区分
            repository.allCourses()
                .onSuccess {
                    val filtered = filterCourses(it, _state.value.searchKeyword, _state.value.exactMatch, _state.value.joinedOnly)
                    _state.value = _state.value.copy(courses = it, filteredCourses = filtered, loading = false)
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程失败")) }
        }
    }

    /** 打开课程详情：并发加载详情、章节、成员数。 */
    fun openDetail(id: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, actionMessage = null)
            val detailResult = repository.courseDetail(id)
            detailResult.onSuccess { detailCourse ->
                // 兜底：详情接口的 joined 若与列表不一致，以列表为准（后端详情未回填 joined 时避免误判）
                val inList = _state.value.courses.firstOrNull { it.id == id }
                val course = if (inList != null && inList.joined && !detailCourse.joined) {
                    detailCourse.copy(joined = true)
                } else detailCourse
                _state.value = _state.value.copy(detail = course)
            }.onFailure { e ->
                _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(e, "加载课程详情失败"))
                return@launch
            }
            repository.chapters(id)
                .onSuccess { _state.value = _state.value.copy(chapters = it) }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载章节失败")) }
            repository.memberCount(id)
                .onSuccess { _state.value = _state.value.copy(memberCount = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载成员数失败")) }
            // 关联笔记：课程 id 即 offeringId，加载该开课实例下已审核公开笔记
            noteRepository.refreshNotes(offeringId = id)
                .onSuccess { notes ->
                    val publicNotes = notes.filter { it.visibility == "SHARED" && it.auditStatus == "APPROVED" }
                    _state.value = _state.value.copy(relatedNotes = publicNotes)
                }
                .onFailure { /* 关联笔记加载失败不阻断详情展示 */ }
        }
    }

    /** 课程关联笔记点赞 / 取消点赞：乐观更新，失败回滚，真实调用 POST/DELETE notes/{id}/like。 */
    fun toggleLike(noteId: Long) {
        val current = _state.value.relatedNotes.firstOrNull { it.id == noteId } ?: return
        val willLike = !current.liked
        val delta = if (willLike) 1L else -1L
        fun apply(liked: Boolean, d: Long) = _state.value.relatedNotes.map { n ->
            if (n.id == noteId) n.copy(liked = liked, likeCount = (n.likeCount + d).coerceAtLeast(0L)) else n
        }
        _state.value = _state.value.copy(relatedNotes = apply(willLike, delta))
        viewModelScope.launch {
            val result = if (willLike) noteRepository.like(noteId) else noteRepository.unlike(noteId)
            if (result.isFailure) {
                _state.value = _state.value.copy(relatedNotes = apply(!willLike, -delta))
            }
        }
    }

    /** AI 一键总结课程笔记（后端复用 v8 缓存持久化，同内容不重复烧 token）。 */
    fun generateNoteSummary() {
        val offeringId = _state.value.detail?.id ?: return
        if (_state.value.summaryGenerating) return
        viewModelScope.launch {
            _state.value = _state.value.copy(summaryGenerating = true)
            analysisRepository.courseNoteSummary(offeringId)
                .onSuccess { _state.value = _state.value.copy(noteSummary = it, summaryGenerating = false) }
                .onFailure {
                    _state.value = _state.value.copy(
                        summaryGenerating = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "AI 总结生成失败")
                    )
                }
        }
    }

    fun backToList() {
        _state.value = _state.value.copy(detail = null, chapters = emptyList(), memberCount = 0,
            relatedNotes = emptyList(), noteSummary = null, error = null, actionMessage = null)
    }

    fun join(id: Long) {
        viewModelScope.launch {
            repository.join(id)
                .onSuccess {
                    // 同步当前详情的 joined 状态，避免详情页加入后状态点仍红、按钮仍是"加入课程"
                    val current = _state.value.detail
                    val updatedDetail = if (current != null && current.id == id) current.copy(joined = true) else current
                    _state.value = _state.value.copy(actionMessage = "已加入课程", detail = updatedDetail)
                    load()
                }
                .onFailure { _state.value = _state.value.copy(actionMessage = com.edushare.core.common.ErrorMessages.userMessage(it, "加入失败")) }
        }
    }

    /** 请求退出：先弹二次确认，不直接执行。 */
    fun requestLeave(course: Course) {
        _state.value = _state.value.copy(pendingLeave = course)
    }

    fun cancelLeave() {
        _state.value = _state.value.copy(pendingLeave = null)
    }

    /** 确认退出：执行后自动返回上一页。 */
    fun confirmLeave() {
        val course = _state.value.pendingLeave ?: return
        viewModelScope.launch {
            repository.leave(course.id)
                .onSuccess {
                    _state.value = _state.value.copy(
                        actionMessage = "已退出课程", pendingLeave = null, navigateBack = true
                    )
                    load()
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        actionMessage = com.edushare.core.common.ErrorMessages.userMessage(it, "退出失败"), pendingLeave = null
                    )
                }
        }
    }

    /** 更新搜索词并实时过滤（课程名或老师名任一命中）。 */
    fun setSearchKeyword(keyword: String) {
        val s = _state.value
        _state.value = s.copy(
            searchKeyword = keyword,
            filteredCourses = filterCourses(s.courses, keyword, s.exactMatch, s.joinedOnly)
        )
    }

    /** 切换模糊/精确匹配，并重新过滤。 */
    fun setExactMatch(exact: Boolean) {
        val s = _state.value
        _state.value = s.copy(
            exactMatch = exact,
            filteredCourses = filterCourses(s.courses, s.searchKeyword, exact, s.joinedOnly)
        )
    }

    /** 按课程名或老师名过滤：任一命中即可。exact=true 完全相等，false 包含匹配（忽略大小写）。 */
    private fun filterCourses(courses: List<Course>, keyword: String, exact: Boolean, joinedOnly: Boolean = false): List<Course> {
        val base = if (joinedOnly) courses.filter { it.joined } else courses
        val kw = keyword.trim()
        if (kw.isEmpty()) return base
        return base.filter { c ->
            val name = c.name
            val teacher = c.teacher ?: ""
            if (exact) {
                name.equals(kw, ignoreCase = true) || teacher.equals(kw, ignoreCase = true)
            } else {
                name.contains(kw, ignoreCase = true) || teacher.contains(kw, ignoreCase = true)
            }
        }
    }

    /** 上传当前开课实例封面图（COS course_intro/ 文件夹），成功后刷新详情。 */
    fun uploadCover(uriString: String) {
        val id = _state.value.detail?.id ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            uploadRepository.uploadOfferingCover(id, uriString)
                .onSuccess { url ->
                    _state.value = _state.value.copy(
                        detail = _state.value.detail?.copy(coverUrl = url),
                        loading = false, actionMessage = "封面已更新"
                    )
                    load()
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "封面上传失败")) }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(actionMessage = null, error = null)
    }

    /** 消费"返回上一页"事件（UI 执行导航后调用）。 */
    fun onNavigatedBack() {
        _state.value = _state.value.copy(navigateBack = false)
    }
}
