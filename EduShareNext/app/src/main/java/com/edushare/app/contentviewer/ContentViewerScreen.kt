package com.edushare.app.contentviewer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.app.DownloadManager
import android.net.Uri as AndroidUri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import java.io.File

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import coil.compose.AsyncImage
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.theme.eduShareColorScheme
import com.edushare.core.ui.components.FullScreenError
import com.edushare.core.ui.components.FullScreenLoading
import com.edushare.core.ui.components.SubjectCover
import com.edushare.core.ui.components.rememberSinglePageFlingBehavior
import com.edushare.domain.model.Favorite
import dev.jeziellago.compose.markdowntext.MarkdownText

/**
 * 通用内容查看页：小红书风格。
 * 主界面 = 作者栏 + 关注 + 大图轮播 + 正文（话题高亮）+ 收藏/插眼 + 卡片评论 + 底部互动栏；
 * 夜间模式 / 字号 / 收藏到合集 / 掌握状态 / 原文件 / 置顶 收进顶部「更多」菜单。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContentViewerScreen(
    type: String,
    id: Long,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    initialDarkMode: Boolean = false,
    clipboardRoute: String? = null,
    viewModel: ContentViewerViewModel = hiltViewModel()
) {
    // 剪贴板识别到分享口令：在当前详情页直接加载对应内容（无需返回再点）
    LaunchedEffect(clipboardRoute) {
        if (clipboardRoute.isNullOrBlank()) return@LaunchedEffect
        val m = Regex("edushare://share/(NOTE|CAMPUS_POST|CAMPUS)/(\\d+)", RegexOption.IGNORE_CASE).find(clipboardRoute)
        if (m == null) return@LaunchedEffect
        val targetId = m.groupValues[2].toLongOrNull() ?: return@LaunchedEffect
        val targetType = if (m.groupValues[1].uppercase() == "NOTE") "note" else "campus"
        if (targetType != type || targetId != id) onNavigate(Routes.contentViewer(targetType, targetId))
    }
    // 进入页面时明暗跟随全局主题；之后用户在「更多」菜单里切换由 state.darkMode 自身维护
    LaunchedEffect(Unit) { viewModel.initDarkMode(initialDarkMode) }
    LaunchedEffect(type, id) { viewModel.load(type, id) }

    val state by viewModel.state.collectAsStateWithLifecycle()
    // 校园圈帖子：与笔记共用查看页，但隐藏掌握/收藏/评论/AI 等笔记专属操作
    val isCampus = type == "campus"
    val shareContext = LocalContext.current
    val fileDownloadManager = remember { shareContext.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as? DownloadManager }
    val viewerScope = rememberCoroutineScope()
    val downloadedIds = remember { mutableStateMapOf<String, Long>() }
    // 下载完成立刻递增，强制附件区重组；否则 Compose 会因 findDownloadedFile 在点击回调里调用而不刷新按钮
    var downloadTick by remember { mutableIntStateOf(0) }
    // 用本地真实文件而非内存 map 命中下载记录：跨详情页/重启后仍能识别已下载附件，避免重复下载
    fun findDownloadedFile(name: String): Pair<Long, File>? {
        @Suppress("UNUSED_VARIABLE")
        val tick = downloadTick
        val safeName = name.ifBlank { "edushare_attachment" }
        val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), safeName)
        if (file.exists() && file.length() > 0L) return (downloadedIds[safeName] ?: -1L) to file
        return null
    }
    fun openLocalAttachment(downloadId: Long, contentType: String?, fallbackFile: File? = null) {
        val uri = fileDownloadManager?.getUriForDownloadedFile(downloadId)
            ?: fallbackFile?.let { androidx.core.content.FileProvider.getUriForFile(shareContext, shareContext.packageName + ".fileprovider", it) }
            ?: return
        val rawName = fallbackFile?.name ?: ""
        val mime = when {
            rawName.endsWith(".docx", true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            rawName.endsWith(".doc", true) -> "application/msword"
            rawName.endsWith(".pdf", true) -> "application/pdf"
            rawName.endsWith(".xlsx", true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            rawName.endsWith(".xls", true) -> "application/vnd.ms-excel"
            rawName.endsWith(".pptx", true) -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            rawName.endsWith(".txt", true) -> "text/plain"
            !contentType.isNullOrBlank() && contentType != "application/octet-stream" -> contentType
            else -> "application/octet-stream"
        }
        // 先按真实 MIME 找能打开的应用（如 WPS）；找不到再回退通用类型，避免 createChooser 报「没有可分享的应用」
        val primary = Intent(Intent.ACTION_VIEW, uri).apply {
            setType(mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        val resolved = shareContext.packageManager.queryIntentActivities(primary, 0).isNotEmpty()
        val intent = if (resolved) primary else Intent(Intent.ACTION_VIEW, uri).apply {
            setType("*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        runCatching { shareContext.startActivity(Intent.createChooser(intent, "选择打开方式（WPS / 系统应用）")) }
    }
    fun downloadAttachment(att: com.edushare.domain.model.NoteAttachment) {
        val rawUrl = att.url
        if (rawUrl.isBlank()) return
        viewerScope.launch {
            val downloadUrl = withContext(Dispatchers.IO) {
                runCatching { viewModel.resignAttachmentUrl(rawUrl).getOrNull() }.getOrNull()
            } ?: rawUrl
            if (fileDownloadManager != null) {
                val req = DownloadManager.Request(AndroidUri.parse(downloadUrl))
                    .setTitle(att.name.ifBlank { "附件" })
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, att.name.ifBlank { "edushare_attachment" })
                    .setMimeType(att.contentType ?: "application/octet-stream")
                val id = runCatching { fileDownloadManager.enqueue(req) }.getOrNull()
                if (id != null) {
                    repeat(60) {
                        val cur = fileDownloadManager.query(DownloadManager.Query().setFilterById(id))
                        val status = cur?.use { c -> if (c.moveToFirst()) c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else null }
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            downloadedIds[att.name.ifBlank { "edushare_attachment" }] = id
                            downloadTick++
                            return@repeat
                        }
                        if (status == DownloadManager.STATUS_FAILED || status == null) return@repeat
                        delay(500L)
                    }
                }
            } else {
                val intent = Intent(Intent.ACTION_VIEW, AndroidUri.parse(downloadUrl)).apply { setType(att.contentType ?: "*/*") }
                runCatching { shareContext.startActivity(Intent.createChooser(intent, "打开附件")) }
            }
        }
    }
    fun shareToWeb() {
        val d = state.data ?: return
        if (d.isKnowledge || d.authorId == null) return
        val shareType = if (isCampus) "CAMPUS_POST" else "NOTE"
        val url = com.edushare.app.BuildConfig.WEB_BASE_URL.trimEnd('/') + "/#/share/" + shareType + "/" + d.id
        val deepLink = "edushare://share/" + shareType + "/" + d.id
        val text = d.title + "\n\n" + url + "\n\n或复制下面口令在智学汇 App 内直接打开：\n" + deepLink
        val intent = Intent(Intent.ACTION_SEND).apply {
            setType("text/plain")
            putExtra(Intent.EXTRA_SUBJECT, d.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        shareContext.startActivity(Intent.createChooser(intent, "分享到"))
    }
    val scrollState = rememberScrollState()
    val imageListState = rememberLazyListState()
    var fullscreenImage by remember { mutableStateOf<String?>(null) }
    var showMore by remember { mutableStateOf(false) }
    var showEmoji by remember { mutableStateOf(false) }
    val commentImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.attachCommentImage(uri.toString())
    }
    val quickEmojis = listOf("😀", "😂", "🥰", "😍", "😭", "👍", "👏", "🎉", "🔥", "❤️")
    val allEmojis = listOf("😀", "😂", "🥰", "😍", "😭", "👍", "👏", "🎉", "🔥", "❤️", "✨", "🤔", "🙏", "💯", "😅", "😊", "😎", "😴", "😘", "🤩")
    val commentFocusRequester = remember { FocusRequester() }
    LaunchedEffect(state.commentInputFocusRequest) {
        if (state.commentInputFocusRequest > 0) runCatching { commentFocusRequester.requestFocus() }
    }
    var showEmojiPanel by remember { mutableStateOf(false) }
    val emojiList = if (showEmojiPanel) allEmojis else quickEmojis

    // 深浅色以 state.darkMode 为唯一色源：整页（含对话框）改用同一 ColorScheme，避免与系统主题形成"半黑半白"双源。
    val viewerScheme = eduShareColorScheme(state.darkMode)
    val xhsRed = viewerScheme.primary
    val topicBlue = Color(0xFF3B6EA8)
    val bg = viewerScheme.background
    val fg = viewerScheme.onBackground
    val sub = viewerScheme.onSurfaceVariant
    val currentPage by remember { derivedStateOf { imageListState.firstVisibleItemIndex } }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(1500)
            viewModel.clearMessage()
        }
    }

    MaterialTheme(colorScheme = viewerScheme) {
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = bg,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.Close, "关闭", tint = fg) }
                },
                title = {
                    val d = state.data
                    if (d != null) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                d.authorId?.let { onNavigate(Routes.userHome(it)) }
                            }) {
                            // 作者头像：有真实头像用 AsyncImage，否则首字占位
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(32.dp).clip(CircleShape)) {
                                if (!d.authorAvatar.isNullOrBlank()) {
                                    AsyncImage(
                                        model = d.authorAvatar, contentDescription = "作者头像",
                                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            (d.authorNickname ?: "知").take(1),
                                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    d.authorNickname?.let { "同学 $it" } ?: d.authorId?.let { "同学$it" } ?: "知识库",
                                    fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg
                                )
                                if (!d.isKnowledge && d.authorId != null) {
                                    Text("校园创作者", fontSize = 10.sp, color = xhsRed)
                                } else {
                                    Text(d.kindLabel, fontSize = 11.sp, color = sub)
                                }
                            }
                        }
                    } else {
                        Text("", color = fg)
                    }
                },
                actions = {
                    val d = state.data
                    if (d != null && !d.isKnowledge && d.authorId != null) {
                        IconButton(onClick = { shareToWeb() }) {
                            Icon(Icons.Default.Share, "分享到外部", tint = fg)
                        }
                    }
                    if (d != null && !d.isKnowledge && !isCampus && d.authorId != null
                        && state.currentUserId != null && d.authorId != state.currentUserId) {
                        OutlinedButton(
                            onClick = { viewModel.toggleFollowAuthor() },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (state.following) sub else xhsRed,
                                containerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(if (state.following) "已关注" else "关注", fontSize = 13.sp)
                        }
                    }
                    Box {
                        IconButton(onClick = { showMore = true }) {
                            Icon(Icons.Default.MoreVert, "更多", tint = fg)
                        }
                        DropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                            DropdownMenuItem(
                                text = { Text(if (state.darkMode) "日间模式" else "夜间模式", fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(if (state.darkMode) Icons.Default.LightMode else Icons.Default.DarkMode, null)
                                },
                                onClick = { viewModel.toggleDarkMode(); showMore = false }
                            )
                            DropdownMenuItem(
                                text = { Text("字号增大", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.TextIncrease, null) },
                                onClick = { viewModel.increaseFontSize(); showMore = false }
                            )
                            DropdownMenuItem(
                                text = { Text("字号减小", fontSize = 13.sp) },
                                leadingIcon = { Icon(Icons.Default.TextDecrease, null) },
                                onClick = { viewModel.decreaseFontSize(); showMore = false }
                            )
                            // 校园圈帖子：作者本人可编辑（需求8）
                            if (isCampus && d != null && d.authorId != null && d.authorId == state.currentUserId) {
                                DropdownMenuItem(
                                    text = { Text("编辑帖子", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                                    onClick = { onNavigate(Routes.noteEditorCampus(d.id)); showMore = false }
                                )
                            }
                            if (!isCampus) {
                                DropdownMenuItem(
                                    text = { Text("收藏到合集", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.Folder, null) },
                                    onClick = { viewModel.openFavoritePicker(); showMore = false }
                                )
                            }
                            if (d != null && !d.isKnowledge && !isCampus) {
                                DropdownMenuItem(
                                    text = { Text(if (state.aiAnalyzing) "分析中…" else "AI 分析笔记", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.InsertChart, null) },
                                    enabled = !state.aiAnalyzing,
                                    onClick = { viewModel.analyzeNote(); showMore = false }
                                )
                            }
                            if (d != null && !d.isKnowledge && !isCampus && state.favoriteStatus.favorite) {
                                DropdownMenuItem(
                                    text = { Text("标记已掌握", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.CheckCircle, null) },
                                    onClick = {
                                        viewModel.setMasteredStatus(
                                            if (state.favoriteStatus.masteredStatus == "MASTERED") "NONE" else "MASTERED"
                                        )
                                        showMore = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("标记未掌握", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.RadioButtonUnchecked, null) },
                                    onClick = {
                                        viewModel.setMasteredStatus(
                                            if (state.favoriteStatus.masteredStatus == "UNMASTERED") "NONE" else "UNMASTERED"
                                        )
                                        showMore = false
                                    }
                                )
                            }
                            if (d?.sourceFileId != null) {
                                DropdownMenuItem(
                                    text = { Text("查看原文件", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.Description, null) },
                                    onClick = { onNavigate(Routes.docViewer(d?.sourceFileId ?: 0L, d?.title ?: "")); showMore = false }
                                )
                            }
                            if (d != null && d.isKnowledge) {
                                DropdownMenuItem(
                                    text = { Text(if (d.pinGlobal) "取消知识库置顶" else "知识库置顶", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                    onClick = { viewModel.togglePin("GLOBAL"); showMore = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (d.pinCourse) "取消课程置顶" else "课程置顶", fontSize = 13.sp) },
                                    leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                    onClick = { viewModel.togglePin("COURSE"); showMore = false }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bg)
            )
        },
        bottomBar = {
            Surface(color = bg, shadowElevation = 6.dp, tonalElevation = 0.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val canComment = !isCampus || state.certified
                    val pendingImg = state.pendingCommentImageUrl
                    // 第一部分：快捷表情（浅暖灰底、40dp 点击区、间距 8dp、横向滑动）
                    if (showEmoji) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            emojiList.forEachIndexed { idx, e ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = viewerScheme.surfaceVariant,
                                    modifier = Modifier.size(40.dp).clickable {
                                        viewModel.setCommentDraft(state.commentDraft + e)
                                    }
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(e, fontSize = 21.sp)
                                    }
                                }
                                if (!showEmojiPanel && idx == quickEmojis.size - 1) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = viewerScheme.surfaceVariant,
                                        modifier = Modifier.size(40.dp).clickable { showEmojiPanel = true }
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.ExpandMore, "更多表情", tint = sub, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (state.uploadingCommentImage) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = xhsRed)
                            Spacer(Modifier.width(8.dp))
                            Text("图片压缩上传中...", fontSize = 12.sp, color = sub)
                        }
                    }
                    if (pendingImg != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(viewerScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box {
                                AsyncImage(
                                    model = pendingImg, contentDescription = "待发送评论图片",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                                        .clickable { fullscreenImage = pendingImg }
                                )
                                Surface(
                                    shape = CircleShape, color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier.size(20.dp).align(Alignment.TopEnd)
                                        .clickable { viewModel.clearCommentImage() }
                                ) {
                                    Icon(Icons.Default.Close, "移除图片", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("已添加 1 张图片", fontSize = 12.sp, color = sub, modifier = Modifier.weight(1f))
                        }
                    }
                    val replyHint = state.replyToName
                    if (replyHint != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("回复 @$replyHint", fontSize = 12.sp, color = xhsRed, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.setReplyTo(null) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("取消回复", fontSize = 11.sp, color = sub)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.commentDraft,
                            onValueChange = { viewModel.setCommentDraft(it) },
                            placeholder = {
                                Text(
                                    if (isCampus && !state.certified) "学校认证后可评论"
                                    else if (replyHint != null) "回复 @$replyHint..." else "说点什么...",
                                    fontSize = 15.sp, color = sub, maxLines = 1
                                )
                            },
                            enabled = canComment,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).focusRequester(commentFocusRequester),
                            singleLine = true,
                            maxLines = 1,
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp),
                            shape = RoundedCornerShape(26.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = xhsRed,
                                unfocusedBorderColor = viewerScheme.outlineVariant,
                                focusedContainerColor = viewerScheme.surface,
                                unfocusedContainerColor = viewerScheme.surface
                            ),
                            trailingIcon = {
                                if (canComment && (state.commentDraft.isNotBlank() || pendingImg != null)
                                    && !state.uploadingCommentImage && state.data?.isKnowledge == false) {
                                    IconButton(onClick = { viewModel.addComment() }) {
                                        Icon(Icons.Default.Send, "发送", tint = xhsRed, modifier = Modifier.size(24.dp))
                                    }
                                }
                            }
                        )
                    }
                    if (canComment && state.data?.isKnowledge == false) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                showEmoji = !showEmoji
                                if (!showEmoji) showEmojiPanel = false
                            }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.EmojiEmotions, "表情",
                                    tint = if (showEmoji) xhsRed else sub, modifier = Modifier.size(24.dp))
                            }
                            IconButton(onClick = { commentImagePicker.launch("image/*") },
                                enabled = !state.uploadingCommentImage, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Image, "评论图片",
                                    tint = if (state.uploadingCommentImage) sub.copy(alpha = 0.45f) else sub,
                                    modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    // 第三部分：统一四等分互动栏
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCampus) {
                            BottomAction(Icons.Default.Favorite, Icons.Default.FavoriteBorder, state.isLiked,
                                "${state.likeCount}", xhsRed, fg, sub, state.certified,
                                onClick = { viewModel.toggleCampusLike() })
                            BottomAction(Icons.Default.ChatBubble, Icons.Default.ChatBubbleOutline, false,
                                "${state.comments.size}", xhsRed, fg, sub, true,
                                onClick = { viewModel.requestCommentInputFocus() })
                        } else {
                            BottomAction(Icons.Default.Favorite, Icons.Default.FavoriteBorder, state.isLiked,
                                "${state.likeCount}", xhsRed, fg, sub, state.data?.isKnowledge == false,
                                onClick = { viewModel.toggleNoteLike() })
                            BottomAction(Icons.Default.Star, Icons.Default.StarBorder, state.noteInFavorites,
                                if (state.noteInFavorites) "已收藏" else "收藏", xhsRed, fg, sub,
                                state.data?.isKnowledge == false,
                                onClick = { viewModel.quickFavorite() },
                                onLongClick = { viewModel.openFavoritePicker() })
                            BottomAction(Icons.Default.Visibility, Icons.Default.VisibilityOff, state.watching,
                                if (state.watching) "已插眼" else "插眼", xhsRed, fg, sub,
                                state.data?.isKnowledge == false,
                                onClick = { viewModel.toggleWatch() })
                            BottomAction(Icons.Default.ChatBubble, Icons.Default.ChatBubbleOutline, false,
                                "${state.comments.size}", xhsRed, fg, sub, true,
                                onClick = { viewModel.requestCommentInputFocus() })
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(bg)) {
            when {
                state.loading -> FullScreenLoading(
                    textColor = sub, indicatorColor = xhsRed
                )
                state.error != null -> FullScreenError(
                    message = state.error.orEmpty(),
                    onRetry = { viewModel.load(type, id) },
                    contentColor = fg,
                    descriptionColor = sub
                )
                state.data != null -> {
                    val data = state.data!!
                    val images = data.attachments.filter { it.isImage }
                    val files = data.attachments.filter { !it.isImage }
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {

                        // 纯文字/无图内容：用同款学科主题封面补上视觉主体，避免正文结束后大片空白
                        if (images.isEmpty()) {
                            Box(
                                Modifier.fillMaxWidth().height(180.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                SubjectCover(data.title, Modifier.matchParentSize(), data.content.take(120))
                            }
                        }

                        // 大图轮播 + 圆点指示器
                        if (images.isNotEmpty()) {
                            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))) {
                                LazyRow(
                                    state = imageListState,
                                    flingBehavior = rememberSinglePageFlingBehavior(imageListState)
                                ) {
                                    items(images.size) { idx ->
                                        // 按原始比例展示（Fit 不裁切），限制最大高度避免超高图片占满首屏；点击进全屏看完整原图
                                        AsyncImage(
                                            model = images[idx].url,
                                            contentDescription = images[idx].name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillParentMaxWidth().heightIn(min = 220.dp, max = 380.dp)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { fullscreenImage = images[idx].url }
                                        )
                                    }
                                }
                                if (images.size > 1) {
                                    // 底部渐变遮罩，保证白色指示点在浅色图片上也清晰
                                    Box(
                                        Modifier.fillMaxWidth().height(56.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f))))
                                    )
                                    Row(
                                        Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        repeat(images.size) { idx ->
                                            Box(
                                                Modifier.size(if (idx == currentPage) 8.dp else 6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (idx == currentPage) xhsRed else Color.White.copy(alpha = 0.75f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        // 标题：加大字号与行高，建立清晰的信息层级
                        Text(
                            data.title,
                            fontSize = (state.fontSize + 8).sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = ((state.fontSize + 8) * 1.25f).sp,
                            color = fg
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "v${data.version} · ${data.kindLabel}",
                            fontSize = 11.sp,
                            color = sub,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        // 话题标签（笔记）：真实 topics 数据，去掉 # 前缀后以品牌色 chip 展示
                        if (!data.isKnowledge && data.topics.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                data.topics.filter { it.isNotBlank() }.forEach { raw ->
                                    val tag = raw.removePrefix("#")
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = viewerScheme.primary.copy(alpha = 0.10f)
                                    ) {
                                        Text(
                                            "#$tag", fontSize = 11.sp, color = viewerScheme.primary,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Spacer(Modifier.height(14.dp))
                        // 正文：Markdown 渲染（与编辑器所见一致）；图片/附件已由 AttachmentCodec 从正文剥离，避免网络图 OOM
                        if (data.content.isNotBlank()) {
                            MarkdownText(
                                markdown = data.content,
                                modifier = Modifier.fillMaxWidth(),
                                style = TextStyle(
                                    fontSize = state.fontSize.sp,
                                    lineHeight = 24.sp,
                                    color = fg
                                ),
                                linkColor = topicBlue
                            )
                        }
                        Spacer(Modifier.height(16.dp))

                            // 课程归属（笔记）：所属课程名，点击可进课程详情
                            if (!data.isKnowledge && !data.courseName.isNullOrBlank() && data.offeringId != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = viewerScheme.primary.copy(alpha = 0.10f),
                                    modifier = Modifier.clickable { onNavigate(Routes.courseDetail(data.offeringId!!)) }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Description, null, tint = viewerScheme.primary,
                                            modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(data.courseName!!, fontSize = 12.sp, color = viewerScheme.primary)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }

                            // 掌握状态（笔记）：与收藏状态绑定，收藏后才显示已掌握 / 未掌握切换
                            if (!data.isKnowledge && !isCampus && state.favoriteStatus.favorite) {
                                val mastered = state.favoriteStatus.masteredStatus
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = mastered == "MASTERED",
                                        onClick = { viewModel.setMasteredStatus(if (mastered == "MASTERED") "NONE" else "MASTERED") },
                                        label = { Text("已掌握", fontSize = 12.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Default.CheckCircle, null,
                                                modifier = Modifier.size(15.dp))
                                        }
                                    )
                                    FilterChip(
                                        selected = mastered == "UNMASTERED",
                                        onClick = { viewModel.setMasteredStatus(if (mastered == "UNMASTERED") "NONE" else "UNMASTERED") },
                                        label = { Text("未掌握", fontSize = 12.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Default.RadioButtonUnchecked, null,
                                                modifier = Modifier.size(15.dp))
                                        }
                                    )
                                }
                            }

                            // 文件附件区
                            if (files.isNotEmpty()) {
                                Spacer(Modifier.height(16.dp))
                                Text("📎 ${files.size} 个附件", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg)
                                files.forEach { f ->
                                    val key = f.name.ifBlank { "edushare_attachment" }
                                    val downloaded = findDownloadedFile(key)
                                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                        .clickable {
                                            if (downloaded != null) openLocalAttachment(downloaded.first, f.contentType, downloaded.second)
                                            else downloadAttachment(f)
                                        }) {
                                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.InsertDriveFile, null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(10.dp))
                                            Text(f.name, fontSize = 14.sp, color = fg, modifier = Modifier.weight(1f))
                                            if (downloaded != null) Text("打开", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                            Icon(
                                                if (downloaded != null) Icons.Default.OpenInNew else Icons.Default.Download,
                                                null, tint = if (downloaded != null) MaterialTheme.colorScheme.primary else sub
                                            )
                                        }
                                    }
                                }
                            }

                            // 关联知识点
                            if (state.related.isNotEmpty()) {
                                Spacer(Modifier.height(22.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Description, null, tint = viewerScheme.primary, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("关联知识点", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = fg)
                                }
                                Spacer(Modifier.height(10.dp))
                                state.related.forEach { r ->
                                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                        .clickable { viewModel.openRelated(r.id) }) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(r.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg)
                                            r.content?.let {
                                                Text(it.take(80), fontSize = 12.sp, color = sub, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }

                            // 卡片化评论（笔记 + 校园圈共用）
                            if (!data.isKnowledge) {
                                Spacer(Modifier.height(24.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ChatBubble, null, tint = viewerScheme.primary, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("评论", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = fg)
                                    Spacer(Modifier.width(8.dp))
                                    Surface(shape = RoundedCornerShape(50), color = viewerScheme.surfaceVariant) {
                                        Text(
                                            "${state.comments.size}", fontSize = 11.sp, color = sub,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val topLevel = state.comments.filter { it.parentId == null }
                                if (topLevel.isEmpty()) {
                                    Column(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                            .background(viewerScheme.surfaceVariant)
                                            .padding(vertical = 28.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.ChatBubbleOutline, null, tint = sub.copy(alpha = 0.6f),
                                            modifier = Modifier.size(28.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text("还没有评论", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = fg)
                                        Spacer(Modifier.height(4.dp))
                                        Text("来说第一句吧，支持文字、表情和图片", fontSize = 12.sp, color = sub)
                                    }
                                }
                                topLevel.forEach { c ->
                                    val replies = state.comments.filter { it.parentId == c.id }
                                    Card(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = viewerScheme.surfaceVariant, contentColor = fg
                                        ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                    ) {
                                        Column(Modifier.padding(16.dp)) {
                                            CommentBubble(c, isReply = false, state.comments, viewerScheme, fg, sub,
                                                canDelete = state.currentUserId == c.userId || state.currentUserId == state.data?.authorId,
                                                onDelete = { viewModel.requestDeleteComment(c.id) },
                                                onOpenImage = { fullscreenImage = it }) {
                                                viewModel.setReplyTo(c.id, c.authorNickname)
                                                viewModel.requestCommentInputFocus()
                                            }
                                            if (replies.isNotEmpty()) {
                                                Spacer(Modifier.height(8.dp))
                                                Row {
                                                    // 淡竖向连接线：视觉上把回复归入主评论
                                                    Box(
                                                        Modifier.width(2.dp).heightIn(min = 40.dp)
                                                            .padding(vertical = 4.dp)
                                                            .background(sub.copy(alpha = 0.18f))
                                                    )
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(Modifier.weight(1f)) {
                                                        replies.forEach { r ->
                                                            CommentBubble(r, isReply = true, state.comments, viewerScheme, fg, sub,
                                                                canDelete = state.currentUserId == r.userId || state.currentUserId == state.data?.authorId,
                                                                onDelete = { viewModel.requestDeleteComment(r.id) },
                                                                onOpenImage = { fullscreenImage = it }) {
                                                                viewModel.setReplyTo(c.id, c.authorNickname)
                                                                viewModel.requestCommentInputFocus()
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            // 底部留白：评论输入框固定在 bottomBar，这里只保留常规收尾间距
                            Spacer(Modifier.height(24.dp))
                            Text(
                                "— 正文结束 —",
                                fontSize = 11.sp,
                                color = sub,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(24.dp))
                        }
                        }
                    }
                }
            }
            state.message?.let { msg ->
                Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text(msg) }
            }
        }
    }

    state.pendingDeleteCommentId?.let { pendingId ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelDeleteComment() },
            title = { Text("删除评论") },
            text = { Text("确定删除这条评论吗？其下的回复也会一并删除。") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmDeleteComment() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDeleteComment() }) { Text("取消") }
            }
        )
    }

    // 图片全屏预览（双指缩放 + 拖拽，缩放范围 1~5 倍）
    fullscreenImage?.let { url ->
        Dialog(
            onDismissRequest = { fullscreenImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var imgScale by remember { mutableStateOf(1f) }
            var imgOffsetX by remember { mutableStateOf(0f) }
            var imgOffsetY by remember { mutableStateOf(0f) }
            Box(
                Modifier.fillMaxSize().background(Color.Black)
                    .clickable { fullscreenImage = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "图片预览",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                imgScale = (imgScale * zoom).coerceIn(1f, 5f)
                                if (imgScale > 1f) {
                                    imgOffsetX += pan.x
                                    imgOffsetY += pan.y
                                } else {
                                    imgOffsetX = 0f
                                    imgOffsetY = 0f
                                }
                            }
                        }
                        .graphicsLayer(
                            scaleX = imgScale, scaleY = imgScale,
                            translationX = imgOffsetX, translationY = imgOffsetY
                        )
                )
            }
        }
    }

    if (state.showFavoritePicker) {
        FavoritePickerDialog(
            favorites = state.favorites,
            inFavoriteIds = state.noteFavoriteIds,
            onDismiss = { viewModel.closeFavoritePicker() },
            onPick = { viewModel.addToFavorite(it) },
            onRemove = { viewModel.removeFromFavorite(it) },
            onCreate = { viewModel.createFavoriteAndAdd(it) }
        )
    }

    // AI 分析报告：发起分析后展示完整度/准确性/知识点/建议
    if (state.showAiReport) {
        state.aiReport?.let { report ->
            AlertDialog(
                onDismissRequest = { viewModel.dismissAiReport() },
                title = { Text("AI 学习分析") },
                text = {
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        report.summary?.let {
                            Text(it, fontSize = 14.sp, color = fg)
                            Spacer(Modifier.height(12.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            report.completeness?.let { Text("完整度 $it%", fontSize = 13.sp, color = xhsRed, fontWeight = FontWeight.Bold) }
                            report.accuracy?.let { Text("准确性 $it%", fontSize = 13.sp, color = xhsRed, fontWeight = FontWeight.Bold) }
                        }
                        if (report.knowledgePoints.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text("知识点", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg)
                            report.knowledgePoints.forEach { kp ->
                                Spacer(Modifier.height(6.dp))
                                Text("• ${kp.name}${kp.coverage?.let { " · 覆盖 $it%" } ?: ""}", fontSize = 13.sp, color = fg)
                            }
                        }
                        if (report.suggestions.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text("建议", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg)
                            report.suggestions.forEach { s ->
                                Spacer(Modifier.height(4.dp))
                                Text("• $s", fontSize = 13.sp, color = fg)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(report.disclaimer, fontSize = 11.sp, color = sub)
                    }
                },
                confirmButton = { TextButton(onClick = { viewModel.dismissAiReport() }) { Text("关闭") } }
            )
        }
    }
    } // MaterialTheme(colorScheme = viewerScheme)
}

/** 底部栏图标+文字纵向排列的动作按钮（小红书风格）。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomAction(
    iconFilled: androidx.compose.ui.graphics.vector.ImageVector,
    iconOutline: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    label: String,
    tint: Color,
    fg: Color,
    sub: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    // 激活态图标弹性缩放：收藏/插眼点按时给一次轻微回弹反馈（纯 UI，不改状态逻辑）
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 380f),
        label = "actionIconScale"
    )
    Column(
        modifier = Modifier
            .widthIn(min = 42.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        enabled = enabled,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(enabled = enabled, onClick = onClick)
                }
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            if (active) iconFilled else iconOutline,
            label,
            tint = if (!enabled) sub.copy(alpha = 0.45f) else if (active) tint else fg.copy(alpha = 0.75f),
            modifier = Modifier.size(24.dp).scale(iconScale)
        )
        Spacer(Modifier.height(1.dp))
        Text(label, fontSize = 10.sp, color = if (!enabled) sub.copy(alpha = 0.45f) else if (active) tint else sub, maxLines = 1)
    }
}

@Composable
private fun FavoritePickerDialog(
    favorites: List<Favorite>,
    inFavoriteIds: List<Long>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    onCreate: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("收藏到合集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (favorites.isEmpty()) {
                    Text("还没有收藏夹，输入名称新建一个：", style = MaterialTheme.typography.bodySmall)
                } else {
                    favorites.forEach { fav ->
                        val included = fav.id in inFavoriteIds
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { if (!included) onPick(fav.id) }, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Default.Folder,
                                    null,
                                    tint = if (included) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(fav.name, modifier = Modifier.weight(1f))
                                if (included) {
                                    Icon(Icons.Default.CheckCircle, "已收藏", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (included) {
                                IconButton(onClick = { onRemove(fav.id) }) {
                                    Icon(Icons.Default.Close, "移出", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("或新建收藏夹：", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("新收藏夹名称") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { if (newName.isNotBlank()) onCreate(newName.trim()) }) { Text("新建并收藏") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

/** 评论气泡（支持顶层/回复缩进展示） */
@Composable
private fun CommentBubble(
    c: com.edushare.domain.model.Comment, isReply: Boolean,
    allComments: List<com.edushare.domain.model.Comment>,
    scheme: androidx.compose.material3.ColorScheme, fg: Color, sub: Color,
    canDelete: Boolean = false, onDelete: () -> Unit = {},
    onOpenImage: ((String) -> Unit)? = null,
    onReply: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = if (isReply) 6.dp else 0.dp)) {
        if (isReply) {
            val parentAuthor = allComments.firstOrNull { it.id == c.parentId }?.authorNickname
            Text("回复 @${parentAuthor ?: "同学"}", fontSize = 12.sp, color = sub)
            Spacer(Modifier.height(4.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val avatar = c.authorAvatar
            val avatarSize = if (isReply) 28.dp else 36.dp
            if (!avatar.isNullOrBlank()) {
                AsyncImage(
                    model = avatar,
                    contentDescription = c.authorNickname,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(avatarSize).clip(CircleShape)
                )
            } else {
                Surface(shape = CircleShape, color = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(avatarSize)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text((c.authorNickname ?: "同").take(1), fontSize = 12.sp,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(c.authorNickname ?: "同学", fontSize = 15.sp,
                    fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
                val time = c.createdAt?.take(16)?.replace('T', ' ')
                if (!time.isNullOrBlank()) {
                    Text(time, fontSize = 12.sp, color = sub.copy(alpha = 0.75f), maxLines = 1)
                }
            }
            TextButton(onClick = onReply, modifier = Modifier.height(28.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("回复", fontSize = 12.sp, color = sub)
            }
            if (canDelete) {
                TextButton(onClick = onDelete, modifier = Modifier.height(28.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("删除", fontSize = 12.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.error.copy(alpha = 0.75f))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (c.content.isNotBlank()) Text(c.content, fontSize = 15.sp, lineHeight = 22.5.sp, color = fg)
        val cImg = c.imageUrl
        if (!cImg.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            AsyncImage(
                model = cImg, contentDescription = "评论图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenImage?.invoke(cImg) }
            )
        }
    }
}
