package com.edushare.core.network

import com.edushare.core.common.ApiResult
import com.edushare.core.common.PageResult
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Streaming
import retrofit2.http.POST
import okhttp3.ResponseBody
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Multipart
import retrofit2.http.Part
import okhttp3.MultipartBody

/**
 * Retrofit API 契约，统一前缀 /api/v1（由 Retrofit baseUrl 配置），
 * 对齐设计文档 6.1~6.7。所有响应以 ApiResult<T> 包装，分页以 PageResult<T> 包装。
 */
interface EduShareApi {

    // ---------------- 广告投放（发现页推荐 / 校园圈） ----------------
    @GET("advertisements")
    suspend fun advertisements(@Query("slot") slot: String? = null, @Query("scope") scope: String? = null): ApiResult<List<AdvertisementDto>>

    @POST("advertisements/{id}/click")
    suspend fun advertisementClick(@Path("id") id: Long): ApiResult<Unit>

    // ---------------- 认证 6.1 ----------------
    @Serializable data class LoginRequest(
        val username: String,
        val password: String,
        val platform: String = "APP",
        val deviceId: String? = null
    )
    @Serializable data class RegisterRequest(
        val username: String, val password: String, val nickname: String? = null
    )
    @Serializable data class LoginResponse(
        val token: String, val refreshToken: String? = null, val userId: Long, val username: String,
        val nickname: String? = null, val avatar: String? = null
    )
    @Serializable data class UserInfo(
        val id: Long, val username: String, val nickname: String? = null,
        val avatar: String? = null, val schoolId: Long? = null, val bio: String? = null,
        val role: String? = null, val certStatus: String? = null, val certSchoolName: String? = null
    )

    // ---- 学校认证 ----
    @Serializable data class CertRecognizeRequest(val imageBase64: String)
    @Serializable data class SchoolCandidate(val id: Long, val schoolName: String, val schoolCode: String? = null)
    @Serializable data class CertRecognizeResult(
        val realName: String? = null, val schoolNameRaw: String? = null,
        val matchedSchoolId: Long? = null, val matchedSchoolName: String? = null,
        val matchStatus: String? = null, val candidates: List<SchoolCandidate> = emptyList(),
        val ocrText: String? = null,
        val aiVerification: String? = null, val newSchoolId: Long? = null,
        val newSchoolName: String? = null, val needManualReview: Boolean = false,
        val reportPageCheck: String? = null
    )
    @Serializable data class CertSubmitRequest(
        val realName: String, val schoolId: Long, val imageBase64: String? = null,
        val aiConfirmedNewSchool: Boolean = false
    )
    @Serializable data class CertStatusResponse(
        val userId: Long? = null, val username: String? = null,
        val certStatus: String? = null, val certRealName: String? = null,
        val certSchoolId: Long? = null, val certSchoolName: String? = null,
        val certReason: String? = null,
        val certReportImageUrl: String? = null
    )
    @POST("certification/recognize")
    suspend fun recognizeCert(@Body request: CertRecognizeRequest): ApiResult<CertRecognizeResult>
    @POST("certification/submit")
    suspend fun submitCert(@Body request: CertSubmitRequest): ApiResult<Unit>
    @GET("certification/status")
    suspend fun certStatus(): ApiResult<CertStatusResponse>
    @GET("certification/schools")
    suspend fun certSchools(): ApiResult<List<SchoolCandidate>>
    @Serializable data class ProfileUpdate(
        val nickname: String? = null, val avatar: String? = null, val bio: String? = null
    )

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiResult<Unit>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResult<LoginResponse>

    @POST("auth/logout")
    suspend fun logout(): ApiResult<Unit>

