package com.edushare.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.edushare.core.navigation.Routes
import com.edushare.core.ui.lifecycle.OnResume
import com.edushare.core.ui.components.ErrorBanner
import com.edushare.core.ui.theme.PagePadding
import com.edushare.core.ui.theme.SpacingLG
import com.edushare.core.ui.theme.SpacingMD
import com.edushare.core.ui.theme.SpacingSM
import com.edushare.core.ui.theme.SpacingXS

/**
 * 我的（社区个人主页）：头像/学校/认证小标 + 笔记-收藏-课程统计 + 功能入口。
 * 连点 5 次底部「我的」进入接口测试模组的隐藏入口在 MainActivity 的 BottomBar 处理。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnResume { if (!state.editing) viewModel.load(force = true) }

    var cropUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        cropUri = uri
    }
    cropUri?.let { pendingUri ->
        AvatarCropper(
            uri = pendingUri,
            onCancel = { cropUri = null },
            onConfirm = { croppedPath ->
                cropUri = null
                viewModel.uploadAvatar(croppedPath)
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("我的", fontWeight = FontWeight.Bold) },
                // 设置与账号入口收敛到页面底部功能列表，顶栏不再重复放齿轮图标
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.loading && state.user == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            val user = state.user
            if (user == null) {
                Spacer(Modifier.height(40.dp))
                Text("未获取到用户信息，请重试。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { viewModel.load(force = true) }, modifier = Modifier.fillMaxWidth()) { Text("重新加载") }
            } else if (state.editing) {
                EditCard(state, viewModel)
            } else {
                // 个人主页式头部：暖白页面 + 白底个人信息卡，品牌红仅用于小点缀
                Column(Modifier.fillMaxWidth()) {
                    ProfileHeader(
                        user = user,
                        onPickAvatar = { avatarPicker.launch("image/*") },
                        onEdit = { viewModel.startEdit() }
                    )
                    Spacer(Modifier.height(16.dp))
                    StatsRow(
                        likeCount = state.likeCount,
                        noteCount = state.noteCount,
                        favoriteCount = state.favoriteCount,
                        courseCount = state.courseCount,
                        campusPostCount = state.campusPostCount,
                        onOpenLikes = { onNavigate(Routes.LIKED_NOTES) },
                        onOpenNotes = { onNavigate(Routes.NOTES) },
                        onOpenFavorites = { onNavigate(Routes.FAVORITES) },
                        onOpenCourses = { onNavigate(Routes.MY_COURSES) },
                        onOpenCampus = { onNavigate(Routes.MY_CAMPUS_POSTS) }
                    )
                }
                // 我的创作：只展示最近 3 条，完整列表/筛选统一由「我的笔记」入口承担，避免同一列表重复出现
                RecentNotesSection(
                    state = state,
                    onOpenNote = { id -> onNavigate(Routes.contentViewer("note", id)) },
                    onOpenAll = { onNavigate(Routes.NOTES) }
                )
                // 功能入口：按「学习空间 / 学习数据 / 账号与设置」分组，每组带小标题
                Column(Modifier.fillMaxWidth()) {
                    MenuGroupTitle("学习空间")
                    MenuRow(Icons.Default.Description, "我的笔记", "全部笔记 · 已公开 / 草稿 / 待审核筛选") {
                        onNavigate(Routes.NOTES)
                    }
                    MenuDivider()
                    MenuRow(Icons.Default.Folder, "我的收藏夹", "收藏的知识与文件合集") {
                        onNavigate(Routes.FAVORITES)
                    }
                    MenuDivider()
                    MenuRow(Icons.Default.MenuBook, "我的课程", "已加入的课程与章节") {
                        onNavigate(Routes.MY_COURSES)
                    }

                    MenuGroupTitle("学习数据")
                    MenuRow(Icons.Default.InsertChart, "学习分析", "个人与课程学习报告") {
                        onNavigate(Routes.ANALYSIS)
                    }

                    MenuGroupTitle("账号与设置")
                    MenuRow(
                        Icons.Default.Verified, "认证中心",
                        when (user.certStatus) {
                            "CERTIFIED" -> "已认证 · ${user.certSchoolName ?: "学校已验证"}"
                            "PENDING" -> "审核中，请等待管理员审核"
                            "REJECTED" -> "认证未通过，点击重新提交"
                            else -> "认证后可创建公开知识库"
                        },
                        trailing = { CertBadge(user.certStatus) }
                    ) { onNavigate(Routes.CERTIFICATION) }
                    MenuDivider()
                    MenuRow(Icons.Default.Settings, "设置与账号", "显示模式 · 退出登录") {
                        onNavigate(Routes.SETTINGS)
                    }
                }
            }

            state.error?.let { err ->
                ErrorBanner(err, onRetry = { viewModel.load(force = true) })
            }
            state.message?.let { msg ->
                Snackbar(modifier = Modifier.padding(16.dp), action = {
                    TextButton(onClick = { viewModel.clearMessage() }) { Text("知道了") }
                }) { Text(msg) }
            }

            Text(
                "智学汇 EduShare",
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }

}

/** 头像 + 昵称 + 学校 + 认证小标 + 编辑资料 */
@Composable
private fun ProfileHeader(
    user: com.edushare.domain.model.User,
    onPickAvatar: () -> Unit,
    onEdit: () -> Unit
) {
    // 个人信息直接落在页面底色上，不再套一层白底圆角卡（减少卡片堆叠）
    Row(
        Modifier.fillMaxWidth().padding(horizontal = PagePadding, vertical = SpacingLG),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onPickAvatar() },
            contentAlignment = Alignment.Center
        ) {
            if (!user.avatar.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(user.avatar)
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .diskCachePolicy(CachePolicy.DISABLED)
                        .build(),
                    contentDescription = "头像",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    (user.nickname ?: user.username).take(1).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    user.nickname ?: user.username,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(Modifier.width(6.dp))
                if (user.certStatus == "CERTIFIED") {
                    Icon(Icons.Default.Verified, "已认证",
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                user.certSchoolName ?: "@${user.username}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "编辑资料 ›",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onEdit)
            )
        }
    }
}

