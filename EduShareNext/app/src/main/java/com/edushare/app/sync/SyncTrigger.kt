package com.edushare.app.sync

import android.content.Context
import androidx.work.Constraints
import dagger.hilt.android.qualifiers.ApplicationContext
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.NetworkType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 离线写队列触发器：网络恢复时调度 SyncWorker 重放 Room 中的待同步任务。
 * 在 Application.onCreate 注册网络回调，联网即触发（Worker 自带网络约束兜底）。
 */
@Singleton
class SyncTrigger @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val WORK_NAME = "edushare_pending_sync"
    }

    fun register() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        try {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    schedule()
                }
            })
        } catch (e: Exception) {
            // 注册失败不影响主功能
        }
        // 启动时也尝试一次（可能已有联网且队列有任务）
        schedule()
    }

    fun schedule() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
