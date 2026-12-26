package com.edushare.app.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.common.ErrorMessages
import com.edushare.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 修改密码页状态 */
data class ChangePasswordState(
    val oldPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val loading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val success: Boolean = false
)

@HiltViewModel
class ChangePasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _state = MutableStateFlow(ChangePasswordState())
    val state: StateFlow<ChangePasswordState> = _state.asStateFlow()

    fun setOld(v: String) { _state.value = _state.value.copy(oldPassword = v, error = null) }
    fun setNew(v: String) { _state.value = _state.value.copy(newPassword = v, error = null) }
    fun setConfirm(v: String) { _state.value = _state.value.copy(confirmPassword = v, error = null) }

    fun submit() {
        val s = _state.value
        if (s.oldPassword.isBlank()) { _state.value = s.copy(error = "请输入原密码"); return }
        if (s.newPassword.length < 6) { _state.value = s.copy(error = "新密码至少 6 位"); return }
        if (s.newPassword != s.confirmPassword) { _state.value = s.copy(error = "两次输入的新密码不一致"); return }
        _state.value = s.copy(loading = true, error = null, message = null)
        viewModelScope.launch {
            authRepository.changePassword(s.oldPassword, s.newPassword)
                .onSuccess {
                    _state.value = _state.value.copy(
                        loading = false, success = true, message = "密码修改成功，请用新密码登录"
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        loading = false, error = ErrorMessages.userMessage(e, "修改密码失败")
                    )
                }
        }
    }
}

/** 设置与账号 → 修改密码：原密码 + 新密码 + 确认。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    onBack: () -> Unit,
    viewModel: ChangePasswordViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("修改密码") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = state.oldPassword,
                onValueChange = viewModel::setOld,
                label = { Text("原密码") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !state.success,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.newPassword,
                onValueChange = viewModel::setNew,
                label = { Text("新密码（至少 6 位）") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !state.success,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.confirmPassword,
                onValueChange = viewModel::setConfirm,
                label = { Text("确认新密码") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !state.success,
                modifier = Modifier.fillMaxWidth()
            )
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            state.message?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
            if (!state.success) {
                Button(
                    onClick = { viewModel.submit() },
                    enabled = !state.loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("确认修改")
                    }
                }
            } else {
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("返回") }
            }
        }
    }
}
