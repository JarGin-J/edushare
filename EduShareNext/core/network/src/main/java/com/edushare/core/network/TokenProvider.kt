package com.edushare.core.network

/** Token 提供者，由 datastore 实现；网络层不直接依赖 DataStore。 */
interface TokenProvider {
    fun getToken(): String?
    /** 刷新令牌（可选；老版本无此字段时返回 null） */
    fun getRefreshToken(): String? = null
    /** 用新令牌更新本地凭证 */
    suspend fun saveTokens(token: String, refreshToken: String?) = Unit
    /** 被挤下线或登录失效时清空本地凭证 */
    suspend fun clearTokens() = Unit
}
