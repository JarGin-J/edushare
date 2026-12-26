package com.edushare.feature.knowledge

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.*

/** 可见性中文标签 */
private fun visLabel(v: String) = when (v.uppercase()) {
    "PUBLIC" -> "公共共享"
    "SHARED" -> "指定共享"
    else -> "私有"
}

private fun visColor(v: String) = when (v.uppercase()) {
    "PUBLIC" -> Color(0xFF26A69A)
    "SHARED" -> Color(0xFFFF8A3D)
    else -> Color(0xFF9A9A9A)
}

/** 收藏夹（合集）：首页(我创建+别人共享，可筛选) → 点击进详情；创建者可设分享权限。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit = {},
    viewModel: FavoritesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newVis by remember { mutableStateOf("PRIVATE") }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        if (state.message != null) { kotlinx.coroutines.delay(1500); viewModel.clearMessage() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.openedId == null) "收藏夹" else "收藏夹详情") },
                navigationIcon = {
                    IconButton(onClick = { if (state.openedId != null) viewModel.backToList() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    if (state.openedId == null) {
                        IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, "新建收藏夹") }
                    } else {
                        state.favorites.firstOrNull { it.id == state.openedId }?.let { fav ->
                            if (fav.myPermission == "OWNER") {
                                if (fav.isDefault != 1) {
                                    IconButton(onClick = {
                                        renameText = fav.name; showRename = true
                                    }) { Icon(Icons.Default.Edit, "改名") }
                                    IconButton(onClick = { showDeleteConfirm = true }) {
                                        Icon(Icons.Default.Delete, "删除收藏夹")
                                    }
                                }
                                IconButton(onClick = { viewModel.openShare(fav) }) { Icon(Icons.Default.Share, "分享设置") }
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (state.openedId == null) {
                FloatingActionButton(onClick = { showCreate = true }) { Icon(Icons.Default.CreateNewFolder, "新建") }
            }
        }
    ) { padding ->
        if (state.openedId == null) {
            FavoritesHome(state, viewModel, Modifier.padding(padding))
        } else {
            FavoriteDetail(state, viewModel, onNavigate, Modifier.padding(padding))
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建收藏夹") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("合集名称") }, singleLine = true)
                    Text("可见性", style = MaterialTheme.typography.labelMedium)
                    Row {
                        listOf("PRIVATE" to "私有", "PUBLIC" to "公共共享", "SHARED" to "指定共享").forEach { (v, label) ->
                            FilterChip(
                                selected = newVis == v,
                                onClick = { newVis = v },
                                label = { Text(label) },
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.create(newName, null, newVis)
                    newName = ""; newVis = "PRIVATE"; showCreate = false
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } }
        )
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("修改收藏夹名称") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("合集名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.openedId?.let { viewModel.rename(it, renameText) }
                    showRename = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("取消") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除收藏夹") },
            text = { Text("确定删除该收藏夹吗？其中的内容不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    state.openedId?.let { viewModel.delete(it) }
                    showDeleteConfirm = false
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") } }
        )
    }

    if (state.shareTarget != null) {
        ShareDialog(state, viewModel)
    }
}

@Composable
private fun FavoritesHome(state: FavoritesState, viewModel: FavoritesViewModel, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        // 筛选 Chips
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "全部", "PRIVATE" to "私有", "PUBLIC" to "公共共享", "SHARED" to "指定共享").forEach { (v, label) ->
                FilterChip(
                    selected = state.filter == v,
                    onClick = { viewModel.setFilter(v) },
                    label = { Text(label) }
                )
            }
        }
        state.error?.let { ErrorBanner(it, onRetry = { viewModel.load() }) }
        state.message?.let { SuccessNotice(it) }

        if (state.favorites.isEmpty() && !state.loading) {
            EmptyState("还没有收藏夹，点右上角 + 新建一个合集。", icon = Icons.Default.Folder)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.favorites, key = { it.id }) { fav ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.open(fav.id) },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = visColor(fav.visibility).copy(alpha = 0.12f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Folder, null,
                                        tint = visColor(fav.visibility), modifier = Modifier.size(24.dp))
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(fav.name, style = MaterialTheme.typography.titleMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${visLabel(fav.visibility)} · ${fav.description ?: "暂无简介"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    color = visColor(fav.visibility).copy(alpha = 0.14f),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        when (fav.myPermission) { "OWNER" -> "我创建的"; "EDIT" -> "可编辑"; else -> "仅查看" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = visColor(fav.visibility),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteDetail(state: FavoritesState, viewModel: FavoritesViewModel, onNavigate: (String) -> Unit, modifier: Modifier) {
    val fav = state.favorites.firstOrNull { it.id == state.openedId }
    val canEdit = fav?.myPermission == "OWNER" || fav?.myPermission == "EDIT"
    Column(modifier.fillMaxSize()) {
        state.error?.let { ErrorBanner(it, onRetry = { state.openedId?.let { viewModel.open(it) } }) }
        state.message?.let { SuccessNotice(it) }

        if (state.items.isEmpty() && !state.loading) {
            EmptyState("这个收藏夹还是空的。到知识库/发现页点收藏图标加入内容。", icon = Icons.Default.FavoriteBorder)
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.items, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (item.itemType == "FILE") Icons.Default.Description else Icons.Default.Article,
                            null, tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title ?: "${item.itemType} #${item.itemId}", style = MaterialTheme.typography.titleSmall)
                            Text(item.itemType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (canEdit) {
                            IconButton(onClick = { viewModel.togglePin(item) }) {
                                Icon(Icons.Default.PushPin, "置顶", tint = if (item.pinned) Color(0xFFFF8F00) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (item.itemType == "FILE" || item.itemType == "KNOWLEDGE" || item.itemType == "NOTE") {
                            IconButton(onClick = {
                                if (item.itemType == "FILE") onNavigate(Routes.docViewer(item.itemId, item.title ?: "文档"))
                                else onNavigate(Routes.contentViewer(
                                    if (item.itemType == "NOTE") "note" else "knowledge", item.itemId
                                ))
                            }) { Icon(Icons.Default.Visibility, "查看") }
                        }
                        if (canEdit) {
                            IconButton(onClick = { viewModel.remove(item) }) { Icon(Icons.Default.Delete, "移除") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareDialog(state: FavoritesState, viewModel: FavoritesViewModel) {
    AlertDialog(
        onDismissRequest = { viewModel.closeShare() },
        title = { Text("分享设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("可见性", style = MaterialTheme.typography.labelMedium)
                Row {
                    listOf("PRIVATE" to "私有", "PUBLIC" to "公共共享", "SHARED" to "指定共享").forEach { (v, label) ->
                        FilterChip(
                            selected = state.shareVisibility == v,
                            onClick = { viewModel.setShareVisibility(v) },
                            label = { Text(label) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
                Text("权限", style = MaterialTheme.typography.labelMedium)
                Row {
                    listOf("VIEW" to "仅查看", "EDIT" to "可编辑").forEach { (p, label) ->
                        FilterChip(
                            selected = state.sharePermission == p,
                            onClick = { viewModel.setSharePermission(p) },
                            label = { Text(label) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
                if (state.shareVisibility == "SHARED") {
                    Text("选择共享用户", style = MaterialTheme.typography.labelMedium)
                    if (state.candidates.isEmpty()) {
                        Text("暂无可共享的用户", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.candidates.forEach { u ->
                            Row(Modifier.fillMaxWidth().clickable { viewModel.toggleCandidate(u.id) }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = state.selectedUserIds.contains(u.id), onCheckedChange = { viewModel.toggleCandidate(u.id) })
                                Text("${u.nickname ?: u.username} (@${u.username})")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { viewModel.saveShare() }) { Text("保存") } },
        dismissButton = { TextButton(onClick = { viewModel.closeShare() }) { Text("取消") } }
    )
}