/** 点赞 / 笔记 / 收藏 / 课程 / 校园圈统计，点击各项进入对应页面 */
@Composable
private fun StatsRow(
    likeCount: Int,
    noteCount: Int,
    favoriteCount: Int,
    courseCount: Int,
    campusPostCount: Int,
    onOpenLikes: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenCampus: () -> Unit
) {
    // 统计行用一条分割线与上下文隔开，去掉又一层白底圆角卡
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = SpacingLG),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatItem("点赞", likeCount, Modifier.weight(1f), onOpenLikes)
            VerticalDivider(Modifier.height(26.dp), color = MaterialTheme.colorScheme.outlineVariant)
            StatItem("笔记", noteCount, Modifier.weight(1f), onOpenNotes)
            VerticalDivider(Modifier.height(26.dp), color = MaterialTheme.colorScheme.outlineVariant)
            StatItem("收藏", favoriteCount, Modifier.weight(1f), onOpenFavorites)
            VerticalDivider(Modifier.height(26.dp), color = MaterialTheme.colorScheme.outlineVariant)
            StatItem("课程", courseCount, Modifier.weight(1f), onOpenCourses)
            VerticalDivider(Modifier.height(26.dp), color = MaterialTheme.colorScheme.outlineVariant)
            StatItem("校园圈", campusPostCount, Modifier.weight(1f), onOpenCampus)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
    }
}

@Composable
private fun StatItem(label: String, value: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "$value",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 我的创作：轻量预览最近 3 条笔记；四类筛选与完整列表收敛到「我的笔记」二级页。 */
@Composable
private fun RecentNotesSection(
    state: ProfileState,
    onOpenNote: (Long) -> Unit,
    onOpenAll: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Description, null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("我的创作", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                "查看全部 " + state.notes.size,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onOpenAll)
            )
        }
        Spacer(Modifier.height(4.dp))
        val shown = state.notes.take(3)
        if (shown.isEmpty()) {
            Text(
                "还没有笔记，去创作第一条吧",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = SpacingSM)
            )
        } else {
            // 轻量细线分隔（不叠圆角卡），让最近创作与功能入口形成明确分区
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
            Column {
                shown.forEachIndexed { index, note ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onOpenNote(note.id) }
                            .padding(vertical = SpacingMD),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 无封面笔记沿用全站学科主题封面缩略，增强内容辨识度
                        Box(
                            Modifier.size(46.dp).clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            com.edushare.core.ui.components.SubjectCover(
                                note.title,
                                Modifier.matchParentSize(),
                                com.edushare.core.common.AttachmentCodec.preview(note.content, 60)
                            )
                        }
                        Spacer(Modifier.width(SpacingMD))
                        Column(Modifier.weight(1f)) {
                            Text(note.title, style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            val preview = com.edushare.core.common.AttachmentCodec.preview(note.content, 40)
                            Text(
                                preview.ifBlank { "（无正文）" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        NoteStatusTag(note.visibility, note.auditStatus)
                    }
                    if (index < shown.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

/** 笔记状态小标：已公开/待审核/未通过/草稿 */
@Composable
private fun NoteStatusTag(visibility: String, auditStatus: String?) {
    val (text, color) = when {
        visibility == "SHARED" && auditStatus == "APPROVED" -> "已公开" to MaterialTheme.colorScheme.primary
        auditStatus == "PENDING" -> "待审核" to MaterialTheme.colorScheme.tertiary
        auditStatus == "REJECTED" -> "未通过" to MaterialTheme.colorScheme.error
        visibility == "PRIVATE" -> "草稿" to MaterialTheme.colorScheme.onSurfaceVariant
        else -> "共享" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
    }
}

/** 功能入口行 */
@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(36.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing?.invoke()
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MenuGroupTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 14.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 47.dp)
    )
}

@Composable
private fun EditCard(state: ProfileState, viewModel: ProfileViewModel) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("编辑资料", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = state.editNickname,
                onValueChange = { viewModel.setEditNickname(it) },
                label = { Text("昵称") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = state.editBio,
                onValueChange = { viewModel.setEditBio(it) },
                label = { Text("简介") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { viewModel.save() }, modifier = Modifier.weight(1f)) {
                    Text(if (state.loading) "保存中…" else "保存")
                }
                OutlinedButton(onClick = { viewModel.cancelEdit() }, modifier = Modifier.weight(1f)) { Text("取消") }
            }
        }
    }
}

/** 学校认证小标：已认证绿色 / 审核中橙色 / 未认证灰色 */
@Composable
private fun CertBadge(certStatus: String?) {
    val (text, color) = when (certStatus) {
        "CERTIFIED" -> "已认证" to MaterialTheme.colorScheme.primary
        "PENDING" -> "审核中" to MaterialTheme.colorScheme.tertiary
        "REJECTED" -> "未通过" to MaterialTheme.colorScheme.error
        else -> "未认证" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.14f), shape = MaterialTheme.shapes.small) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}
