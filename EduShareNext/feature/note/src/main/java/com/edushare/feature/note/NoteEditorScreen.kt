package com.edushare.feature.note

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.rememberSinglePageFlingBehavior
import coil.compose.AsyncImage
import com.edushare.core.ui.theme.BrandPrimary
import dev.jeziellago.compose.markdowntext.MarkdownText

import com.edushare.domain.model.NoteAttachment

/**
 * 笔记编辑器：现代简约风格。
 * 大标题输入 + 课程选择芯片 + 富文本工具栏 + 附件区 + 分享开关，预览页小红书风格。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long = 0L,
    campusMode: Boolean = false,
    campusPostId: Long = 0L,
    onBack: () -> Unit,
    viewModel: NoteEditorViewModel = hiltViewModel()
) {
    LaunchedEffect(noteId, campusMode, campusPostId) {
        if (campusMode) viewModel.initCampus(campusPostId) else viewModel.init(noteId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // 图片入口：只选图片
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.uploadAttachment(it.toString()) }
    }
    // 附件入口：任意文件
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.uploadAttachment(it.toString()) }
    }
    // 返回时先落草稿，避免未保存内容丢失
    val backWithDraft: () -> Unit = {
        if (!campusMode) viewModel.saveDraftNow()
        onBack()
    }
    LaunchedEffect(state.saved) { if (state.saved) onBack() }
    // 提示消息几秒后自动消失
    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(2000)
            viewModel.clearMessage()
        }
    }

    // 第一步：自定义图库选图页
    if (state.step == 1) {
        GalleryPickerScreen(
            state = state,
            onAddUri = { viewModel.addPickedUri(it) },
            onRemoveUri = { viewModel.removePickedUri(it) },
            onNext = { viewModel.goToEdit() },
            onBack = backWithDraft
        )
        return@NoteEditorScreen
    }

    // 第二步：文字/话题/标签编辑页
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (campusMode) "发校园圈" else if (noteId == 0L) "写笔记" else "编辑笔记",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.draftSavedAt != null && noteId == 0L && !campusMode) {
                            Text(
                                "草稿已自动保存",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        // 新建笔记回到选图页；编辑已有笔记/校园圈直接退出
                        if (noteId == 0L && !campusMode) viewModel.backToGallery() else backWithDraft()
                    }) {
                        Icon(Icons.Default.ArrowBack, "返回")
                    }
                },
                actions = {
                    // 编辑/预览切换
                    SegmentedButton(
                        editing = !state.preview,
                        onEdit = { viewModel.setPreview(false) },
                        onPreview = { viewModel.setPreview(true) }
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { if (campusMode) viewModel.saveCampusPost() else viewModel.save() },
                        enabled = !state.saving && (if (campusMode) (state.content.isNotBlank() || state.title.isNotBlank()) else state.title.isNotBlank()),
                        modifier = Modifier.height(38.dp)
                    ) {
                        if (state.saving) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (campusMode) "发布" else "保存")
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = {
            if (state.message != null) {
                Snackbar(modifier = Modifier.padding(16.dp)) { Text(state.message.orEmpty()) }
            }
        }
    ) { padding ->
        if (state.preview) {
            NotePreview(state, onBack = { viewModel.setPreview(false) }, modifier = Modifier.padding(padding))
        } else {
            NoteEditorBody(state, viewModel, imagePicker, attachmentPicker, Modifier.padding(padding))
        }
    }
}

/** 编辑/预览分段控件 */
@Composable
private fun SegmentedButton(editing: Boolean, onEdit: () -> Unit, onPreview: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.height(36.dp)
    ) {
        Row(Modifier.padding(3.dp)) {
            Segment(selected = editing, label = "编辑", icon = Icons.Default.Edit, onClick = onEdit)
            Segment(selected = !editing, label = "预览", icon = Icons.Default.Visibility, onClick = onPreview)
        }
    }
}

