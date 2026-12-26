package com.edushare.core.common

import kotlinx.serialization.Serializable

/**
 * 服务端 SSE 推送的站内消息载荷，字段与后端 NotificationPushEvent 对齐。
 * 接收者 userId 由服务端连接表区分，不放在载荷中。
 */
@Serializable
data class PushNotification(
    val notificationId: Long = 0L,
    val noteId: Long? = null,
    val noteTitle: String? = null,
    val actorId: Long? = null,
    val actorName: String? = null,
    val commentContent: String? = null,
    val type: String = "COMMENT",
    val createdAt: String? = null,
    val accountName: String? = null,
    val loginIp: String? = null,
    val loginTime: String? = null,
    val kickReason: String? = null
) {
    /**
     * 挤下线消息判定：优先按 type=KICK_OUT；兼容旧版后端未设置类型时按文案识别，
     * 避免被普通通知渠道误渲染成「XX评论了你的笔记」。
     */
    val isKickout: Boolean
        get() = type == "KICK_OUT"
            || (commentContent?.contains("当前设备已下线") == true)
            || (kickReason?.contains("账号已在其他设备登录") == true)
}
