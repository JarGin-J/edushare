package com.edushare.domain.repository

import com.edushare.domain.model.*
import kotlinx.coroutines.flow.Flow

/** Repository 契约：数据层对领域层暴露的唯一入口，UI/UseCase 不直接依赖网络或数据库。 */

interface AuthRepository {
    val isLoggedIn: Flow<Boolean>
    suspend fun login(username: String, password: String): Result<User>
    suspend fun register(username: String, password: String, nickname: String? = null): Result<Unit>
    /** 退出登录；invalidateServer=false 用于已被挤下线时仅清本地凭证，避免用失效 token 再请求 */
    suspend fun logout(invalidateServer: Boolean = true)
    suspend fun currentUser(): Result<User?>
    /** 更新个人资料（昵称/头像/简介）。 */
    suspend fun updateProfile(nickname: String?, avatar: String?, bio: String?): Result<Unit>
    /** 修改密码：校验原密码后更新。 */
    suspend fun changePassword(oldPassword: String, newPassword: String): Result<Unit>
}

/** 广告投放仓库：只读启用广告，按频率插入瀑布流 */
interface AdvertisementRepository {
    suspend fun activeAds(slot: String? = null, scope: String? = null): Result<List<Advertisement>>
    suspend fun reportClick(id: Long)
}

/** 用户操作记录仓库 */
interface OperationLogRepository {
    suspend fun listMine(page: Int = 1, size: Int = 20): Result<Pair<List<OperationLog>, Int>>
}

/** 图片/文件上传仓库：上传后返回 URL 与对象信息（COS 按 bizType 分文件夹） */
interface UploadRepository {
    /** 上传头像，返回访问 URL（后端自动写用户资料） */
    suspend fun uploadAvatar(uriString: String): Result<String>
    /** 上传课程主体介绍图 */
    suspend fun uploadCourseCover(courseId: Long, uriString: String): Result<String>
    /** 上传开课实例介绍图 */
    suspend fun uploadOfferingCover(offeringId: Long, uriString: String): Result<String>
    /** 上传笔记附件，返回对象信息（含 url 供 Markdown 引用） */
    suspend fun uploadAttachment(uriString: String): Result<UploadedFile>
    /** 上传评论图片：压缩为长边 480 的 webp 小文件，返回访问 URL */
    suspend fun uploadCommentImage(uriString: String): Result<String>
    /** 过期/403 存储链接换新签名 */
    suspend fun resignStorageUrl(url: String): Result<String>
}

/** 学校认证仓库：OCR 预览 / 提交 / 状态查询 */
interface CertificationRepository {
    suspend fun recognize(imageBase64: String): Result<CertPreview>
    suspend fun submit(
        realName: String, schoolId: Long,
        imageBase64: String? = null, aiConfirmedNewSchool: Boolean = false
    ): Result<Unit>
    suspend fun status(): Result<CertStatus>
    suspend fun schools(): Result<List<SchoolCandidate>>
}

interface CourseRepository {
    fun observeCourses(): Flow<List<Course>>
    suspend fun refreshCourses(forceRefresh: Boolean = false): Result<List<Course>>
    /** 全部开课实例（标注 joined），供课程库区分已加入/未加入 */
    suspend fun allCourses(onlySchool: Boolean = false, forceRefresh: Boolean = false): Result<List<Course>>
    suspend fun courseDetail(id: Long): Result<Course>
    suspend fun chapters(id: Long): Result<List<Chapter>>
    suspend fun memberCount(id: Long): Result<Int>
    suspend fun join(id: Long): Result<Unit>
    suspend fun leave(id: Long): Result<Unit>
}

