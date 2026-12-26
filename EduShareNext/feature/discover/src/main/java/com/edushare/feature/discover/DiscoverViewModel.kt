package com.edushare.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.BadgeSyncBus
import com.edushare.core.common.NotificationPushBus
import com.edushare.core.common.FollowChangeBus
import com.edushare.domain.model.Advertisement
import com.edushare.domain.model.Course
import com.edushare.domain.model.Note
import com.edushare.domain.model.SocialUser
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.NotificationRepository
import com.edushare.domain.repository.UserSocialRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import kotlin.math.max

/**
 * 发现页状态：三个内容 Tab。
 * 0 笔记广场（他人审核通过的共享笔记）/ 1 关注·插眼（关注用户 + 插眼笔记）/ 2 课程广场（全部课程）。
 */
data class DiscoverState(
    val tab: Int = 0,
    val keyword: String = "",
    /** 学校范围：true=只看本校 / false=全高校（需求9，统一作用于四个 Tab） */
    val onlySchool: Boolean = true,
    val sharedNotes: List<Note> = emptyList(),
    /** 关注·插眼 Tab：关键词非空时为搜索结果，否则为「我的关注」列表 */
    val socialUsers: List<SocialUser> = emptyList(),
    val followingIds: Set<Long> = emptySet(),
    /** 插眼（订阅评论更新）的笔记列表 */
    val watchedNotes: List<Note> = emptyList(),
    /** 课程广场：全部开课实例 */
    val courses: List<Course> = emptyList(),
    /** 校园圈帖子 */
    val campusPosts: List<com.edushare.domain.model.CampusPost> = emptyList(),
    /** 推荐/校园圈瀑布流广告：按后端配置频率插入，不改任何原有内容 */
    val recommendAds: List<Advertisement> = emptyList(),
    val campusAds: List<Advertisement> = emptyList(),
    /** 点击关注用户头像后展示的动态：该用户发布的公开笔记 */
    val authorNotesUser: SocialUser? = null,
    val authorNotes: List<Note> = emptyList(),
    val authorNotesLoading: Boolean = false,
    val loading: Boolean = false,
    /** 下拉刷新中（独立于首屏 loading，用于明确视觉反馈） */
    val refreshing: Boolean = false,
    val error: String? = null,
    /** 关注/取消关注等轻量操作提示，不触发整屏错误态 */
    val message: String? = null,
    /** 是否已至少成功加载过一次（区分「首次加载」与「筛选后为空」） */
    val loadedOnce: Boolean = false,
    val unreadCount: Long = 0
) {
    val isEmpty: Boolean get() = when (tab) {
        0 -> sharedNotes.isEmpty()
        1 -> socialUsers.isEmpty() && watchedNotes.isEmpty()
        3 -> campusPosts.isEmpty()
        else -> courses.isEmpty()
    }
}

/** 一次加载的结果，按 Tab 归类。 */
private data class DiscoverData(
    val sharedNotes: List<Note> = emptyList(),
    val socialUsers: List<SocialUser> = emptyList(),
    val followingIds: Set<Long> = emptySet(),
    val watchedNotes: List<Note> = emptyList(),
    val courses: List<Course> = emptyList(),
    val campusPosts: List<com.edushare.domain.model.CampusPost> = emptyList()
)

