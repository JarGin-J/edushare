package com.edushare.app.splash

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.network.EduShareApi
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 启动页数据：优先用本地缓存 URL 立即显示，同时后台拉取最新配置并预缓存图片。 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val api: EduShareApi
) : ViewModel() {

    private val cache = SplashCache(context)

    val cachedUrl: StateFlow<String?> = cache.cachedUrl
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        refresh()
    }

    /** 拉取服务端开屏图配置：启用则保存 URL 并预热图片；停用则清缓存。 */
    fun refresh() {
        viewModelScope.launch {
            try {
                val resp = api.splashConfig()
                if (resp.isSuccess) {
                    val splash = resp.data
                    val url = splash?.imageUrl
                    if (splash != null && splash.enabled && !url.isNullOrBlank()) {
                        cache.saveUrl(url)
                        cache.prefetch(url!!)
                    } else {
                        cache.saveUrl(null)
                    }
                }
            } catch (t: Throwable) {
                // 网络失败：保留上次缓存，不影响启动
            }
        }
    }
}
