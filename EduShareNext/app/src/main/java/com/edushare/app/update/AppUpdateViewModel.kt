package com.edushare.app.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.app.BuildConfig
import com.edushare.core.network.AppReleaseInfo
import com.edushare.core.network.EduShareApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * App 全局版本更新检查。
 * 进入 App 自动检查一次；设置与账号页可手动触发。仅当服务端当前发布版本的 versionCode 大于本机
 * BuildConfig.VERSION_CODE 时提示升级。
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val api: EduShareApi
) : ViewModel() {

    data class UiState(
        val checking: Boolean = false,
        val available: AppReleaseInfo? = null,
        val hint: String? = null
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var autoChecked = false

    /** App 启动后自动检查一次（全局更新提醒） */
    fun checkAutomatically() {
        if (autoChecked) return
        autoChecked = true
        check(manual = false)
    }

    /** 设置与账号页手动点击「版本更新」 */
    fun checkManually() = check(manual = true)

    fun dismiss() {
        // 强制更新不允许关闭
        val current = _state.value.available
        if (current != null && current.forceUpdate) return
        _state.value = _state.value.copy(available = null)
    }

    fun clearHint() { _state.value = _state.value.copy(hint = null) }

    private fun check(manual: Boolean) {
        viewModelScope.launch {
            if (_state.value.checking) return@launch
            _state.value = _state.value.copy(checking = true)
            try {
                val resp = api.appReleaseLatest()
                val latest = resp.data
                if (resp.isSuccess && latest != null && latest.versionCode > BuildConfig.VERSION_CODE) {
                    _state.value = _state.value.copy(checking = false, available = latest)
                } else if (manual) {
                    val hint = if (resp.isSuccess) {
                        "当前已是最新版本（v" + BuildConfig.VERSION_NAME + "）"
                    } else {
                        "检查更新失败：" + resp.message
                    }
                    _state.value = _state.value.copy(checking = false, hint = hint)
                } else {
                    _state.value = _state.value.copy(checking = false)
                }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    checking = false,
                    hint = if (manual) "检查更新失败，请检查网络后重试" else null
                )
            }
        }
    }
}
