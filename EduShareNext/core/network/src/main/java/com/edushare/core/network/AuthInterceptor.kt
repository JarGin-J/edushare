package com.edushare.core.network

import com.edushare.core.common.KickoutBus
import okhttp3.Interceptor
import okhttp3.Response

/** JWT 请求拦截器：为所有请求附加 Authorization: Bearer <token>，并识别 1003 会话失效/挤下线 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider,
    private val kickoutBus: KickoutBus = KickoutBus()
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenProvider.getToken()
        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        val response = chain.proceed(request)
        if (response.code == 401) {
            val body = try { response.peekBody(4096L).string().orEmpty() } catch (_: Exception) { "" }
            // 只有会话过期/已作废才直接回登录页；access token 过期交给 TokenAuthenticator 用 refresh 静默续期
            val sessionExpired = body.contains("登录状态已过期") || body.contains("账号已在其他设备登录")
            if (sessionExpired) {
                // 只处理当前仍在使用的 token：忽略旧请求/旧 SSE 的迟到 401
                if (!token.isNullOrBlank() && token == tokenProvider.getToken()) {
                    val msg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
                        ?: "登录状态已失效，请重新登录"
                    kickoutBus.emit(msg)
                }
            }
        }
        return response
    }
}
