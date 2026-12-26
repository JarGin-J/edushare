package com.edushare.app.userhome

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.components.FullScreenLoading
import com.edushare.core.ui.components.NoteFeedCard

/**
 * 他人用户主页：顶部作者信息 + 关注按钮，Tab 切换「发布的笔记 / 公开收藏夹」。
 * 纯只读展示，所有数据走真实接口；点击笔记进内容查看页。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserHomeScreen(
    userId: Long,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    viewModel: UserHomeViewModel = hiltViewModel()
) {
    LaunchedEffect(userId) { viewModel.load(userId) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.user?.displayName ?: "用户主页") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } }
            )
        }
    ) { padding ->
        if (state.loading) {
            FullScreenLoading(modifier = Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 作者信息卡
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val user = state.user
                        if (!user?.avatar.isNullOrBlank()) {
                            AsyncImage(
                                model = user!!.avatar, contentDescription = "头像",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text((user?.displayName ?: "用").take(1), fontSize = 24.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(user?.displayName ?: "智学汇用户", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (!user?.bio.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(user!!.bio!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(12.dp))
                        if (!state.isSelf) {
                            Button(onClick = { viewModel.toggleFollow() }) {
                                Text(if (state.following) "已关注" else "关注")
                            }
                        }
                    }
                }
            }

            // 发布的笔记
            item {
                Text("发布的笔记", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp))
            }
            if (state.notes.isEmpty()) {
                item { EmptyState(message = "TA 还没有发布公开笔记") }
            } else {
                items(state.notes) { note ->
                    NoteFeedCard(
                        title = note.title,
                        excerpt = com.edushare.core.common.AttachmentCodec.preview(note.content, 80),
                        coverUrl = com.edushare.core.common.AttachmentCodec.firstImageUrl(note.content),
                        authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                        authorAvatarUrl = note.authorAvatar,
                        likeCount = note.likeCount.toInt(),
                        liked = note.liked,
                        onLike = { viewModel.toggleLike(note.id) },
                        onClick = { onOpenNote(note.id) }
                    )
                }
            }

            // 公开收藏夹
            item {
                Text("公开收藏夹", fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp))
            }
            if (state.favorites.isEmpty()) {
                item { EmptyState(message = "TA 还没有公开收藏夹") }
            } else {
                items(state.favorites) { fav ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(fav.name, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                val desc = fav.description
                                if (!desc.isNullOrBlank()) {
                                    Text(desc, fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
