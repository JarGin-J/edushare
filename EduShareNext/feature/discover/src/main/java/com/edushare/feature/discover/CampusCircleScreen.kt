package com.edushare.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.components.LoadingBox
import com.edushare.core.ui.components.SuccessNotice
import com.edushare.domain.model.CampusPost

/** 校园圈（校园贴吧）：认证用户可发帖，支持本校/全校园切换 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusCircleScreen(
    onBack: () -> Unit,
    mineOnly: Boolean = false,
    viewModel: CampusCircleViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(mineOnly) { if (mineOnly != state.mineOnly) viewModel.loadPosts(state.onlySchool, mineOnly) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (mineOnly) "我的校园圈" else "校园圈") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    TextButton(onClick = { viewModel.loadPosts(!state.onlySchool) }) {
                        Text(if (state.onlySchool) "本校" else "全校园")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // 发帖区（仅认证用户可见）
            if (state.canPost) {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        OutlinedTextField(
                            value = state.draft,
                            onValueChange = { viewModel.setDraft(it) },
                            placeholder = { Text("分享校园生活、经验、提问…") },
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 3
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.publish() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = state.draft.isNotBlank()
                        ) {
                            Icon(Icons.Default.Send, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("发布")
                        }
                    }
                }
            } else {
                Surface(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("完成学校认证后即可发帖", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp))
                }
            }

            state.error?.let { ErrorBanner(it, onRetry = { viewModel.loadPosts() }) }
            state.message?.let { SuccessNotice(it) }

            if (state.loading && state.posts.isEmpty()) {
                LoadingBox()
            } else if (state.posts.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("校园圈还没有帖子，来发第一条吧", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.posts, key = { it.id }) { post ->
                        CampusPostCard(post, onDelete = { viewModel.deletePost(post.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusPostCard(post: CampusPost, onDelete: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text((post.authorNickname ?: "同").take(1), fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorNickname ?: "同学", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold)
                    post.createdAt?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (post.visibility == "ALL") {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text("全校园", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(post.content, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
