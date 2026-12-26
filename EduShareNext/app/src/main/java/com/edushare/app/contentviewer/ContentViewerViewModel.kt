package com.edushare.app.contentviewer

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.AttachmentCodec
import com.edushare.core.common.FollowChangeBus
import com.edushare.domain.model.Comment
import com.edushare.domain.model.Favorite
import com.edushare.domain.model.FavoriteStatus
import com.edushare.domain.model.LearningReport
import com.edushare.domain.model.NoteAttachment
import com.edushare.domain.repository.AnalysisRepository
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CampusRepository
import com.edushare.domain.repository.FavoriteRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.KnowledgeRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.NotificationRepository
import com.edushare.domain.repository.UserSocialRepository
import com.edushare.domain.repository.UploadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 统一的内容数据：知识库条目 / 笔记 都归一成这个结构供查看页渲染。 */
data class ContentData(
    val id: Long,
    val title: String,
    val content: String,                       // 纯正文（已剥离附件标记）
    val attachments: List<NoteAttachment> = emptyList(),
    val version: Int = 1,
    val sourceFileId: Long? = null,
    val kindLabel: String = "",
    val isKnowledge: Boolean = true,
    val knowledgePointId: Long? = null,
    val pinGlobal: Boolean = false,
    val pinCourse: Boolean = false,
    val authorId: Long? = null,                 // 笔记作者 id（知识条目无作者）
    val authorAvatar: String? = null,           // 作者头像（笔记）
    val authorNickname: String? = null,         // 作者昵称（笔记）
    val courseName: String? = null,             // 笔记所属课程名
    val offeringId: Long? = null,               // 笔记所属课程 id（用于查课程名）
    val topics: List<String> = emptyList(),      // 笔记话题标签
    val isCampus: Boolean = false,               // 校园圈帖子
    val isLiked: Boolean = false,                // 当前用户是否已点赞（笔记/校园圈帖子）
    val likeCount: Int = 0                       // 点赞数（笔记/校园圈帖子）
)

data class ContentViewerState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: ContentData? = null,
    val related: List<ContentData> = emptyList(),
    val fontSize: Int = 16,
    val darkMode: Boolean = false,
    val favorites: List<Favorite> = emptyList(),
    val showFavoritePicker: Boolean = false,
    val comments: List<Comment> = emptyList(),
    val commentDraft: String = "",
    val pendingCommentImageUrl: String? = null,
    val uploadingCommentImage: Boolean = false,
    val replyToId: Long? = null,   // 正在回复的评论 id
    val replyToName: String? = null, // 正在回复的用户名
    val pendingDeleteCommentId: Long? = null, // 待二次确认删除的评论 id
    val commentInputFocusRequest: Int = 0, // 递增时请求聚焦评论输入框
    /** 笔记收藏 + 掌握状态（NONE / MASTERED / UNMASTERED） */
    val favoriteStatus: FavoriteStatus = FavoriteStatus(),
    /** 是否已插眼该笔记（有新评论会提醒） */
    val watching: Boolean = false,
    /** 是否已关注该笔记作者 */
    val following: Boolean = false,
    /** 笔记是否已加入任一收藏夹（底部收藏按钮的显示状态以此为准） */
    val noteInFavorites: Boolean = false,
    /** 包含当前笔记的收藏夹 id 列表 */
    val noteFavoriteIds: List<Long> = emptyList(),
    /** AI 分析：进行中状态 */
    val aiAnalyzing: Boolean = false,
    /** AI 分析结果（笔记） */
    val aiReport: LearningReport? = null,
    /** 是否展示 AI 分析结果 */
    val showAiReport: Boolean = false,
    /** 当前用户是否已通过学校认证（校园圈点赞/评论权限） */
    val certified: Boolean = false,
    /** 笔记/校园圈：当前用户是否已点赞 / 点赞数（UI 绑定，可乐观更新） */
    val isLiked: Boolean = false,
    val likeCount: Int = 0,
    /** 当前登录用户 id（校园圈帖子编辑权限判断） */
    val currentUserId: Long? = null,
    val message: String? = null
)

/**
 * 通用内容查看页 ViewModel：按 type(knowledge/note) 与 id 加载正文，
 * 支持字号调节、夜间阅读、收藏到合集、知识置顶、关联知识点。
 * 笔记额外支持：收藏笔记 + 掌握状态标记 + 插眼（有新评论提醒）。
 */
