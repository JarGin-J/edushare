package com.edushare.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.edushare.app.MainActivity
import com.edushare.app.R
import com.edushare.core.common.PushNotification

/**
 * 系统通知栏封装：创建渠道 + 显示站内消息通知 + 构建前台服务常驻通知。
 * 放在 app 层（依赖 R.drawable 与 MainActivity），core 层保持纯净。
 */
object NotificationPresenter {
    const val CHANNEL_MESSAGES = "edushare_messages"
    const val CHANNEL_FOREGROUND = "edushare_push_service"
    const val ACTION_OPEN_NOTIFICATIONS = "com.edushare.app.OPEN_NOTIFICATIONS"
    const val FOREGROUND_NOTIFICATION_ID = 1001

    private var messageNotificationId = 2000
    @Volatile private var lastMessageNotificationId: Int? = null

    /** 前台横幅接管时取消服务刚发的系统通知，避免重复提醒。 */
    fun cancelLastMessageNotification(context: Context) {
        val id = lastMessageNotificationId ?: return
        lastMessageNotificationId = null
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(id) }
    }

    /** 创建通知渠道（Android 8+ 必须）。幂等，重复调用无副作用。 */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            // 渠道已存在则不重复删除重建：删除再重建会导致前台服务的常驻通知瞬间失效，
            // 从而触发 ForegroundServiceDidNotStartInTimeException 闪退。
            val existing = manager.getNotificationChannel(CHANNEL_MESSAGES)
            if (existing != null) {
                // 已创建的渠道若曾被改为低重要性，升级为高重要性以恢复顶部横幅（不删重建，避免前台服务通知失效）
                if (existing.importance < NotificationManager.IMPORTANCE_HIGH) {
                    existing.importance = NotificationManager.IMPORTANCE_HIGH
                    existing.enableVibration(true)
                    existing.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
            }
            val messageChannel = NotificationChannel(
                CHANNEL_MESSAGES, "站内消息", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "系统消息、插眼笔记新评论与关注用户发布提醒"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
                setSound(
                    android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            if (existing == null) {
                manager.createNotificationChannel(messageChannel)
            } else {
                manager.createNotificationChannel(existing)
            }
            if (manager.getNotificationChannel(CHANNEL_FOREGROUND) == null) {
                val foregroundChannel = NotificationChannel(
                    CHANNEL_FOREGROUND, "消息推送服务", NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "消息推送服务运行中（系统最低优先级，不打扰）"
                }
                manager.createNotificationChannel(foregroundChannel)
            }
        }
    }

    /** 前台服务常驻通知（低优先级、不可滑动消失）。 */
    fun buildForegroundNotification(context: Context): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent, pendingIntentFlags()
        )
        return NotificationCompat.Builder(context, CHANNEL_FOREGROUND)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF244F.toInt())
            .setContentTitle("智学汇")
            .setContentText("消息服务运行中")
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    /** 显示一条站内消息通知，点击跳转到消息中心。KICK_OUT 不走系统通知栏，由全局确认弹窗展示。 */
    fun showMessageNotification(context: Context, push: PushNotification) {
        if (push.isKickout) return
        val title = when (push.type) {
            "PUBLISH" -> "${push.actorName ?: "同学"}发布了新笔记"
            "AUDIT" -> "审核结果通知"
            "KICK_OUT" -> "账号已在其他设备登录"
            "SYSTEM" -> "系统消息"
            else -> "${push.actorName ?: "同学"}评论了你的笔记"
        }
        val text = when (push.type) {
            "PUBLISH" -> push.noteTitle ?: ""
            "SYSTEM" -> push.commentContent ?: ""
            else -> push.commentContent ?: ""
        }
        val id = messageNotificationId++
        lastMessageNotificationId = id
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_NOTIFICATIONS
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(context, id, intent, pendingIntentFlags())
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF244F.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setFullScreenIntent(pendingIntent, true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    private fun pendingIntentFlags(): Int =
        PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
}
