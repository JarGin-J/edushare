package com.edushare.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.domain.model.User
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.UploadRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.FavoriteRepository
import com.edushare.core.common.NotificationPushBus
import com.edushare.domain.model.Note
import kotlinx.coroutines.flow.filter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 我的页状态。 */
data class ProfileState(
    val user: User? = null,
    val loading: Boolean = false,
    val editing: Boolean = false,
    val editNickname: String = "",
    val editBio: String = "",
    val message: String? = null,
    val error: String? = null,
    /** 社区主页统计：笔记数 / 收藏夹数 / 已加入课程数 */
    val noteCount: Int = 0,
    val favoriteCount: Int = 0,
    val courseCount: Int = 0,
    val campusPostCount: Int = 0,
    val likeCount: Int = 0,
    /** 我的笔记（真实数据，来自 GET /notes/search） */
    val notes: List<Note> = emptyList(),
    /** 笔记筛选：0 全部 / 1 已公开 / 2 草稿 / 3 待审核 */
    val noteFilter: Int = 0
) {
    /** 按当前筛选条件过滤后的笔记 */
    val filteredNotes: List<Note>
        get() = when (noteFilter) {
            1 -> notes.filter { it.visibility == "SHARED" && it.auditStatus == "APPROVED" }
            2 -> notes.filter { it.visibility == "PRIVATE" }
            3 -> notes.filter { it.auditStatus == "PENDING" }
            else -> notes
        }

    /** 各分类真实数量（用于筛选 chip 显示） */
    val publishedCount: Int get() = notes.count { it.visibility == "SHARED" && it.auditStatus == "APPROVED" }
    val draftCount: Int get() = notes.count { it.visibility == "PRIVATE" }
    val pendingCount: Int get() = notes.count { it.auditStatus == "PENDING" }
}

/** 我的：个人资料查看/编辑 + 退出登录。 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val uploadRepository: UploadRepository,
    private val noteRepository: NoteRepository,
    private val courseRepository: CourseRepository,
    private val favoriteRepository: FavoriteRepository,
    private val analysisRepository: com.edushare.domain.repository.AnalysisRepository,
    private val notificationPushBus: NotificationPushBus
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    init {
        load(force = true)
        // 收到审核结果 SSE 后强制刷新本人笔记，避免「我的创作」仍显示待审核
        viewModelScope.launch {
            notificationPushBus.events.filter { it.type == "AUDIT" }.collect {
                load(force = true)
            }
        }
    }

    /** 每次进入/回到「我的」页都拉最新资料与统计数据，保证头像/昵称等变化及时可见 */
    fun load(force: Boolean = true) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            authRepository.currentUser()
                .onSuccess { user ->
                    _state.value = _state.value.copy(
                        user = user,
                        editNickname = user?.nickname.orEmpty(),
                        editBio = user?.bio.orEmpty(),
                        loading = false
                    )
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载资料失败")) }
            loadStats()
        }
    }

    /** 社区主页统计：笔记/收藏/课程数量（后端真实计数，失败时回退本地列表统计） */
    private fun loadStats(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            // 优先用后端统计接口（准确且不受缓存/分页影响）
            // 「我的创作」最近笔记：独立加载本人笔记（mineOnly=true），绕开 30 秒缓存确保审核状态实时
            val myNotes = noteRepository.refreshNotes(null, null, forceRefresh = true, mineOnly = true).getOrNull().orEmpty()
            val stats = analysisRepository.personalStats().getOrNull()
            if (stats != null) {
                // 「收藏」入口指向收藏夹（合集）列表，统计口径与后端 statistics/personal 一致（本人收藏夹数量）
                _state.value = _state.value.copy(
                    noteCount = myNotes.size.coerceAtLeast(stats.noteCount),
                    favoriteCount = stats.favoriteCount,
                    courseCount = stats.courseCount,
                    campusPostCount = stats.campusPostCount,
                    likeCount = stats.likeCount,
                    notes = myNotes
                )
            } else {
                // 回退：本地列表统计（统计接口不可用时仍展示真实数量）
                val favs = favoriteRepository.listFavorites().getOrNull()?.count { it.isDefault != 1 } ?: 0
                val courses = courseRepository.refreshCourses().getOrNull()?.count { it.joined } ?: 0
                val likedCount = noteRepository.refreshNotes(null, null, forceRefresh = true, likedOnly = true)
                    .getOrNull()?.size ?: myNotes.count { it.liked }
                _state.value = _state.value.copy(
                    noteCount = myNotes.size, favoriteCount = favs, courseCount = courses,
                    likeCount = likedCount, notes = myNotes
                )
            }
        }
    }

    /** 切换笔记筛选分类 */
    fun setNoteFilter(filter: Int) {
        _state.value = _state.value.copy(noteFilter = filter)
    }

    fun startEdit() {
        _state.value = _state.value.copy(editing = true, error = null)
    }

    fun cancelEdit() {
        val user = _state.value.user
        _state.value = _state.value.copy(
            editing = false,
            editNickname = user?.nickname.orEmpty(),
            editBio = user?.bio.orEmpty(),
            error = null
        )
    }

    fun setEditNickname(value: String) {
        _state.value = _state.value.copy(editNickname = value)
    }

    fun setEditBio(value: String) {
        _state.value = _state.value.copy(editBio = value)
    }

    fun save() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val nickname = _state.value.editNickname.ifBlank { null }
            val bio = _state.value.editBio.ifBlank { null }
            authRepository.updateProfile(nickname, null, bio)
                .onSuccess {
                    _state.value = _state.value.copy(loading = false, editing = false, message = "资料已保存")
                    load()
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "保存失败")) }
        }
    }

    /** 上传头像：上传到 COS avatar/ 文件夹，后端自动写用户资料，成功后刷新。 */
    fun uploadAvatar(uriString: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            uploadRepository.uploadAvatar(uriString)
                .onSuccess {
                    _state.value = _state.value.copy(loading = false, message = "头像已提交 AI 审核，通过后会通知你")
                    load()
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "头像上传失败")) }
        }
    }

    /** 退出登录：清除 token，isLoggedIn Flow 变为 false，MainActivity 自动切回登录页。 */
    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = null)
    }
}
