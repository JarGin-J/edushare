package com.edushare.core.common

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 笔记附件编解码：把附件 JSON 以 HTML 注释块编码进正文，避免 MarkdownText 渲染网络图片导致闪退。
 * 格式：正文文本 + \n<!--EDS_ATTACH:base64(json)-->\n
 * 老笔记没有该标记时解析为空，完全兼容。
 */
object AttachmentCodec {

    private const val PREFIX = "<!--EDS_ATTACH:"
    private const val SUFFIX = "-->"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    // 老笔记正文里残留的图片/附件 Markdown 语法：MarkdownText 渲染网络大图会 OOM 闪退，
    // 这里在展示前统一剥离（图片/文件已由独立附件列表展示，不依赖正文渲染）。
    private val imageMarkdown = Regex("!\\[[^\\]]*\\]\\([^)]*\\)")
    private val attachTag = Regex("<!--EDS_ATTACH:[^>]*-->")

    /** 清洗正文：移除图片语法、残留附件标记与误粘贴的构建日志 */
    private fun sanitize(text: String): String =
        stripBuildNoise(imageMarkdown.replace(attachTag.replace(text, ""), "")).trim()

    // 误粘贴进正文的构建日志行（Gradle/编译输出），列表与详情展示前剔除
    private val buildNoiseLines = listOf(
        Regex("^\\s*Executing tasks:.*$"),
        Regex("^\\s*>\\s*Task\\s+:.*$"),
        Regex("^\\s*(Starting|Welcome to) Gradle Daemon.*$"),
        Regex("^\\s*BUILD (SUCCESSFUL|FAILED).*$"),
        Regex("^\\s*[we]:\\s*file:///.*$"),
        Regex("^\\s*-{3,}\\s*$"),
        Regex("^\\s*actionable tasks:.*$"),
        Regex("^\\s*\\d+\\s+actionable tasks.*$")
    )

    /** 剔除构建日志噪声行，并压缩多余空白 */
    private fun stripBuildNoise(text: String): String {
        val kept = text.lineSequence()
            .filterNot { line -> buildNoiseLines.any { it.matches(line) } }
            .joinToString("\n")
        return kept.replace(Regex("[ \\t]{2,}"), " ").trim()
    }

    /**
     * 列表卡片预览文本：解码 → 剔除附件标记与构建日志 → 折叠空白 → 截断。
     * 保证 `<!--EDS_ATTACH:...` 等内部标记绝不裸露给用户。
     */
    fun preview(stored: String?, maxLen: Int = 100): String {
        val (text, _) = decode(stored)
        val flat = stripBuildNoise(text).replace(Regex("\\s+"), " ").trim()
        return if (flat.length <= maxLen) flat else flat.take(maxLen).trimEnd() + "…"
    }

    /**
     * 列表卡片封面：取该笔记第一张真实图片附件的 URL（无图片返回 null）。
     * 只读取真实存在的附件数据，不伪造封面；新老笔记都覆盖（decode 已兼容老笔记 ![](url)）。
     */
    fun firstImageUrl(stored: String?): String? =
        decode(stored).second.firstOrNull { it.isImage }?.url?.takeIf { it.isNotBlank() }

    /**
     * 兼容老笔记：从正文残留的 ![](url) 中提取图片作为附件，
     * 这样旧数据既能防闪退、又能继续看到图片（与新版附件列表统一展示）。
     */
    private fun extractLegacyAttachments(text: String): List<AttachmentData> {
        val result = mutableListOf<AttachmentData>()
        val regex = Regex("!\\[([^\\]]*)\\]\\(([^)]*)\\)")
        regex.findAll(text).forEach { m ->
            val name = m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "图片"
            val url = m.groupValues.getOrNull(2).orEmpty()
            if (url.isNotBlank()) {
                result.add(AttachmentData(url = url, name = name, isImage = true))
            }
        }
        return result
    }

    /** 把正文与附件列表编码为存储字符串 */
    fun encode(text: String, attachments: List<AttachmentData>): String {
        if (attachments.isEmpty()) return text
        val payload = json.encodeToString(attachments.map {
            AttachmentData(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
        })
        val token = java.util.Base64.getEncoder().encodeToString(payload.toByteArray(Charsets.UTF_8))
        return text.trimEnd() + "\n\n$PREFIX$token$SUFFIX"
    }

    /** 从存储字符串解码出 (纯正文, 附件列表) */
    fun decode(stored: String?): Pair<String, List<AttachmentData>> {
        if (stored.isNullOrBlank()) return "" to emptyList()
        val start = stored.lastIndexOf(PREFIX)
        if (start < 0) return sanitize(stored) to extractLegacyAttachments(stored)
        val end = stored.indexOf(SUFFIX, start + PREFIX.length)
        if (end < 0) return sanitize(stored) to extractLegacyAttachments(stored)
        val token = stored.substring(start + PREFIX.length, end)
        val text = stored.substring(0, start).trimEnd()
        return try {
            val bytes = java.util.Base64.getDecoder().decode(token)
            val list = json.decodeFromString<List<AttachmentData>>(String(bytes, Charsets.UTF_8)).toMutableList()
            // 正文里可能还残留旧版图片语法，一并提取，避免遗漏导致闪退
            list.addAll(extractLegacyAttachments(text))
            sanitize(text) to list
        } catch (e: Exception) {
            sanitize(stored) to extractLegacyAttachments(stored)
        }
    }

    /** 轻量 data class（放 core:common，避免依赖 domain:model） */
    @Serializable
    data class AttachmentData(
        val url: String,
        val name: String,
        val objectKey: String = "",
        val isImage: Boolean = false,
        val contentType: String? = null,
        val fileSize: Long = 0
    )
}