@HiltViewModel
class ContentViewerViewModel @Inject constructor(
    private val knowledgeRepository: KnowledgeRepository,
    private val noteRepository: NoteRepository,
    private val courseRepository: CourseRepository,
    private val favoriteRepository: FavoriteRepository,
    private val notificationRepository: NotificationRepository,
    private val userSocialRepository: UserSocialRepository,
    private val analysisRepository: AnalysisRepository,
    private val campusRepository: CampusRepository,
    private val authRepository: AuthRepository,
    private val followChangeBus: FollowChangeBus,
    private val uploadRepository: UploadRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ContentViewerState())
    val state: StateFlow<ContentViewerState> = _state.asStateFlow()

    /** 附件下载前刷新过期存储链接，失败时调用方回退原链接 */
    suspend fun resignAttachmentUrl(url: String): Result<String> = uploadRepository.resignStorageUrl(url)

    private var currentType: String = "knowledge"
    private var currentId: Long = 0L

    init {
        // 首页/发现页关注按钮变更后，同步更新详情页关注状态
        viewModelScope.launch {
            followChangeBus.events.collect { (targetUserId, nowFollowing) ->
                val authorId = _state.value.data?.authorId
                if (authorId == targetUserId) {
                    _state.value = _state.value.copy(following = nowFollowing)
                }
            }
        }
    }

    fun load(type: String, id: Long) {
        currentType = type
        currentId = id
        viewModelScope.launch {
            _state.value = _state.value.copy(
                loading = true, error = null, data = null, related = emptyList(),
                favoriteStatus = FavoriteStatus(), watching = false, following = false,
                noteInFavorites = false, noteFavoriteIds = emptyList(),
                isLiked = false, likeCount = 0, comments = emptyList(), replyToId = null
            )
            val result = if (type == "campus") {
                campusRepository.getPost(id).map { post ->
                    ContentData(
                        id = post.id, title = post.title?.takeIf { it.isNotBlank() } ?: "未命名帖子",
                        content = post.content,
                        attachments = post.imageUrls.map { url ->
                            NoteAttachment(url = url, name = "帖子图片", objectKey = "", isImage = true, contentType = "image/*", fileSize = 0L)
                        },
                        kindLabel = "校园圈", isKnowledge = false,
                        authorId = post.userId,
                        authorAvatar = post.authorAvatar, authorNickname = post.authorNickname,
                        isCampus = true, isLiked = post.isLiked, likeCount = post.likeCount
                    )
                }
            } else if (type == "note") {
                noteRepository.detail(id).map { note ->
                    val (text, atts) = AttachmentCodec.decode(note.content)
                    ContentData(
                        id = note.id, title = note.title,
                        content = text,
                        attachments = atts.map { NoteAttachment(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize) },
                        version = note.version, kindLabel = "笔记", isKnowledge = false,
                        authorId = note.userId,
                        authorAvatar = note.authorAvatar, authorNickname = note.authorNickname,
                        courseName = null, offeringId = note.offeringId, topics = note.topics,
                        isLiked = note.liked, likeCount = note.likeCount.toInt()
                    )
                }
            } else {
                knowledgeRepository.detail(id).map { k ->
                    val (text, atts) = AttachmentCodec.decode(k.content)
                    ContentData(
                        id = k.id, title = k.title,
                        content = text,
                        attachments = atts.map { NoteAttachment(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize) },
                        version = k.version, sourceFileId = k.sourceFileId, kindLabel = "知识内容",
                        isKnowledge = true, knowledgePointId = k.knowledgePointId,
                        pinGlobal = k.pinGlobal, pinCourse = k.pinCourse
                    )
                }
            }
            result.onSuccess { data ->
                _state.value = _state.value.copy(loading = false, data = data, comments = emptyList())
                data.knowledgePointId?.let { loadRelated(it) }
                if (type == "note") {
                    _state.value = _state.value.copy(isLiked = data.isLiked, likeCount = data.likeCount)
                    loadCertified()
                    loadComments(id)
                    loadFavoriteStatus(id)
                    loadNoteFavoriteFolders(id)
                    loadWatchState(id)
                    data.authorId?.let { loadFollowState(it) }
                    data.offeringId?.let { loadCourseName(id, it) }
                } else if (type == "campus") {
                    _state.value = _state.value.copy(isLiked = data.isLiked, likeCount = data.likeCount)
                    loadCampusComments(id)
                    loadCertified()
                }
            }.onFailure { e ->
                _state.value = _state.value.copy(loading = false, error = com.edushare.core.common.ErrorMessages.userMessage(e, "加载内容失败"))
            }
        }
        loadFavorites()
    }

    /** 按笔记所属课程 id 异步查课程名，回填到当前内容（失败静默，不影响正文阅读） */
    private fun loadCourseName(noteId: Long, offeringId: Long) {
        viewModelScope.launch {
            val name = courseRepository.courseDetail(offeringId).getOrNull()?.name ?: return@launch
            val current = _state.value.data ?: return@launch
            if (current.id != noteId) return@launch
            _state.value = _state.value.copy(data = current.copy(courseName = name))
        }
    }

    /** 加载笔记评论（复用现有笔记评论接口） */
    private fun loadComments(noteId: Long) {
        viewModelScope.launch {
            noteRepository.comments(noteId)
                .onSuccess { _state.value = _state.value.copy(comments = it) }
                .onFailure { e -> Log.w("ContentVM", "评论加载失败（不阻断正文）: ${e.message}") }
        }
    }

    /** 加载校园圈评论（复用校园圈评论接口，Comment.noteId 存 postId） */
    private fun loadCampusComments(postId: Long) {
        viewModelScope.launch {
            campusRepository.comments(postId)
                .onSuccess { _state.value = _state.value.copy(comments = it) }
                .onFailure { e -> Log.w("ContentVM", "校园圈评论加载失败（不阻断正文）: ${e.message}") }
        }
    }

    /** 加载当前用户认证状态与用户 id（决定校园圈点赞/评论/编辑权限） */
    private fun loadCertified() {
        viewModelScope.launch {
            val user = authRepository.currentUser().getOrNull()
            val certified = user?.certStatus == "CERTIFIED"
            _state.value = _state.value.copy(certified = certified, currentUserId = user?.id)
        }
    }

    /** 加载当前用户对笔记的收藏 + 掌握状态 */
    private fun loadFavoriteStatus(noteId: Long) {
        viewModelScope.launch {
            noteRepository.favoriteStatus(noteId)
                .onSuccess { _state.value = _state.value.copy(favoriteStatus = it) }
                .onFailure { e -> Log.w("ContentVM", "收藏状态加载失败（不阻断正文）: ${e.message}") }
        }
    }

    /**
     * 遍历所有收藏夹的条目，找出包含当前笔记的收藏夹。
     * 底部「收藏」按钮的显示状态以此为准：只有真正加入了某个收藏夹才算已收藏。
     */
    private fun loadNoteFavoriteFolders(noteId: Long) {
        viewModelScope.launch {
            val folders = favoriteRepository.listFavorites().getOrElse {
                _state.value = _state.value.copy(noteInFavorites = false, noteFavoriteIds = emptyList())
                return@launch
            }
            val hitIds = mutableListOf<Long>()
            for (folder in folders) {
                val items = favoriteRepository.listItems(folder.id).getOrDefault(emptyList())
                if (items.any { it.itemType == "NOTE" && it.itemId == noteId }) {
                    hitIds.add(folder.id)
                }
            }
            _state.value = _state.value.copy(
                noteInFavorites = hitIds.isNotEmpty(),
                noteFavoriteIds = hitIds
            )
        }
    }

    /** 加载是否已插眼该笔记 */
    private fun loadWatchState(noteId: Long) {
        viewModelScope.launch {
            notificationRepository.isWatching(noteId)
                .onSuccess { _state.value = _state.value.copy(watching = it) }
                .onFailure { e -> Log.w("ContentVM", "插眼状态加载失败（不阻断正文）: ${e.message}") }
        }
    }

    /** 加载是否已关注该笔记作者（作者 id 由 note.userId 提供） */
    private fun loadFollowState(authorId: Long) {
        viewModelScope.launch {
            // 确保 currentUserId 已加载，避免瞬间把本人作者误判为他人
            val selfId = _state.value.currentUserId ?: authRepository.currentUser().getOrNull()?.id
            if (selfId != null && authorId == selfId) {
                _state.value = _state.value.copy(following = false)
                return@launch
            }
            userSocialRepository.isFollowing(authorId)
                .onSuccess { following ->
                    if (_state.value.data?.authorId == authorId) {
                        _state.value = _state.value.copy(following = following)
                    }
                }
                .onFailure { e -> Log.w("ContentVM", "关注状态加载失败（不阻断正文）: ${e.message}") }
        }
    }

    /** 关注 / 取消关注当前笔记作者（关注后其发布的新笔记公开时会提醒）。乐观更新：点击即变色，失败回滚。 */
    fun toggleFollowAuthor() {
        val data = _state.value.data ?: return
        val authorId = data.authorId ?: return
        if (data.isKnowledge || authorId == _state.value.currentUserId) return
        val wasFollowing = _state.value.following
        // 立即更新 UI，不等网络
        _state.value = _state.value.copy(following = !wasFollowing)
        viewModelScope.launch {
            val result = if (wasFollowing) {
                userSocialRepository.unfollow(authorId)
            } else {
                userSocialRepository.follow(authorId)
            }
            result.onSuccess {
                _state.value = _state.value.copy(
                    message = if (wasFollowing) "已取消关注" else "已关注，该用户发布新笔记时会提醒你"
                )
            }.onFailure {
                // 失败回滚到点击前状态
                _state.value = _state.value.copy(
                    following = wasFollowing,
                    message = com.edushare.core.common.ErrorMessages.userMessage(it, "操作失败")
                )
            }
        }
    }

    /** 是否允许分享到 Web：仅已公开且审核通过的内容可生成外部链接 */
    fun canShareToWeb(): Boolean {
        val d = _state.value.data ?: return false
        if (d.isKnowledge || d.authorId == null) return false
        if (currentType == "campus") return true
        return currentType == "note"
    }

    fun setCommentDraft(value: String) { _state.value = _state.value.copy(commentDraft = value) }
    fun setReplyTo(commentId: Long?, authorName: String? = null) {
        _state.value = _state.value.copy(replyToId = commentId, replyToName = authorName)
    }
    fun requestCommentInputFocus() {
        _state.value = _state.value.copy(commentInputFocusRequest = _state.value.commentInputFocusRequest + 1)
    }
    fun requestDeleteComment(commentId: Long) {
        _state.value = _state.value.copy(pendingDeleteCommentId = commentId)
    }
    fun cancelDeleteComment() {
        _state.value = _state.value.copy(pendingDeleteCommentId = null)
    }
    fun confirmDeleteComment() {
        val id = _state.value.pendingDeleteCommentId ?: return
        _state.value = _state.value.copy(pendingDeleteCommentId = null)
        deleteComment(id)
    }

    /** 选择评论图片：压缩为 webp 小文件后上传，成功后存 URL 供发送时一并提交 */
    fun attachCommentImage(uriString: String) {
        if (_state.value.uploadingCommentImage) return
        _state.value = _state.value.copy(uploadingCommentImage = true)
        viewModelScope.launch {
            uploadRepository.uploadCommentImage(uriString)
                .onSuccess { url ->
                    _state.value = _state.value.copy(
                        pendingCommentImageUrl = url,
                        uploadingCommentImage = false,
                        message = "评论图片已压缩上传"
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        uploadingCommentImage = false,
                        message = com.edushare.core.common.ErrorMessages.userMessage(e, "图片上传失败")
                    )
                }
        }
    }

    fun clearCommentImage() { _state.value = _state.value.copy(pendingCommentImageUrl = null) }

    /** 删除评论（笔记 / 校园圈共用；评论作者或内容作者可删） */
    fun deleteComment(commentId: Long) {
        val data = _state.value.data ?: return
        viewModelScope.launch {
            val result = if (data.isCampus) {
                campusRepository.deleteComment(data.id, commentId)
            } else {
                noteRepository.deleteComment(data.id, commentId)
            }
            result.onSuccess {
                _state.value = _state.value.copy(
                    comments = _state.value.comments.filterNot { it.id == commentId || it.parentId == commentId },
                    message = "评论已删除"
                )
            }.onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "删除评论失败")) }
        }
    }

    /** 发表评论（笔记 / 校园圈共用） */
    fun addComment() {
        val draft = _state.value.commentDraft.trim()
        val imageUrl = _state.value.pendingCommentImageUrl
        val data = _state.value.data ?: return
        if (data.isKnowledge || (draft.isEmpty() && imageUrl == null) || _state.value.uploadingCommentImage) return
        val parentId = _state.value.replyToId
        viewModelScope.launch {
            if (data.isCampus) {
                campusRepository.addComment(data.id, draft, parentId, imageUrl)
                    .onSuccess {
                        _state.value = _state.value.copy(commentDraft = "", replyToId = null, replyToName = null, pendingCommentImageUrl = null)
                        loadCampusComments(data.id)
                    }
                    .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "评论失败")) }
            } else {
                noteRepository.addComment(data.id, draft, parentId, imageUrl)
                    .onSuccess {
                        _state.value = _state.value.copy(commentDraft = "", replyToId = null, replyToName = null, pendingCommentImageUrl = null)
                        loadComments(data.id)
                    }
                    .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "评论失败")) }
            }
        }
    }

    /** 笔记点赞 / 取消点赞（乐观更新，失败回滚，真实调用 POST/DELETE notes/{id}/like） */
    fun toggleNoteLike() {
        val data = _state.value.data ?: return
        if (data.isCampus || data.isKnowledge) return
        val wasLiked = _state.value.isLiked
        val beforeCount = _state.value.likeCount
        _state.value = _state.value.copy(
            isLiked = !wasLiked,
            likeCount = (beforeCount + if (wasLiked) -1 else 1).coerceAtLeast(0)
        )
        viewModelScope.launch {
            val result = if (wasLiked) noteRepository.unlike(data.id) else noteRepository.like(data.id)
            result.onFailure {
                _state.value = _state.value.copy(
                    isLiked = wasLiked,
                    likeCount = beforeCount,
                    message = com.edushare.core.common.ErrorMessages.userMessage(it, "点赞失败")
                )
            }
        }
    }

    /** 校园圈点赞 / 取消点赞（乐观更新，失败回滚） */
    fun toggleCampusLike() {
        val data = _state.value.data ?: return
        if (!data.isCampus) return
        if (!_state.value.certified) {
            _state.value = _state.value.copy(message = "仅学校认证用户可点赞")
            return
        }
        val wasLiked = _state.value.isLiked
        val beforeCount = _state.value.likeCount
        _state.value = _state.value.copy(
            isLiked = !wasLiked,
            likeCount = beforeCount + if (wasLiked) -1 else 1
        )
        viewModelScope.launch {
            campusRepository.likePost(data.id, !wasLiked)
                .onFailure {
                    _state.value = _state.value.copy(
                        isLiked = wasLiked,
                        likeCount = beforeCount,
                        message = com.edushare.core.common.ErrorMessages.userMessage(it, "点赞失败")
                    )
                }
        }
    }

    private fun loadRelated(kpId: Long) {
        viewModelScope.launch {
            knowledgeRepository.related(kpId)
                .onSuccess { list ->
                    _state.value = _state.value.copy(related = list.filterNot { it.id == currentId }.map { k ->
                        val (text, atts) = AttachmentCodec.decode(k.content)
                        ContentData(id = k.id, title = k.title, content = text,
                            attachments = atts.map { a -> NoteAttachment(a.url, a.name, a.objectKey, a.isImage, a.contentType, a.fileSize) },
                            version = k.version)
                    })
                }
        }
    }

    /** 知识置顶：scope=GLOBAL 知识库 / COURSE 课程内。仅知识条目可用。 */
    fun togglePin(scope: String) {
        val data = _state.value.data ?: return
        if (!data.isKnowledge) return
        val pinned = if (scope == "GLOBAL") !data.pinGlobal else !data.pinCourse
        viewModelScope.launch {
            knowledgeRepository.setPin(data.id, scope, pinned)
                .onSuccess {
                    _state.value = _state.value.copy(
                        data = data.copy(pinGlobal = if (scope == "GLOBAL") pinned else data.pinGlobal,
                                         pinCourse = if (scope == "COURSE") pinned else data.pinCourse),
                        message = if (pinned) "已置顶" else "已取消置顶"
                    )
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "置顶失败")) }
        }
    }

    fun openRelated(id: Long) { load("knowledge", id) }

    fun increaseFontSize() { _state.value = _state.value.copy(fontSize = (_state.value.fontSize + 2).coerceAtMost(30)) }
    fun decreaseFontSize() { _state.value = _state.value.copy(fontSize = (_state.value.fontSize - 2).coerceAtLeast(10)) }
    /** 进入查看页时把明暗初始化为全局主题（仍保留页内「更多」菜单的日/夜切换能力）。 */
    fun initDarkMode(dark: Boolean) { _state.value = _state.value.copy(darkMode = dark) }

    fun toggleDarkMode() { _state.value = _state.value.copy(darkMode = !_state.value.darkMode) }

    private fun loadFavorites() {
        viewModelScope.launch {
            favoriteRepository.listFavorites()
                .onSuccess { _state.value = _state.value.copy(favorites = it) }
        }
    }

    fun openFavoritePicker() { _state.value = _state.value.copy(showFavoritePicker = true) }
    fun closeFavoritePicker() { _state.value = _state.value.copy(showFavoritePicker = false) }

    fun addToFavorite(favoriteId: Long) {
        val data = _state.value.data ?: return
        val itemType = if (data.isKnowledge) "KNOWLEDGE" else "NOTE"
        val previousIds = _state.value.noteFavoriteIds
        val previousFavorite = _state.value.favoriteStatus.favorite
        // 立即更新 UI，不等网络（NOTE 类型同步底部收藏按钮状态）
        if (!data.isKnowledge) {
            _state.value = _state.value.copy(
                noteFavoriteIds = if (favoriteId in previousIds) previousIds else previousIds + favoriteId,
                noteInFavorites = true,
                favoriteStatus = _state.value.favoriteStatus.copy(favorite = true),
                showFavoritePicker = false,
                message = "已加入收藏夹"
            )
        } else {
            _state.value = _state.value.copy(showFavoritePicker = false, message = "已加入收藏夹")
        }
        viewModelScope.launch {
            favoriteRepository.addItem(favoriteId, itemType, data.id, data.title)
                .onSuccess {
                    if (!data.isKnowledge) {
                        // 同步笔记收藏，保证「掌握状态」可用
                        noteRepository.favorite(data.id)
                    }
                }
                .onFailure {
                    // 失败回滚到点击前状态
                    _state.value = if (data.isKnowledge) {
                        _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "收藏失败"))
                    } else {
                        _state.value.copy(
                            noteFavoriteIds = previousIds,
                            noteInFavorites = previousIds.isNotEmpty(),
                            favoriteStatus = _state.value.favoriteStatus.copy(favorite = previousFavorite),
                            message = com.edushare.core.common.ErrorMessages.userMessage(it, "收藏失败")
                        )
                    }
                }
        }
    }

    fun createFavoriteAndAdd(name: String) {
        val data = _state.value.data ?: return
        val itemType = if (data.isKnowledge) "KNOWLEDGE" else "NOTE"
        viewModelScope.launch {
            favoriteRepository.createFavorite(name.trim())
                .onSuccess { fav ->
                    favoriteRepository.addItem(fav.id, itemType, data.id, data.title)
                        .onSuccess {
                            _state.value = _state.value.copy(showFavoritePicker = false, message = "已新建收藏夹并收藏")
                            if (!data.isKnowledge) {
                                noteRepository.favorite(data.id)
                                _state.value = _state.value.copy(
                                    favoriteStatus = _state.value.favoriteStatus.copy(favorite = true)
                                )
                                loadNoteFavoriteFolders(data.id)
                            }
                        }
                        .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "收藏失败")) }
                    loadFavorites()
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "新建收藏夹失败")) }
        }
    }

    /** 从某个收藏夹移出当前笔记。乐观更新：点击即变色，失败回滚。 */
    fun removeFromFavorite(favoriteId: Long) {
        val data = _state.value.data ?: return
        val itemType = if (data.isKnowledge) "KNOWLEDGE" else "NOTE"
        val previousIds = _state.value.noteFavoriteIds
        val remaining = previousIds.filter { it != favoriteId }
        // 立即更新 UI，不等网络
        if (!data.isKnowledge) {
            _state.value = _state.value.copy(
                noteFavoriteIds = remaining,
                noteInFavorites = remaining.isNotEmpty(),
                showFavoritePicker = false,
                message = "已移出收藏夹"
            )
        } else {
            _state.value = _state.value.copy(showFavoritePicker = false, message = "已移出收藏夹")
        }
        viewModelScope.launch {
            favoriteRepository.removeItem(favoriteId, itemType, data.id)
                .onFailure {
                    // 失败回滚到点击前状态
                    _state.value = if (data.isKnowledge) {
                        _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "移出失败"))
                    } else {
                        _state.value.copy(
                            noteFavoriteIds = previousIds,
                            noteInFavorites = previousIds.isNotEmpty(),
                            message = com.edushare.core.common.ErrorMessages.userMessage(it, "移出失败")
                        )
                    }
                }
        }
    }

    /**
     * 单击收藏按钮：快速收藏进「默认收藏夹」（懒创建），不弹选择框。
     * 已收藏则只提示（长按可选择其它收藏夹 / 移出）。乐观更新：点击即变色，失败回滚。
     */
    fun quickFavorite() {
        val data = _state.value.data ?: return
        if (data.isKnowledge) return
        if (_state.value.noteInFavorites) {
            _state.value = _state.value.copy(message = "已收藏，长按可选择收藏夹")
            return
        }
        val previousIds = _state.value.noteFavoriteIds
        val previousFavorite = _state.value.favoriteStatus.favorite
        // 立即更新 UI，不等网络
        _state.value = _state.value.copy(
            noteInFavorites = true,
            favoriteStatus = _state.value.favoriteStatus.copy(favorite = true),
            message = "已快速收藏"
        )
        viewModelScope.launch {
            // 1) 同步笔记收藏（掌握状态依赖它）
            val noteOk = noteRepository.favorite(data.id).isSuccess
            if (!noteOk) {
                _state.value = _state.value.copy(
                    noteInFavorites = false,
                    favoriteStatus = _state.value.favoriteStatus.copy(favorite = previousFavorite),
                    message = "收藏失败"
                )
                return@launch
            }
            // 2) 懒创建 / 取默认收藏夹
            val favoriteId = _state.value.favorites.firstOrNull { it.isDefault == 1 }?.id
                ?: favoriteRepository.createFavorite(DEFAULT_FAVORITE_NAME, isDefault = true).getOrNull()?.id
            if (favoriteId == null) {
                // 笔记收藏成功但未进夹：底部收藏按钮按「收藏夹维度」回滚
                _state.value = _state.value.copy(
                    noteInFavorites = previousIds.isNotEmpty(),
                    message = "已收藏笔记，但默认收藏夹创建失败"
                )
                return@launch
            }
            loadFavorites()
            // 3) 加入默认收藏夹
            favoriteRepository.addItem(favoriteId, "NOTE", data.id, data.title)
                .onSuccess {
                    _state.value = _state.value.copy(
                        noteFavoriteIds = if (favoriteId in previousIds) previousIds else previousIds + favoriteId,
                        message = "已快速收藏到默认收藏夹，长按可选择其它收藏夹"
                    )
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        noteInFavorites = previousIds.isNotEmpty(),
                        message = "已收藏笔记，但加入收藏夹失败"
                    )
                }
        }
    }

    /** 收藏 / 取消收藏当前笔记（笔记专用，区别于「收藏到合集」） */
    fun toggleNoteFavorite() {
        val data = _state.value.data ?: return
        if (data.isKnowledge) return
        viewModelScope.launch {
            val favorited = _state.value.favoriteStatus.favorite
            val result = if (favorited) noteRepository.unfavorite(data.id) else noteRepository.favorite(data.id)
            result.onSuccess {
                _state.value = if (favorited) {
                    _state.value.copy(
                        favoriteStatus = FavoriteStatus(false, "NONE"),
                        message = "已取消收藏"
                    )
                } else {
                    _state.value.copy(
                        favoriteStatus = FavoriteStatus(true, "NONE"),
                        message = "已收藏笔记"
                    )
                }
                // 新收藏成功：自动收入「默认收藏夹」（懒创建），并弹选择框允许改到其它夹
                if (!favorited) autoAddToDefaultFavorite(data.id, data.title)
            }.onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "操作失败")) }
        }
    }

    /** 收藏笔记后自动收入「默认收藏夹」（懒创建），并弹出收藏夹选择框允许改到其它夹。 */
    private fun autoAddToDefaultFavorite(noteId: Long, title: String) {
        viewModelScope.launch {
            val existing = _state.value.favorites.firstOrNull { it.isDefault == 1 }
            val favoriteId = if (existing != null) {
                existing.id
            } else {
                val created = favoriteRepository.createFavorite(DEFAULT_FAVORITE_NAME, isDefault = true).getOrNull()
                if (created == null) {
                    _state.value = _state.value.copy(message = "已收藏笔记，但默认收藏夹创建失败")
                    return@launch
                }
                loadFavorites()
                created.id
            }
            favoriteRepository.addItem(favoriteId, "NOTE", noteId, title)
                .onSuccess {
                    _state.value = _state.value.copy(
                        showFavoritePicker = true,
                        message = "已收藏到「默认收藏夹」，可改到其它收藏夹"
                    )
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "已收藏笔记，但加入收藏夹失败")) }
        }
    }

    /** 设置掌握状态：NONE / MASTERED / UNMASTERED。掌握按钮与收藏状态绑定，未收藏时提示先收藏。乐观更新：点击即变色，失败回滚。 */
    fun setMasteredStatus(status: String) {
        val data = _state.value.data ?: return
        if (data.isKnowledge) return
        if (!_state.value.favoriteStatus.favorite) {
            _state.value = _state.value.copy(message = "请先收藏该笔记后再设置掌握状态")
            return
        }
        val previousStatus = _state.value.favoriteStatus.masteredStatus
        if (previousStatus == status) return
        // 立即更新 UI，不等网络
        _state.value = _state.value.copy(
            favoriteStatus = _state.value.favoriteStatus.copy(masteredStatus = status),
            message = when (status) {
                "MASTERED" -> "已标记为掌握"
                "UNMASTERED" -> "已标记为未掌握"
                else -> "已清除掌握标记"
            }
        )
        viewModelScope.launch {
            noteRepository.setMasteredStatus(data.id, status)
                .onFailure {
                    // 失败回滚到点击前状态
                    _state.value = _state.value.copy(
                        favoriteStatus = _state.value.favoriteStatus.copy(masteredStatus = previousStatus),
                        message = com.edushare.core.common.ErrorMessages.userMessage(it, "设置掌握状态失败")
                    )
                }
        }
    }

    /** 插眼 / 取消插眼当前笔记（有新评论会提醒）。乐观更新：点击即变色，失败回滚。 */
    fun toggleWatch() {
        val data = _state.value.data ?: return
        if (data.isKnowledge) return
        val wasWatching = _state.value.watching
        // 立即更新 UI，不等网络
        _state.value = _state.value.copy(
            watching = !wasWatching,
            message = if (wasWatching) "已取消插眼" else "已插眼，有新评论会提醒你"
        )
        viewModelScope.launch {
            val result = if (wasWatching) {
                notificationRepository.unwatch(data.id)
            } else {
                notificationRepository.watch(data.id)
            }
            result.onFailure {
                // 失败回滚到点击前状态
                _state.value = _state.value.copy(
                    watching = wasWatching,
                    message = com.edushare.core.common.ErrorMessages.userMessage(it, "操作失败")
                )
            }
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    /** 发起 AI 分析：提交异步任务 → 轮询状态 → 取结果（仅笔记可用）。 */
    fun analyzeNote() {
        val d = _state.value.data ?: return
        if (d.isKnowledge) return
        if (_state.value.aiAnalyzing) return
        viewModelScope.launch {
            _state.value = _state.value.copy(aiAnalyzing = true, showAiReport = false, message = "正在提交分析…")
            val taskId = analysisRepository.analyzeNote(d.id).getOrElse {
                _state.value = _state.value.copy(aiAnalyzing = false, message = "发起分析失败：${it.message}")
                return@launch
            }
            // 轮询任务状态，最多 ~15 秒（15 次 × 1 秒）
            var finished = false
            repeat(15) {
                val status = analysisRepository.taskStatus(taskId).getOrNull() ?: "FAILED"
                if (status.equals("SUCCESS", true)) { finished = true; return@repeat }
                if (status.equals("FAILED", true)) {
                    _state.value = _state.value.copy(aiAnalyzing = false, message = "分析失败，请稍后重试")
                    finished = true
                    return@repeat
                }
                delay(1000)
            }
            if (!finished) {
                _state.value = _state.value.copy(aiAnalyzing = false, message = "分析超时，请稍后查看结果")
                return@launch
            }
            val report = analysisRepository.noteResult(d.id).getOrElse {
                _state.value = _state.value.copy(aiAnalyzing = false, message = "获取分析结果失败：${it.message}")
                return@launch
            }
            _state.value = _state.value.copy(aiAnalyzing = false, aiReport = report, showAiReport = true, message = null)
        }
    }

    fun dismissAiReport() { _state.value = _state.value.copy(showAiReport = false) }

    companion object {
        private const val DEFAULT_FAVORITE_NAME = "默认收藏夹"
    }
}
