package com.edushare.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.AppException
import com.edushare.domain.model.User
import com.edushare.domain.usecase.LoginUseCase
import com.edushare.domain.usecase.LogoutUseCase
import com.edushare.core.datastore.AuthPrefsDataStore
import com.edushare.domain.usecase.RegisterUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 登录/注册页状态与业务逻辑：仅通过 UseCase 访问数据层。 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val registerUseCase: RegisterUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val authPrefsDataStore: AuthPrefsDataStore
) : ViewModel() {

    data class AuthUiState(
        val loading: Boolean = false,
        val user: User? = null,
        val registered: Boolean = false,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val rememberedAccount: Flow<String> = authPrefsDataStore.savedAccount
    val rememberEnabled: Flow<Boolean> = authPrefsDataStore.rememberAccount

    fun rememberAccount(username: String, remember: Boolean) {
        viewModelScope.launch {
            if (remember) authPrefsDataStore.remember(username.trim()) else authPrefsDataStore.forget()
        }
    }

    fun login(username: String, password: String) {
        val u = username.trim()
        if (u.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState(error = "用户名和密码不能为空")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(loading = true)
            val result = loginUseCase(u, password)
            _uiState.value = result.fold(
                onSuccess = {
                    com.edushare.core.common.KickoutBus.lastMessage = null
                    AuthUiState(user = it)
                },
                onFailure = { AuthUiState(error = readableError(it)) }
            )
        }
    }

    fun register(username: String, password: String, nickname: String?) {
        val u = username.trim()
        if (u.isBlank() || password.isBlank()) {
            _uiState.value = AuthUiState(error = "用户名和密码不能为空")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(loading = true)
            val result = registerUseCase(u, password, nickname?.trim().takeUnless { it.isNullOrBlank() })
            val registered = result.getOrNull()
            if (registered == null) {
                _uiState.value = AuthUiState(error = readableError(result.exceptionOrNull()!!))
                return@launch
            }
            // 注册成功后自动登录，用户无需手动切回登录页
            val loginResult = loginUseCase(u, password)
            _uiState.value = loginResult.fold(
                onSuccess = {
                    com.edushare.core.common.KickoutBus.lastMessage = null
                    AuthUiState(user = it)
                },
                onFailure = {
                    AuthUiState(registered = true, error = "注册成功，自动登录失败，请手动登录")
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch { logoutUseCase() }
        _uiState.value = AuthUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private fun readableError(t: Throwable): String = when (t) {
        is AppException -> t.message ?: "请求失败（code=${t.code}）"
        else -> t.message ?: "网络异常，请检查连接后重试"
    }
}
