package com.edushare.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.edushare.core.common.AttachmentCodec
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.ContentSectionTitle
import com.edushare.core.ui.components.ContentTab
import com.edushare.core.ui.theme.CardGap
import com.edushare.core.ui.theme.ListPadding
import com.edushare.core.ui.theme.ListVerticalPadding
import com.edushare.core.ui.theme.PagePadding
import com.edushare.core.ui.components.CourseGridCard
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.components.FullScreenError
import com.edushare.core.ui.components.NoteCardSkeleton
import com.edushare.core.ui.components.NoteFeedCard
import com.edushare.core.ui.lifecycle.OnResume
import com.edushare.domain.model.SocialUser

/**
 * 发现页（首页）：顶部三个内容 Tab——笔记广场 / 关注·插眼 / 课程广场。
 * 四态完整：首次 Loading / 内容 Success / 空 Empty / 异常 Error（带重试）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // 同步当前 tab 到全局状态，供 MainActivity 底部「+」按钮判断（校园圈 tab 下改为发帖入口）
    LaunchedEffect(state.tab) {
        com.edushare.core.navigation.DiscoverTabState.currentTab = state.tab
    }
    DisposableEffect(Unit) {
        onDispose { com.edushare.core.navigation.DiscoverTabState.currentTab = 0 }
    }

    // 仅在已有数据时静默刷新；首次加载由 init 负责，避免重复请求
    OnResume {
        viewModel.refreshUnreadCount()
        if (state.loadedOnce) viewModel.search()
    }

    // 关注/取消关注等操作提示自动消失
    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(1500)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                // 品牌行：品牌名 + 消息入口（收藏夹等入口统一收敛到「我的」页，减少顶部按钮）
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "智学汇",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(6.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onNavigate(Routes.NOTIFICATIONS) }) {
                        Icon(
                            if (state.unreadCount > 0) Icons.Default.Notifications else Icons.Default.NotificationsNone,
                            "消息中心",
                            tint = if (state.unreadCount > 0) Color(0xFFFF244F) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 搜索行：暖灰胶囊输入框 + 文字搜索按钮
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f).height(40.dp)
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f)) {
                                if (state.keyword.isEmpty()) {
                                    val hint = when (state.tab) {
                                        0 -> "搜索共享笔记"
                                        1 -> "搜索用户"
                                        else -> "搜索课程"
                                    }
                                    Text(hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BasicTextField(
                                    value = state.keyword,
                                    onValueChange = { viewModel.setKeyword(it) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (state.keyword.isNotEmpty()) {
                                Icon(Icons.Default.Close, "清除",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp).clickable {
                                        viewModel.setKeyword("")
                                        viewModel.search()
                                    })
                            }
                        }
                    }
                    TextButton(onClick = { viewModel.search() }) {
                        Text("搜索", color = MaterialTheme.colorScheme.primary)
                    }
                }

                // 分类：推荐 / 关注 / 课程（与 ViewModel 的 tab 索引 0/1/2 对应）
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContentTab("推荐", state.tab == 0) { viewModel.setTab(0) }
                    ContentTab("关注", state.tab == 1) { viewModel.setTab(1) }
                    ContentTab("课程", state.tab == 2) { viewModel.setTab(2) }
                    ContentTab("校园圈", state.tab == 3) { viewModel.setTab(3) }
                }
                // 统一学校范围筛选：本校 / 全高校（作用于推荐/关注/课程/校园圈四个 Tab）
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.onlySchool,
                        onClick = { viewModel.setOnlySchool(true) },
                        label = { Text("本校", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = !state.onlySchool,
                        onClick = { viewModel.setOnlySchool(false) },
                        label = { Text("全高校", fontSize = 12.sp) }
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            }
        }
    ) { padding ->
        // 下拉刷新：推荐/关注/课程三 Tab 共用，force=true 绕过缓存
        // 只用默认 indicator（单个刷新条），不再叠加 LinearProgressIndicator 避免双条
        PullToRefreshBox(
            isRefreshing = state.refreshing || state.loading,
            onRefresh = { viewModel.search(force = true) },
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
            when {
                // ① 首次加载：骨架屏
                state.loading && !state.loadedOnce -> {
                    if (state.tab == 1) {
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            repeat(5) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Box(Modifier.fillMaxWidth(0.5f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                                        Spacer(Modifier.height(8.dp))
                                        Box(Modifier.fillMaxWidth(0.3f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
                            horizontalArrangement = Arrangement.spacedBy(CardGap),
                            verticalItemSpacing = CardGap,
                            userScrollEnabled = false
                        ) {
                            items(6) { idx -> NoteCardSkeleton(coverHeight = 100 + ((idx * 13) % 50)) }
                        }
                    }
                }

                // ② 异常且无数据：整屏错误 + 重试（统一状态反馈组件）
                state.error != null && state.isEmpty -> {
                    FullScreenError(message = state.error.orEmpty(), onRetry = { viewModel.search() })
                }

                // ③ 空数据
                state.isEmpty -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (state.tab) {
                            0 -> EmptyState(
                                "暂无共享笔记。\n同学分享的笔记通过审核后会出现在这里。",
                                icon = Icons.Default.MenuBook,
                                actionText = "刷新",
                                onAction = { viewModel.search() }
                            )
                            1 -> EmptyState(
                                if (state.keyword.isBlank())
                                    "还没有关注用户或插眼笔记。\n搜索框可找用户关注；在笔记详情点「插眼」订阅评论更新。"
                                else "没有找到匹配的用户，换个关键词试试。",
                                icon = Icons.Default.Person,
                                actionText = if (state.keyword.isBlank()) "刷新" else null,
                                onAction = { viewModel.search() }
                            )
                            else -> EmptyState(
                                "暂无课程。\n可在「我的」页导入学习通课程。",
                                icon = Icons.Default.MenuBook,
                                actionText = "刷新",
                                onAction = { viewModel.search() }
                            )
                        }
                    }
                }

                // ④ 关注页：上方横向关注头像 + 下方「稍后阅读」插眼笔记瀑布流
                // 关注列表不再逐行占据纵向空间，给内容流留出更多展示区域
                state.tab == 1 -> {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
                        horizontalArrangement = Arrangement.spacedBy(CardGap),
                        verticalItemSpacing = CardGap
                    ) {
                        if (state.loading) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                            }
                        }
                        if (state.socialUsers.isNotEmpty()) {
                            if (state.keyword.isBlank()) {
                                // 已关注用户：横向头像列表，点击头像查看该用户动态（不占纵向空间）
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    ContentSectionTitle("关注动态")
                                }
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        "点击头像查看 Ta 的最新笔记",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    FollowingAvatarRow(
                                        users = state.socialUsers,
                                        onOpenUser = { viewModel.openAuthorNotes(it) }
                                    )
                                }
                            } else {
                                // 搜索用户结果：保留逐行列表与关注/取消关注按钮，不能退化成头像
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    ContentSectionTitle("搜索结果")
                                }
                                state.socialUsers.forEach { user ->
                                    item(span = StaggeredGridItemSpan.FullLine) {
                                        SocialUserRow(
                                            user = user,
                                            following = state.followingIds.contains(user.id),
                                            onToggleFollow = { viewModel.toggleFollow(user.id) },
                                            onOpenNotes = { viewModel.openAuthorNotes(user) }
                                        )
                                    }
                                }
                            }
                        }
                        if (state.watchedNotes.isNotEmpty()) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ContentSectionTitle("稍后阅读")
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    "插眼的笔记有新评论时会提醒你",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(state.watchedNotes, key = { "w-${it.id}" }) { note ->
                                NoteFeedCard(
                                    title = note.title,
                                    excerpt = AttachmentCodec.preview(note.content, 60),
                                    coverUrl = AttachmentCodec.firstImageUrl(note.content),
                                    authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                                    authorAvatarUrl = note.authorAvatar,
                                    likeCount = note.likeCount.toInt(),
                                    liked = note.liked,
                                    onLike = { viewModel.toggleLike(note.id) },
                                    onClick = { onNavigate(Routes.contentViewer("note", note.id)) }
                                )
                            }
                        }
                    }
                }

                // ⑤ 课程广场：课程网格
                state.tab == 2 -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(PagePadding),
                        horizontalArrangement = Arrangement.spacedBy(CardGap),
                        verticalArrangement = Arrangement.spacedBy(CardGap)
                    ) {
                        if (state.loading) {
                            item(span = { GridItemSpan(2) }) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
                            }
                        }
                        state.error?.let { err ->
                            item(span = { GridItemSpan(2) }) {
                                ErrorBanner(err, onRetry = { viewModel.search() })
                            }
                        }
                        gridItems(state.courses, key = { it.id }) { course ->
                            CourseGridCard(
                                name = course.name,
                                teacher = course.teacher,
                                semester = course.semester,
                                joined = course.joined,
                                coverUrl = course.coverUrl,
                                onClick = { onNavigate(Routes.courseDetail(course.id)) }
                            )
                        }
                    }
                }

                // ⑥ 校园圈：帖子瀑布流（发帖统一走底部「+」按钮）
                state.tab == 3 -> {
                    Column(Modifier.fillMaxSize()) {
                        // 顶部提示：引导用「+」发帖
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = ListPadding, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "点底部「＋」发布校园圈帖子 · 仅认证用户可发",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize().weight(1f),
                            contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
                            horizontalArrangement = Arrangement.spacedBy(CardGap),
                            verticalItemSpacing = CardGap
                        ) {
                            items(
                                viewModel.mergeFeed(state.campusPosts, state.campusAds) { it.id },
                                key = { it.first }
                            ) { entry ->
                                val ad = entry.second as? com.edushare.domain.model.Advertisement
                                if (ad != null) {
                                    NoteFeedCard(
                                        title = ad.title,
                                        excerpt = ad.displayText ?: ad.merchantName,
                                        coverUrl = ad.coverUrl,
                                        authorName = ad.merchantName,
                                        authorAvatarUrl = ad.merchantAvatarUrl,
                                        adBadge = true,
                                        onClick = { onNavigate(Routes.adBrowser(ad.id)) }
                                    )
                                    return@items
                                }
                                val post = entry.second as com.edushare.domain.model.CampusPost
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        onNavigate(Routes.contentViewer("campus", post.id))
                                    },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column {
                                        // 有图片：第一张作为封面（与笔记卡片一致）
                                        val coverUrl = post.imageUrls.firstOrNull()
                                        if (!coverUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = coverUrl,
                                                contentDescription = "帖子封面",
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth().height(140.dp)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            )
                                        }
                                        Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val postAvatar = post.authorAvatar
                                            if (!postAvatar.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = postAvatar,
                                                    contentDescription = post.authorNickname,
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                    modifier = Modifier.size(28.dp).clip(CircleShape)
                                                )
                                            } else {
                                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                                                    modifier = Modifier.size(28.dp)) {
                                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                        Text((post.authorNickname ?: "同").take(1),
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(post.authorNickname ?: "同学", style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1, modifier = Modifier.weight(1f))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        val postTitle = post.title
                                        if (!postTitle.isNullOrBlank()) {
                                            Text(postTitle, style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold, maxLines = 2)
                                            Spacer(Modifier.height(4.dp))
                                        }
                                        Text(post.content, style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 6, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("♡ ${post.likeCount}", style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("💬 ${post.commentCount}", style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    }
                }

                // ⑦ 笔记广场：共享笔记瀑布流
                else -> {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
                        horizontalArrangement = Arrangement.spacedBy(CardGap),
                        verticalItemSpacing = CardGap
                    ) {
                        if (state.loading) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        state.error?.let { err ->
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ErrorBanner(err, onRetry = { viewModel.search() })
                            }
                        }
                        items(
                            viewModel.mergeFeed(state.sharedNotes, state.recommendAds) { it.id },
                            key = { "rec-${it.first}" }
                        ) { entry ->
                            val ad = entry.second as? com.edushare.domain.model.Advertisement
                            if (ad != null) {
                                NoteFeedCard(
                                    title = ad.title,
                                    excerpt = ad.displayText ?: ad.merchantName,
                                    coverUrl = ad.coverUrl,
                                    authorName = ad.merchantName,
                                    authorAvatarUrl = ad.merchantAvatarUrl,
                                    adBadge = true,
                                    onClick = { onNavigate(Routes.adBrowser(ad.id)) }
                                )
                                return@items
                            }
                            val note = entry.second as com.edushare.domain.model.Note
                            NoteFeedCard(
                                title = note.title,
                                excerpt = AttachmentCodec.preview(note.content, 60),
                                coverUrl = AttachmentCodec.firstImageUrl(note.content),
                                authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                                authorAvatarUrl = note.authorAvatar,
                                likeCount = note.likeCount.toInt(),
                                liked = note.liked,
                                onLike = { viewModel.toggleLike(note.id) },
                                onClick = { onNavigate(Routes.contentViewer("note", note.id)) }
                            )
                        }
                    }
                }
            }

            // 操作提示 Snackbar
            state.message?.let { msg ->
                Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text(msg) }
            }

            // 点击关注用户头像：该用户的公开笔记动态（B站动态式）
            state.authorNotesUser?.let { user ->
                Dialog(onDismissRequest = { viewModel.closeAuthorNotes() }) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(user.displayName.take(1), fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${user.displayName}的动态", style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold)
                                    Text("Ta 发布的公开笔记", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { viewModel.closeAuthorNotes() }) {
                                    Icon(Icons.Default.Close, contentDescription = "关闭")
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            when {
                                state.authorNotesLoading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                state.authorNotes.isEmpty() -> EmptyState(message = "Ta 还没有公开发布笔记")
                                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                    state.authorNotes.forEach { note ->
                                        NoteFeedCard(
                                            title = note.title,
                                            excerpt = AttachmentCodec.preview(note.content, 60),
                                            coverUrl = AttachmentCodec.firstImageUrl(note.content),
                                            authorName = user.displayName,
                                            authorAvatarUrl = user.avatar,
                                            modifier = Modifier.padding(vertical = 4.dp),
                                            likeCount = note.likeCount.toInt(),
                                            liked = note.liked,
                                            onLike = { viewModel.toggleLike(note.id) },
                                            onClick = {
                                                viewModel.closeAuthorNotes()
                                                onNavigate(Routes.contentViewer("note", note.id))
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            } // Box
        } // PullToRefreshBox
    }
}

/** 关注用户横向头像列表：只占一行，点击头像查看该用户的公开笔记动态。 */
@Composable
private fun FollowingAvatarRow(
    users: List<SocialUser>,
    onOpenUser: (SocialUser) -> Unit
) {
    // 关注人数有限且已有完整列表，用 Row + 横向滚动即可，避免嵌套 Lazy 容器与 items 作用域歧义
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        users.forEach { user ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(64.dp).clickable { onOpenUser(user) }
            ) {
                val avatar = user.avatar
                if (!avatar.isNullOrBlank()) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = user.displayName,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(52.dp).clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                user.displayName.take(1),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    user.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 关注用户行：头像 + 展示名 + 简介 + 关注按钮（仅搜索结果使用） */
@Composable
private fun SocialUserRow(
    user: SocialUser,
    following: Boolean,
    onToggleFollow: () -> Unit,
    onOpenNotes: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rowAvatar = user.avatar
            if (!rowAvatar.isNullOrBlank()) {
                AsyncImage(
                    model = rowAvatar,
                    contentDescription = user.displayName,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onOpenNotes)
                )
            } else {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp).clickable(onClick = onOpenNotes)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(user.displayName.take(1), fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(user.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                val subtitle = listOfNotNull(
                    user.bio?.takeIf { it.isNotBlank() },
                    if (user.certStatus == "CERTIFIED") "已认证" else null
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            Spacer(Modifier.width(8.dp))
            if (following) {
                OutlinedButton(onClick = onToggleFollow, modifier = Modifier.height(34.dp)) {
                    Text("已关注", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Button(onClick = onToggleFollow, modifier = Modifier.height(34.dp)) {
                    Text("关注", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}



