package com.edushare.app.diagnostic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.app.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import javax.inject.Inject

/** 单个接口的测试结果：状态、耗时、业务 code/message、数据摘要、报错、所属任务组。 */
data class TestResult(
    val group: String,
    val name: String,
    val path: String,
    val ok: Boolean,
    val httpCode: Int,
    val bizCode: Int?,
    val message: String,
    val elapsedMs: Long,
    val dataPreview: String,
    val error: String? = null
)

/** 测试模组页面状态。 */
data class DiagnosticState(
    val running: Boolean = false,
    val results: List<TestResult> = emptyList(),
    val finished: Boolean = false,
    val baseUrl: String = BuildConfig.API_BASE_URL
) {
    val passCount: Int get() = results.count { it.ok }
    val failCount: Int get() = results.count { !it.ok }
}

/**
 * 接口联通测试 ViewModel（按任务分组的累积式清单）。
 *
 * 每完成一个 Android 任务，就在 [groups] 里新增一个任务组，把该任务用到的后端接口列为测试项。
 * 同一接口可以被多个任务组各自引用（按任务归属分别验证），因此测试项总数随任务推进持续增长。
 * 每项独立执行、独立捕获异常，单项失败不影响其它项，结果实时刷新到 UI。
 */
@HiltViewModel
class DiagnosticViewModel @Inject constructor(
    private val api: DiagnosticApi,
    private val json: Json
) : ViewModel() {

    private val _state = MutableStateFlow(DiagnosticState())
    val state: StateFlow<DiagnosticState> = _state.asStateFlow()

    /**
     * 测试项按任务分组。新增任务 = 新增一个 CheckGroup；本次任务用到的接口写进对应组。
     * path 仅用于展示。已完成任务：T10 认证、T11 首页、T12 课程库、T13 笔记、T14 发现、
     * T15 学习分析、T16 知识库、T17 我的、知识库增强、学习通导入、收藏夹分享、对象存储、图片签名自动换签、
     * 操作日志与认证增强（B端管理/Redis审核队列/操作日志/AI认证验真四大增强），另有「后端其它接口」组。
     */
    private fun groups(): List<CheckGroup> = listOf(
        CheckGroup("T10 认证", listOf(
            Check("用户资料", "GET users/me") { api.profile() }
        )),
        CheckGroup("T11 首页", listOf(
            Check("用户资料", "GET users/me") { api.profile() },
            Check("课程列表", "GET courses") { api.courses() }
        )),
        CheckGroup("T12 课程库", listOf(
            Check("课程列表", "GET courses") { api.courses() },
            Check("全部课程", "GET courses/all") { api.allCourses() },
            Check("课程详情", "GET courses/1") { api.courseDetail() },
            Check("课程章节", "GET courses/1/chapters") { api.chapters() },
            Check("课程成员数", "GET courses/1/members") { api.members() }
        )),
        CheckGroup("T13 笔记", listOf(
            Check("笔记搜索", "GET notes/search") { api.noteSearch() },
            Check("笔记评论列表", "GET notes/1/comments") { api.noteComments() }
        )),
        CheckGroup("T14 发现", listOf(
            Check("知识库检索", "GET knowledge/search") { api.knowledgeSearch() },
            Check("共享笔记搜索", "GET notes/search") { api.noteSearch() }
        )),
        CheckGroup("T15 学习分析", listOf(
            Check("AI 个人报告", "GET ai/personal/report") { api.personalReport() },
            Check("AI 课程分析", "GET ai/courses/1/insight") { api.courseInsight() },
            Check("课程笔记AI总结", "POST ai/courses/1/notes/summary") { api.courseNoteSummary() },
            Check("AI内容归纳", "GET ai/content/record/summary") { api.aiContentSummary() },
            Check("校园圈帖子", "GET campus/posts") { api.campusPosts() },
            Check("校园圈帖子详情", "GET campus/posts/{id}", accept404 = true) { api.campusPostDetail() },
            Check("校园圈评论列表", "GET campus/posts/{id}/comments", accept404 = true) { api.campusComments() },
            Check("个人统计", "GET statistics/personal") { api.statsPersonal() }
        )),
        CheckGroup("T16 知识库", listOf(
            Check("知识库检索", "GET knowledge/search") { api.knowledgeSearch() },
            Check("知识详情", "GET knowledge/1") { api.knowledgeDetail() },
            Check("关联知识点", "GET knowledge/points/1/related") { api.knowledgeRelated() }
        )),
        CheckGroup("T17 我的", listOf(
            Check("用户资料", "GET users/me") { api.profile() }
        )),
        CheckGroup("学校认证", listOf(
            Check("认证状态", "GET certification/status") { api.certStatus() }
        )),
        CheckGroup("对象存储", listOf(
            Check("存储引擎状态", "GET storage/status") { api.storageStatus() }
        )),
        CheckGroup("图片签名自动换签", listOf(
            // 用一个 COS 风格示例 URL 探测重签接口连通性；重签只计算签名，不校验对象是否真实存在。
            Check("旧签名URL重签", "GET storage/resign") {
                api.storageResign("https://example.myqcloud.com/note_file/probe.jpg?q-sign-algorithm=sha1")
            }
        )),
        CheckGroup("知识库增强", listOf(
            Check("知识库检索(置顶排序)", "GET knowledge/search") { api.knowledgeSearch() },
            Check("收藏夹列表", "GET favorites") { api.favorites() }
        )),
        CheckGroup("学习通导入", listOf(
            // 导入/匹配是 POST 写操作，不在只读探测范围；这里验证该模块只读接口连通性。
            Check("同步任务", "GET learningpass/tasks") { api.syncTasks() },
            // 需先在导入页导入学习通会话 Cookie 才会返回 200；未导入时 500 属预期。
            Check("学习通课程抓取", "GET learningpass/chaoxing/courses") { api.chaoxingCourses() },
            // 用假凭据验证登录接口可达（预期业务错误码，不建立会话、不污染数据）。
            Check("学习通登录接口", "POST learningpass/chaoxing/login(假凭据)") {
                api.chaoxingLogin(com.edushare.app.diagnostic.DiagnosticApi.ChaoxingLoginReq())
            }
        )),
        CheckGroup("收藏夹分享", listOf(
            Check("收藏夹首页", "GET favorites") { api.favorites() },
            Check("可见性筛选(PUBLIC)", "GET favorites?visibility=PUBLIC") { api.favoritesByVisibility("PUBLIC") },
            // 需传入本人拥有的收藏夹 ID；无 ID 时 404 属预期，仅验证连通性。
            Check("共享候选用户", "GET favorites/1/candidates") { api.favoriteCandidates() }
        )),
        CheckGroup("用户社交与掌握状态", listOf(
            Check("搜索可关注用户", "GET users/search?keyword=") { api.socialUserSearch("") },
            Check("我的关注列表", "GET users/following") { api.socialFollowing() },
            Check("笔记收藏/掌握状态", "GET notes/1/favorite/status") { api.noteFavoriteStatus() },
            Check("查询关注状态", "GET users/1/follow") { api.socialIsFollowing() }
        )),
        CheckGroup("笔记插眼与消息", listOf(
            Check("笔记插眼状态", "GET notes/1/watch") { api.noteWatchStatus() },
            Check("我插眼的笔记列表", "GET notes/watched") { api.notesWatched() },
            Check("按作者查公开笔记", "GET notes/by-author?authorId=1") { api.notesByAuthor(1) },
            Check("我的消息列表", "GET notifications") { api.notifications() },
            Check("未读消息数", "GET notifications/unread-count") { api.notificationUnreadCount() },
            Check("本人操作记录", "GET operation-log/mine") { api.operationLogs() }
        )),
        CheckGroup("P2 点赞接后端", listOf(
            Check("笔记列表(liked/likeCount)", "GET notes/search") { api.notesSearch() },
            Check("点赞笔记", "POST notes/1/like") { api.noteLike() },
            Check("取消点赞", "DELETE notes/1/like") { api.noteUnlike() }
        )),
        CheckGroup("V6 内容体验", listOf(
            Check("他人公开资料", "GET users/1/profile") { api.userProfile() },
            Check("按用户公开收藏夹", "GET favorites/user/1") { api.publicFavorites() },
            Check("按作者查公开笔记", "GET notes/by-author?authorId=1") { api.notesByAuthor(1) },
            Check("课程详情(课程归属)", "GET courses/1") { api.courseDetail() }
        )),
        CheckGroup("V6 笔记AI分析", listOf(
            Check("发起笔记分析", "POST ai/notes/22/analyze") { api.noteAnalyze() },
            Check("查询分析任务", "GET ai/tasks/1") { api.aiTaskStatus() },
            Check("获取分析结果", "GET ai/notes/22/result") { api.noteAnalyzeResult() }
        )),
        CheckGroup("阶段七 AI问答", listOf(
            Check("问答会话列表", "GET ai/chat/sessions") { api.chatSessions() }
        )),
        CheckGroup("AI 学习诊断", listOf(
            Check("生成个人AI诊断", "POST ai/report/diagnosis (耗一次AI调用)") {
                api.aiDiagnosis(com.edushare.app.diagnostic.DiagnosticApi.DiagnosisRequest("PERSONAL"))
            }
        )),
        CheckGroup("操作日志与认证增强", listOf(
            Check("本人操作记录", "GET operation-log/mine") { api.operationLogs() },
            Check("认证状态", "GET certification/status") { api.certStatus() }
        )),
        CheckGroup("后端其它接口", listOf(
            Check("同步任务", "GET learningpass/tasks") { api.syncTasks() },
            Check("笔记搜索", "GET notes/search") { api.noteSearch() },
            Check("AI 个人报告", "GET ai/personal/report") { api.personalReport() },
            Check("AI 课程分析", "GET ai/courses/1/insight") { api.courseInsight() },
            Check("课程笔记AI总结", "POST ai/courses/1/notes/summary") { api.courseNoteSummary() },
            Check("AI内容归纳", "GET ai/content/record/summary") { api.aiContentSummary() },
            Check("校园圈帖子", "GET campus/posts") { api.campusPosts() },
            Check("校园圈帖子详情", "GET campus/posts/{id}", accept404 = true) { api.campusPostDetail() },
            Check("校园圈评论列表", "GET campus/posts/{id}/comments", accept404 = true) { api.campusComments() },
            Check("知识库检索", "GET knowledge/search") { api.knowledgeSearch() },
            Check("个人统计", "GET statistics/personal") { api.statsPersonal() },
            Check("群体统计", "GET statistics/courses/1/group") { api.statsGroup() }
        )),
        CheckGroup("T20 开屏图配置", listOf(
            Check("开屏图配置", "GET app-config/splash") { api.splashConfig() }
        )),
        CheckGroup("首页推荐随机", listOf(
            Check("推荐笔记列表(随机)", "GET notes/search?sortBy=RANDOM") { api.noteRandomSearch() }
        )),
        CheckGroup("首页消息角标", listOf(
            Check("消息未读数", "GET notifications/unread-count") { api.notificationUnreadCount() }
        )),
        CheckGroup("T21 统计与本校搜索", listOf(
            Check("个人统计", "GET statistics/personal") { api.statsPersonal() },
            Check("AI个人报告", "GET ai/personal/report") { api.personalReport() },
            Check("收藏夹列表", "GET favorites") { api.favorites() },
            Check("已加入课程", "GET courses") { api.courses() },
            Check("本校笔记搜索", "GET notes/search?onlySchool=true") { api.noteSchoolSearch() },
            Check("本校校园圈帖子", "GET campus/posts?onlySchool=true") { api.campusPosts() },
            Check("学习分析个人报告", "GET ai/personal/report") { api.learningAnalysisPersonalReport() },
            Check("学习分析课程分析", "GET ai/courses/1/insight") { api.courseInsight() },
            Check("公开分享快照", "GET public/share/NOTE/1", accept404 = true) { api.publicShareProbe() },
            Check("认证学校列表", "GET certification/schools") { api.certSchools() }
        )),
        CheckGroup("公开分享外链与消息中心", listOf(
            Check("公开分享笔记快照", "GET public/share/NOTE/1") { api.publicShareNote() },
            Check("公开分享校园帖子快照", "GET public/share/CAMPUS_POST/1", accept404 = true) { api.publicShareCampus() },
            Check("通知列表", "GET notifications") { api.notifications() },
            Check("未读消息数", "GET notifications/unread-count") { api.notificationUnreadCount() }
        )),
        CheckGroup("登录页升级与协议", listOf(
            // 登录/注册用无效参数探测接口可达，预期业务错误码，不建立会话、不创建用户。
            // POST auth/logout 会销毁当前会话，属于写操作不纳入只读探测。
            Check("用户登录接口", "POST auth/login(假凭据)", allowedBizCodes = setOf(1002)) {
                api.authLoginProbe(com.edushare.app.diagnostic.DiagnosticApi.AuthLoginProbeReq())
            },
            Check("用户注册接口", "POST auth/register(参数校验)", allowedBizCodes = setOf(400)) {
                api.authRegisterProbe(com.edushare.app.diagnostic.DiagnosticApi.AuthRegisterProbeReq())
            },
            Check("用户资料", "GET users/me") { api.profile() }
        )),
        CheckGroup("笔记卡片点赞联通", listOf(
            Check("点赞笔记", "POST notes/1/like") { api.noteLike() },
            Check("取消点赞", "DELETE notes/1/like") { api.noteUnlike() },
            Check("笔记列表(liked/likeCount)", "GET notes/search") { api.notesSearch() },
            Check("我的点赞列表", "GET notes/search?likedOnly=true") { api.likedNotes() },
            Check("个人统计(点赞数)", "GET statistics/personal") { api.statsPersonal() },
            Check("笔记评论列表(含图片)", "GET notes/1/comments") { api.noteCommentsProbe() },
            Check("校园圈评论列表(含图片)", "GET campus/posts/1/comments", accept404 = true) { api.campusCommentsProbe() },
            Check("存储引擎状态(评论图片)", "GET storage/status") { api.storageStatus() },
            Check("通知列表(头像审核结果)", "GET notifications") { api.notifications() },
            Check("我发布的校园圈", "GET campus/posts?mineOnly=true") { api.myCampusPosts() }
        )),
        CheckGroup("发现页广告投放", listOf(
            Check("启用广告列表", "GET advertisements") { api.advertisements() },
            Check("推荐位广告", "GET advertisements?slot=RECOMMEND") { api.advertisements("RECOMMEND") },
            Check("校园圈位广告", "GET advertisements?slot=CAMPUS") { api.advertisements("CAMPUS") },
            Check("本校模式广告", "GET advertisements?scope=SCHOOL") { api.advertisements(scope = "SCHOOL") },
            Check("全校园模式广告", "GET advertisements?scope=ALL") { api.advertisements(scope = "ALL") },
            Check("广告点击上报", "POST advertisements/1/click") { api.advertisementClickProbe() }
        )),
        CheckGroup("Web 笔记页广告", listOf(
            Check("笔记页推荐位广告", "GET advertisements?slot=RECOMMEND&scope=ALL") { api.advertisements("RECOMMEND", "ALL") },
            Check("笔记页广告点击上报", "POST advertisements/1/click") { api.advertisementClickProbe() }
        )),
        CheckGroup("笔记附件查看与下载", listOf(
            Check("存储引擎状态", "GET storage/status") { api.storageStatus() },
            // 假对象路径换签：后端校验 storage_object 不存在时返回业务码 9002，视为接口联通。
            Check("附件链接换签", "GET storage/resign?url=...", allowedBizCodes = setOf(9002)) {
                api.storageResignProbe("https://api.example.com/api/v1/storage/objects/probe")
            }
        )),
        CheckGroup("默认收藏夹保护", listOf(
            Check("收藏夹列表(含 isDefault)", "GET favorites") { api.favorites() }
        )),
        CheckGroup("App 推送与挤下线", listOf(
            Check("用户资料(会话校验)", "GET users/me") { api.profile() },
            Check("通知列表(含系统消息)", "GET notifications") { api.notifications() },
            Check("未读消息数", "GET notifications/unread-count") { api.notificationUnreadCount() }
        )),
        CheckGroup("笔记掌握状态全量开放", listOf(
            Check("笔记详情(含私有)", "GET notes/1") { api.noteDetailProbe() },
            Check("笔记收藏/掌握状态", "GET notes/1/favorite/status") { api.noteFavoriteStatus() },
            Check("设置掌握状态(参数校验)", "PUT notes/1/mastered", allowedBizCodes = setOf(400)) { api.noteMasteredProbe(DiagnosticApi.NoteMasteredProbeReq()) }
        )),
        CheckGroup("全站图片永不过期", listOf(
            Check("匿名公开重签(假对象校验)", "GET storage/public-resign?url=...", allowedBizCodes = setOf(9002)) {
                api.storagePublicResignProbe("https://api.example.com/api/v1/storage/objects/probe")
            },
            Check("登录态重签(假对象校验)", "GET storage/resign?url=...", allowedBizCodes = setOf(9002)) {
                api.storageResignProbe("https://api.example.com/api/v1/storage/objects/probe")
            }
        )),
        CheckGroup("课程学校绑定", listOf(
            Check("当前用户资料(含 schoolId)", "GET users/me") { api.profile() },
            Check("我的认证状态(含 certSchoolId)", "GET certification/status") { api.certStatus() },
            Check("仅本校课程列表", "GET courses/all?onlySchool=true") { api.allCoursesOnlySchool(true) }
        )),
        CheckGroup("Web 静默续期与会话恢复", listOf(
            Check("会话有效性校验", "GET users/me") { api.profile() },
            Check("刷新令牌续期(无效令牌校验)", "POST auth/refresh", allowedBizCodes = setOf(1003)) {
                api.authRefreshProbe(DiagnosticApi.AuthRefreshProbeReq())
            }
        )),
        CheckGroup("真人感有效业务数据", listOf(
            Check("用户资料与学校绑定", "GET users/me") { api.profile() },
            Check("真实课程详情(101)", "GET courses/101") { api.realisticCourseDetail() },
            Check("真实笔记详情(101)", "GET notes/101") { api.realisticNoteDetail() },
            Check("真实校园圈帖子(101)", "GET campus/posts/101") { api.realisticCampusPostDetail() }
        )),
        CheckGroup("收藏计数、附件与剪贴板直达", listOf(
            Check("个人统计(收藏口径核对)", "GET statistics/personal") { api.personalStatsProbe() },
            Check("收藏夹列表(真实条数)", "GET favorites") { api.favorites() },
            Check("公开分享笔记快照", "GET public/share/NOTE/1") { api.publicShareNote() },
            Check("匿名公开素材重签", "GET storage/public-resign?url=...", allowedBizCodes = setOf(9002)) {
                api.storagePublicResignProbe("https://api.example.com/api/v1/storage/objects/probe")
            }
        )),
        CheckGroup("AI 问答空上下文修复", listOf(
            Check("问答会话列表", "GET ai/chat/sessions") { api.chatSessions() },
            Check("发送问答(空问题校验)", "POST ai/chat/sessions/1/send", allowedBizCodes = setOf(400)) { api.chatSendProbe() }
        )),
        CheckGroup("AI 个人数据对话上下文", listOf(
            Check("我发布的笔记", "GET notes/search?mineOnly=true") { api.refreshNotesMineProbe() },
            Check("点赞笔记列表", "GET notes/search?likedOnly=true") { api.likedNotes() },
            Check("收藏夹列表", "GET favorites") { api.favorites() },
            Check("个人统计(学习行为)", "GET statistics/personal") { api.personalStatsProbe() }
        )),
        CheckGroup("后台推送、系统消息时间与 env", listOf(
            Check("通知列表(系统消息时间)", "GET notifications") { api.notifications() },
            Check("未读消息数", "GET notifications/unread-count") { api.notificationUnreadCount() },
            Check("会话有效性校验(SSE 鉴权)", "GET users/me") { api.profile() }
        )),
        CheckGroup("AI 深度融合上下文", listOf(
            Check("AI 用户资料", "GET users/me") { api.profile() },
            Check("AI 课程与开课实例", "GET courses") { api.courses() },
            Check("AI 笔记正文来源", "GET notes/search?mineOnly=true") { api.refreshNotesMineProbe() },
            Check("AI 我的操作记录", "GET operation-logs") { api.operationLogs() },
            Check("AI 我的评论", "GET notes/1/comments") { api.noteComments() },
            Check("AI 校园圈动态", "GET campus/posts?mineOnly=true") { api.myCampusPosts() },
            Check("AI 知识库内容", "GET knowledge/search") { api.knowledgeSearch() },
            Check("AI 问答会话联通", "GET ai/chat/sessions") { api.chatSessions() }
        )),
        CheckGroup("App 宣传页与版本更新", listOf(
            Check("App 最新版本(更新提醒)", "GET app-release/latest") { api.appLatestReleaseProbe() },
            Check("App 宣传页落地数据", "GET app-release/landing") { api.appLandingProbe() }
        )),
        CheckGroup("多端登录与滑动过期(7天/2小时)", listOf(
            Check("登录接口(假凭据)", "POST auth/login", allowedBizCodes = setOf(1002)) {
                api.authLoginProbe(DiagnosticApi.AuthLoginProbeReq())
            },
            Check("刷新令牌校验", "POST auth/refresh", allowedBizCodes = setOf(1003)) {
                api.authRefreshProbe(DiagnosticApi.AuthRefreshProbeReq())
            },
            Check("当前用户(会话校验)", "GET users/me") { api.profile() }
        )),
        CheckGroup("认证审核同步与收藏计数修复", listOf(
            Check("认证状态与截图", "GET certification/status") { api.certStatus() },
            Check("管理端待审核学校认证明细", "GET admin/certification/pending-details") { api.adminCertificationPendingDetailsProbe() },
            Check("认证学校列表", "GET certification/schools") { api.certSchools() },
            Check("个人统计(排除默认收藏夹)", "GET statistics/personal") { api.personalStatsProbe() },
            Check("收藏夹列表(isDefault)", "GET favorites") { api.favorites() },
            Check("管理端上传代理联通", "GET admin/upload/resign") { api.adminUploadResignProbe() }
        ))
    )

    /** 总测试项数（用于展示）。 */
    val totalChecks: Int get() = groups().sumOf { it.checks.size }

    fun runAll() {
        if (_state.value.running) return
        viewModelScope.launch {
            _state.value = DiagnosticState(running = true)
            val collected = mutableListOf<TestResult>()
            for (group in groups()) {
                for (check in group.checks) {
                    val result = runCatching { executeOne(group.task, check) }
                        .getOrElse { errorResult(group.task, check, 0, it) }
                    collected.add(result)
                    _state.value = _state.value.copy(results = collected.toList())
                }
            }
            _state.value = _state.value.copy(running = false, finished = true)
        }
    }

    fun retry() = runAll()

    private suspend fun executeOne(group: String, check: Check): TestResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val resp = check.call()
        val elapsed = System.currentTimeMillis() - start
        val httpCode = resp.code()
        // ResponseBody.string() 会消费流，只读一次。
        val bodyStr = try { resp.body()?.string().orEmpty() } catch (e: Exception) { "" }
        var bizCode: Int? = null
        var message: String = resp.message()
        val dataPreview: String

        if (bodyStr.isNotBlank()) {
            val parsed = runCatching { json.parseToJsonElement(bodyStr) as? JsonObject }.getOrNull()
            if (parsed != null) {
                bizCode = parsed.primitiveText("code")?.toIntOrNull()
                message = parsed.primitiveText("message") ?: message
                dataPreview = preview(parsed["data"])
            } else {
                dataPreview = "响应非对象: ${bodyStr.take(160)}"
            }
        } else {
            dataPreview = "响应体为空"
        }

        val ok = (resp.isSuccessful && (bizCode == 200 || bizCode in check.allowedBizCodes)) ||
            (check.accept404 && httpCode == 404)
        val error = when {
            ok && check.accept404 && httpCode == 404 -> "HTTP 404（帖子不存在，接口联通）"
            !resp.isSuccessful && bodyStr.isBlank() -> "HTTP $httpCode（无响应体）"
            !resp.isSuccessful -> "HTTP $httpCode"
            bizCode == null -> "响应缺少 code 字段"
            else -> null
        }
        TestResult(group, check.name, check.path, ok, httpCode, bizCode, message, elapsed, dataPreview, error)
    }

    private fun errorResult(group: String, check: Check, httpCode: Int, throwable: Throwable): TestResult =
        TestResult(
            group = group,
            name = check.name,
            path = check.path,
            ok = false,
            httpCode = httpCode,
            bizCode = null,
            message = throwable.message ?: "",
            elapsedMs = 0,
            dataPreview = "",
            error = throwable.message ?: throwable.toString()
        )

    private fun preview(data: JsonElement?): String = when (data) {
        null -> "data=null"
        is JsonObject -> "data={${data.keys.take(8).joinToString(",")}}（${data.keys.size} 个字段）"
        else -> data.toString().take(200)
    }

    private fun JsonObject.primitiveText(key: String): String? =
        runCatching { this[key]?.toString()?.trim('"') }.getOrNull()

    private data class Check(
        val name: String,
        val path: String,
        val accept404: Boolean = false,  // 详情类接口：目标 id 不存在时 404 也算联通
        val allowedBizCodes: Set<Int> = emptySet(), // 探测类接口：预期业务错误码也视为联通
        val call: suspend () -> Response<ResponseBody>
    )

    private data class CheckGroup(
        val task: String,
        val checks: List<Check>
    )
}