    @Serializable data class ChangePasswordRequest(val oldPassword: String, val newPassword: String)
    @POST("auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): ApiResult<Unit>

    // ---- 操作记录 ----
    @Serializable data class OperationLogDto(
        val id: Long, val module: String? = null, val operation: String? = null,
        val success: Boolean = true, val ip: String? = null, val detail: String? = null,
        val createdAt: String? = null
    )
    @GET("operation-log/mine")
    suspend fun operationLogs(
        @Query("page") page: Int = 1, @Query("size") size: Int = 20
    ): ApiResult<PageResult<OperationLogDto>>

    @GET("users/me")
    suspend fun getProfile(): ApiResult<UserInfo>

    @PUT("users/me")
    suspend fun updateProfile(@Body request: ProfileUpdate): ApiResult<Unit>

    // ---------------- 用户社交：搜索与关注 ----------------
    /** 用户社交简要信息（搜索/关注列表） */
    @Serializable data class SocialUserDto(
        val id: Long, val username: String, val nickname: String? = null,
        val avatar: String? = null, val bio: String? = null, val certStatus: String? = null,
        val schoolId: Long? = null
    )
    /** 当前用户对某笔记的收藏与掌握状态 */
    @Serializable data class FavoriteStatusDto(
        val favorite: Boolean = false, val masteredStatus: String = "NONE"
    )
    @Serializable data class MasteredStatusBody(val status: String)

    /** 笔记插眼状态 */
    @Serializable data class WatchStatusDto(val watching: Boolean = false)

    /** 站内消息（COMMENT 插眼评论提醒 / PUBLISH 关注用户发布提醒） */
    @Serializable data class NotificationDto(
        val id: Long, val noteId: Long? = null, val noteTitle: String? = null,
        val actorId: Long? = null, val actorName: String? = null,
        val commentContent: String? = null, val type: String = "COMMENT",
        val read: Boolean = false, val createdAt: String? = null
    )

    /** 搜索可关注用户（已认证、启用、排除自己） */
    @GET("users/search")
    suspend fun searchUsers(@Query("keyword") keyword: String? = null,
                            @Query("onlySchool") onlySchool: Boolean = false): ApiResult<List<SocialUserDto>>

    /** 用户公开主页资料（他人查看用户主页） */
    @GET("users/{id}/profile")
    suspend fun userProfile(@Path("id") id: Long): ApiResult<SocialUserDto>

    @POST("users/{id}/follow")
    suspend fun followUser(@Path("id") id: Long): ApiResult<Unit>

    @DELETE("users/{id}/follow")
    suspend fun unfollowUser(@Path("id") id: Long): ApiResult<Unit>

    @GET("users/{id}/follow")
    suspend fun isFollowing(@Path("id") id: Long): ApiResult<Boolean>

    @GET("users/following")
    suspend fun listFollowing(@Query("onlySchool") onlySchool: Boolean = false): ApiResult<List<SocialUserDto>>

    @GET("users/followers")
    suspend fun listFollowers(): ApiResult<List<SocialUserDto>>

    // ---------------- 课程 6.2 ----------------
    @Serializable data class CourseOffering(
        val id: Long, val courseId: Long, val schoolId: Long? = null,
        val semester: String? = null, val teacherName: String? = null,
        val classCode: String? = null, val source: String? = null, val status: Int = 1,
        // joined 后端详情接口旧版可能返回 null，必须可空接收，否则 kotlinx.serialization 解析崩溃
        val courseName: String? = null, val joined: Boolean? = null,
        val coverUrl: String? = null
    )
    @Serializable data class Chapter(
        val id: Long, val offeringId: Long, val chapterName: String, val sortOrder: Int = 0
    )

    @GET("courses")
    suspend fun listCourses(@Query("page") page: Int = 1, @Query("size") size: Int = 20): ApiResult<PageResult<CourseOffering>>

    @GET("courses/all")
    suspend fun listAllCourses(@Query("page") page: Int = 1, @Query("size") size: Int = 20, @Query("onlySchool") onlySchool: Boolean = false): ApiResult<PageResult<CourseOffering>>

    @GET("courses/{id}")
    suspend fun getCourse(@Path("id") id: Long): ApiResult<CourseOffering>

    @GET("courses/{id}/members")
    suspend fun courseMembers(@Path("id") id: Long): ApiResult<Int>

    @GET("courses/{id}/chapters")
    suspend fun chapters(@Path("id") id: Long): ApiResult<List<Chapter>>

    @POST("courses/{id}/join")
    suspend fun joinCourse(@Path("id") id: Long): ApiResult<Unit>

    @POST("courses/{id}/leave")
    suspend fun leaveCourse(@Path("id") id: Long): ApiResult<Unit>

    // ---------------- 学习通导入 6.3 ----------------
    @Serializable data class ImportedCourse(
        val courseName: String, val teacherName: String? = null,
        val schoolName: String? = null, val semester: String? = null,
        val courseCode: String? = null, val classCode: String? = null
    )
    @Serializable data class CourseImportRequest(
        val source: String = "LEARNING_PASS", val courses: List<ImportedCourse>
    )
    @Serializable data class CourseMatch(
        val offeringId: Long? = null, val courseName: String? = null,
        val teacherName: String? = null, val schoolName: String? = null,
        val semester: String? = null, val classCode: String? = null,
        val matchType: String? = null
    )
    @Serializable data class ImportResult(
        val added: List<CourseMatch> = emptyList(), val existing: List<CourseMatch> = emptyList(),
        val updated: List<CourseMatch> = emptyList(), val unmatched: List<CourseMatch> = emptyList(),
        val archived: List<CourseMatch> = emptyList(), val taskId: Long? = null
    )

    @POST("learningpass/import")
    suspend fun importCourses(@Body request: CourseImportRequest): ApiResult<ImportResult>

    @POST("learningpass/match")
    suspend fun matchCourses(@Body request: CourseImportRequest): ApiResult<List<CourseMatch>>

    /** 个人统计（后端真实计数，避免前端本地统计不准） */
    @Serializable data class PersonalStatsDto(
        val totalNotes: Int = 0, val noteCount: Int = 0,
        val favoriteCount: Int = 0, val courseCount: Int = 0,
        val campusPostCount: Int = 0, val likeCount: Int = 0,
        val knowledgeCoverage: Map<String, Int> = emptyMap(),
        val weakPoints: List<String> = emptyList(),
        val trend: List<String> = emptyList(),
        val suggestions: List<String> = emptyList(),
        val disclaimer: String? = null
    )
    @GET("statistics/personal")
    suspend fun personalStats(): ApiResult<PersonalStatsDto>

    // ---------------- 校园圈（校园贴吧） ----------------
    @Serializable data class CampusPostDto(
        val id: Long, val userId: Long = 0, val schoolId: Long = 0,
        val title: String? = null, val content: String = "", val imageUrls: List<String> = emptyList(),
        val visibility: String = "SCHOOL", val likeCount: Int = 0, val commentCount: Int = 0,
        val createdAt: String? = null, val authorNickname: String? = null, val authorAvatar: String? = null,
        val isLiked: Boolean = false
    )
    @Serializable data class CampusPostCreate(val content: String, val imageUrls: List<String> = emptyList(),
                                              val visibility: String = "SCHOOL", val title: String? = null)
    @Serializable data class CampusPostPage(val records: List<CampusPostDto> = emptyList(),
                                            val total: Int = 0, val page: Int = 1, val size: Int = 20)
    @Serializable data class CampusCommentDto(
        val id: Long, val postId: Long = 0, val userId: Long = 0,
        val parentId: Long? = null, val content: String = "", val imageUrl: String? = null,
        val createdAt: String? = null,
        val authorNickname: String? = null, val authorAvatar: String? = null
    )
    @Serializable data class CampusCommentCreate(val content: String = "", val parentId: Long? = null, val imageUrl: String? = null)
    @GET("campus/posts")
    suspend fun campusPosts(@Query("onlySchool") onlySchool: Boolean = true,
                            @Query("page") page: Int = 1, @Query("size") size: Int = 20,
                            @Query("mineOnly") mineOnly: Boolean = false): ApiResult<CampusPostPage>
    @GET("campus/posts/{id}")
    suspend fun campusPostDetail(@Path("id") id: Long): ApiResult<CampusPostDto>
    @POST("campus/posts")
    suspend fun createCampusPost(@Body request: CampusPostCreate): ApiResult<Long>
    @PUT("campus/posts/{id}")
    suspend fun updateCampusPost(@Path("id") id: Long, @Body request: CampusPostCreate): ApiResult<Unit>
    @DELETE("campus/posts/{id}")
    suspend fun deleteCampusPost(@Path("id") id: Long): ApiResult<Unit>
    @POST("campus/posts/{id}/like")
    suspend fun likeCampusPost(@Path("id") id: Long): ApiResult<Unit>
    @DELETE("campus/posts/{id}/like")
    suspend fun unlikeCampusPost(@Path("id") id: Long): ApiResult<Unit>
    @POST("campus/posts/{id}/comments")
    suspend fun addCampusComment(@Path("id") id: Long, @Body request: CampusCommentCreate): ApiResult<CampusCommentDto>
    @GET("campus/posts/{id}/comments")
    suspend fun campusComments(@Path("id") id: Long): ApiResult<List<CampusCommentDto>>
    @DELETE("campus/posts/{id}/comments/{commentId}")
    suspend fun deleteCampusComment(@Path("id") id: Long, @Path("commentId") commentId: Long): ApiResult<Unit>

    @Serializable data class SyncTaskDto(
        val id: Long, val userId: Long = 0, val source: String? = null,
        val status: String = "", val totalCount: Int = 0, val successCount: Int = 0,
        val failCount: Int = 0, val resultJson: String? = null, val errorMsg: String? = null,
        val createdAt: String? = null
    )

    @GET("learningpass/tasks")
    suspend fun syncHistory(): ApiResult<List<SyncTaskDto>>

    // ---------------- 学习通后端抓取（Cookie 会话 + Jsoup）----------------
    @Serializable data class ChaoxingSessionRequest(
        val cookie: String, val referer: String? = null
    )
    @Serializable data class ChaoxingCourse(
        val courseId: String? = null, val clazzId: String? = null, val personId: String? = null,
        val courseName: String? = null, val teacher: String? = null, val semester: String? = null,
        val coverUrl: String? = null, val courseUrl: String? = null,
        val folderId: String? = null, val folderName: String? = null
    )
    @Serializable data class ChaoxingCourseResult(
        val success: Boolean = false, val message: String? = null, val total: Int = 0,
        val courses: List<ChaoxingCourse> = emptyList()
    )

    /** 学习通账号密码登录（后端 AES 加密后调官方接口，成功即建立会话） */
    @Serializable data class ChaoxingLoginRequest(val username: String, val password: String)
    @POST("learningpass/chaoxing/login")
    suspend fun loginChaoxing(@Body request: ChaoxingLoginRequest): ApiResult<Unit>

    /** 导入学习通会话 Cookie（仅 Cookie，不含账号密码） */
    @POST("learningpass/chaoxing/session")
    suspend fun importChaoxingSession(@Body request: ChaoxingSessionRequest): ApiResult<Unit>

    /** 清除当前用户学习通会话 */
    @DELETE("learningpass/chaoxing/session")
    suspend fun clearChaoxingSession(): ApiResult<Unit>

    /** 后端 Jsoup 抓取根目录课程 */
    @GET("learningpass/chaoxing/courses")
    suspend fun fetchChaoxingCourses(@Query("recursive") recursive: Boolean = false): ApiResult<ChaoxingCourseResult>

    /** 抓取并直接导入 */
    @POST("learningpass/chaoxing/courses/import")
    suspend fun fetchAndImportChaoxing(@Query("recursive") recursive: Boolean = false): ApiResult<ImportResult>

    // ---------------- 笔记 6.4 ----------------
    @Serializable data class NoteCreate(
        val title: String, val offeringId: Long? = null, val content: String? = null,
        val share: Boolean = false, val topics: List<String> = emptyList(),
        val scopeType: String = "COURSE"
    )
    @Serializable data class NoteUpdate(val title: String, val content: String? = null, val topics: List<String> = emptyList(), val share: Boolean? = null)
    @Serializable data class Note(
        val id: Long, val offeringId: Long? = null, val userId: Long, val title: String,
        val content: String? = null, val visibility: String = "PRIVATE",
        val auditStatus: String? = null, val knowledgeStatus: String? = null,
        val currentVersion: Int = 1, val topics: List<String> = emptyList(),
        val liked: Boolean = false, val likeCount: Long = 0,
        val authorAvatar: String? = null, val authorNickname: String? = null,
        val scopeType: String = "COURSE", val courseId: Long? = null
    )
    @Serializable data class CommentRequest(val content: String = "", val parentId: Long? = null, val imageUrl: String? = null)
    @Serializable data class Comment(val id: Long, val noteId: Long, val userId: Long, val content: String,
                                     val parentId: Long? = null, val imageUrl: String? = null, val createdAt: String? = null,
                                     val authorNickname: String? = null, val authorAvatar: String? = null)

    @POST("notes")
    suspend fun createNote(@Body request: NoteCreate): ApiResult<Note>

    @GET("notes/{id}")
    suspend fun getNote(@Path("id") id: Long): ApiResult<Note>

    @PUT("notes/{id}")
    suspend fun updateNote(@Path("id") id: Long, @Body request: NoteUpdate): ApiResult<Note>

    @DELETE("notes/{id}")
    suspend fun deleteNote(@Path("id") id: Long): ApiResult<Unit>

    @POST("notes/{id}/share")
    suspend fun shareNote(@Path("id") id: Long): ApiResult<Unit>

    @POST("notes/{id}/favorite")
    suspend fun favorite(@Path("id") id: Long): ApiResult<Unit>

    @DELETE("notes/{id}/favorite")
    suspend fun unfavorite(@Path("id") id: Long): ApiResult<Unit>

    /** 查询当前用户对某笔记的收藏与掌握状态 */
    @GET("notes/{id}/favorite/status")
    suspend fun favoriteStatus(@Path("id") id: Long): ApiResult<FavoriteStatusDto>

    /** 设置收藏笔记的掌握状态：NONE / MASTERED / UNMASTERED（须先收藏） */
    @PUT("notes/{id}/mastered")
    suspend fun setMasteredStatus(@Path("id") id: Long, @Body body: MasteredStatusBody): ApiResult<Unit>

    // ---- 笔记插眼（评论订阅）----
    @POST("notes/{id}/watch")
    suspend fun watchNote(@Path("id") id: Long): ApiResult<Unit>

    @DELETE("notes/{id}/watch")
    suspend fun unwatchNote(@Path("id") id: Long): ApiResult<Unit>

    @GET("notes/{id}/watch")
    suspend fun watchStatus(@Path("id") id: Long): ApiResult<WatchStatusDto>

    /** 我插眼的笔记列表（发现页「关注/插眼」Tab）。 */
    @GET("notes/watched")
    suspend fun watchedNotes(): ApiResult<List<Note>>

    @POST("notes/{id}/like")
    suspend fun like(@Path("id") id: Long): ApiResult<Unit>

    @DELETE("notes/{id}/like")
    suspend fun unlike(@Path("id") id: Long): ApiResult<Unit>

    @POST("notes/{id}/comments")
    suspend fun addComment(@Path("id") id: Long, @Body request: CommentRequest): ApiResult<Comment>

    @GET("notes/{id}/comments")
    suspend fun comments(@Path("id") id: Long): ApiResult<List<Comment>>

    @DELETE("notes/{id}/comments/{commentId}")
    suspend fun deleteComment(@Path("id") id: Long, @Path("commentId") commentId: Long): ApiResult<Unit>

    /** 搜索笔记：自己的笔记 + 他人审核通过的共享笔记（FR-026） */
    @GET("notes/search")
    suspend fun searchNotes(
        @Query("offeringId") offeringId: Long? = null,
        @Query("keyword") keyword: String? = null,
        @Query("page") page: Int = 1,
        @Query("size") size: Int = 20,
        @Query("sortBy") sortBy: String? = null,
        @Query("mineOnly") mineOnly: Boolean = false,
        @Query("onlySchool") onlySchool: Boolean = false,
        @Query("likedOnly") likedOnly: Boolean = false
    ): ApiResult<PageResult<Note>>

    /** 按作者查询其公开笔记（点击用户头像查看动态） */
    @GET("notes/by-author")
    suspend fun notesByAuthor(@Query("authorId") authorId: Long): ApiResult<List<Note>>

    // ---------------- App 配置：开屏图 ----------------
    @Serializable data class SplashResponse(val imageUrl: String? = null, val enabled: Boolean = false)
    // 开屏图由后台 Worker 定时预取，属被动请求，不续期登录会话
    @Headers("X-Edushare-Passive: 1")
    @GET("app-config/splash")
    suspend fun splashConfig(): ApiResult<SplashResponse>

    // ---------------- App 版本更新（全局更新提醒 / 设置页手动检查） ----------------
    @GET("app-release/latest")
    suspend fun appReleaseLatest(): ApiResult<AppReleaseInfo>

    // ---------------- 站内消息（插眼笔记新评论提醒）----------------
    @GET("notifications")
    suspend fun listNotifications(@Query("limit") limit: Int = 50): ApiResult<List<NotificationDto>>

    @GET("notifications/unread-count")
    suspend fun notificationUnreadCount(): ApiResult<Long>

    @POST("notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Long): ApiResult<Unit>

    @POST("notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiResult<Unit>

    // ---------------- 文件 6.5 ----------------
    @Serializable data class FileInfo(
        val id: Long, val originalName: String, val contentType: String? = null,
        val fileSize: Long = 0, val sha256: String? = null
    )

    /** 内联预览字节流（PDF/图片/Office），前缀 /api/v1 由 baseUrl 提供。 */
    @Streaming
    @GET("files/{id}/preview")
    suspend fun previewFile(@Path("id") id: Long): ResponseBody

    // ---------------- 业务图片上传（COS 按 bizType 分文件夹）----------------
    /** 存储对象结果（笔记附件上传返回） */
    @Serializable data class StorageObject(
        val id: Long, val objectKey: String, val url: String,
        val originalName: String? = null, val contentType: String? = null,
        val fileSize: Long = 0, val backend: String? = null, val bizType: String? = null
    )

    /** 上传头像（COS avatar/ 文件夹，后端自动写用户资料） */
    @Multipart
    @POST("users/avatar")
    suspend fun uploadAvatar(@Part file: MultipartBody.Part): ApiResult<String>

    /** 上传课程主体介绍图（COS course_intro/ 文件夹） */
    @Multipart
    @POST("courses/course/{courseId}/cover")
    suspend fun uploadCourseCover(@Path("courseId") courseId: Long, @Part file: MultipartBody.Part): ApiResult<String>

    /** 上传开课实例介绍图（COS course_intro/ 文件夹） */
    @Multipart
    @POST("courses/{id}/cover")
    suspend fun uploadOfferingCover(@Path("id") id: Long, @Part file: MultipartBody.Part): ApiResult<String>

    /** 上传笔记附件（COS note_file/ 文件夹，返回 url 供 Markdown 引用） */
    @Multipart
    @POST("notes/attachment")
    suspend fun uploadAttachment(@Part file: MultipartBody.Part): ApiResult<StorageObject>

    // ---------------- 签名 URL 刷新 ----------------
    /** 按旧签名 URL 重新签发新鲜 URL（同步 Call，供 Coil 403 自动换签拦截器使用） */
    @GET("storage/resign")
    fun resignStorageUrlCall(@Query("url") url: String): retrofit2.Call<ApiResult<String>>

    @GET("storage/resign")
    suspend fun resignStorageUrl(@Query("url") url: String): ApiResult<String>

    /** 匿名公开素材重签（未登录页/分享图遇 403 时兜底，同步 Call 供 Coil 拦截器使用） */
    @GET("storage/public-resign")
    fun publicResignStorageUrlCall(@Query("url") url: String): retrofit2.Call<ApiResult<String>>

    // ---------------- AI 6.6 ----------------
    @Serializable data class AnalyzeResponse(val taskId: Long, val status: String)
    @Serializable data class AiTaskDto(
        val id: Long, val taskKey: String? = null, val noteId: Long = 0,
        val noteVersion: Int? = null, val status: String = "",
        val retryCount: Int = 0, val errorMsg: String? = null
    )
    @Serializable data class KnowledgePointResult(
        val name: String, val coverage: Int? = null,
        val confidence: Double? = null, val evidence: String? = null
    )
    @Serializable data class PossibleError(
        val content: String? = null, val reason: String? = null, val suggestion: String? = null
    )
    @Serializable data class NoteAnalysis(
        val summary: String? = null, val completeness: Int? = null,
        val accuracy: Int? = null, val logic: Int? = null,
        val knowledgePoints: List<KnowledgePointResult> = emptyList(),
        val possibleErrors: List<PossibleError> = emptyList(),
        val suggestions: List<String> = emptyList(),
        val analyzedAt: String? = null, val modelName: String? = null, val modelVersion: String? = null
    )
    @Serializable data class StatPoint(val label: String = "", val value: Int = 0)
    @Serializable data class PersonalReport(
        val totalNotes: Int = 0, val suggestions: List<String> = emptyList(),
        val disclaimer: String? = null,
        val masteredCount: Int = 0, val unmasteredCount: Int = 0, val unstudiedCount: Int = 0,
        val viewCount: Int = 0,
        val knowledgeCoverage: Map<String, Int> = emptyMap(),
        val weakPoints: List<String> = emptyList(),
        val trend: List<String> = emptyList(),
        // 分析增强：评分均值/有效分析篇数/近8周趋势（默认值保证旧后端响应兼容）
        val avgCompleteness: Double? = null, val avgAccuracy: Double? = null, val avgLogic: Double? = null,
        val analyzedCount: Int = 0,
        val behaviorTrend: List<StatPoint> = emptyList(),
        val noteTrend: List<StatPoint> = emptyList()
    )
    @Serializable data class CourseInsight(
        val offeringId: Long, val participantCount: Int = 0, val noteCount: Int = 0,
        val feedbackCount: Int = 0,
        val knowledgeDistribution: Map<String, Int> = emptyMap(),
        val weakPoints: List<String> = emptyList(), val suggestions: List<String> = emptyList(),
        val insufficientSample: Boolean = false,
        val avgCompleteness: Double? = null, val avgAccuracy: Double? = null, val avgLogic: Double? = null,
        val analyzedCount: Int = 0,
        val behaviorTrend: List<StatPoint> = emptyList()
    )

    @POST("ai/notes/{id}/analyze")
    suspend fun analyzeNote(@Path("id") id: Long): ApiResult<AnalyzeResponse>

    @GET("ai/tasks/{id}")
    suspend fun aiTask(@Path("id") id: Long): ApiResult<AiTaskDto>

    @GET("ai/notes/{id}/result")
    suspend fun noteResult(@Path("id") id: Long): ApiResult<NoteAnalysis>

    @GET("ai/personal/report")
    suspend fun personalReport(): ApiResult<PersonalReport>

    @GET("ai/courses/{id}/insight")
    suspend fun courseInsight(@Path("id") id: Long): ApiResult<CourseInsight>

    /** 课程笔记 AI 一键总结（后端用 v8 缓存表持久化，同内容不重复请求 AI） */
    @Serializable data class CourseNoteSummaryDto(
        val summary: String = "", val noteCount: Int = 0,
        val modelName: String? = null, val cached: Boolean = false
    )
    @POST("ai/courses/{id}/notes/summary")
    suspend fun courseNoteSummary(@Path("id") id: Long): ApiResult<CourseNoteSummaryDto>

    /** AI 生成内容归纳（按用户聚合各 scene） */
    @Serializable data class AiContentRecordDto(
        val scene: String = "", val title: String? = null,
        val contentSummary: String? = null, val modelName: String? = null, val createdAt: String? = null
    )
    @Serializable data class AiContentSummaryDto(
        val counts: Map<String, Int> = emptyMap(),
        val recent: List<AiContentRecordDto> = emptyList(),
        val total: Int = 0
    )
    @GET("ai/content/record/summary")
    suspend fun aiContentSummary(): ApiResult<AiContentSummaryDto>

    // ---------------- 按需 AI 学习诊断 ----------------
    @Serializable data class AiDiagnosisRequest(val reportType: String, val courseId: Long? = null)
    @Serializable data class AiDiagnosisResponse(
        val diagnosis: String = "", val advice: String = "",
        val modelName: String? = null, val cached: Boolean = false
    )
    @POST("ai/report/diagnosis")
    suspend fun aiDiagnosis(@Body request: AiDiagnosisRequest): ApiResult<AiDiagnosisResponse>

    // ---------------- AI 学习问答（阶段七） ----------------
    @Serializable data class ChatSessionDto(
        val id: Long, val contextType: String = "PERSONAL", val contextId: Long = 0,
        val title: String = "", val updatedAt: String? = null
    )
    @Serializable data class ChatMessageDto(
        val id: Long = 0, val role: String = "USER", val content: String = "", val createdAt: String? = null
    )
    @Serializable data class ChatSendResponse(
        val sessionId: Long, val userContent: String = "", val answer: String = ""
    )

    @GET("ai/chat/sessions")
    suspend fun chatSessions(): ApiResult<List<ChatSessionDto>>

    @POST("ai/chat/sessions")
    suspend fun openChatSession(
        @Query("contextType") contextType: String? = null,
        @Query("contextId") contextId: Long? = null,
        @Query("title") title: String? = null
    ): ApiResult<ChatSessionDto>

    @GET("ai/chat/sessions/{id}/messages")
    suspend fun chatMessages(@Path("id") id: Long): ApiResult<List<ChatMessageDto>>

    @POST("ai/chat/sessions/{id}/send")
    suspend fun chatSend(@Path("id") id: Long, @Query("question") question: String): ApiResult<ChatSendResponse>

    @DELETE("ai/chat/sessions/{id}")
    suspend fun deleteChatSession(@Path("id") id: Long): ApiResult<Unit>

    // ---------------- 知识库 6.7 ----------------
    @Serializable data class KnowledgeContent(
        val id: Long, val title: String, val content: String? = null,
        val courseId: Long? = null, val courseName: String? = null,
        val knowledgePointId: Long? = null, val sourceFileId: Long? = null,
        val version: Int = 1,
        // 后端为 TINYINT 映射的 Integer（0/1），须用 Int 接收，映射层转 Boolean
        val pinGlobal: Int = 0, val pinCourse: Int = 0
    )

    @GET("knowledge/search")
    suspend fun searchKnowledge(
        @Query("keyword") keyword: String? = null, @Query("courseId") courseId: Long? = null,
        @Query("knowledgePointId") knowledgePointId: Long? = null, @Query("page") page: Int = 1, @Query("size") size: Int = 20
    ): ApiResult<PageResult<KnowledgeContent>>

    @GET("knowledge/{id}")
    suspend fun knowledgeDetail(@Path("id") id: Long): ApiResult<KnowledgeContent>

    @GET("knowledge/points/{id}/related")
    suspend fun relatedKnowledge(@Path("id") id: Long): ApiResult<List<KnowledgeContent>>

    @POST("favorites/knowledge/{contentId}/pin")
    suspend fun setKnowledgePin(
        @Path("contentId") contentId: Long,
        @Query("scope") scope: String,
        @Query("pinned") pinned: Boolean
    ): ApiResult<Unit>

    // ---------------- 收藏夹（合集）----------------
    @Serializable data class FavoriteDto(
        val id: Long, val name: String, val description: String? = null, val sortOrder: Int = 0,
        val visibility: String = "PRIVATE", val userId: Long = 0,
        val myPermission: String = "OWNER", val isDefault: Int = 0
    )
    @Serializable data class FavoriteItemDto(
        val id: Long, val favoriteId: Long, val itemType: String,
        val itemId: Long, val title: String? = null,
        // 后端为 Integer（0/1），用 Int 接收，映射层转 Boolean
        val pinned: Int = 0, val sortOrder: Int = 0
    )
    @Serializable data class UserBriefDto(val id: Long, val username: String, val nickname: String? = null)
    @Serializable data class FavoriteBody(val name: String, val description: String? = null, val sortOrder: Int = 0, val visibility: String? = null, val isDefault: Boolean? = null)
    @Serializable data class FavoriteShareBody(val visibility: String, val userIds: List<Long> = emptyList(), val permission: String = "VIEW")
    @Serializable data class FavoriteItemBody(val itemType: String, val itemId: Long, val title: String? = null)

    @GET("favorites") suspend fun listFavorites(@Query("visibility") visibility: String? = null): ApiResult<List<FavoriteDto>>
    /** 指定用户的公开合集（用户主页展示） */
    @GET("favorites/user/{userId}") suspend fun publicFavorites(@Path("userId") userId: Long): ApiResult<List<FavoriteDto>>
    @POST("favorites") suspend fun createFavorite(@Body body: FavoriteBody): ApiResult<FavoriteDto>
    @PUT("favorites/{id}") suspend fun updateFavorite(@Path("id") id: Long, @Body body: FavoriteBody): ApiResult<FavoriteDto>
    @DELETE("favorites/{id}") suspend fun deleteFavorite(@Path("id") id: Long): ApiResult<Unit>
    @PUT("favorites/{id}/share") suspend fun shareFavorite(@Path("id") id: Long, @Body body: FavoriteShareBody): ApiResult<FavoriteDto>
    @GET("favorites/{id}/candidates") suspend fun favoriteCandidates(@Path("id") id: Long): ApiResult<List<UserBriefDto>>
    @GET("favorites/{id}/items") suspend fun favoriteItems(@Path("id") id: Long): ApiResult<List<FavoriteItemDto>>
    @POST("favorites/{id}/items") suspend fun addFavoriteItem(@Path("id") id: Long, @Body body: FavoriteItemBody): ApiResult<FavoriteItemDto>
    @DELETE("favorites/{id}/items") suspend fun removeFavoriteItem(
        @Path("id") id: Long, @Query("itemType") itemType: String, @Query("itemId") itemId: Long
    ): ApiResult<Unit>
    @POST("favorites/{id}/items/{itemId}/pin") suspend fun toggleFavoriteItemPin(
        @Path("id") id: Long, @Path("itemId") itemId: Long, @Query("pinned") pinned: Boolean
    ): ApiResult<FavoriteItemDto>
}
