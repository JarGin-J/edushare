package com.edushare.core.ui.lifecycle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * 页面重新可见（ON_RESUME）时执行 action。
 * 用于在从详情页/其它 Tab 返回时刷新数据，避免 ViewModel 复用旧状态导致列表过期。
 *
 * 用 remember 保存最新 action，避免 DisposableEffect 捕获到陈旧的 lambda（如 state.detail）。
 * Composable 首次进入也会走一次 ON_RESUME，因此 ViewModel 里可去掉重复的 init load（保留也无害，只是多刷一次）。
 */
@Composable
fun OnResume(action: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var latestAction by remember { mutableStateOf(action) }
    latestAction = action
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) latestAction()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
