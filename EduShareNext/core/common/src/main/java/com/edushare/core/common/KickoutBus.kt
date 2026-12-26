package com.edushare.core.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 全局挤下线信号：SSE KICK_OUT 或任何 HTTP 401/code 1003 均触发，用于弹窗后强制回登录页。 */
@Singleton
class KickoutBus @Inject constructor() {
    data class KickoutEvent(val message: String)

    private val _events = MutableSharedFlow<KickoutEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<KickoutEvent> = _events.asSharedFlow()

    fun emit(message: String) {
        lastMessage = message
        _events.tryEmit(KickoutEvent(message))
    }

    fun clearLastMessage() { lastMessage = null }

    companion object {
        /** 挤下线提示文案，供登录页展示（点击确定退出后仍保留到下次登录） */
        @Volatile var lastMessage: String? = null
    }
}
