package com.edushare.app.notification

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * 追踪 App 是否处于前台：通过 ActivityLifecycleCallbacks 统计处于 resumed 状态的 Activity 数量。
 * 前台服务据此决定"前台用 Snackbar、后台用系统通知栏"，避免同一条消息重复提醒。
 */
object AppForegroundTracker {
    @Volatile
    var isForeground: Boolean = false
        private set

    private var resumedCount = 0

    /** 在 Application.onCreate 中注册一次。 */
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                resumedCount++
                isForeground = true
            }
            override fun onActivityPaused(activity: Activity) {
                resumedCount = (resumedCount - 1).coerceAtLeast(0)
                if (resumedCount == 0) isForeground = false
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
