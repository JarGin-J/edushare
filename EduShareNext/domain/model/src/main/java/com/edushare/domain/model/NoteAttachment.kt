package com.edushare.domain.model

import kotlinx.serialization.Serializable

/**
 * 笔记附件（图片/文件）。
 * 以 HTML 注释块编码进笔记正文，后端零改动、向后兼容；查看时解码出来分别渲染。
 */
@Serializable
data class NoteAttachment(
    val url: String,
    val name: String,
    val objectKey: String = "",
    val isImage: Boolean = false,
    val contentType: String? = null,
    val fileSize: Long = 0
)