@Composable
private fun Segment(selected: Boolean, label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(15.dp), tint = if (selected) BrandPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = if (selected) BrandPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 编辑主体 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorBody(
    state: EditorState,
    viewModel: NoteEditorViewModel,
    imagePicker: androidx.activity.result.ActivityResultLauncher<String>,
    attachmentPicker: androidx.activity.result.ActivityResultLauncher<String>,
    modifier: Modifier = Modifier
) {
    // 图片附件预览：纯 UI 局部状态，不触碰 ViewModel / 附件数据
    var previewImage by remember { mutableStateOf<String?>(null) }
    previewImage?.let { url ->
        Dialog(onDismissRequest = { previewImage = null }) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f))
                    .clickable { previewImage = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "图片预览",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            // 大标题输入（无边框）
            OutlinedTextField(
                value = state.title,
                onValueChange = { viewModel.setTitle(it) },
                placeholder = { Text("标题", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                textStyle = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )

            // 课程选择芯片（校园圈模式不显示）
            if (!state.campusMode) {
                Text("选择课程（公开笔记必选，私人笔记可不选）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // 不关联课程：私人笔记走 OTHER 归属
                    FilterChip(
                        selected = state.offeringId == 0L,
                        onClick = { viewModel.setOffering(0L) },
                        label = { Text("个人笔记", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandPrimary.copy(alpha = 0.12f),
                            selectedLabelColor = BrandPrimary
                        )
                    )
                    state.courses.forEach { course ->
                        FilterChip(
                            selected = state.offeringId == course.id,
                            onClick = { viewModel.setOffering(course.id) },
                            label = { Text(course.name, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = if (state.offeringId == course.id) {
                                { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandPrimary.copy(alpha = 0.12f),
                                selectedLabelColor = BrandPrimary,
                                selectedLeadingIconColor = BrandPrimary
                            )
                        )
                    }
                    if (state.courses.isEmpty()) {
                        Text("暂无已加入的课程", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(12.dp))

            // 正文输入（无边框，纯净写作区）
            OutlinedTextField(
                value = state.content,
                onValueChange = { viewModel.setContent(it) },
                placeholder = {
                    Column {
                        Text("开始记录你的想法…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(8.dp))
                        Text("支持 Markdown：# 标题、**粗体**、- 列表", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        Spacer(Modifier.height(2.dp))
                        Text("支持 Markdown · 可粘贴图片", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    }
                },
                textStyle = TextStyle(fontSize = 16.sp, lineHeight = 28.sp, color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                maxLines = 50
            )

            // 话题/标签区：预设推荐 + 自由输入
            TopicEditorSection(state = state, viewModel = viewModel)

            // 附件区
            AnimatedVisibility(visible = state.attachments.isNotEmpty()) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AttachFile, null, Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        Text("附件 (${state.attachments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    // 图片横滑
                    val images = state.attachments.mapIndexed { i, a -> i to a }.filter { it.second.isImage }
                    if (images.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            images.forEach { (idx, att) ->
                                Box(modifier = Modifier.size(88.dp)) {
                                    AsyncImage(
                                        model = att.url,
                                        contentDescription = att.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(88.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .clickable { previewImage = att.url }
                                    )
                                    // 右上角悬浮删除按钮：半透明深色小圆 + 白色关闭图标
                                    Surface(
                                        onClick = { viewModel.removeAttachment(idx) },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Close, "删除", Modifier.size(14.dp), tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    // 文件列表
                    state.attachments.mapIndexed { i, a -> i to a }.filter { !it.second.isImage }.forEach { (idx, att) ->
                        AttachmentItem(att, onRemove = { viewModel.removeAttachment(idx) })
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(12.dp))

            // 分享开关（校园圈模式不显示）
            if (!state.campusMode) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Public, null, tint = BrandPrimary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("分享到课程空间", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("保存后提交审核，通过后其他人可见", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.share, onCheckedChange = { viewModel.setShare(it) })
                }
            }
            Spacer(Modifier.height(80.dp))
        }

        // 底部工具栏：格式按钮 + 添加附件
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!state.campusMode) {
                    FormatButton("H", "标题") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.HEADING) }
                    FormatButton("B", "加粗") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.BOLD) }
                    FormatButton("I", "斜体") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.ITALIC) }
                    FormatButton("≡", "列表") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.LIST) }
                    FormatButton("1.", "编号") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.ORDERED) }
                    FormatButton("❝", "引用") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.QUOTE) }
                    FormatButton("</>", "代码") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.CODE) }
                    FormatButton("▦", "表格") { viewModel.insertMarkdown(NoteEditorViewModel.MarkdownKind.TABLE) }
                    HorizontalDivider(Modifier.height(24.dp).width(1.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
                FilledTonalButton(
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !state.uploading,
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.uploading) "上传中…" else "图片")
                }
                if (!state.campusMode) {
                    FilledTonalButton(
                        onClick = { attachmentPicker.launch("*/*") },
                        enabled = !state.uploading,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.AttachFile, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("附件")
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatButton(label: String, desc: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).clickable { onClick() }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
        }
    }
}

/** 预览页：小红书风格 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NotePreview(state: EditorState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val imageListState = rememberLazyListState()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).background(MaterialTheme.colorScheme.background)) {
        // 作者栏
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = BrandPrimary, modifier = Modifier.size(40.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("我", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("我", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("智学汇笔记", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onBack) { Text("继续编辑") }
        }
        // 图片：一张一张吸附滑动
        val images = state.attachments.filter { it.isImage }
        if (images.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                state = imageListState,
                flingBehavior = rememberSinglePageFlingBehavior(imageListState)
            ) {
                items(images) { att ->
                    AsyncImage(
                        model = att.url, contentDescription = att.name, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillParentMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(state.title.ifBlank { "无标题" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            if (state.content.isNotBlank()) {
                // Markdown 渲染（与阅读页一致）；先清洗正文剥离残留图片语法，避免 Markwon 加载网络图 OOM 闪退
                MarkdownText(
                    markdown = com.edushare.core.common.AttachmentCodec.decode(state.content).first,
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(
                        fontSize = 16.sp,
                        lineHeight = 28.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
            val files = state.attachments.filter { !it.isImage }
            if (files.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text("附件", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                files.forEach { AttachmentItem(it, onRemove = {}) }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

/** 附件项：图标 + 文件名，可删除 */
@Composable
private fun AttachmentItem(att: NoteAttachment, onRemove: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(40.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.InsertDriveFile, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(att.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("文件", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, "移除", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** 预设推荐话题（点击即选） */
private val SUGGESTED_TOPICS = listOf(
    "考研", "学习笔记", "期末复习", "干货分享", "课程笔记", "知识点总结", "自习打卡", "校园生活"
)

/**
 * 话题/标签编辑区：预设推荐 chip + 已选话题 chip + 自由输入。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopicEditorSection(state: EditorState, viewModel: NoteEditorViewModel) {
    var input by remember { mutableStateOf("") }
    Spacer(Modifier.height(16.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    Spacer(Modifier.height(12.dp))
    Text("话题", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))

    // 已选话题
    if (state.topics.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.topics.forEach { topic ->
                FilterChip(
                    selected = true,
                    onClick = { viewModel.toggleTopic(topic) },
                    label = { Text("#$topic") },
                    trailingIcon = { Icon(Icons.Default.Close, null, Modifier.size(14.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandPrimary.copy(alpha = 0.15f),
                        selectedLabelColor = BrandPrimary
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    // 自由输入
    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        placeholder = { Text("输入自定义话题，回车添加") },
        leadingIcon = { Icon(Icons.Default.Tag, null, Modifier.size(18.dp)) },
        trailingIcon = {
            if (input.isNotBlank()) {
                IconButton(onClick = {
                    viewModel.addCustomTopic(input)
                    input = ""
                }) { Icon(Icons.Default.Add, "添加话题") }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent
        )
    )

    Spacer(Modifier.height(10.dp))
    Text("推荐话题", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SUGGESTED_TOPICS.forEach { topic ->
            val selected = state.topics.contains(topic)
            FilterChip(
                selected = selected,
                onClick = { viewModel.toggleTopic(topic) },
                label = { Text("#$topic") },
                leadingIcon = if (selected) {
                    { Icon(Icons.Default.Check, null, Modifier.size(14.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandPrimary.copy(alpha = 0.12f),
                    selectedLabelColor = BrandPrimary,
                    selectedLeadingIconColor = BrandPrimary
                )
            )
        }
    }
}
