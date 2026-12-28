package com.edushare.app.diagnostic

import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

/**
 * 接口联通测试专用 API 契约。
 *
 * 只覆盖各后端模块的只读 GET 接口，不产生写操作、不污染数据。
 * 统一返回原始 Response<ResponseBody>，由测试页手动解析 code/message/data，
 * 这样无论 data 是对象、数组还是标量都能展示，不会因类型不匹配崩溃。
 *
 * baseUrl 已是 https://api.example.com/api/v1/，故相对路径不带前缀。
 */
interface DiagnosticApi {

    /** 广告投放：启用中的广告列表（推荐/校园圈广告位） */
    @GET("advertisements")
    suspend fun advertisements(@Query("slot") slot: String? = null, @Query("scope") scope: String? = null): Response<ResponseBody>

    @POST("advertisements/1/click")
    suspend fun advertisementClickProbe(): Response<ResponseBody>

    @GET("storage/resign")
    suspend fun storageResignProbe(@Query("url") url: String): Response<ResponseBody>

    /** 公开图片匿名重签探测（假对象路径返回业务码 9002，视为联通） */
    @GET("storage/public-resign")
    suspend fun storagePublicResignProbe(@Query("url") url: String): Response<ResponseBody>

    @GET("users/me")
    suspend fun profile(): Response<ResponseBody>

    @GET("courses")
    suspend fun courses(): Response<ResponseBody>

    @GET("courses/all")
    suspend fun allCourses(): Response<ResponseBody>

    /** 课程学校绑定：仅本校课程列表（按当前用户认证学校过滤） */
    @GET("courses/all")
    suspend fun allCoursesOnlySchool(@Query("onlySchool") onlySchool: Boolean = true): Response<ResponseBody>


    /** 真人感业务数据：真实课程详情（id=101 数据结构与算法） */
    @GET("courses/101")
    suspend fun realisticCourseDetail(): Response<ResponseBody>

    /** 真人感业务数据：真实笔记详情（id=101 二叉树遍历） */
    @GET("notes/101")
    suspend fun realisticNoteDetail(): Response<ResponseBody>

    /** 真人感业务数据：真实校园圈帖子详情（id=101 图书馆四楼） */
    @GET("campus/posts/101")
    suspend fun realisticCampusPostDetail(): Response<ResponseBody>

    @GET("courses/1")
    suspend fun courseDetail(): Response<ResponseBody>

    @GET("courses/1/chapters")
    suspend fun chapters(): Response<ResponseBody>

    @GET("courses/1/members")
    suspend fun members(): Response<ResponseBody>

    @GET("learningpass/tasks")
    suspend fun syncTasks(): Response<ResponseBody>

    /** 学习通后端抓取（需先导入会话 Cookie；未导入时返回 code=500 属预期）。 */
    @GET("learningpass/chaoxing/courses")
    suspend fun chaoxingCourses(): Response<ResponseBody>

    /** 学习通账号密码登录（联通性测试用假凭据，预期返回业务错误码，不建立会话）。 */
    @POST("learningpass/chaoxing/login")
    suspend fun chaoxingLogin(@Body request: ChaoxingLoginReq): Response<ResponseBody>

    @Serializable
    data class ChaoxingLoginReq(val username: String = "__diag__", val password: String = "__diag__")

    @GET("notes/search")
    suspend fun noteSearch(): Response<ResponseBody>

    /** AI 个人上下文：本人发布的笔记（含私有） */
    @GET("notes/search")
    suspend fun refreshNotesMineProbe(@Query("mineOnly") mineOnly: Boolean = true): Response<ResponseBody>

    /** 首页推荐流：sortBy=RANDOM 每次刷新返回随机顺序（本任务接口验证） */
    @GET("notes/search")
    suspend fun noteRandomSearch(@Query("sortBy") sortBy: String = "RANDOM"): Response<ResponseBody>

    /** 本校范围笔记搜索（统计与本校搜索任务接口验证） */
    @GET("notes/search")
    suspend fun noteSchoolSearch(@retrofit2.http.Query("onlySchool") onlySchool: Boolean = true): Response<ResponseBody>

    @GET("notes/1/comments")
    suspend fun noteComments(): Response<ResponseBody>

    @GET("ai/personal/report")
    suspend fun personalReport(): Response<ResponseBody>

    /** 学习分析页：个人报告状态（GET personal/report） */
    @GET("ai/personal/report")
    suspend fun learningAnalysisPersonalReport(): Response<ResponseBody>

    @GET("ai/courses/1/insight")
    suspend fun courseInsight(): Response<ResponseBody>

    /** AI 生成内容归纳 */
    @GET("ai/content/record/summary")
    suspend fun aiContentSummary(): Response<ResponseBody>

    /** 课程笔记AI总结（联通性测试，非成员/无笔记时返回业务错误码，不烧token）。 */
    @POST("ai/courses/1/notes/summary")
    suspend fun courseNoteSummary(): Response<ResponseBody>

    /** V6 笔记 AI 分析：发起异步任务（用笔记 22，已审核公开笔记）。 */
    @POST("ai/notes/22/analyze")
    suspend fun noteAnalyze(): Response<ResponseBody>

