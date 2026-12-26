package com.edushare.core.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局关注状态变更总线：首页/发现页关注成功后广播，详情页等页面同步刷新关注按钮。
 * 进程级单例（同 DiscoverTabState 模式），既支持 Hilt 注入，也支持在 Composable 层直接调用。
 */
@Singleton
class FollowChangeBus @Inject constructor() {
    private val _events = MutableSharedFlow<Pair<Long, Boolean>>(extraBufferCapacity = 8)
    val events: SharedFlow<Pair<Long, Boolean>> = _events.asSharedFlow()

    fun emit(targetUserId: Long, following: Boolean) {
        _events.tryEmit(targetUserId to following)
    }

    companion object {
        @Volatile
        private var instanceRef: FollowChangeBus? = null

        fun getInstance(): FollowChangeBus = instanceRef ?: synchronized(this) {
            instanceRef ?: FollowChangeBus().also { instanceRef = it }
        }
    }

    init {
        instanceRef = this
    }
}
