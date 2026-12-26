package com.edushare.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.edushare.core.network.TokenProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.tokenDataStore by preferencesDataStore(name = "edushare_token")

/**
 * 使用 DataStore 持久化 JWT，退出登录时清除（FR-003）。
 * 实现 TokenProvider 供网络拦截器使用；同步 getToken() 用 runBlocking 读取当前值。
 */
class TokenDataStore(private val context: Context) : TokenProvider {
    private val key = stringPreferencesKey("jwt_token")
    private val refreshKey = stringPreferencesKey("refresh_token")
    private val themeKey = stringPreferencesKey("theme_mode")

    val tokenFlow: Flow<String?> = context.tokenDataStore.data.map { it[key] }

    /** 显示模式：跟随系统/浅色/深色。退出登录不清空，作为设备偏好保留。 */
    val themeModeFlow: Flow<ThemeMode> = context.tokenDataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.AUTO.name) }
            .getOrDefault(ThemeMode.AUTO)
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.tokenDataStore.edit { it[themeKey] = mode.name }
    }

    override fun getToken(): String? = runBlocking { tokenFlow.first() }

    override fun getRefreshToken(): String? = runBlocking {
        context.tokenDataStore.data.map { it[refreshKey] }.first()
    }

    override suspend fun saveTokens(token: String, refreshToken: String?) {
        context.tokenDataStore.edit { prefs ->
            prefs[key] = token
            if (refreshToken != null) prefs[refreshKey] = refreshToken
        }
    }

    suspend fun save(token: String) {
        context.tokenDataStore.edit { it[key] = token }
    }

    override suspend fun clearTokens() = clear()

    suspend fun clear() {
        context.tokenDataStore.edit {
            it.remove(key)
            it.remove(refreshKey)
        }
    }
}
