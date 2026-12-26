package com.edushare.feature.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edushare.core.common.AttachmentCodec
import com.edushare.domain.model.NoteAttachment
import com.edushare.domain.repository.CourseRepository
import com.edushare.domain.repository.NoteRepository
import com.edushare.domain.repository.UploadRepository
import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Markdown 笔记编辑器状态 */
data class EditorState(
    val noteId: Long = 0L,
    val offeringId: Long = 0L,
    val courses: List<com.edushare.domain.model.Course> = emptyList(),
    val title: String = "",
    val content: String = "",                       // 纯正文（不含附件标记）
    val topics: List<String> = emptyList(),         // 话题/标签
    val attachments: List<NoteAttachment> = emptyList(),
    val preview: Boolean = false,
    val share: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val uploading: Boolean = false,
    /** 两步发布流程：1=选图页，2=文字编辑页 */
    val step: Int = 1,
    /** 选图页暂存的本地图片 URI（点下一步才批量上传） */
    val pickedUris: List<String> = emptyList(),
    /** 草稿自动保存时间戳（毫秒），null 表示当前无草稿 */
    val draftSavedAt: Long? = null,
    /** true=校园圈发帖模式（复用编辑器，标题+正文+图片发到校园圈） */
    val campusMode: Boolean = false,
    val message: String? = null
) {
    /** 是否已填写过内容（用于草稿提示与退出确认） */
    val hasContent: Boolean get() = title.isNotBlank() || content.isNotBlank() || topics.isNotEmpty() || attachments.isNotEmpty()
}

/**
 * Markdown 笔记编辑器：正文与附件分离，附件以独立列表管理，避免 MarkdownText 渲染网络图片闪退。
 * 新建笔记（noteId=0）支持本地草稿自动保存与恢复；已有笔记编辑直接走后端保存。
 */
