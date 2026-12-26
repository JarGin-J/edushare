package com.edushare.core.network

import com.edushare.core.common.KickoutBus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route

/**
 * 401 自动刷新：用 refresh token 同步换发新的 access token，重试原请求一次。
 * 刷新失败或无 refresh token 时返回 null（保持 401，由上层跳登录）。
 * 同步 OkHttp 调用符合 Authenticator 线程约束。
 */
class TokenAuthenticator(
    private val baseUrl: String,
    private val tokenProvider: TokenProvider,
    private val json: Json,
    private val kickoutBus: KickoutBus
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // 避免重试循环：已是刷新请求或对刷新接口的 401 不再尝试
        if (response.request.header("X-Retry-Refresh") == "1") return null
        // 只有会话过期/已作废才禁止自动刷新；access token 过期（Token 无效或已过期）仍允许静默续期，
        // 配合后端滑动过期实现「有操作自动续期」
        val body = try { response.body?.string().orEmpty() } catch (e: Exception) { "" }
        val code = Regex("\"code\"\\s*:\\s*(\\d+)").find(body)?.groupValues?.getOrNull(1)
        val sessionExpired = body.contains("登录状态已过期") || body.contains("账号已在其他设备登录")
        if (code == "1003" && sessionExpired) {
            // 仅当前仍在使用的 token 触发失效提示，忽略旧请求迟到的 401
            if (response.request.header("Authorization") == "Bearer " + tokenProvider.getToken()) {
                val msg = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
                    ?: "登录状态已失效，请重新登录"
                kickoutBus.emit(msg)
            }
            return null
        }
        val refreshToken = tokenProvider.getRefreshToken()
        if (refreshToken.isNullOrBlank()) return null
        // 并发下可能有多个线程同时刷新，只允许首个（用synchronized保护一次换发）
        return synchronized(this) {
            val currentRefresh = tokenProvider.getRefreshToken()
            if (currentRefresh.isNullOrBlank() || currentRefresh != refreshToken) {
                // 已被其它线程刷新，用新 token 直接重试
                tokenProvider.getToken()?.let { retry(response, it) }
            } else {
                val newToken = doRefresh(currentRefresh)
                if (newToken != null) retry(response, newToken) else null
            }
        }
    }

    private fun doRefresh(refreshToken: String): String? = try {
        val body = "{\"refreshToken\":\"$refreshToken\"}".toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url(baseUrl + "auth/refresh")
            .post(body)
            .build()
        val client = okhttp3.OkHttpClient.Builder().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string() ?: return null
            val root = json.parseToJsonElement(text).jsonObject
            val code = root["code"]?.jsonPrimitive?.content
            if (code == "1003") {
                // 刷新令牌失效或会话已被替换：后端统一返回 1003，按会话失效回登录页
                val msg = root["message"]?.jsonPrimitive?.content.orEmpty()
                kickoutBus.emit(msg.ifBlank { "登录状态已失效，请重新登录" })
                return null
            }
            if (code != "200") return null
            val data = root["data"]?.jsonObject ?: return null
            val token = data["token"]?.jsonPrimitive?.content ?: return null
            val newRefresh = data["refreshToken"]?.jsonPrimitive?.content
            // 保存新令牌（同步写，Authenticator 线程）
            runBlockingSave(token, newRefresh)
            token
        }
    } catch (e: Exception) {
        null
    }

    private fun runBlockingSave(token: String, refresh: String?) {
        kotlinx.coroutines.runBlocking { tokenProvider.saveTokens(token, refresh) }
    }

    private fun retry(response: Response, token: String): Request =
        response.request.newBuilder()
            .header("Authorization", "Bearer $token")
            .header("X-Retry-Refresh", "1")
            .build()
}
