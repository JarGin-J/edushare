package com.edushare.app.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.FullScreenLoading

/** 站内消息中心：插眼笔记有新评论时生成的未读提醒。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationScreen(
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    viewModel: NotificationViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(1500)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("消息中心") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    TextButton(onClick = { viewModel.markAllRead() }) { Text("全部已读") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when {
                state.loading -> FullScreenLoading()
                state.items.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    com.edushare.core.ui.components.EmptyState(
                        "插眼笔记有新评论、关注的用户发布新笔记时会在这里提醒你",
                        icon = Icons.Default.Notifications
                    )
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.items, key = { it.id }) { item ->
                        NotificationRow(item = item, onClick = {
                            if (!item.read) viewModel.markRead(item.id)
                            item.noteId?.let { onOpenNote(it) }
                        })
                    }
                }
            }
            state.message?.let { msg ->
                Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text(msg) }
            }
        }
    }
}

@Composable
private fun NotificationRow(
    item: com.edushare.domain.model.AppNotification,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (item.read)
                MaterialTheme.colorScheme.surface
            else
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        )
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (item.type == "SYSTEM") "系" else (item.actorName ?: "用").take(1),
                        color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when (item.type) {
                        "PUBLISH" -> "你关注的 ${item.actorName ?: "用户"} 发布了新笔记《${item.noteTitle ?: "笔记"}》"
                        "AUDIT" -> "审核通知：《${item.noteTitle ?: "内容"}》${item.commentContent ?: "状态已更新"}"
                        "SYSTEM" -> item.commentContent ?: "系统消息"
                        else -> "${item.actorName ?: "有用户"} 评论了你插眼的笔记《${item.noteTitle ?: "笔记"}》"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (item.read) FontWeight.Normal else FontWeight.Bold
                )
                if (item.type != "PUBLISH" && item.type != "SYSTEM") {
                    item.commentContent?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
                item.createdAt?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(if (it.length >= 16) it.substring(0, 16).replace('T', ' ') else it,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
            if (!item.read) {
                Spacer(Modifier.width(6.dp))
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(8.dp)) {}
            }
        }
    }
}
