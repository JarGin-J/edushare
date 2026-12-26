package com.edushare.core.network

import kotlinx.serialization.Serializable

/** 广告投放 DTO（C 端 /api/v1/advertisements 返回结构，放 core:network 避免下层依赖 data:remote）。 */
@Serializable
data class AdvertisementDto(
    val id: Long = 0L,
    val slot: String = "RECOMMEND",
    val scope: String = "BOTH",
    val title: String = "",
    val coverUrl: String? = null,
    val merchantName: String? = null,
    val merchantAvatarUrl: String? = null,
    val displayText: String? = null,
    val targetUrl: String = "",
    val frequency: Int = 20
)
