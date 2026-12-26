package com.edushare.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.BadgeSyncBus
import com.edushare.core.common.FollowChangeBus
import com.edushare.core.common.NotificationPushBus
import com.edushare.domain.model.Course
import com.edushare.domain.model.Note
import com.edushare.domain.model.SocialUser
import com.edushare.domain.model.User
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.NotificationRepository
import com.edushare.domain.repository.UserSocialRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/** 首页状态：用户信息、内容推荐流、我的课程、加载状态。 */
data class HomeState(
    val user: User? = null,
    val courses: List<Course> = emptyList(),
    /** 推荐流：他人已审核通过的共享笔记（不含自己的私有/待审核） */
    val feed: List<Note> = emptyList(),
    /** 关注流：已关注用户发布的公开笔记（由 feed 按关注用户 id 过滤） */
    val followingFeed: List<Note> = emptyList(),
    /** 已关注的用户（用于关注流过滤与作者名展示） */
    val followingUsers: List<SocialUser> = emptyList(),
    /** 已关注用户 id 集合（关注按钮即时反馈 + 关注流过滤） */
    val followingIds: Set<Long> = emptySet(),
    /** 0 推荐 / 1 关注 / 2 课程 */
    val tab: Int = 0,
    val loading: Boolean = false,
    /** 下拉刷新中（独立于首次 loading，用于明确视觉反馈） */
    val refreshing: Boolean = false,
    val error: String? = null,
    /** 是否已完成首次加载（用于避免页面切换时重复请求） */
    val loadedOnce: Boolean = false,
    /** 站内消息未读数（插眼笔记新评论提醒） */
    val unreadCount: Long = 0,
    /** 未读数是否已成功从服务端拉取（失败时保留旧值，不误清角标） */
    val unreadLoaded: Boolean = false
)

