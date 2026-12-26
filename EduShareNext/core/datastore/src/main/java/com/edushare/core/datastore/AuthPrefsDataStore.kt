package com.edushare.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.authPrefsDataStore by preferencesDataStore(name = "edushare_auth_prefs")

/** 登录页「记住账号」本地持久化：仅保存用户名与勾选状态，绝不保存密码。 */
@Singleton
class AuthPrefsDataStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val rememberKey = booleanPreferencesKey("remember_account")
    private val accountKey = stringPreferencesKey("last_account")

    val rememberAccount: Flow<Boolean> = context.authPrefsDataStore.data.map { it[rememberKey] == true }
    val savedAccount: Flow<String> = context.authPrefsDataStore.data.map { it[accountKey].orEmpty() }

    suspend fun remember(username: String) {
        context.authPrefsDataStore.edit {
            it[rememberKey] = true
            it[accountKey] = username
        }
    }

    suspend fun forget() {
        context.authPrefsDataStore.edit {
            it[rememberKey] = false
            it.remove(accountKey)
        }
    }

    suspend fun rememberedUsername(): String =
        if (rememberAccount.first()) savedAccount.first() else ""
}
