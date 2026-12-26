package com.edushare.app

import coil.Coil
import coil.ImageLoader
import com.edushare.core.datastore.TokenDataStore
import com.edushare.core.network.AuthInterceptor
import com.edushare.core.network.EduShareApi
import com.edushare.core.network.ResignUrlInterceptor
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.hilt.android.HiltAndroidApp
import com.edushare.app.sync.SyncTrigger
import com.edushare.app.notification.AppForegroundTracker
import com.edushare.app.notification.NotificationPresenter
import com.edushare.app.notification.LauncherBadgeSync
import javax.inject.Inject
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * 继承 BaseApplication（内含 WorkManager Configuration.Provider 实现）：
 * 把接口实现放基类，让本 @HiltAndroidApp 类只继承不实现接口，规避 Hilt KSP
 * 对「@HiltAndroidApp 类实现接口」误判基类为 kotlin.Any 的历史 bug。
 *
 * 全局 ImageLoader：所有 Coil AsyncImage 共用一个 OkHttpClient，
 * 挂 AuthInterceptor（JWT）+ ResignUrlInterceptor（图片 403 自动换签）。
 * 换签请求走独立 api client，与图片加载 client 分离，不递归。
 */
@HiltAndroidApp
class EduShareApplication : BaseApplication() {

    @Inject
    lateinit var syncTrigger: SyncTrigger
    @Inject
    lateinit var splashPrefetchTrigger: com.edushare.app.splash.SplashPrefetchTrigger
    @Inject
    lateinit var launcherBadgeSync: LauncherBadgeSync

    override fun onCreate() {
        super.onCreate()
        Coil.setImageLoader(buildImageLoader())
        // 离线写队列：网络恢复时重放待同步任务
        syncTrigger.register()
        // 开屏图预缓存：联网且闲置时刷新，下次启动秒开
        splashPrefetchTrigger.register()
        // 系统通知栏：创建渠道 + 追踪前后台状态（前台 Snackbar / 后台通知栏去重）
        NotificationPresenter.ensureChannels(this)
        AppForegroundTracker.install(this)
        launcherBadgeSync.install(this)
    }

    private fun buildImageLoader(): ImageLoader {
        // TokenDataStore 直接读同一份 DataStore 文件，token 与 AppModule 实例一致。
        val tokenProvider = TokenDataStore(this)
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        // 换签专用 API client（带 JWT），与图片加载 client 分离，避免递归。
        val api = Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(AuthInterceptor(tokenProvider)).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(EduShareApi::class.java)

        val imageClient = OkHttpClient.Builder()
            // 与主 API client 对齐：复用连接、避免瀑布流图片反复握手
            .connectionPool(okhttp3.ConnectionPool(8, 5, java.util.concurrent.TimeUnit.MINUTES))
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(ResignUrlInterceptor(api))
            .build()
        return ImageLoader.Builder(this)
            .okHttpClient(imageClient)
            .build()
    }
}
