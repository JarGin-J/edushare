package com.edushare.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.edushare.core.ui.R
import com.edushare.core.ui.theme.CardPadding
import com.edushare.core.ui.theme.PagePadding
import com.edushare.core.ui.theme.RadiusMedium
import com.edushare.core.ui.theme.SpacingLG
import com.edushare.core.ui.theme.SpacingMD
import com.edushare.core.ui.theme.SpacingSM
import com.edushare.core.ui.theme.SpacingXS
import com.edushare.core.ui.theme.StatusSuccess
import kotlin.math.absoluteValue

/**
 * 通用分区小标题（纯文字，不用卡片）：左标题 + 可选右侧操作。
 * 供各 Feature 复用，避免每个页面重复实现 SectionTitle/HomeTab 之外的标题行。
 */
@Composable
fun ContentSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = SpacingSM),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (actionText != null) {
            Text(actionText, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onAction))
        }
    }
}

/**
 * 通用分类 Tab（下划线高亮，纯文字无卡片）：供发现页/首页等复用。
 */
@Composable
fun ContentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            style = if (selected) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(5.dp))
        val indicatorWidth by animateDpAsState(
            targetValue = if (selected) 20.dp else 0.dp,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 380f),
            label = "tabIndicatorWidth"
        )
        Box(
            Modifier.width(indicatorWidth).height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

/** 章节标题：左侧色条 + 标题 + 可选操作，统一各页面的分区视觉。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = PagePadding, vertical = SpacingSM),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(width = 3.dp, height = 17.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(Modifier.width(10.dp))
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        action?.invoke()
    }
}

/** 统一空态（小红书式）：柔和渐变插画底 + 标题 + 说明 + 主色行动按钮。 */
@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Inbox,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Lottie 脉冲光环 + icon，弱化"空"的苍白感（视觉升级）
        Box(contentAlignment = Alignment.Center) {
            val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.empty_pulse))
            val progress by animateLottieCompositionAsState(
                composition = composition,
                iterations = LottieConstants.IterateForever
            )
            LottieAnimation(
                composition = composition,
                progress = { progress },
                modifier = Modifier.size(120.dp)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(86.dp)
            ) {}
            Icon(
                icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = Squircle,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 10.dp)
            ) { Text(actionText) }
        }
    }
}

/** 统一的加载态。 */
@Composable
fun LoadingBox(modifier: Modifier = Modifier, text: String = "加载中…") {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 品牌脉冲加载：三个圆点依次起伏，比传统转圈更灵动
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(0, 1, 2).forEach { index ->
                key(index) {
                    val transition = rememberInfiniteTransition(label = "loading-dot-$index")
                    val scale by transition.animateFloat(
                        initialValue = 0.55f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(620, delayMillis = index * 140, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot-scale-$index"
                    )
                    val alpha by transition.animateFloat(
                        initialValue = 0.35f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(620, delayMillis = index * 140, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot-alpha-$index"
                    )
                    Box(
                        Modifier.size(11.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 统一错误条：红色浅底 + 错误文案 + 重试按钮。 */
@Composable
fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = PagePadding, vertical = SpacingXS),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RadiusMedium
    ) {
        Row(modifier = Modifier.padding(SpacingMD), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(10.dp))
            Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) {
                TextButton(onClick = onRetry) { Text("重试") }
            }
        }
    }
}

/** 通用信息卡片：标题 + 图标 + 内容，供首页快捷入口和详情展示复用。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    val card: @Composable () -> Unit = {
        Row(modifier = Modifier.padding(SpacingLG), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = Squircle, color = tint.copy(alpha = 0.14f), modifier = Modifier.size(46.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onClick != null) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RadiusMedium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { card() }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = RadiusMedium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { card() }
    }
}

/** 小标签：用于状态、知识点、免责声明前的装饰。 */
@Composable
fun BrandTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f),
        contentColor = color
    ) {
        Text(text, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
    }
}

// ==================== 内容社区组件 ====================

/**
 * 瀑布流笔记卡片（小红书式）：封面 → 标题 → 摘要 → 作者/点赞。
 * 参数用基础类型，避免 core:ui 依赖 domain:model。
 * 有图片直接用首图；无图片由 SubjectCover 按标题生成学科主题封面（客户端即时生成，无需用户制作）。
 */
