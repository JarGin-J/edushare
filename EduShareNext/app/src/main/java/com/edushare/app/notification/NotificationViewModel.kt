package com.edushare.app.notification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.BadgeSyncBus
import com.edushare.domain.model.AppNotification
import com.edushare.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationState(
    val loading: Boolean = true,
    val items: List<AppNotification> = emptyList(),
    val message: String? = null
)

/** 站内消息中心：插眼笔记有新评论的未读提醒。 */
@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val badgeSyncBus: BadgeSyncBus
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationState())
    val state: StateFlow<NotificationState> = _state.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true)
            notificationRepository.listNotifications(100)
                .onSuccess {
                    _state.value = _state.value.copy(loading = false, items = it)
                    badgeSyncBus.emit(it.count { !it.read }.toLong())
                }
                .onFailure { _state.value = _state.value.copy(loading = false, message = com.edushare.core.common.ErrorMessages.userMessage(it, "加载消息失败")) }
        }
    }

    /** 点击消息：标为已读并更新本地列表 */
    fun markRead(id: Long) {
        viewModelScope.launch {
            notificationRepository.markRead(id)
                .onSuccess {
                    _state.value = _state.value.copy(
                        items = _state.value.items.map { if (it.id == id) it.copy(read = true) else it }
                    )
                    notificationRepository.unreadCount().onSuccess { badgeSyncBus.emit(it) }
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "操作失败")) }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            notificationRepository.markAllRead()
                .onSuccess {
                    _state.value = _state.value.copy(items = _state.value.items.map { it.copy(read = true) })
                    notificationRepository.unreadCount().onSuccess { badgeSyncBus.emit(it) }
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "操作失败")) }
        }
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }
}
