package com.edushare.app.notification

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.edushare.core.common.BadgeSyncBus
import com.edushare.core.common.NotificationPushBus
import com.edushare.domain.repository.NotificationRepository
import com.edushare.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 系统桌面（Home 页）应用图标角标同步。
 *
 * 使用 Android 官方 ShortcutManagerCompat.setDynamicShortcuts 设置动态快捷方式数量，
 * 支持三星、小米、华为、OPPO、vivo 等主流厂商桌面；原生 AOSP Launcher 不显示角标，
 * 属系统限制无法绕过。角标数与首页铃铛、消息中心共用服务端未读数。
 */
@Singleton
class LauncherBadgeSync @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val pushBus: NotificationPushBus,
    private val badgeSyncBus: BadgeSyncBus
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun install(app: Application) {
        scope.launch {
            notificationRepository.unreadCount().onSuccess { setBadge(app, it) }
        }
        scope.launch {
            badgeSyncBus.counts.collect { setBadge(app, it) }
        }
        scope.launch {
            pushBus.events.collect {
                notificationRepository.unreadCount().onSuccess { count -> setBadge(app, count) }
            }
        }
    }

    companion object {
        private const val SHORTCUT_ID = "edushare_unread_badge"

        fun setBadge(context: Context, count: Long) {
            try {
                val shortcuts = if (count > 0) {
                    val intent = Intent(context, MainActivity::class.java).apply {
                        action = NotificationPresenter.ACTION_OPEN_NOTIFICATIONS
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
                        .setShortLabel("智学汇")
                        .setLongLabel("智学汇 · $count 条未读消息")
                        .setIcon(IconCompat.createWithResource(context, com.edushare.app.R.mipmap.ic_launcher))
                        .setIntent(intent)
                        .build()
                    listOf(shortcut)
                } else {
                    emptyList()
                }
                ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
            } catch (e: Exception) {
                // 不支持角标的桌面或权限受限时静默降级，不影响业务
            }
        }
    }
}