    /** V6 笔记 AI 分析：查询任务状态。 */
    @GET("ai/tasks/1")
    suspend fun aiTaskStatus(): Response<ResponseBody>

    /** V6 笔记 AI 分析：获取分析结果。 */
    @GET("ai/notes/22/result")
    suspend fun noteAnalyzeResult(): Response<ResponseBody>

    /** AI 学习诊断（按需生成，会消耗一次 AI 调用；用 PERSONAL 上下文）。 */
    @POST("ai/report/diagnosis")
    suspend fun aiDiagnosis(@Body request: DiagnosisRequest): Response<ResponseBody>

    @Serializable
    data class DiagnosisRequest(
        val reportType: String = "PERSONAL",
        val courseId: Long? = null
    )

    @GET("knowledge/search")
    suspend fun knowledgeSearch(): Response<ResponseBody>

    @GET("knowledge/1")
    suspend fun knowledgeDetail(): Response<ResponseBody>

    @GET("knowledge/points/1/related")
    suspend fun knowledgeRelated(): Response<ResponseBody>

    @GET("admin/upload/resign")
    suspend fun adminUploadResignProbe(@retrofit2.http.Query("key") key: String = "apk/probe.apk"): Response<ResponseBody>

    @GET("admin/certification/pending-details")
    suspend fun adminCertificationPendingDetailsProbe(): Response<ResponseBody>

    @GET("certification/status")
    suspend fun certStatus(): Response<ResponseBody>

    /** 对象存储引擎状态（本地/COS） */
    @GET("storage/status")
    suspend fun storageStatus(): Response<ResponseBody>

    /** 旧签名 URL 重新签发（用一个 COS 风格示例 URL 探测接口连通性） */
    @GET("storage/resign")
    suspend fun storageResign(@retrofit2.http.Query("url") url: String): Response<ResponseBody>

    @GET("statistics/personal")
    suspend fun statsPersonal(): Response<ResponseBody>

    /** 校园圈帖子列表（只读，POST发帖/DELETE删除不在只读探测范围） */
    @GET("campus/posts?onlySchool=true&page=1&size=5")
    suspend fun campusPosts(): Response<ResponseBody>

    /** 我发布的校园圈帖子 */
    @GET("campus/posts")
    suspend fun myCampusPosts(@Query("mineOnly") mineOnly: Boolean = true): Response<ResponseBody>

    /** 校园圈帖子详情（查看页按 id 加载；只读探测用 id=1，不存在返回 404 属正常） */
    @GET("campus/posts/1")
    suspend fun campusPostDetail(): Response<ResponseBody>

    /** 校园圈评论列表（只读探测；点赞/取消/发评论为写操作，不进只读探测范围） */
    @GET("campus/posts/1/comments")
    suspend fun campusComments(): Response<ResponseBody>

    @GET("statistics/courses/1/group")
    suspend fun statsGroup(): Response<ResponseBody>

    /** 收藏夹列表（知识库增强）。 */
    @GET("favorites")
    suspend fun favorites(): Response<ResponseBody>

    /** 收藏夹分享：可见性筛选列表。 */
    @GET("favorites")
    suspend fun favoritesByVisibility(@retrofit2.http.Query("visibility") visibility: String): Response<ResponseBody>

    /** 收藏夹分享：共享候选用户（需有效收藏夹 ID，未传时探测连通性即可）。 */
    @GET("statistics/personal")
    suspend fun personalStatsProbe(): Response<ResponseBody>

    @GET("favorites/1/candidates")
    suspend fun favoriteCandidates(): Response<ResponseBody>

    /** 用户社交：搜索可关注用户。 */
    @GET("users/search")
    suspend fun socialUserSearch(@retrofit2.http.Query("keyword") keyword: String): Response<ResponseBody>

    /** 用户社交：我的关注列表。 */
    @GET("users/following")
    suspend fun socialFollowing(): Response<ResponseBody>

    /** 笔记掌握状态：收藏状态 + 掌握标签。 */
    @GET("notes/1/favorite/status")
    suspend fun noteFavoriteStatus(): Response<ResponseBody>

    /** 用户社交：查询是否关注某用户（笔记详情页判断作者关注状态）。 */
    @GET("users/1/follow")
    suspend fun socialIsFollowing(): Response<ResponseBody>

    /** 笔记插眼：查询当前用户对笔记 1 的插眼状态。 */
    @GET("notes/1/watch")
    suspend fun noteWatchStatus(): Response<ResponseBody>

    /** 站内消息：我的消息列表。 */
    @GET("notifications")
    suspend fun notifications(): Response<ResponseBody>

    /** 站内消息：未读数。 */
    @GET("notifications/unread-count")
    suspend fun notificationUnreadCount(): Response<ResponseBody>

    /** 匿名公开分享快照：笔记 / 校园帖子（外链打不开排查） */
    @GET("public/share/NOTE/1")
    suspend fun publicShareNote(): Response<ResponseBody>

    @GET("public/share/CAMPUS_POST/1")
    suspend fun publicShareCampus(): Response<ResponseBody>

