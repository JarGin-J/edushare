package com.edushare.core.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局站内消息推送总线：SSE 客户端收到消息后 emit，
 * 首页（未读 Badge）与 Activity（Snackbar 提醒）各自 collect。
 */
@Singleton
class NotificationPushBus @Inject constructor() {
    private val _events = MutableSharedFlow<PushNotification>(extraBufferCapacity = 16)
    val events: SharedFlow<PushNotification> = _events.asSharedFlow()

    fun emit(notification: PushNotification) {
        _events.tryEmit(notification)
    }
}
