package com.edushare.feature.note

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.lifecycle.OnResume
import com.edushare.core.ui.theme.CardGap
import com.edushare.core.ui.theme.ListPadding
import com.edushare.core.ui.theme.ListVerticalPadding
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.BrandTag
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.components.NoteFeedCard
import com.edushare.core.ui.components.SectionHeader
import com.edushare.core.ui.components.NoteCardSkeleton

/**
 * 笔记模块：课程切换 + 笔记列表（搜索）+ 新建/删除/分享 + 评论。
 * 新建与编辑统一走 Markdown 编辑器页（NoteEditorScreen），体验更好。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteScreen(
    onNavigate: (String) -> Unit = {},
    likedOnly: Boolean = false,
    viewModel: NoteViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResume { viewModel.refresh() }
    LaunchedEffect(likedOnly) { viewModel.setLikedOnly(likedOnly) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.detail != null) "笔记详情" else if (likedOnly) "我点赞的笔记" else "我的笔记") },
                navigationIcon = {
                    if (state.detail != null) {
                        IconButton(onClick = { viewModel.closeDetail() }) { Icon(Icons.Default.ArrowBack, "返回") }
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.detail == null && !state.likedOnly) {
                ExtendedFloatingActionButton(
                    onClick = { onNavigate(Routes.noteEditor()) },
                    icon = { Icon(Icons.Default.Edit, null) },
                    text = { Text("写笔记") }
                )
            }
        }
    ) { padding ->
        state.message?.let { msg ->
            Snackbar(modifier = Modifier.padding(16.dp), action = {
                TextButton(onClick = { viewModel.clearMessage() }) { Text("知道了") }
            }) { Text(msg) }
        }

        if (state.detail == null) {
            NoteList(state, viewModel, onNavigate, Modifier.padding(padding))
        } else {
            NoteDetail(state, viewModel, onNavigate, Modifier.padding(padding))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteList(
    state: NoteState,
    viewModel: NoteViewModel,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
        verticalItemSpacing = CardGap
    ) {
        // 顶部筛选区横跨两列
        item(span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
            Column {
                Text(
                    "共 ${state.notes.size} 篇笔记",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                // 搜索框
                OutlinedTextField(
                    value = state.keyword,
                    onValueChange = { viewModel.setKeyword(it) },
                    placeholder = { Text("搜索我的笔记（标题/内容）") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (state.keyword.isNotBlank()) {
                            IconButton(onClick = { viewModel.setKeyword(""); viewModel.refresh(forceRefresh = true) }) {
                                Icon(Icons.Default.Close, "清除")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { viewModel.refresh(forceRefresh = true) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Search, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.loading) "搜索中…" else "搜索")
                }
                Spacer(Modifier.height(14.dp))
                // 课程筛选：全部 + 所有课程，横向滚动
                SectionHeader(title = "按课程筛选", icon = Icons.Default.MenuBook)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(scroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedCourseId == null,
                        onClick = { viewModel.selectCourse(null) },
                        label = { Text("全部") },
                        leadingIcon = { if (state.selectedCourseId == null) Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                    )
                    state.courses.forEach { course ->
                        FilterChip(
                            selected = course.id == state.selectedCourseId,
                            onClick = { viewModel.selectCourse(course.id) },
                            label = { Text(course.name) },
                            leadingIcon = { if (course.id == state.selectedCourseId) Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        state.error?.let { err ->
            item(span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                ErrorBanner(err, onRetry = { viewModel.refresh(forceRefresh = true) })
            }
        }
        if (state.notes.isEmpty() && !state.loading) {
            item(span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                EmptyState(
                    message = "暂无笔记，点右下角「写笔记」开始记录",
                    icon = Icons.Default.Note,
                    actionText = "写笔记",
                    onAction = { onNavigate(Routes.noteEditor()) }
                )
            }
        }
        if (state.loading && state.notes.isEmpty()) {
            repeat(4) {
                item { NoteCardSkeleton(coverHeight = 110 + it * 15) }
            }
        }
        staggeredItems(state.notes, key = { it.id }) { note ->
            val statusTag = when {
                note.auditStatus == "PENDING" -> "待审核"
                note.auditStatus == "REJECTED" -> "未通过"
                note.visibility == "SHARED" && note.auditStatus == "APPROVED" -> "已公开"
                else -> "私有"
            }
            NoteFeedCard(
                title = note.title,
                excerpt = com.edushare.core.common.AttachmentCodec.preview(note.content, 60),
                statusTag = statusTag,
                authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                authorAvatarUrl = note.authorAvatar,
                likeCount = note.likeCount.toInt(),
                liked = note.liked,
                onLike = { viewModel.toggleLike(note.id) },
                onClick = { viewModel.openDetail(note.id) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteDetail(
    state: NoteState,
    viewModel: NoteViewModel,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val note = state.detail ?: return
    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(note.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    // 作者 / 版本 / 状态：补齐笔记详情的信息层次，短内容也不会显得孤立
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(28.dp)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("同", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("${note.authorNickname?.takeIf { it.isNotBlank() } ?: "我的笔记"} · v${note.version}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BrandTag(if (note.visibility == "SHARED") "已分享" else "私有")
                        note.auditStatus?.let { BrandTag("审核:$it", color = MaterialTheme.colorScheme.secondary) }
                    }
                    // 话题标签：真实来自 Note.topics，无话题时不显示（不编造数据）
                    if (note.topics.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            note.topics.take(4).forEach { topic ->
                                BrandTag("#$topic", color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // 详情正文经 decode 清洗：剥离附件标记/图片语法/构建日志，附件由下方列表展示
                    val detailBody = com.edushare.core.common.AttachmentCodec.decode(note.content).first
                    if (detailBody.isBlank()) {
                        Text("（无正文）", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(detailBody, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onNavigate(Routes.noteEditor(note.id)) }) {
                            Icon(Icons.Default.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("编辑")
                        }
                        OutlinedButton(onClick = { viewModel.share(note.id) }) { Icon(Icons.Default.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("分享") }
                        OutlinedButton(onClick = { viewModel.delete(note.id) }) { Icon(Icons.Default.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("删除") }
                    }
                }
            }
        }
        item { SectionHeader(title = "评论（${state.comments.size}）", icon = Icons.Default.Comment) }
        if (state.comments.isEmpty()) {
            item { EmptyState(message = "还没有评论，来说点什么吧", icon = Icons.Default.Comment) }
        }
        // 楼中楼：顶层评论 + 缩进回复
        val topLevel = state.comments.filter { it.parentId == null }
        topLevel.forEach { c ->
            item(key = "c-${c.id}") {
                CommentItem(c, state.comments, onReply = { viewModel.setReplyTo(c.id) },
                    canDelete = state.selfId == c.userId || state.selfId == state.detail?.userId,
                    onDelete = { viewModel.deleteComment(c.id) })
            }
            val replies = state.comments.filter { it.parentId == c.id }
            replies.forEach { r ->
                item(key = "c-${r.id}") {
                    Row(Modifier.padding(start = 24.dp)) {
                        CommentItem(r, state.comments, onReply = { viewModel.setReplyTo(c.id) }, isReply = true,
                            canDelete = state.selfId == r.userId || state.selfId == state.detail?.userId,
                            onDelete = { viewModel.deleteComment(r.id) })
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = state.commentDraft,
                onValueChange = { viewModel.setCommentDraft(it) },
                label = { Text(if (state.replyToId != null) "回复评论…" else "写评论") },
                leadingIcon = { Icon(Icons.Default.Comment, null) },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            if (state.replyToId != null) {
                TextButton(onClick = { viewModel.setReplyTo(null) }) { Text("取消回复") }
            }
            Spacer(Modifier.height(6.dp))
            Button(onClick = { viewModel.addComment() }, modifier = Modifier.fillMaxWidth()) { Text("发表评论") }
        }
    }
}

/** 单条评论卡：作者 + 内容 + 回复入口 */
@Composable
private fun CommentItem(c: com.edushare.domain.model.Comment, all: List<com.edushare.domain.model.Comment>,
                        onReply: () -> Unit, isReply: Boolean = false,
                        canDelete: Boolean = false, onDelete: () -> Unit = {}) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = if (isReply) MaterialTheme.colorScheme.surface
                         else MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            if (isReply) {
                val parentAuthor = all.firstOrNull { it.id == c.parentId }?.authorNickname
                Text("回复 ${parentAuthor ?: "同学"}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val avatar = c.authorAvatar
                if (!avatar.isNullOrBlank()) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = c.authorNickname,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(24.dp).clip(CircleShape)
                    )
                } else {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(24.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text((c.authorNickname ?: "同").take(1),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(c.authorNickname ?: "同学", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(c.content, style = MaterialTheme.typography.bodyMedium)
            Row {
                TextButton(onClick = onReply, modifier = Modifier.height(28.dp)) { Text("回复") }
                if (canDelete) {
                    TextButton(onClick = onDelete, modifier = Modifier.height(28.dp)) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