    /** 本人操作记录（设置 → 操作记录）。 */
    @GET("operation-log/mine")
    suspend fun operationLogs(): Response<ResponseBody>

    /** 我插眼的笔记列表（发现页「关注/插眼」Tab）。 */
    @GET("notes/watched")
    suspend fun notesWatched(): Response<ResponseBody>

    /** 按作者查询公开笔记（点击关注用户头像查看动态）。 */
    @GET("notes/by-author")
    suspend fun notesByAuthor(@retrofit2.http.Query("authorId") authorId: Long): Response<ResponseBody>

    /** 笔记列表：本任务 P2 新增 liked/likeCount 派生字段，用只读 GET 验证返回结构。 */
    @GET("notes/search")
    suspend fun notesSearch(): Response<ResponseBody>

    /** 点赞笔记（POST，本任务 P2 点赞接后端；与 noteUnlike 配对执行以还原数据）。 */
    @POST("notes/1/like")
    suspend fun noteLike(): Response<ResponseBody>

    /** 取消点赞笔记（DELETE，本任务 P2 点赞接后端）。 */
    @DELETE("notes/1/like")
    suspend fun noteUnlike(): Response<ResponseBody>

    /** V6 用户主页：他人公开资料。 */
    @GET("users/1/profile")
    suspend fun userProfile(): Response<ResponseBody>

    /** V6 用户主页：按用户查公开收藏夹。 */
    @GET("favorites/user/1")
    suspend fun publicFavorites(): Response<ResponseBody>

    /** 阶段七：AI 问答会话列表（只读检查）。 */
    @GET("ai/chat/sessions")
    suspend fun chatSessions(): Response<ResponseBody>

    /** AI 问答发送（空问题参数校验，不消耗 token） */
    @POST("ai/chat/sessions/1/send")
    suspend fun chatSendProbe(@Query("question") question: String = ""): Response<ResponseBody>

    /** T20 开屏图配置（只读检查）。 */
    @GET("app-config/splash")
    suspend fun splashConfig(): Response<ResponseBody>

    /** App 分享到 Web 的匿名公开快照接口（仅已公开过审内容） */
    @GET("public/share/NOTE/1")
    suspend fun publicShareProbe(): Response<ResponseBody>

    /** T22 学校认证 AI 核验：学校列表 */
    @GET("certification/schools")
    suspend fun certSchools(): Response<ResponseBody>

    /** 我的点赞列表：likedOnly=true 返回当前用户点赞过的笔记 */
    @GET("notes/search")
    suspend fun likedNotes(@Query("likedOnly") likedOnly: Boolean = true): Response<ResponseBody>

    /** 笔记评论列表（含 imageUrl） */
    @GET("notes/1/comments")
    suspend fun noteCommentsProbe(): Response<ResponseBody>

    /** 校园圈评论列表（含 imageUrl） */
    @GET("campus/posts/1/comments")
    suspend fun campusCommentsProbe(): Response<ResponseBody>

    /** 登录页升级：登录接口连通性（用不存在的探测账号，预期业务码 1002，不建立会话、不污染数据）。 */
    @POST("auth/login")
    suspend fun authLoginProbe(@Body request: AuthLoginProbeReq): Response<ResponseBody>

    @Serializable
    data class AuthLoginProbeReq(
        val username: String = "__edushare_diag__",
        val password: String = "__edushare_diag__",
        val platform: String = "APP"
    )

    /** 登录页升级：注册接口连通性（用缺失字段触发参数校验，不创建用户）。 */
    @POST("auth/register")
    suspend fun authRegisterProbe(@Body request: AuthRegisterProbeReq): Response<ResponseBody>

    @Serializable
    data class AuthRegisterProbeReq(
        val username: String = "",
        val password: String = ""
    )

    /** 笔记掌握状态全量开放：笔记详情（含本人私有笔记）。 */
    @GET("notes/1")
    suspend fun noteDetailProbe(): Response<ResponseBody>

    /** 笔记掌握状态全量开放：设置掌握状态（用非法 status 触发参数校验，不写数据）。 */
    @PUT("notes/1/mastered")
    suspend fun noteMasteredProbe(@Body request: NoteMasteredProbeReq): Response<ResponseBody>

    /** Web 静默续期：用无效 refreshToken 触发令牌校验，不建立新会话。 */
    @POST("auth/refresh")
    suspend fun authRefreshProbe(@Body request: AuthRefreshProbeReq): Response<ResponseBody>

    @Serializable
    data class AuthRefreshProbeReq(
        val refreshToken: String = "__edushare_diag__"
    )

    @Serializable
    data class NoteMasteredProbeReq(val status: String = "__DIAG_INVALID__")

    /** App 宣传页与版本更新：最新版本（App 全局更新提醒 / 设置页手动检查） */
    @GET("app-release/latest")
    suspend fun appLatestReleaseProbe(): Response<ResponseBody>

    /** App 宣传页与版本更新：落地页数据（应用信息 + 截图 + 最新版本 + 历史更新日志） */
    @GET("app-release/landing")
    suspend fun appLandingProbe(): Response<ResponseBody>
}
