package com.edushare.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edushare.core.common.AttachmentCodec
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.components.ContentSectionTitle
import com.edushare.core.ui.components.ContentTab
import com.edushare.core.ui.components.CourseGridCard
import com.edushare.core.ui.components.EmptyState
import com.edushare.core.ui.theme.CardGap
import com.edushare.core.ui.theme.ListPadding
import com.edushare.core.ui.theme.ListVerticalPadding
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.components.NoteCardSkeleton
import com.edushare.core.ui.components.NoteFeedCard
import com.edushare.core.ui.lifecycle.OnResume

/**
 * 首页（内容社区形态）：顶部品牌 + 分类 Tab + 双列瀑布流。
 * 推荐流只展示他人已审核通过的共享笔记；无内容时展示知识分类、课程推荐与创作引导（不伪造数据）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit = {},
    onUnreadCount: (Long) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val joinedCourses = state.courses.filter { it.joined }
    // 关注用户 id → 展示名（昵称优先），用于关注流作者栏
    val followingNames = state.followingUsers.associate { it.id to it.displayName }

    // 回到首页时刷新（退课/新分享后内容与课程同步 + 消息未读数）
    OnResume {
        viewModel.load(force = true)
        viewModel.loadUnreadCount()
    }
    LaunchedEffect(state.unreadCount, state.unreadLoaded) {
        if (state.unreadLoaded) onUnreadCount(state.unreadCount)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "智学汇",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onNavigate(Routes.KNOWLEDGE_SEARCH) }) {
                        Icon(Icons.Default.Search, "搜索")
                    }
                    IconButton(onClick = { onNavigate(Routes.NOTIFICATIONS) }) {
                        Box {
                            Icon(
                                if (state.unreadCount > 0) Icons.Default.Notifications else Icons.Default.NotificationsNone,
                                "消息中心",
                                tint = if (state.unreadCount > 0) Color(0xFFFF244F) else MaterialTheme.colorScheme.onSurface
                            )
                            if (state.unreadCount > 0) {
                                val label = if (state.unreadCount > 99) "99+" else "${state.unreadCount}"
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .size(if (label.length > 2) 20.dp else 16.dp),
                                    shape = CircleShape,
                                    color = Color(0xFFFF244F),
                                    contentColor = Color.White
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            label,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // 分类 Tab
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    ContentTab("推荐", state.tab == 0) { viewModel.setTab(0) }
                    ContentTab("关注", state.tab == 1) { viewModel.setTab(1) }
                    ContentTab("课程", state.tab == 2) { viewModel.setTab(2) }
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), thickness = 0.5.dp)
            }
        }
    ) { padding ->
        // 下拉刷新：只用默认 indicator（单个刷新条），不再叠加 LinearProgressIndicator
        PullToRefreshBox(
            isRefreshing = state.refreshing || state.loading,
            onRefresh = { viewModel.load(force = true) },
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = ListPadding, vertical = ListVerticalPadding),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            verticalItemSpacing = CardGap
        ) {
            state.error?.let { err ->
                item(span = StaggeredGridItemSpan.FullLine) { ErrorBanner(err, onRetry = { viewModel.load(force = true) }) }
            }

            when (state.tab) {
                0 -> {
                    if (state.feed.isEmpty()) {
                        // 首次加载：双列骨架屏，避免白屏/孤立转圈
                        if (state.loading && !state.loadedOnce) {
                            items(6) { idx ->
                                NoteCardSkeleton(coverHeight = 100 + ((idx * 11) % 50))
                            }
                        }
                        // 无推荐内容：知识分类 + 课程推荐 + 创作引导（全部真实数据，不伪造笔记）
                        if (!state.loading && state.loadedOnce) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                KnowledgeCategoryEntry(
                                    courses = joinedCourses,
                                    onOpenAll = { onNavigate(Routes.DISCOVER) },
                                    onOpenCourse = { onNavigate(Routes.DISCOVER) }
                                )
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                CreateGuide(onCreate = { onNavigate(Routes.noteEditor()) })
                            }
                            if (joinedCourses.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    ContentSectionTitle("我的课程", actionText = "全部") { onNavigate(Routes.COURSES) }
                                }
                                items(joinedCourses.take(4), key = { "hc-${it.id}" }) { course ->
                                    CourseGridCard(
                                        name = course.name,
                                        teacher = course.teacher,
                                        semester = course.semester,
                                        joined = true,
                                        coverUrl = course.coverUrl,
                                        onClick = { onNavigate(Routes.courseDetail(course.id)) }
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.feed, key = { "feed-${it.id}" }) { note ->
                            NoteFeedCard(
                                title = note.title,
                                excerpt = AttachmentCodec.preview(note.content, 60),
                                coverUrl = AttachmentCodec.firstImageUrl(note.content),
                                authorName = note.authorNickname?.takeIf { it.isNotBlank() } ?: "同学",
                                authorAvatarUrl = note.authorAvatar,
                                likeCount = note.likeCount.toInt(),
                                liked = note.liked,
                                onLike = { viewModel.toggleLike(note.id) },
                                following = state.followingIds.contains(note.userId),
                                onFollow = { viewModel.toggleFollow(note.userId, note.authorNickname ?: "同学") },
                                onClick = { onNavigate(Routes.contentViewer("note", note.id)) }
                            )
                        }
                    }
                }

                1 -> {
                    // 关注流：已关注用户发布的公开笔记
                    if (state.followingFeed.isEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            EmptyState(
                                message = if (state.followingUsers.isEmpty())
                                    "还没有关注任何人\n去「关注」页搜索并关注同学，他们的新笔记会出现在这里"
                                else
                                    "关注的同学还没有发布公开笔记\n他们分享的笔记审核通过后会显示在这里",
                                icon = Icons.Default.People,
                                actionText = "去关注",
                                onAction = { onNavigate(Routes.DISCOVER) }
                            )
                        }
                    } else {
                        items(state.followingFeed, key = { "follow-${it.id}" }) { note ->
                            NoteFeedCard(
                                title = note.title,
                                excerpt = AttachmentCodec.preview(note.content, 60),
                                coverUrl = AttachmentCodec.firstImageUrl(note.content),
                                authorName = followingNames[note.userId] ?: "同学",
                                authorAvatarUrl = note.authorAvatar,
                                likeCount = note.likeCount.toInt(),
                                liked = note.liked,
                                onLike = { viewModel.toggleLike(note.id) },
                                onClick = { onNavigate(Routes.contentViewer("note", note.id)) }
                            )
                        }
                    }
                }

                else -> {
                    if (joinedCourses.isEmpty()) {
                        item(span = StaggeredGridItemSpan.FullLine) {
                            EmptyState(
                                message = "还没有加入课程\n导入学习通课程或手动加入后开始学习",
                                icon = Icons.Default.School,
                                actionText = "去课程库",
                                onAction = { onNavigate(Routes.COURSES) }
                            )
                        }
                    } else {
                        items(joinedCourses, key = { "c-${it.id}" }) { course ->
                            CourseGridCard(
                                name = course.name,
                                teacher = course.teacher,
                                semester = course.semester,
                                joined = true,
                                coverUrl = course.coverUrl,
                                onClick = { onNavigate(Routes.courseDetail(course.id)) }
                            )
                        }
                    }
                }
            }
        }
        } // PullToRefreshBox
    }
}

/** 知识分类入口：按已加入课程分类浏览知识库 */
@Composable
private fun KnowledgeCategoryEntry(
    courses: List<com.edushare.domain.model.Course>,
    onOpenAll: () -> Unit,
    onOpenCourse: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Category, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("知识分类", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("全部", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onOpenAll))
        }
        Spacer(Modifier.height(10.dp))
        if (courses.isEmpty()) {
            Text("加入课程后，可按课程浏览对应的知识内容",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            // 两行课程分类（超出省略）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                courses.take(6).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenCourse)
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MenuBook, null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(c.name, style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** 创作引导：无推荐内容时引导用户产出第一条内容 */
@Composable
private fun CreateGuide(onCreate: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.EditNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("分享你的第一份笔记", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("支持 Markdown、图片与附件，审核通过后同学可见",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Button(onClick = onCreate, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
            Text("去创作", style = MaterialTheme.typography.labelMedium)
        }
    }
}


