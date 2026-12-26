package com.edushare.core.network

import kotlinx.serialization.Serializable

/** App 最新版本信息（GET app-release/latest，用于全局更新提醒与设置页手动检查更新） */
@Serializable
data class AppReleaseInfo(
    val appName: String? = null,
    val versionCode: Int = 0,
    val versionName: String = "",
    val releaseNotes: String? = null,
    val downloadUrl: String? = null,
    val fileSize: Long? = null,
    val forceUpdate: Boolean = false,
    val publishedAt: String? = null
)
