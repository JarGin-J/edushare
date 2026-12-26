package com.edushare.domain.model

/** 广告投放配置：由管理端发布，按频率插入发现页推荐/校园圈瀑布流 */
data class Advertisement(
    val id: Long,
    val slot: String,
    /** 显示范围：SCHOOL 本校 / ALL 全校园（全高校） */
    val scope: String = "ALL",
    val title: String,
    val coverUrl: String? = null,
    val merchantName: String = "广告",
    val merchantAvatarUrl: String? = null,
    val displayText: String? = null,
    val targetUrl: String,
    val frequency: Int = 20
)
