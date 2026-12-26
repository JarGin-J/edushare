package com.edushare.core.network

import com.edushare.core.common.KickoutBus
import com.edushare.core.common.NotificationPushBus
import com.edushare.core.common.PushNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 站内消息 SSE 长连接客户端。
 * - 使用主 OkHttpClient（自动附带 JWT），无新增依赖，手工解析 SSE data 帧；
 * - 断线/异常后指数退避重连，登录期间常驻；
 * - 收到的消息投递到 [NotificationPushBus]，由 UI 层决定提醒方式。
 */
@Singleton
class NotificationStreamClient @Inject constructor(
    private val client: OkHttpClient,
    private val retrofit: Retrofit,
    private val json: Json,
    private val bus: NotificationPushBus,
    private val kickoutBus: KickoutBus,
    private val tokenProvider: TokenProvider
) {
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // SSE 是长连接：读超时设为 0（无限），否则默认 10s 会在心跳到达前断开。
    // 复用主 client 的拦截器链（含 JWT），仅覆盖 readTimeout。
    private val sseClient: OkHttpClient = client.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    /** 启动长连接（幂等：已启动则忽略）。应在登录成功后调用。 */
    fun start() {
        NotificationStreamClientHolder.bind(this)
        if (job?.isActive == true) return
        job = scope.launch { streamLoop() }
    }

    /** 停止长连接（退出登录或应用退出时调用）。 */
    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun CoroutineScope.streamLoop() {
        val url = retrofit.baseUrl().newBuilder()
            .addPathSegment("notifications")
            .addPathSegment("stream")
            .build()
        var retryDelay = 1_000L
        while (isActive) {
            try {
                // SSE 标准头：显式声明接受事件流，禁用缓存，避免被代理缓冲或匹配失败
                val jwt = tokenProvider.getToken()
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "text/event-stream")
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                sseClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        // SSE 401：只有会话过期/已作废才提示回登录页；access token 过期等待下一次 API 静默刷新后重连
                        if (response.code == 401) {
                            val text = try { response.body?.string().orEmpty() } catch (_: Exception) { "" }
                            val sessionExpired = text.contains("登录状态已过期") || text.contains("账号已在其他设备登录")
                            if (sessionExpired) {
                                // 仅当前登录 token 的 401 才弹窗，避免旧 SSE 的迟到响应误判当前会话
                                if (jwt == tokenProvider.getToken()) {
                                    val msg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.getOrNull(1)
                                        ?: "登录状态已失效，请重新登录"
                                    kickoutBus.emit(msg)
                                }
                                return@use
                            }
                        }
                        delay(retryDelay)
                        retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY)
                        return@use
                    }
                    // 连接成功即重置退避
                    retryDelay = 1_000L
                    val source = response.body?.source() ?: return@use
                    while (isActive) {
                        val line = source.readUtf8Line() ?: break
                        // SSE 帧：仅处理 data: 行；忽略心跳注释(:)与 event: 行
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        if (data.isBlank() || data == "connected") continue
                        runCatching { json.decodeFromString<PushNotification>(data) }
                            .getOrNull()
                            ?.let { bus.emit(it) }
                    }
                }
            } catch (t: Throwable) {
                // 网络抖动/后台切走都会走到这里，退避后重连
            }
            if (isActive) {
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(MAX_RETRY)
            }
        }
    }

    private companion object {
        const val MAX_RETRY = 30_000L
    }
}
