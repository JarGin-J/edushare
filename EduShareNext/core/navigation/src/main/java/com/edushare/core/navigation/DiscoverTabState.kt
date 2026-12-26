package com.edushare.core.navigation

/**
 * 发现页当前 Tab 的轻量全局状态。
 * 用途：MainActivity 底部「+」按钮需要知道发现页是否处于「校园圈」Tab，
 * 以决定是弹创作菜单还是直接进入校园圈发帖编辑器。
 * 离开发现页时由 DiscoverScreen 重置为 0。
 */
object DiscoverTabState {
    @Volatile
    var currentTab: Int = 0
}