interface NoteRepository {
    fun observeNotes(offeringId: Long): Flow<List<Note>>
    /** 读取全部本地笔记缓存（不按课程过滤，含离线临时笔记），供 UI 离线展示全量缓存。 */
    fun observeAllNotes(): Flow<List<Note>>
    /** 按课程/关键词刷新笔记列表（后端 search）；offeringId 为 null 时查全部（发现页共享笔记）。 */
    suspend fun refreshNotes(offeringId: Long?, keyword: String? = null, sortBy: String? = null, forceRefresh: Boolean = false, mineOnly: Boolean = false, onlySchool: Boolean = false, likedOnly: Boolean = false): Result<List<Note>>
    /** 按作者查询其公开笔记（点击用户头像查看动态） */
    suspend fun notesByAuthor(authorId: Long): Result<List<Note>>
    suspend fun detail(noteId: Long): Result<Note>
    suspend fun create(offeringId: Long?, title: String, content: String?, share: Boolean, topics: List<String> = emptyList(), scopeType: String = "COURSE"): Result<Note>
    suspend fun update(noteId: Long, title: String, content: String?, topics: List<String> = emptyList(), share: Boolean? = null): Result<Note>
    suspend fun delete(noteId: Long): Result<Unit>
    suspend fun share(noteId: Long): Result<Unit>
    suspend fun favorite(noteId: Long): Result<Unit>
    suspend fun unfavorite(noteId: Long): Result<Unit>
    suspend fun like(noteId: Long): Result<Unit>
    suspend fun unlike(noteId: Long): Result<Unit>
    suspend fun comments(noteId: Long): Result<List<Comment>>
    suspend fun addComment(noteId: Long, content: String, parentId: Long? = null, imageUrl: String? = null): Result<Comment>
    suspend fun deleteComment(noteId: Long, commentId: Long): Result<Unit>
    /** 当前用户对某笔记的收藏与掌握状态 */
    suspend fun favoriteStatus(noteId: Long): Result<FavoriteStatus>
    /** 设置收藏笔记的掌握状态：NONE / MASTERED / UNMASTERED */
    suspend fun setMasteredStatus(noteId: Long, status: String): Result<Unit>
}

/** 用户社交仓库：搜索可关注用户 + 关注关系 */
interface UserSocialRepository {
    /** 用户公开主页资料 */
    suspend fun publicProfile(userId: Long): Result<SocialUser>
    suspend fun searchUsers(keyword: String?, onlySchool: Boolean = false): Result<List<SocialUser>>
    suspend fun follow(userId: Long): Result<Unit>
    suspend fun unfollow(userId: Long): Result<Unit>
    suspend fun isFollowing(userId: Long): Result<Boolean>
    suspend fun listFollowing(onlySchool: Boolean = false): Result<List<SocialUser>>
    suspend fun listFollowers(): Result<List<SocialUser>>
}

/** 笔记插眼（评论订阅）与站内消息仓库 */
interface NotificationRepository {
    /** 插眼笔记：有新评论会生成未读提醒 */
    suspend fun watch(noteId: Long): Result<Unit>
    suspend fun unwatch(noteId: Long): Result<Unit>
    suspend fun isWatching(noteId: Long): Result<Boolean>
    /** 我的消息列表 */
    suspend fun listNotifications(limit: Int = 50): Result<List<AppNotification>>
    suspend fun unreadCount(): Result<Long>
    suspend fun markRead(id: Long): Result<Unit>
    suspend fun markAllRead(): Result<Unit>
    /** 我插眼的笔记列表（发现页「关注/插眼」Tab） */
    suspend fun watchedNotes(): Result<List<Note>>
}

interface LearningPassRepository {
    /** 导入课程数据，后端按五类归集（新增/已有/更新/无法匹配/已归档）。 */
    suspend fun importCourses(courses: List<ImportedCourse>): Result<ImportResult>
    /** 仅匹配不导入，歧义时返回候选供用户确认。 */
    suspend fun matchCourses(courses: List<ImportedCourse>): Result<List<CourseMatch>>
    /** 学习通账号密码登录（明文仅内存传输，后端加密后调官方接口，成功即建立会话）。 */
    suspend fun loginWithPassword(username: String, password: String): Result<Unit>
    /** 导入学习通会话 Cookie（仅 Cookie，服务端内存保存、TTL 过期）。 */
    suspend fun importSession(cookie: String, referer: String? = null): Result<Unit>
    /** 清除当前用户学习通会话。 */
    suspend fun clearSession(): Result<Unit>
    /** 后端 Jsoup 抓取根目录课程（返回课程列表，文件夹层级暂不用于 UI）。 */
    suspend fun fetchCourses(recursive: Boolean = false): Result<List<ImportedCourse>>
    /** 抓取并直接导入，五类归集结果。 */
    suspend fun fetchAndImport(recursive: Boolean = false): Result<ImportResult>
}

