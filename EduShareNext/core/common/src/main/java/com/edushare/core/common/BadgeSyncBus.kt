package com.edushare.core.common

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** 未读数同步总线：首页/消息中心更新未读数后通知桌面图标角标同步。 */
@Singleton
class BadgeSyncBus @Inject constructor() {
    private val _counts = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val counts: SharedFlow<Long> = _counts.asSharedFlow()

    fun emit(count: Long) {
        _counts.tryEmit(count)
    }
}