/** 首页 ViewModel：社区内容推荐 + 我的课程。 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val courseRepository: CourseRepository,
    private val noteRepository: NoteRepository,
    private val notificationRepository: NotificationRepository,
    private val userSocialRepository: UserSocialRepository,
    private val pushBus: NotificationPushBus,
    private val badgeSyncBus: BadgeSyncBus,
    private val followChangeBus: FollowChangeBus
) : ViewModel() {

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    /** 上次加载时间：用于页面切换节流，避免重复请求 */
    private var lastLoadAt = 0L

    /** 请求序号：只有最新一次请求的结果才写入状态，旧请求结果丢弃 */
    private var requestSeq = 0
    /** 上次推荐流顺序，用于避免连续刷新洗出完全相同的排列 */
    private var lastFeedIds: List<Long> = emptyList()

    private fun reshuffleFeed(items: List<com.edushare.domain.model.Note>): List<com.edushare.domain.model.Note> {
        if (items.size <= 1) return items
        for (attempt in 0 until 8) {
            val candidate = items.shuffled()
            if (candidate.map { it.id } != lastFeedIds) {
                lastFeedIds = candidate.map { it.id }
                return candidate
            }
        }
        // 极端小列表（如仅 2 条）兜底：旋转一位保证与上次不同
        val rotated = items.drop(1) + items.take(1)
        lastFeedIds = rotated.map { it.id }
        return rotated
    }

    init {
        load(force = true)
        loadUnreadCount()
        // 实时推送到达时立即刷新未读 Badge（消息本体已由服务端落库，这里只重新计数）
        viewModelScope.launch {
            pushBus.events.collect { loadUnreadCount() }
        }
        // 消息中心「标记已读/全部已读」后同步未读数，铃铛立即从实心红变线条图标
        viewModelScope.launch {
            badgeSyncBus.counts.collect { count ->
                _state.value = _state.value.copy(unreadCount = count, unreadLoaded = true)
            }
        }
    }

    /** 加载未读消息数（独立请求，失败不阻断首页内容） */
    fun loadUnreadCount() {
        viewModelScope.launch {
            notificationRepository.unreadCount()
                .onSuccess {
                    _state.value = _state.value.copy(unreadCount = it, unreadLoaded = true)
                    badgeSyncBus.emit(it)
                }
                .onFailure { e -> Log.w("HomeVM", "未读数加载失败（不阻断首页）: ${e.message}") }
        }
    }

    fun setTab(tab: Int) {
        _state.value = _state.value.copy(tab = tab)
    }

    /**
     * 加载首页数据。
     * force=false 时若 30 秒内已加载过则跳过，避免页面切换重复请求；下拉/重试请传 force=true。
     * 一次获取用户（selfId 与 user 共用），统一超时保护 + try/catch/finally，异常时也能进入 Error 态且 loading 一定复位。
     */
    fun load(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && _state.value.loadedOnce && now - lastLoadAt < 30_000L) return
        lastLoadAt = now
        val seq = ++requestSeq
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null, refreshing = force)
            try {
                val result = withTimeoutOrNull(15_000L) {
                    coroutineScope {
                        // 4 个独立接口并发请求，总耗时由累加变为取最大值
                        val userDeferred = async { authRepository.currentUser() }
                        val feedDeferred = async { noteRepository.refreshNotes(null, null, sortBy = "RANDOM", forceRefresh = true) }
                        val courseDeferred = async { courseRepository.refreshCourses() }
                        val followingDeferred = async { userSocialRepository.listFollowing() }
                        val userResult = userDeferred.await()
                        val selfId = userResult.getOrNull()?.id
                        // 推荐流返回即先渲染，不等待课程/关注列表
                        val feedResult = feedDeferred.await()
                        val visibleFeed = feedResult.getOrNull()?.filter {
                            it.visibility == "SHARED" &&
                                it.auditStatus == "APPROVED" &&
                                (selfId == null || it.userId != selfId)
                        } ?: emptyList()
                        // 每次刷新客户端重新洗牌，保证推荐流顺序必定变化（不依赖后端 RANDOM/缓存）
                        val shuffledFeed = reshuffleFeed(visibleFeed)
                        if (seq == requestSeq) {
                            _state.value = _state.value.copy(
                                user = userResult.getOrNull(),
                                feed = shuffledFeed,
                                loading = false,
                                loadedOnce = true
                            )
                        }
                        Triple(userResult, selfId, Triple(
                            Pair(feedResult, shuffledFeed), courseDeferred.await(), followingDeferred.await()
                        ))
                    }
                }
                if (seq != requestSeq) return@launch  // 已有更新的请求，丢弃本次结果
                when {
                    result == null -> _state.value = _state.value.copy(
                        loading = false, error = "请求超时，请检查网络后重试", loadedOnce = true
                    )
                    else -> {
                        val (userResult, selfId, triple) = result
                        val (feedResult, feed) = triple.first
                        val courseResult = triple.second
                        val followingResult = triple.third
                        // 推荐流：仅他人 SHARED + APPROVED 的笔记，保持本次唯一一次洗牌结果
                        val visibleFeed = feedResult.getOrNull()?.filter {
                            it.visibility == "SHARED" &&
                                it.auditStatus == "APPROVED" &&
                                (selfId == null || it.userId != selfId)
                        } ?: emptyList()
                        // 关注流：保持时间序，从推荐候选里筛出已关注用户发布的笔记
                        val followingUsers = followingResult.getOrNull() ?: emptyList()
                        val followingIds = followingUsers.map { it.id }.toSet()
                        val followingFeed = visibleFeed.filter { it.userId in followingIds }
                        val courses = courseResult.getOrNull() ?: emptyList()
                        // 任一接口失败都给出提示，但保留其它接口已返回的数据（关注列表失败静默降级为空关注流）
                        val err = userResult.exceptionOrNull()?.message
                            ?: feedResult.exceptionOrNull()?.message
                            ?: courseResult.exceptionOrNull()?.message
                        _state.value = _state.value.copy(
                            user = userResult.getOrNull(),
                            feed = feed,
                            followingFeed = followingFeed,
                            followingUsers = followingUsers,
                            followingIds = followingUsers.map { it.id }.toSet(),
                            courses = courses,
                            loading = false,
                            error = err,
                            loadedOnce = true
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e  // 协程取消正常传播，不吞掉
            } catch (e: Exception) {
                // 未被 Repository 转成 Result 的异常也要进入 Error 状态
                if (seq == requestSeq) {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(e, "加载失败，请重试"),
                        loadedOnce = true
                    )
                }
            } finally {
                // 兜底：任何异常路径都不能让 loading / refreshing 永久停留
                if (seq == requestSeq) {
                    val patch = _state.value.copy(loading = false, refreshing = false)
                    _state.value = patch
                }
            }
        }
    }

    /** 点赞/取消点赞：先乐观更新两个列表，失败则回滚。 */
    fun toggleLike(noteId: Long) {
        val current = _state.value.feed.firstOrNull { it.id == noteId }
            ?: _state.value.followingFeed.firstOrNull { it.id == noteId }
            ?: return
        val willLike = !current.liked
        fun List<Note>.apply(liked: Boolean, count: Long) = map { n ->
            if (n.id == noteId) n.copy(liked = liked, likeCount = count) else n
        }
        val newCount = (current.likeCount + if (willLike) 1L else -1L).coerceAtLeast(0L)
        _state.value = _state.value.copy(
            feed = _state.value.feed.apply(willLike, newCount),
            followingFeed = _state.value.followingFeed.apply(willLike, newCount)
        )
        viewModelScope.launch {
            val result = if (willLike) noteRepository.like(noteId) else noteRepository.unlike(noteId)
            if (result.isFailure) {
                _state.value = _state.value.copy(
                    feed = _state.value.feed.apply(current.liked, current.likeCount),
                    followingFeed = _state.value.followingFeed.apply(current.liked, current.likeCount)
                )
            }
        }
    }

    /**
     * 关注/取消关注作者：乐观更新关注 id 集合与关注流，失败回滚。
     * 关注后立即把该作者已公开的笔记并入关注流，无需等待 30 秒缓存过期。
     */
    fun toggleFollow(authorId: Long, authorName: String) {
        if (authorId <= 0) return
        val wasFollowing = _state.value.followingIds.contains(authorId)
        fun List<Note>.visibleFor(ids: Set<Long>) = filter { it.userId in ids }
        val newIds = _state.value.followingIds.toMutableSet().apply {
            if (wasFollowing) remove(authorId) else add(authorId)
        }
        _state.value = _state.value.copy(
            followingIds = newIds,
            followingFeed = _state.value.feed.visibleFor(newIds),
            followingUsers = if (wasFollowing) {
                _state.value.followingUsers.filterNot { it.id == authorId }
            } else {
                _state.value.followingUsers + SocialUser(
                    id = authorId, username = "", nickname = authorName
                )
            }
        )
        viewModelScope.launch {
            val result = if (wasFollowing) userSocialRepository.unfollow(authorId)
                         else userSocialRepository.follow(authorId)
            if (result.isSuccess) {
                followChangeBus.emit(authorId, !wasFollowing)
            } else {
                val oldIds = _state.value.followingIds.toMutableSet().apply {
                    if (wasFollowing) add(authorId) else remove(authorId)
                }
                _state.value = _state.value.copy(
                    followingIds = oldIds,
                    followingFeed = _state.value.feed.visibleFor(oldIds)
                )
            }
        }
    }
}