interface AnalysisRepository {
    suspend fun analyzeNote(noteId: Long): Result<Long>
    suspend fun taskStatus(taskId: Long): Result<String>
    suspend fun noteResult(noteId: Long): Result<LearningReport>
    suspend fun personalReport(): Result<LearningReport>
    suspend fun courseInsight(offeringId: Long): Result<LearningReport>
    /** 按需生成 AI 学习诊断（reportType=PERSONAL/COURSE） */
    suspend fun aiDiagnosis(reportType: String, courseId: Long? = null): Result<com.edushare.domain.model.AiDiagnosis>
    /** 课程笔记 AI 一键总结（后端缓存持久化） */
    suspend fun courseNoteSummary(offeringId: Long): Result<com.edushare.domain.model.AiDiagnosis>
    /** 个人统计（笔记/收藏/课程真实计数） */
    suspend fun personalStats(): Result<com.edushare.domain.model.PersonalStats>
}

/** 校园圈仓库 */
interface CampusRepository {
    suspend fun listPosts(onlySchool: Boolean, page: Int, size: Int, mineOnly: Boolean = false): Result<com.edushare.domain.model.CampusPostPage>
    suspend fun getPost(id: Long): Result<com.edushare.domain.model.CampusPost>
    suspend fun createPost(content: String, imageUrls: List<String>, visibility: String, title: String? = null): Result<Unit>
    suspend fun updatePost(id: Long, content: String, imageUrls: List<String>, visibility: String, title: String? = null): Result<Unit>
    suspend fun deletePost(id: Long): Result<Unit>
    suspend fun likePost(id: Long, like: Boolean): Result<Unit>
    suspend fun comments(id: Long): Result<List<com.edushare.domain.model.Comment>>
    suspend fun addComment(id: Long, content: String, parentId: Long? = null, imageUrl: String? = null): Result<com.edushare.domain.model.Comment>
    suspend fun deleteComment(id: Long, commentId: Long): Result<Unit>
}

interface KnowledgeRepository {
    /** 知识库检索（FR-050/FR-051）：按关键词/课程/知识点过滤。 */
    suspend fun search(keyword: String? = null, courseId: Long? = null, knowledgePointId: Long? = null): Result<List<KnowledgeItem>>
    suspend fun detail(id: Long): Result<KnowledgeItem>
    suspend fun related(id: Long): Result<List<KnowledgeItem>>
    /** 知识置顶：scope=GLOBAL 知识库 / COURSE 课程内 */
    suspend fun setPin(contentId: Long, scope: String, pinned: Boolean): Result<Unit>
}

/** 收藏夹（合集）仓库：个人私有，条目可为知识内容或外部文件 */
interface FavoriteRepository {
    /** 指定用户的公开合集（用户主页展示） */
    suspend fun publicFavoritesByUser(userId: Long): Result<List<Favorite>>
    /** visibility 筛选：null 全部 / PRIVATE / PUBLIC / SHARED */
    suspend fun listFavorites(visibility: String? = null): Result<List<Favorite>>
    suspend fun createFavorite(name: String, description: String? = null, visibility: String = "PRIVATE", isDefault: Boolean = false): Result<Favorite>
    suspend fun updateFavorite(id: Long, name: String, description: String? = null, visibility: String? = null): Result<Favorite>
    suspend fun deleteFavorite(id: Long): Result<Unit>
    /** 分享设置：仅创建者；userIds 为指定用户（SHARED 时） */
    suspend fun shareFavorite(id: Long, visibility: String, userIds: List<Long>, permission: String): Result<Favorite>
    suspend fun candidateUsers(id: Long): Result<List<FavoriteCandidate>>
    suspend fun listItems(favoriteId: Long): Result<List<FavoriteItem>>
    suspend fun addItem(favoriteId: Long, itemType: String, itemId: Long, title: String? = null): Result<FavoriteItem>
    suspend fun removeItem(favoriteId: Long, itemType: String, itemId: Long): Result<Unit>
    suspend fun toggleItemPin(favoriteId: Long, itemId: Long, pinned: Boolean): Result<FavoriteItem>
}

/** AI 学习问答仓库（阶段七） */
interface ChatRepository {
    suspend fun listSessions(): Result<List<com.edushare.domain.model.ChatSession>>
    suspend fun openSession(contextType: String, contextId: Long, title: String? = null): Result<com.edushare.domain.model.ChatSession>
    suspend fun listMessages(sessionId: Long): Result<List<com.edushare.domain.model.ChatMessage>>
    suspend fun send(sessionId: Long, question: String): Result<Pair<String, String>>
    suspend fun deleteSession(sessionId: Long): Result<Unit>
    /** AI 生成内容归纳（按用户聚合各场景） */
    suspend fun contentSummary(): Result<com.edushare.domain.model.AiContentSummary>
}