@Composable
fun NoteFeedCard(
    title: String,
    modifier: Modifier = Modifier,
    excerpt: String = "",
    coverUrl: String? = null,
    authorName: String = "智学汇用户",
    authorAvatarUrl: String? = null,
    likeCount: Int = 0,
    liked: Boolean = false,
    onLike: (() -> Unit)? = null,
    following: Boolean = false,
    onFollow: (() -> Unit)? = null,
    statusTag: String? = null,
    /** 右下角「广告」合规角标：仅广告卡片传 true */
    adBadge: Boolean = false,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RadiusMedium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            // 封面区：高度随 hash 变化，形成错落瀑布流；无图片时由 SubjectCover 生成学科主题封面
            val coverHeight = (140 + (title.hashCode().absoluteValue % 70)).dp
            Box(
                Modifier.fillMaxWidth()
                    .height(coverHeight)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // 无图片笔记：由标题+摘要生成学科主题封面，同类内容还有 3 种构图变体
                    SubjectCover(title, Modifier.matchParentSize(), excerpt)
                }
                // 封面底部渐变：让状态标签与浅色封面之间有清晰过渡，提升文字可读性
                Box(
                    Modifier.fillMaxWidth().height(48.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))))
                )
                if (statusTag != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text(statusTag, style = MaterialTheme.typography.labelSmall, color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                    }
                }
                if (adBadge) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    ) {
                        Text("广告", style = MaterialTheme.typography.labelSmall, color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            // 文字区：标题（主体）→ 摘要（辅助）→ 作者/互动（脚注），三级层次
            Column(Modifier.padding(horizontal = CardPadding, vertical = SpacingSM)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    lineHeight = 22.sp,
                    overflow = TextOverflow.Ellipsis
                )
                if (excerpt.isNotBlank()) {
                    Spacer(Modifier.height(SpacingXS))
                    Text(
                        excerpt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        lineHeight = 18.sp,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(SpacingSM + 2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 作者头像：有真实头像时显示圆形图片，否则首字占位，主色浅底增强识别
                    val avatarUrl = authorAvatarUrl
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = authorName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(22.dp).clip(CircleShape)
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    authorName.take(1),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        authorName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    // 关注按钮（可选）：首页推荐流传入，点击即时反馈关注状态
                    if (onFollow != null) {
                        TextButton(
                            onClick = onFollow,
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text(
                                if (following) "已关注" else "关注",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (following) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    // 点赞：受控状态由外部（ViewModel）提供，点击回调走后端；弹性缩放为纯 UI 反馈
                    val heartScale by animateFloatAsState(
                        targetValue = if (liked) 1.35f else 1f,
                        animationSpec = spring(dampingRatio = 0.4f, stiffness = 420f),
                        label = "likeHeartScale"
                    )
                    // 用独立 clickable 消费事件，避免与外层 Card(onClick) 竞争导致点赞被当成打开详情
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.then(
                            if (onLike != null) Modifier.clickable(interactionSource = null, indication = null) { onLike() }
                            else Modifier
                        )
                    ) {
                        Icon(
                            if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            "点赞",
                            tint = if (liked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                                .graphicsLayer { scaleX = heartScale; scaleY = heartScale }
                        )
                        Spacer(Modifier.width(3.dp))
                        Text("$likeCount", style = MaterialTheme.typography.labelMedium,
                            color = if (liked) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** 课程卡片（课程库/首页共用）：封面 + 课程名 + 教师学期 + 已加入状态 */
@Composable
fun CourseGridCard(
    name: String,
    modifier: Modifier = Modifier,
    teacher: String? = null,
    semester: String? = null,
    joined: Boolean = false,
    coverUrl: String? = null,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RadiusMedium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(116.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUrl, contentDescription = name, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // 无封面课程：与笔记封面同源的学科主题构图，取代单个汉字 + 图标
                    CourseCover(name, Modifier.matchParentSize())
                }
            }
            Column(Modifier.padding(horizontal = CardPadding, vertical = SpacingSM)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    lineHeight = 20.sp,
                    overflow = TextOverflow.Ellipsis
                )
                // 教师 / 学期分行展示，作为次级信息（比课程名更轻）
                val teacherLine = teacher?.takeIf { it.isNotBlank() }
                val semesterLine = semester?.takeIf { it.isNotBlank() }
                if (teacherLine != null || semesterLine != null) {
                    Spacer(Modifier.height(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        teacherLine?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        semesterLine?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), maxLines = 1)
                        }
                    }
                }
                if (joined) {
                    Spacer(Modifier.height(8.dp))
                    BrandTag("已加入", color = StatusSuccess)
                }
            }
        }
    }
}

