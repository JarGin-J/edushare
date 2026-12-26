package com.edushare.feature.course

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.CourseCover
import com.edushare.core.ui.components.CourseGridCard
import com.edushare.core.ui.components.NoteFeedCard
import com.edushare.core.common.AttachmentCodec
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.lifecycle.OnResume
import com.edushare.core.ui.theme.CardGap
import com.edushare.core.ui.theme.PagePadding
import com.edushare.core.ui.theme.SpacingMD
import com.edushare.core.ui.theme.StatusSuccess

/**
 * 课程库：课程列表（FR-014）+ 课程详情（FR-015）+ 章节（FR-016）+ 加入/退出（FR-018）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseScreen(
    initialCourseId: Long? = null,
    joinedOnly: Boolean = false,
    onBack: (() -> Unit)? = null,
    onNavigate: (String) -> Unit = {},
    viewModel: CourseViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // 从课程卡片直达详情：带 initialCourseId 进入时直接打开对应课程，无需先经课程库列表
    LaunchedEffect(initialCourseId) {
        if (initialCourseId != null && initialCourseId > 0) {
            viewModel.openDetail(initialCourseId)
        }
    }

    // 封面选图：从相册选图上传到 COS course_intro/ 文件夹
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.uploadCover(it.toString()) }
    }

    // 每次重新可见时刷新课程列表（用列表刷新，不碰详情）；详情直达模式不触发，避免与 openDetail 竞争
    LaunchedEffect(joinedOnly) { viewModel.setJoinedOnly(joinedOnly) }
    OnResume { if (initialCourseId == null && state.detail == null) viewModel.load() }

    // 操作结果（加入/退出课程）以 Snackbar 浮出提示，几秒后自动消失
    LaunchedEffect(state.actionMessage) {
        state.actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // 退出成功后自动从详情返回课程列表（详情直达模式则返回上一页）
    LaunchedEffect(state.navigateBack) {
        if (state.navigateBack) {
            viewModel.onNavigatedBack()
            if (onBack != null) onBack() else viewModel.backToList()
        }
    }

    // 退出二次确认弹窗
    state.pendingLeave?.let { course ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelLeave() },
            title = { Text("退出课程") },
            text = { Text("确定要退出《${course.name}》吗？退出后不影响已入库的笔记和知识内容。") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmLeave() }) { Text("确定退出") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelLeave() }) { Text("取消") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.detail == null && initialCourseId == null) "课程库" else "课程详情") },
                navigationIcon = {
                    if (state.detail != null) {
                        TextButton(onClick = {
                            if (onBack != null) onBack() else viewModel.backToList()
                        }) { Text("返回") }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (state.detail != null) {
            CourseDetail(state, viewModel, Modifier.padding(padding), onPickCover = { coverPicker.launch("image/*") },
                onOpenNote = { id -> onNavigate(com.edushare.core.navigation.Routes.contentViewer("note", id)) })
        } else if (initialCourseId != null) {
            // 详情直达：详情加载中，只显示加载态，绝不闪现课程库列表
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.error != null) {
                        Text(state.error!!, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.openDetail(initialCourseId) }) { Text("重试") }
                            if (onBack != null) {
                                OutlinedButton(onClick = { onBack() }) { Text("返回") }
                            }
                        }
                    } else {
                        CircularProgressIndicator()
                        Text("正在加载课程详情…", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            CourseList(state, viewModel, Modifier.padding(padding))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseList(state: CourseState, viewModel: CourseViewModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        // 搜索区：低边框输入框 + 轻量筛选，减少后台管理系统的表单感
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 16.dp)
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = state.searchKeyword,
                    onValueChange = { viewModel.setSearchKeyword(it) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) { innerTextField ->
                    if (state.searchKeyword.isEmpty()) {
                        Text("搜索课程名或老师名",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    innerTextField()
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !state.exactMatch,
                onClick = { viewModel.setExactMatch(false) },
                label = { Text("模糊") },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                border = null
            )
            FilterChip(
                selected = state.exactMatch,
                onClick = { viewModel.setExactMatch(true) },
                label = { Text("精确") },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                border = null
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (state.searchKeyword.isBlank()) "共 ${state.courses.size} 门"
                else "命中 ${state.filteredCourses.size} 门",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = PagePadding, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            verticalArrangement = Arrangement.spacedBy(CardGap)
        ) {
            state.error?.let { err -> item(span = { GridItemSpan(2) }) { ErrorBanner(err, onRetry = { viewModel.load() }) } }
            if (state.filteredCourses.isEmpty() && !state.loading) {
                item(span = { GridItemSpan(2) }) {
                    EmptyState(
                        message = if (state.searchKeyword.isBlank()) "暂无课程\n可在「我的」页导入学习通课程"
                        else "没有匹配的课程\n试试「模糊」匹配或换个关键词",
                        icon = if (state.searchKeyword.isBlank()) Icons.Default.MenuBook else Icons.Default.Search
                    )
                }
            }
            gridItems(state.filteredCourses, key = { it.id }) { course ->
                CourseGridCard(
                    name = course.name,
                    teacher = course.teacher,
                    semester = course.semester,
                    joined = course.joined,
                    coverUrl = course.coverUrl,
                    onClick = { viewModel.openDetail(course.id) }
                )
            }
            item(span = { GridItemSpan(2) }) {
                TextButton(onClick = { viewModel.load() }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.loading) "加载中…" else "刷新课程",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseDetail(state: CourseState, viewModel: CourseViewModel, modifier: Modifier = Modifier,
                         onPickCover: () -> Unit = {}, onOpenNote: (Long) -> Unit = {}) {
    val course = state.detail ?: return
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(PagePadding), verticalArrangement = Arrangement.spacedBy(SpacingMD)) {
        item {
            // 独立视觉布局：大尺寸封面在上，课程名/辅助信息在下，弱化卡片边框
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier.fillMaxWidth().height(200.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (!course.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = course.coverUrl,
                            contentDescription = "课程封面",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // 无封面课程：与课程卡片同源的学科主题构图，详情与列表视觉一致
                        CourseCover(course.name, Modifier.matchParentSize())
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        course.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    if (course.joined) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = StatusSuccess.copy(alpha = 0.12f)
                        ) {
                            Text("已加入", color = StatusSuccess,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val meta = listOfNotNull(course.teacher, course.semester).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    "${state.memberCount} 位同学 · ${if (course.status == 1) "正常开课" else "已归档"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onPickCover) {
                    Text(if (course.coverUrl.isNullOrBlank()) "上传课程封面" else "更换课程封面",
                        color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item { Text("课程章节", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        if (state.chapters.isEmpty()) {
            item { Text("暂无章节", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(state.chapters, key = { it.id }) { ch ->
            ListItem(
                headlineContent = { Text(ch.name) },
                supportingContent = { Text("顺序 ${ch.sortOrder}") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }

        // AI 一键总结（后端缓存持久化，同内容不重复烧 token）
        item {
            OutlinedButton(
                onClick = { viewModel.generateNoteSummary() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.summaryGenerating
            ) {
                if (state.summaryGenerating) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("AI 正在总结…")
                } else {
                    Text("✦ AI 一键总结本课程笔记")
                }
            }
        }
        state.noteSummary?.let { summary ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("✦ AI 课程笔记总结", style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (summary.diagnosis.isNotBlank()) {
                            Text(summary.diagnosis, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface)
                        }
                        val meta = buildString {
                            summary.modelName?.let { append("模型：$it") }
                            if (summary.cached) { if (isNotEmpty()) append(" · "); append("缓存结果") }
                        }
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // 关联笔记：本课程已审核公开的笔记
        item {
            Text("关联笔记（${state.relatedNotes.size}）", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        if (state.relatedNotes.isEmpty()) {
            item { Text("暂无已审核公开的笔记", color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall) }
        }
        items(state.relatedNotes, key = { it.id }) { note ->
            NoteFeedCard(
                title = note.title,
                excerpt = AttachmentCodec.preview(note.content, 60),
                coverUrl = AttachmentCodec.firstImageUrl(note.content),
                authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                authorAvatarUrl = note.authorAvatar,
                likeCount = note.likeCount.toInt(),
                liked = note.liked,
                onLike = { viewModel.toggleLike(note.id) },
                onClick = { onOpenNote(note.id) }
            )
        }

        // 已加入则不显示加入按钮；未加入显示加入按钮
        item {
            if (course.joined) {
                OutlinedButton(
                    onClick = { viewModel.requestLeave(course) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("退出课程") }
            } else {
                Button(onClick = { viewModel.join(course.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("加入课程")
                }
            }
        }
        state.error?.let { err -> item { ErrorBanner(err) } }
    }
}
