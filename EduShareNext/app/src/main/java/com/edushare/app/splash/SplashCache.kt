package com.edushare.app.splash

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.splashDataStore by preferencesDataStore(name = "edushare_splash")

/** 开屏图本地缓存：URL 存 DataStore，图片本体交给 Coil 磁盘缓存，闲置时预取。 */
class SplashCache(private val context: Context) {
    private val urlKey = stringPreferencesKey("splash_image_url")

    val cachedUrl: Flow<String?> = context.splashDataStore.data.map { it[urlKey] }

    suspend fun saveUrl(url: String?) {
        context.splashDataStore.edit { prefs ->
            if (url.isNullOrBlank()) prefs.remove(urlKey) else prefs[urlKey] = url
        }
    }

    /** 预热图片到 Coil 内存+磁盘缓存，启动开屏时即可秒开。 */
    suspend fun prefetch(url: String) {
        context.imageLoader.execute(ImageRequest.Builder(context).data(url).build())
    }
}