@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val courseRepository: CourseRepository,
    private val uploadRepository: UploadRepository,
    private val draftStore: NoteDraftStore,
    private val campusRepository: com.edushare.domain.repository.CampusRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    /** 草稿防抖任务：内容变化后延迟写入，避免频繁 IO */
    private var draftJob: Job? = null

    fun init(noteId: Long) {
        _state.value = EditorState(noteId = noteId)
        viewModelScope.launch {
            courseRepository.allCourses()
                .onSuccess { list ->
                    val joined = list.filter { it.joined }
                    _state.value = _state.value.copy(courses = joined)
                    // 新建笔记且未选课程时，默认第一门已加入课程
                    if (noteId == 0L && _state.value.offeringId == 0L) {
                        joined.firstOrNull()?.id?.let { _state.value = _state.value.copy(offeringId = it) }
                    }
                }
                .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "加载课程失败")) }

            if (noteId > 0) {
                noteRepository.detail(noteId)
                    .onSuccess { note ->
                        // 解码正文与附件（老笔记无标记 → 附件为空）
                        val (text, atts) = AttachmentCodec.decode(note.content)
                        _state.value = _state.value.copy(
                            offeringId = note.offeringId ?: 0L,
                            title = note.title,
                            content = text,
                            topics = note.topics.map { it.removePrefix("#") },
                            attachments = atts.map {
                                NoteAttachment(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
                            },
                            share = note.visibility == "SHARED",
                            step = 2
                        )
                    }
                    .onFailure { _state.value = _state.value.copy(message = com.edushare.core.common.ErrorMessages.userMessage(it, "加载笔记失败")) }
            } else {
                // 新建笔记：恢复本地草稿（若有）
                restoreDraft()
            }
        }
    }

    /** 校园圈发帖模式初始化：不走课程/草稿逻辑，直接进文字编辑页；postId>0 时回填编辑 */
    fun initCampus(postId: Long = 0L) {
        if (postId <= 0L) {
            _state.value = EditorState(campusMode = true, step = 2)
            return
        }
        _state.value = EditorState(campusMode = true, step = 2, saving = true)
        viewModelScope.launch {
            campusRepository.getPost(postId)
                .onSuccess { post ->
                    _state.value = _state.value.copy(
                        saving = false,
                        noteId = postId,
                        title = post.title.orEmpty(),
                        content = post.content,
                        attachments = post.imageUrls.map { url ->
                            NoteAttachment(url, "帖子图片", "", true, "image/*", 0L)
                        }
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        saving = false,
                        message = com.edushare.core.common.ErrorMessages.userMessage(e, "加载帖子失败")
                    )
                }
        }
    }

    /** 校园圈发帖：标题单独传，图片 URL 从附件提取 */
    fun saveCampusPost() {
        val s = _state.value
        val body = s.content.trim()
        if (body.isBlank() && s.title.isBlank()) {
            _state.value = s.copy(message = "请输入内容"); return
        }
        val stored = AttachmentCodec.encode(s.content, s.attachments.map {
            AttachmentCodec.AttachmentData(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
        })
        val (_, atts) = AttachmentCodec.decode(stored)
        val imageUrls = atts.filter { it.isImage }.map { it.url }
        val postTitle = s.title.trim().ifBlank { null }
        // 后端 content 必填：正文为空时用标题充当（标题仍照常传给 title 字段）
        val postContent = body.ifBlank { postTitle ?: "" }
        val editingPostId = s.noteId  // 编辑模式下 noteId 存的是 campusPostId
        viewModelScope.launch {
            _state.value = _state.value.copy(saving = true, message = null)
            val result = if (editingPostId > 0L) {
                campusRepository.updatePost(editingPostId, postContent, imageUrls, "SCHOOL", postTitle)
            } else {
                campusRepository.createPost(postContent, imageUrls, "SCHOOL", postTitle)
            }
            result.onSuccess {
                _state.value = _state.value.copy(saving = false, saved = true, message = if (editingPostId > 0L) "修改成功" else "发布成功")
            }.onFailure {
                _state.value = _state.value.copy(
                    saving = false,
                    message = com.edushare.core.common.ErrorMessages.userMessage(it, if (editingPostId > 0L) "修改失败" else "发布失败")
                )
            }
        }
    }

    /** 恢复上次未保存的草稿 */
    private fun restoreDraft() {
        val draft = draftStore.load() ?: return
        if (draft.title.isBlank() && draft.content.isBlank() && draft.attachments.isEmpty()) return
        _state.value = _state.value.copy(
            offeringId = if (draft.offeringId != 0L) draft.offeringId else _state.value.offeringId,
            title = draft.title,
            content = draft.content,
            topics = draft.topics.map { it.removePrefix("#") },
            share = draft.share,
            attachments = draft.attachments.map {
                NoteAttachment(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
            },
            step = 2,
            draftSavedAt = draft.savedAt,
            message = "已恢复上次未保存的草稿"
        )
    }

    fun setOffering(id: Long) {
        _state.value = _state.value.copy(offeringId = id)
        scheduleDraftSave()
    }

    fun setTitle(value: String) {
        _state.value = _state.value.copy(title = value)
        scheduleDraftSave()
    }

    fun setContent(value: String) {
        _state.value = _state.value.copy(content = value)
        scheduleDraftSave()
    }

    fun setPreview(value: Boolean) { _state.value = _state.value.copy(preview = value) }

    fun setShare(value: Boolean) {
        _state.value = _state.value.copy(share = value)
        scheduleDraftSave()
    }

    // ---------------- 两步发布流程 ----------------

    /** 选图页：添加一张本地图片 URI（去重） */
    fun addPickedUri(uriString: String) {
        if (uriString.isBlank() || _state.value.pickedUris.contains(uriString)) return
        _state.value = _state.value.copy(pickedUris = _state.value.pickedUris + uriString)
    }

    /** 选图页：移除一张已选图片 */
    fun removePickedUri(index: Int) {
        _state.value = _state.value.copy(pickedUris = _state.value.pickedUris.filterIndexed { i, _ -> i != index })
    }

    /**
     * 从选图页进入文字编辑页：批量上传选中的图片，全部完成后进入 step=2。
     * 已上传的附件直接沿用，避免重复上传。
     */
    fun goToEdit() {
        val uris = _state.value.pickedUris
        if (uris.isEmpty()) {
            // 没有选图也允许进入编辑页（纯文字笔记）
            _state.value = _state.value.copy(step = 2)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(uploading = true, message = null)
            val uploaded = mutableListOf<NoteAttachment>()
            var failed = 0
            for (uri in uris) {
                uploadRepository.uploadAttachment(uri)
                    .onSuccess { file ->
                        val isImage = file.contentType?.startsWith("image/") == true
                            || file.objectKey.substringAfterLast('.', "").lowercase() in imageExt
                        val name = file.originalName ?: file.objectKey.substringAfterLast('/')
                        uploaded += NoteAttachment(file.url, name, file.objectKey, isImage, file.contentType, file.fileSize)
                    }
                    .onFailure { failed++ }
            }
            _state.value = _state.value.copy(
                uploading = false,
                attachments = _state.value.attachments + uploaded,
                step = 2,
                pickedUris = emptyList(),
                message = if (failed > 0) "已上传 ${uploaded.size} 张，$failed 张失败" else null
            )
            scheduleDraftSave()
        }
    }

    /** 编辑页返回选图页 */
    fun backToGallery() {
        _state.value = _state.value.copy(step = 1)
    }

    /** 切换话题（已选则移除，未选则添加），去重且最多 10 个 */
    fun toggleTopic(topic: String) {
        val t = topic.trim().removePrefix("#")
        if (t.isBlank()) return
        val current = _state.value.topics
        val next = if (current.contains(t)) {
            current.filterNot { it == t }
        } else {
            if (current.size >= 10) {
                _state.value = _state.value.copy(message = "最多添加 10 个话题")
                return
            }
            current + t
        }
        _state.value = _state.value.copy(topics = next)
        scheduleDraftSave()
    }

    /** 添加自定义话题（自由输入） */
    fun addCustomTopic(input: String) {
        val t = input.trim().removePrefix("#").replace("#", "")
        if (t.isBlank()) return
        if (_state.value.topics.contains(t)) {
            _state.value = _state.value.copy(message = "该话题已添加")
            return
        }
        toggleTopic(t)
    }

    fun clearMessage() { _state.value = _state.value.copy(message = null) }

    fun insertMarkdown(kind: MarkdownKind) {
        val snippet = when (kind) {
            MarkdownKind.HEADING -> "\n# 标题\n"
            MarkdownKind.BOLD -> "**加粗文字**"
            MarkdownKind.ITALIC -> "*斜体文字*"
            MarkdownKind.LIST -> "\n- 列表项\n- 列表项\n"
            MarkdownKind.ORDERED -> "\n1. 第一项\n2. 第二项\n"
            MarkdownKind.CODE -> "\n```kotlin\n// 代码\n```\n"
            MarkdownKind.QUOTE -> "\n> 引用内容\n"
            MarkdownKind.LINK -> "[链接文字](https://example.com)"
            MarkdownKind.TABLE -> "\n| 列1 | 列2 |\n| --- | --- |\n| 内容 | 内容 |\n"
        }
        _state.value = _state.value.copy(content = _state.value.content + snippet)
        scheduleDraftSave()
    }

    enum class MarkdownKind { HEADING, BOLD, ITALIC, LIST, ORDERED, CODE, QUOTE, LINK, TABLE }

    private val imageExt = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")

    /** 上传附件（图片/文件）到 COS note_file/，加入附件列表，不插入正文；校园圈仅允许图片。 */
    fun uploadAttachment(uriString: String) {
        viewModelScope.launch {
            if (_state.value.campusMode) {
                val uri = android.net.Uri.parse(uriString)
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                } ?: uri.lastPathSegment.orEmpty()
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext !in imageExt) {
                    _state.value = _state.value.copy(message = "校园圈仅支持上传图片")
                    return@launch
                }
            }
            _state.value = _state.value.copy(uploading = true, message = null)
            uploadRepository.uploadAttachment(uriString)
                .onSuccess { file ->
                    val isImage = file.contentType?.startsWith("image/") == true
                        || file.objectKey.substringAfterLast('.', "").lowercase() in imageExt
                    val name = file.originalName ?: file.objectKey.substringAfterLast('/')
                    val att = NoteAttachment(file.url, name, file.objectKey, isImage, file.contentType, file.fileSize)
                    _state.value = _state.value.copy(
                        uploading = false,
                        attachments = _state.value.attachments + att,
                        message = if (isImage) "图片已添加" else "附件已添加"
                    )
                    scheduleDraftSave()
                }
                .onFailure { _state.value = _state.value.copy(uploading = false, message = com.edushare.core.common.ErrorMessages.userMessage(it, "上传失败")) }
        }
    }

    /** 删除附件（图片/文件都可删；非图片附件不提供元数据编辑，只能删）。 */
    fun removeAttachment(index: Int) {
        _state.value = _state.value.copy(attachments = _state.value.attachments.filterIndexed { i, _ -> i != index })
        scheduleDraftSave()
    }

    /** 防抖写入草稿：内容变化 1.2 秒后落盘 */
    private fun scheduleDraftSave() {
        if (_state.value.noteId != 0L || _state.value.campusMode) return  // 已有笔记/校园圈不写本地草稿
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(1200)
            saveDraftNow()
        }
    }

    /** 立即写草稿（退出页面或保存前调用） */
    fun saveDraftNow() {
        val s = _state.value
        if (s.noteId != 0L || s.campusMode || !s.hasContent) return
        draftStore.save(
            NoteDraft(
                offeringId = s.offeringId,
                title = s.title,
                content = s.content,
                share = s.share,
                topics = s.topics,
                attachments = s.attachments.map {
                    DraftAttachment(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
                },
                savedAt = System.currentTimeMillis()
            )
        )
        _state.value = _state.value.copy(draftSavedAt = System.currentTimeMillis())
    }

    /** 丢弃草稿（用户主动放弃编辑） */
    fun discardDraft() {
        draftJob?.cancel()
        draftStore.clear()
        _state.value = _state.value.copy(draftSavedAt = null)
    }

    fun save() {
        val s = _state.value
        if (s.title.isBlank()) { _state.value = s.copy(message = "请输入笔记标题"); return }
        // 归属判定：未选课程 → 其它笔记（OTHER）；选了课程 → 课程笔记（COURSE）。
        // OTHER 笔记同样可以公开分享（share=true 统一走审核入库），不再强制选择课程。
        val isOther = s.offeringId == 0L
        val scopeType = if (isOther) "OTHER" else "COURSE"
        val createOfferingId: Long? = if (isOther) null else s.offeringId
        // 把附件编码进正文末尾
        val stored = AttachmentCodec.encode(s.content, s.attachments.map {
            AttachmentCodec.AttachmentData(it.url, it.name, it.objectKey, it.isImage, it.contentType, it.fileSize)
        })
        viewModelScope.launch {
            _state.value = _state.value.copy(saving = true, message = null)
            // 话题以 # 前缀提交（自由输入时已去除 #，这里统一补齐）
            val topics = s.topics.map { if (it.startsWith("#")) it else "#$it" }
            val result = if (s.noteId == 0L) {
                noteRepository.create(createOfferingId, s.title, stored, s.share, topics, scopeType)
            } else {
                // 编辑时把分享开关传给后端：私密转公开进入审核，关闭则撤回私有
                noteRepository.update(s.noteId, s.title, stored, topics, share = s.share)
            }
            result.onSuccess {
                // 保存成功：清除本地草稿（仅新建笔记有草稿）
                draftJob?.cancel()
                draftStore.clear()
                _state.value = _state.value.copy(
                    saving = false, saved = true, draftSavedAt = null,
                    message = if (s.share) "已提交审核" else "保存成功"
                )
            }.onFailure {
                _state.value = _state.value.copy(saving = false, message = com.edushare.core.common.ErrorMessages.userMessage(it, "保存失败"))
            }
        }
    }
}
