package com.edushare.feature.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.NotificationPushBus
import com.edushare.domain.model.Comment
import kotlinx.coroutines.flow.filter
import com.edushare.domain.model.Course
import com.edushare.domain.model.Note
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 笔记模块状态。 */
data class NoteState(
    val courses: List<Course> = emptyList(),
    val selectedCourseId: Long? = null,
    val notes: List<Note> = emptyList(),
    val keyword: String = "",
    val detail: Note? = null,
    val comments: List<Comment> = emptyList(),
    val commentDraft: String = "",
    val replyToId: Long? = null,   // 正在回复的评论 id（null=顶层评论）
    val selfId: Long = 0,          // 当前登录用户 id（用于评论删除权限判断）
    val likedOnly: Boolean = false, // true=只看我点赞过的笔记
    val likedModeInitialized: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

/**
 * 笔记模块 ViewModel：课程切换 + 笔记列表（FR-026 搜索）+ 创建/修改/删除/分享（FR-019~022）+ 评论（FR-025）。
 */
@HiltViewModel
class NoteViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val courseRepository: CourseRepository,
    private val authRepository: AuthRepository,
    private val notificationPushBus: NotificationPushBus
) : ViewModel() {

    private val _state = MutableStateFlow(NoteState())
    val state: StateFlow<NoteState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            notificationPushBus.events.filter { it.type == "AUDIT" }.collect { refresh(forceRefresh = true) }
        }
        viewModelScope.launch {
            // 取当前用户 id，用于评论删除按钮显示
            authRepository.currentUser().onSuccess { self -> _state.value = _state.value.copy(selfId = self?.id ?: 0L) }
            courseRepository.refreshCourses()
                .onSuccess { courses ->
                    _state.value = _state.value.copy(courses = courses)
                    // 默认展示全部笔记（跨课程），用户可再按课程筛选
                    refresh()
                }
                .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程失败")) }
        }
    }

    /** 切换「我的笔记 / 我点赞的笔记」模式并刷新 */
    fun setLikedOnly(liked: Boolean) {
        val s = _state.value
        if (s.likedModeInitialized && s.likedOnly == liked) return
        _state.value = s.copy(
            likedOnly = liked, likedModeInitialized = true,
            detail = null, comments = emptyList(), selectedCourseId = null
        )
        refresh(forceRefresh = true)
    }

    /** 切换课程并刷新该课程笔记；id 为 null 表示查看全部笔记。 */
    fun selectCourse(id: Long?) {
        _state.value = _state.value.copy(selectedCourseId = id, detail = null, comments = emptyList())
        refresh()
    }

    fun setKeyword(value: String) {
        _state.value = _state.value.copy(keyword = value)
    }

    fun refresh(forceRefresh: Boolean = false) {
        // cid 为 null 表示查看全部笔记（跨课程）
        val cid = _state.value.selectedCourseId
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val kw = _state.value.keyword.ifBlank { null }
            val liked = _state.value.likedOnly
            noteRepository.refreshNotes(cid, kw, forceRefresh = forceRefresh, mineOnly = !liked, likedOnly = liked)
                .onSuccess { _state.value = _state.value.copy(notes = it, loading = false) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载笔记失败")) }
        }
    }

    fun openDetail(noteId: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            noteRepository.detail(noteId)
                .onSuccess { note ->
                    _state.value = _state.value.copy(detail = note, loading = false)
                    noteRepository.comments(noteId)
                        .onSuccess { _state.value = _state.value.copy(comments = it) }
                        .onFailure { _state.value = _state.value.copy(error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载评论失败")) }
                }
                .onFailure { _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(it, "加载笔记详情失败")) }
        }
    }

    fun closeDetail() {
        _state.value = _state.value.copy(detail = null, comments = emptyList(), commentDraft = "", error = null)
    }

    fun create(title: String, content: String?, share: Boolean) {
        val cid = _state.value.selectedCourseId ?: return
        if (title.isBlank()) {
            _state.value = _state.value.copy(message = "标题不能为空")
            return
        }
        viewModelScope.launch {
            noteRepository.create(cid, title.trim(), content, share)
                .onSuccess { _state.value = _state.value.copy(message = "笔记已创建"); refresh() }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "创建失败")) }
        }
    }

    fun update(title: String, content: String?) {
        val note = _state.value.detail ?: return
        if (title.isBlank()) {
            _state.value = _state.value.copy(message = "标题不能为空")
            return
        }
        viewModelScope.launch {
            noteRepository.update(note.id, title.trim(), content)
                .onSuccess { updated ->
                    _state.value = _state.value.copy(detail = updated, message = "已保存")
                    refresh()
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "保存失败")) }
        }
    }

    fun delete(noteId: Long) {
        viewModelScope.launch {
            noteRepository.delete(noteId)
                .onSuccess { _state.value = _state.value.copy(message = "已删除", detail = null); refresh() }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "删除失败")) }
        }
    }

    fun share(noteId: Long) {
        viewModelScope.launch {
            noteRepository.share(noteId)
                .onSuccess { _state.value = _state.value.copy(message = "已提交分享，等待审核"); refresh() }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "分享失败")) }
        }
    }

    fun setCommentDraft(value: String) {
        _state.value = _state.value.copy(commentDraft = value)
    }

    /** 开始回复某条评论（设置 parentId 并聚焦输入） */
    fun setReplyTo(commentId: Long?) {
        _state.value = _state.value.copy(replyToId = commentId)
    }

    fun addComment() {
        val note = _state.value.detail ?: return
        val content = _state.value.commentDraft.trim()
        if (content.isBlank()) return
        val parentId = _state.value.replyToId
        viewModelScope.launch {
            noteRepository.addComment(note.id, content, parentId)
                .onSuccess {
                    _state.value = _state.value.copy(
                        commentDraft = "", replyToId = null,
                        comments = _state.value.comments + it
                    )
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "评论失败")) }
        }
    }

    fun deleteComment(commentId: Long) {
        val note = _state.value.detail ?: return
        viewModelScope.launch {
            noteRepository.deleteComment(note.id, commentId)
                .onSuccess {
                    _state.value = _state.value.copy(
                        comments = _state.value.comments.filterNot { it.id == commentId },
                        message = "评论已删除"
                    )
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "删除评论失败")) }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = null)
    }

    /** 点赞/取消点赞：列表与详情乐观更新，失败回滚。 */
    fun toggleLike(noteId: Long) {
        val current = _state.value.notes.firstOrNull { it.id == noteId }
            ?: _state.value.detail?.takeIf { it.id == noteId }
            ?: return
        val willLike = !current.liked
        val delta = if (willLike) 1L else -1L
        // 用增量而非绝对快照：乐观更新与回滚都基于"当前 state + delta"，
        // 避免回滚时把期间其它成功更新（如另一次点赞）覆盖回旧值。
        fun List<Note>.apply(liked: Boolean, d: Long) = map { n ->
            if (n.id == noteId) n.copy(liked = liked, likeCount = (n.likeCount + d).coerceAtLeast(0L)) else n
        }
        val newDetail = _state.value.detail?.takeIf { it.id == noteId }
            ?.let { it.copy(liked = willLike, likeCount = (it.likeCount + delta).coerceAtLeast(0L)) }
            ?: _state.value.detail
        _state.value = _state.value.copy(
            notes = _state.value.notes.apply(willLike, delta), detail = newDetail
        )
        viewModelScope.launch {
            val result = if (willLike) noteRepository.like(noteId) else noteRepository.unlike(noteId)
            if (result.isFailure) {
                // 回滚：反向增量，基于当前 state，不覆盖期间其它成功变更
                val revertDelta = -delta
                val revertDetail = _state.value.detail?.takeIf { it.id == noteId }
                    ?.let { it.copy(liked = !willLike, likeCount = (it.likeCount + revertDelta).coerceAtLeast(0L)) }
                    ?: _state.value.detail
                _state.value = _state.value.copy(
                    notes = _state.value.notes.apply(!willLike, revertDelta), detail = revertDetail
                )
            }
        }
    }
}
