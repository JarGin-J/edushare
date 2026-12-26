package com.edushare.app.notification

import android.app.Service
import android.content.Intent
import androidx.core.app.ServiceCompat
import android.os.Build
import android.os.IBinder
import android.content.pm.ServiceInfo
import com.edushare.core.common.NotificationPushBus
import com.edushare.core.network.NotificationStreamClient
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 后台常驻服务：登录后由 MainActivity 通过 startService 启动，负责维持 SSE 长连接并把收到的
 * 站内消息投递到系统通知栏。
 *
 * 声明为 dataSync 前台服务（IMPORTANCE_MIN 常驻通知）：Android 8+ 后台普通 Service 会被冻结，
 * 导致 SSE 断开、消息送达延迟或不弹；通过 ServiceCompat.startForeground 立即前台化避免超时闪退。
 */
@AndroidEntryPoint
class NotificationPushService : Service() {

    @Inject lateinit var notificationStreamClient: NotificationStreamClient
    @Inject lateinit var notificationPushBus: NotificationPushBus

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collectJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        NotificationPresenter.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android 8+ 必须调用 startForeground，否则后台几分钟内被系统冻结/杀掉，SSE 断开后收不到消息；
        // 使用 dataSync 类型 + IMPORTANCE_MIN 常驻通知，避免触发 ForegroundServiceDidNotStartInTimeException。
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(
            this, NotificationPresenter.FOREGROUND_NOTIFICATION_ID,
            NotificationPresenter.buildForegroundNotification(this), type
        )
        // 建立（或复用）SSE 长连接
        notificationStreamClient.start()
        // 订阅推送 → 系统通知栏
        collectJob?.cancel()
        collectJob = scope.launch {
            notificationPushBus.events.collect { push ->
                // KICK_OUT 必须走全局只能点确定的弹窗，不弹系统通知栏。
                if (push.isKickout) return@collect
                // App 在前台时走 MainActivity 的横幅，不显示系统通知栏；后台才弹系统通知栏。
                if (!AppForegroundTracker.isForeground) {
                    NotificationPresenter.showMessageNotification(this@NotificationPushService, push)
                }
            }
        }
        // 停止由 MainActivity 在退出登录时显式调用
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        collectJob?.cancel()
        notificationStreamClient.stop()
        super.onDestroy()
    }
}
