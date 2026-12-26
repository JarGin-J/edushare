package com.edushare.feature.note

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 笔记草稿（本地持久化，不上传后端）。
 * 用于「写笔记」页的草稿状态管理与自动保存：退出后重新进入可恢复。
 * 仅保存新建笔记（noteId=0）的草稿；已有笔记的编辑直接走后端保存。
 */
@Serializable
data class NoteDraft(
    val offeringId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val share: Boolean = false,
    /** 话题/标签列表 */
    val topics: List<String> = emptyList(),
    /** 附件列表（与 AttachmentCodec 的 AttachmentData 结构一致） */
    val attachments: List<DraftAttachment> = emptyList(),
    val savedAt: Long = 0L
)

@Serializable
data class DraftAttachment(
    val url: String,
    val name: String,
    val objectKey: String = "",
    val isImage: Boolean = false,
    val contentType: String? = null,
    val fileSize: Long = 0
)

@Singleton
class NoteDraftStore @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences("note_draft", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** 读取草稿；无草稿或解析失败返回 null */
    fun load(): NoteDraft? {
        val raw = prefs.getString(KEY_DRAFT, null) ?: return null
        return try {
            json.decodeFromString<NoteDraft>(raw)
        } catch (e: Exception) {
            null
        }
    }

    /** 写入草稿（空内容不写入，避免覆盖有意义草稿） */
    fun save(draft: NoteDraft) {
        if (draft.title.isBlank() && draft.content.isBlank() && draft.attachments.isEmpty()) return
        try {
            prefs.edit().putString(KEY_DRAFT, json.encodeToString(draft.copy(savedAt = System.currentTimeMillis()))).apply()
        } catch (e: Exception) {
            // 草稿写入失败不影响主流程
        }
    }

    /** 清除草稿（保存成功或用户主动放弃后调用） */
    fun clear() {
        prefs.edit().remove(KEY_DRAFT).apply()
    }

    fun exists(): Boolean = prefs.contains(KEY_DRAFT)

    private companion object {
        const val KEY_DRAFT = "draft_json"
    }
}
