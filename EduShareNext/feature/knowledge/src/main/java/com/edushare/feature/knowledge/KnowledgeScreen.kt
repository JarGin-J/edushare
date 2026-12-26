package com.edushare.feature.knowledge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.lifecycle.OnResume
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.*
import androidx.compose.ui.Alignment
import com.edushare.domain.model.KnowledgeItem

/**
 * 知识库：按课程分组 + 三位置置顶标识 + 收藏到合集 + 详情。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgeScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: KnowledgeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResume { viewModel.search(); viewModel.loadFavorites() }
    var showFavDialog by remember { mutableStateOf<KnowledgeItem?>(null) }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(1500)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.detail == null) "知识库" else "知识详情") },
                actions = {
                    IconButton(onClick = { onNavigate(Routes.FAVORITES) }) {
                        Icon(Icons.Default.Folder, "收藏夹")
                    }
                },
                navigationIcon = {
                    if (state.detail != null) {
                        IconButton(onClick = { viewModel.closeDetail() }) { Icon(Icons.Default.ArrowBack, "返回") }
                    }
                }
            )
        }
    ) { padding ->
        if (state.detail == null) {
            // 我的笔记已在「发现」页；知识库页只展示已入库内容
            KnowledgeList(state, viewModel, Modifier.padding(padding), onShowFav = { showFavDialog = it },
                onOpen = { item -> onNavigate(Routes.contentViewer("knowledge", item.id)) })
        } else {
            KnowledgeDetail(
                state, viewModel, Modifier.padding(padding), onShowFav = { showFavDialog = it },
                onOpenViewer = { fid, name -> onNavigate(Routes.docViewer(fid, name)) }
            )
        }
    }

    showFavDialog?.let { item ->
        FavoritePickerDialog(
            favorites = state.favorites,
            onDismiss = { showFavDialog = null },
            onPick = { fid -> viewModel.addToFavorite(fid, item); showFavDialog = null },
            onCreate = { name -> viewModel.createFavoriteAndAdd(name, item); showFavDialog = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KnowledgeList(
    state: KnowledgeState, viewModel: KnowledgeViewModel, modifier: Modifier = Modifier,
    onShowFav: (KnowledgeItem) -> Unit, onOpen: (KnowledgeItem) -> Unit
) {
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.keyword, onValueChange = { viewModel.setKeyword(it) },
                    label = { Text("检索知识内容") }, modifier = Modifier.weight(1f), singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) }
                )
                Button(onClick = { viewModel.search() }, modifier = Modifier.height(56.dp)) { Text("搜索") }
            }
        }
        state.error?.let { item { ErrorBanner(it, onRetry = { viewModel.search() }) } }
        state.message?.let { item { SuccessNotice(it) } }
        if (state.loading) { item { LoadingBox() } }
        if (state.results.isEmpty() && !state.loading) {
            item { EmptyState("暂无知识内容。合规分享的笔记审核通过并入库后会显示在这里。", icon = Icons.Default.MenuBook) }
        }
        state.groups.forEach { group ->
            item {
                SectionHeader(
                    title = group.courseName,
                    subtitle = "${group.items.size} 条知识",
                    icon = Icons.Default.Class
                )
            }
            items(group.items, key = { "g-${it.id}" }) { item ->
                KnowledgeCard(item, viewModel, onShowFav, onOpen)
            }
        }
    }
}

/** 我的笔记列表：作者自己的笔记（含私有/待审核），点击进统一查看页 */
@Composable
private fun MyNotesList(state: KnowledgeState, viewModel: KnowledgeViewModel, modifier: Modifier = Modifier, onOpen: (com.edushare.domain.model.Note) -> Unit) {
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(
                value = state.keyword, onValueChange = { viewModel.setKeyword(it) },
                label = { Text("搜索我的笔记") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { IconButton(onClick = { viewModel.loadMyNotes() }) { Icon(Icons.Default.Search, "搜索") } }
            )
        }
        state.error?.let { item { ErrorBanner(it, onRetry = { viewModel.loadMyNotes() }) } }
        if (state.loading) { item { LoadingBox() } }
        if (state.myNotes.isEmpty() && !state.loading) {
            item { EmptyState("还没有笔记。去笔记模块写一条吧。", icon = Icons.Default.MenuBook) }
        }
        items(state.myNotes, key = { it.id }) { note ->
            Card(modifier = Modifier.fillMaxWidth(), onClick = { onOpen(note) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    val status = when {
                        note.visibility == "PRIVATE" -> "私有"
                        note.auditStatus == "PENDING" -> "待审核"
                        note.auditStatus == "APPROVED" -> "已通过"
                        note.auditStatus == "REJECTED" -> "未通过"
                        else -> "共享"
                    }
                    val color = when (status) {
                        "待审核" -> Color(0xFFF57C00)
                        "已通过" -> Color(0xFF2E7D32)
                        "未通过" -> Color(0xFFC62828)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    BrandTag(status, color = color)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KnowledgeCard(item: KnowledgeItem, viewModel: KnowledgeViewModel, onShowFav: (KnowledgeItem) -> Unit, onOpen: (KnowledgeItem) -> Unit = {}) {
    Card(
        modifier = Modifier.fillMaxWidth(), onClick = { onOpen(item) },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.pinGlobal) {
                    BrandTag("知识库置顶", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                }
                if (item.pinCourse) {
                    BrandTag("课程置顶", color = MaterialTheme.colorScheme.secondary)
                }
            }
            Spacer(Modifier.height(if (item.pinGlobal || item.pinCourse) 8.dp else 0.dp))
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            item.content?.let { Text(it.take(100), style = MaterialTheme.typography.bodySmall, maxLines = 2) }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("v${item.version}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { viewModel.togglePin(item, "GLOBAL") }) {
                    Icon(Icons.Default.PushPin, "知识库置顶",
                        tint = if (item.pinGlobal) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onShowFav(item) }) {
                    Icon(Icons.Default.FavoriteBorder, "收藏")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KnowledgeDetail(
    state: KnowledgeState, viewModel: KnowledgeViewModel, modifier: Modifier = Modifier,
    onShowFav: (KnowledgeItem) -> Unit, onOpenViewer: (Long, String) -> Unit
) {
    val item = state.detail ?: return
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("版本 v${item.version}　·　长期保存", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onShowFav(item) }) { Icon(Icons.Default.FavoriteBorder, null); Spacer(Modifier.width(4.dp)); Text("收藏") }
                        item.sourceFileId?.let { fid ->
                            OutlinedButton(onClick = { onOpenViewer(fid, item.title) }) { Icon(Icons.Default.Description, null); Spacer(Modifier.width(4.dp)); Text("查看原文件") }
                        }
                    }
                }
            }
        }
        item { SectionHeader("知识内容", icon = Icons.Default.Article) }
        item { Text(item.content.orEmpty(), style = MaterialTheme.typography.bodyMedium) }
        item { SectionHeader("置顶设置", icon = Icons.Default.PushPin) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = item.pinGlobal, onClick = { viewModel.togglePin(item, "GLOBAL") }, label = { Text("知识库置顶") }, leadingIcon = { Icon(Icons.Default.PushPin, null) })
                FilterChip(selected = item.pinCourse, onClick = { viewModel.togglePin(item, "COURSE") }, label = { Text("课程内置顶") }, leadingIcon = { Icon(Icons.Default.PushPin, null) })
            }
        }
        item { SectionHeader("关联知识点", icon = Icons.Default.AccountTree) }
        if (state.related.isEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.AccountTree, null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("暂无关联知识点，导入更多笔记后自动沉淀",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        items(state.related, key = { it.id }) { r ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        // 版本标识：关联知识可能已迭代，标注版本避免误读
                        Surface(
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text("v${r.version}", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    r.content?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it.take(80), style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    r.courseName?.let {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Class, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(it, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        state.error?.let { item { ErrorBanner(it) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritePickerDialog(
    favorites: List<com.edushare.domain.model.Favorite>,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
    onCreate: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("收藏到合集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (favorites.isEmpty()) {
                    Text("还没有收藏夹，输入名称新建一个：", style = MaterialTheme.typography.bodySmall)
                } else {
                    favorites.forEach { fav ->
                        TextButton(onClick = { onPick(fav.id) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Folder, null)
                            Spacer(Modifier.width(8.dp))
                            Text(fav.name, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                        }
                    }
                    HorizontalDivider()
                    Text("或新建收藏夹：", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("新收藏夹名称") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (newName.isNotBlank()) onCreate(newName.trim()) }) { Text("新建并收藏") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
