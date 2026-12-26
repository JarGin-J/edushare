package com.edushare.app.splash

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.edushare.core.network.EduShareApi
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** 闲置时预缓存开屏图：拉配置→保存 URL→预热图片到 Coil 缓存，下次启动秒开。 */
@HiltWorker
class SplashPrefetchWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val api: EduShareApi
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val resp = api.splashConfig()
            if (!resp.isSuccess) return Result.retry()
            val splash = resp.data
            val cache = SplashCache(applicationContext)
            val url = splash?.imageUrl
            if (splash != null && splash.enabled && !url.isNullOrBlank()) {
                cache.saveUrl(url)
                cache.prefetch(url!!)
            } else {
                cache.saveUrl(null)
            }
            Result.success()
        } catch (t: Throwable) {
            Result.retry()
        }
    }
}