/**
 * 发现模块 ViewModel。
 * 笔记广场走 notes/search（他人审核通过的共享笔记）；
 * 关注·插眼走 users/search + users/following（用户）与 notes/watched（插眼笔记）；
 * 课程广场走 courses（全部开课实例），关键词在客户端按课程名过滤。
 *
 * 防「永久 Loading」：用 requestSeq 丢弃过期结果（不再 cancel 协程），并用 try/finally 保证 loading 一定复位。
 */
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val authRepository: AuthRepository,
    private val courseRepository: CourseRepository,
    private val userSocialRepository: UserSocialRepository,
    private val notificationRepository: NotificationRepository,
    private val campusRepository: com.edushare.domain.repository.CampusRepository,
    private val followChangeBus: FollowChangeBus,
    private val badgeSyncBus: BadgeSyncBus,
    private val pushBus: NotificationPushBus,
    private val advertisementRepository: com.edushare.domain.repository.AdvertisementRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DiscoverState())
    val state: StateFlow<DiscoverState> = _state.asStateFlow()

    /** 请求序号：只有最新一次请求的结果才写入状态，旧请求结果直接丢弃 */
    private var requestSeq = 0

    init {
        search()
        refreshAds()
        refreshUnreadCount()
        viewModelScope.launch {
            badgeSyncBus.counts.collect { count ->
                _state.value = _state.value.copy(unreadCount = count)
            }
        }
        viewModelScope.launch {
            pushBus.events.collect { refreshUnreadCount() }
        }
    }

    /** 实时拉取未读数，保证铃铛图标与消息中心红点一致 */
    fun refreshUnreadCount() {
        viewModelScope.launch {
            notificationRepository.unreadCount().onSuccess { count ->
                _state.value = _state.value.copy(unreadCount = count)
                badgeSyncBus.emit(count)
            }
        }
    }

    fun setTab(tab: Int) {
        if (_state.value.tab == tab) return
        _state.value = _state.value.copy(tab = tab, error = null)
        search()
    }

    fun setKeyword(value: String) {
        _state.value = _state.value.copy(keyword = value)
    }

    /** 切换本校 / 全高校范围（需求9），切换后立即按当前 Tab 重新加载。 */
    fun setOnlySchool(value: Boolean) {
        if (_state.value.onlySchool == value) return
        _state.value = _state.value.copy(onlySchool = value, error = null)
        refreshAds()
        search()
    }

    /** 广告位失败静默，绝不影响笔记/校园圈正常加载；频率取启用广告的最小值，按位置插入。 */
    fun refreshAds() {
        viewModelScope.launch {
            val scope = if (_state.value.onlySchool) "SCHOOL" else "ALL"
            val all = advertisementRepository.activeAds(scope = scope).getOrNull().orEmpty()
            val recommend = all.filter { it.slot.equals("RECOMMEND", ignoreCase = true) }
            val campus = all.filter { it.slot.equals("CAMPUS", ignoreCase = true) }
            _state.value = _state.value.copy(recommendAds = recommend, campusAds = campus)
        }
    }

    /** 瀑布流插入位置：每 frequency 条内容后出现 1 条广告，显式构造统一列表避免索引错位。 */
    private fun adFrequency(ads: List<Advertisement>): Int =
        if (ads.isEmpty()) 0 else ads.minOf { max(1, it.frequency) }

    /** 把内容与广告合成为同一有序流：每 freq 条内容后插入 1 条广告。 */
    fun <T> mergeFeed(items: List<T>, ads: List<Advertisement>, keyOf: (T) -> Long): List<Pair<String, Any>> {
        val freq = adFrequency(ads)
        val out = mutableListOf<Pair<String, Any>>()
        items.forEachIndexed { index, item ->
            out.add("c-${keyOf(item)}" to (item as Any))
            if (freq > 0 && (index + 1) % freq == 0) {
                val ad = ads[((index + 1) / freq - 1) % ads.size]
                out.add("a-${ad.id}-$index" to ad)
            }
        }
        return out
    }

    /** 搜索当前 Tab 内容。旧请求不取消，用序号丢弃过期结果。force=true 表示下拉刷新，绕过缓存。 */
    fun search(force: Boolean = false) {
        val seq = ++requestSeq
        val tab = _state.value.tab
        val kw = _state.value.keyword.ifBlank { null }
        val onlySchool = _state.value.onlySchool
        _state.value = _state.value.copy(loading = true, error = null, refreshing = force)
        if (force) refreshAds()
        viewModelScope.launch {
            try {
                val result = withTimeoutOrNull(15_000L) {
                    when (tab) {
                        0 -> {
                            val selfId = runCatching { authRepository.currentUser().getOrNull()?.id }.getOrNull()
                            noteRepository.refreshNotes(null, kw, "RECOMMEND", forceRefresh = force, onlySchool = onlySchool).map { notes ->
                                // 展示「已审核通过」的共享笔记（含自己发布的过审笔记，便于在搜索中找到）
                                val shared = notes.filter {
                                    it.visibility == "SHARED" && it.auditStatus == "APPROVED"
                                }
                                // 每次刷新强制改变推荐顺序（与上次不同则采用，否则旋转一位）
                                val prev = _state.value.sharedNotes.map { it.id }
                                val shuffled = if (shared.size <= 1) shared else {
                                    val candidate = shared.shuffled()
                                    if (candidate.map { it.id } != prev) candidate else shared.drop(1) + shared.take(1)
                                }
                                DiscoverData(sharedNotes = shuffled)
                            }
                        }
                        1 -> {
                            // 关注 Tab：有关键词搜用户，否则显示我的关注列表；插眼笔记独立加载，失败静默
                            val ids = if (kw != null) {
                                userSocialRepository.listFollowing(onlySchool).getOrNull()
                                    ?.map { it.id }?.toSet() ?: emptySet()
                            } else emptySet()
                            val usersResult = if (kw != null) {
                                userSocialRepository.searchUsers(kw, onlySchool)
                            } else {
                                userSocialRepository.listFollowing(onlySchool)
                            }
                            val watched = notificationRepository.watchedNotes().getOrNull() ?: emptyList()
                            usersResult.map { users ->
                                DiscoverData(
                                    socialUsers = users,
                                    followingIds = if (kw != null) ids else users.map { it.id }.toSet(),
                                    watchedNotes = watched
                                )
                            }
                        }
                        3 -> {
                            // 校园圈：按本校/全高校范围过滤（keyword 客户端按内容过滤）
                            campusRepository.listPosts(onlySchool, 1, 100).map { page ->
                                DiscoverData(
                                    campusPosts = if (kw != null) {
                                        page.records.filter { it.content.contains(kw, ignoreCase = true) }
                                    } else page.records
                                )
                            }
                        }
                        else -> {
                            // 课程广场：按本校/全高校范围过滤，关键词按课程名在客户端过滤；force 时绕过缓存
                            courseRepository.allCourses(onlySchool = onlySchool, forceRefresh = force).map { list ->
                                DiscoverData(
                                    courses = if (kw != null) {
                                        list.filter { it.name.contains(kw, ignoreCase = true) }
                                    } else list
                                )
                            }
                        }
                    }
                }
                if (seq != requestSeq) return@launch
                when {
                    result == null -> _state.value = _state.value.copy(
                        loading = false, error = "请求超时，请检查网络后重试", loadedOnce = true
                    )
                    result.isSuccess -> {
                        val d = result.getOrThrow()
                        _state.value = _state.value.copy(
                            sharedNotes = if (tab == 0) d.sharedNotes else _state.value.sharedNotes,
                            socialUsers = if (tab == 1) d.socialUsers else _state.value.socialUsers,
                            followingIds = if (tab == 1) d.followingIds else _state.value.followingIds,
                            watchedNotes = if (tab == 1) d.watchedNotes else _state.value.watchedNotes,
                            courses = if (tab == 2) d.courses else _state.value.courses,
                            campusPosts = if (tab == 3) d.campusPosts else _state.value.campusPosts,
                            loading = false, error = null, loadedOnce = true
                        )
                    }
                    else -> _state.value = _state.value.copy(
                        loading = false,
                        error = result.exceptionOrNull()?.let { com.edushare.core.common.ErrorMessages.userMessage(it, "加载失败，请重试") } ?: "加载失败，请重试",
                        loadedOnce = true
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (seq == requestSeq) {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = com.edushare.core.common.ErrorMessages.userMessage(e, "加载失败，请重试"),
                        loadedOnce = true
                    )
                }
            } finally {
                // 兜底：任何路径都不能让 loading / refreshing 永久停留
                if (seq == requestSeq) {
                    _state.value = _state.value.copy(loading = false, refreshing = false)
                }
            }
        }
    }

    /** 关注 / 取消关注用户，成功后即时更新按钮状态。 */
    fun toggleFollow(userId: Long) {
        viewModelScope.launch {
            val following = _state.value.followingIds.contains(userId)
            val result = if (following) {
                userSocialRepository.unfollow(userId)
            } else {
                userSocialRepository.follow(userId)
            }
            result.onSuccess {
                val ids = _state.value.followingIds.toMutableSet()
                if (following) ids.remove(userId) else ids.add(userId)
                _state.value = _state.value.copy(
                    followingIds = ids,
                    message = if (following) "已取消关注" else "关注成功"
                )
                followChangeBus.emit(userId, !following)
            }.onFailure { e ->
                _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(e, "操作失败"))
            }
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    /** 点击关注用户头像：打开该用户的公开笔记动态弹窗并加载。 */
    fun openAuthorNotes(user: SocialUser) {
        _state.value = _state.value.copy(
            authorNotesUser = user, authorNotes = emptyList(), authorNotesLoading = true
        )
        viewModelScope.launch {
            noteRepository.notesByAuthor(user.id)
                .onSuccess { _state.value = _state.value.copy(authorNotes = it, authorNotesLoading = false) }
                .onFailure {
                    _state.value = _state.value.copy(
                        authorNotesLoading = false, message = com.edushare.core.common.ErrorMessages.userMessage(it, "加载用户动态失败")
                    )
                }
        }
    }

    fun closeAuthorNotes() {
        _state.value = _state.value.copy(authorNotesUser = null, authorNotes = emptyList())
    }

    /** 点赞/取消点赞：三个笔记列表统一乐观更新，失败回滚。 */
    fun toggleLike(noteId: Long) {
        val current = _state.value.sharedNotes.firstOrNull { it.id == noteId }
            ?: _state.value.watchedNotes.firstOrNull { it.id == noteId }
            ?: _state.value.authorNotes.firstOrNull { it.id == noteId }
            ?: return
        val willLike = !current.liked
        val delta = if (willLike) 1L else -1L
        // 用增量而非绝对快照，回滚只撤销自己那次 +1/-1，不覆盖期间其它成功变更
        fun List<Note>.apply(liked: Boolean, d: Long) = map { n ->
            if (n.id == noteId) n.copy(liked = liked, likeCount = (n.likeCount + d).coerceAtLeast(0L)) else n
        }
        _state.value = _state.value.copy(
            sharedNotes = _state.value.sharedNotes.apply(willLike, delta),
            watchedNotes = _state.value.watchedNotes.apply(willLike, delta),
            authorNotes = _state.value.authorNotes.apply(willLike, delta)
        )
        viewModelScope.launch {
            val result = if (willLike) noteRepository.like(noteId) else noteRepository.unlike(noteId)
            if (result.isFailure) {
                val revertDelta = -delta
                _state.value = _state.value.copy(
                    sharedNotes = _state.value.sharedNotes.apply(!willLike, revertDelta),
                    watchedNotes = _state.value.watchedNotes.apply(!willLike, revertDelta),
                    authorNotes = _state.value.authorNotes.apply(!willLike, revertDelta)
                )
            }
        }
    }

    /** 校园圈发帖 */
    fun publishCampusPost(content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            campusRepository.createPost(content.trim(), emptyList(), "SCHOOL")
                .onSuccess {
                    _state.value = _state.value.copy(message = "发布成功")
                    search(force = true)
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "发布失败")
                    )
                }
        }
    }

    /** 删除本人校园圈帖子 */
    fun deleteCampusPost(id: Long) {
        viewModelScope.launch {
            campusRepository.deletePost(id)
                .onSuccess { search(force = true) }
                .onFailure {
                    _state.value = _state.value.copy(
                        error = com.edushare.core.common.ErrorMessages.userMessage(it, "删除失败")
                    )
                }
        }
    }
}
