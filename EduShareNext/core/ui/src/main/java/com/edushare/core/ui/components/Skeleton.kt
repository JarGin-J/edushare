package com.edushare.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 骨架屏组件：纯 Compose Animation 实现微光扫过（shimmer）效果，零第三方依赖。
 * 用于首页/发现页首次加载占位，替代孤立转圈或白屏，让首屏结构更完整。
 */

/** 微光扫过渐变：同一组件内所有骨架块共用一次动画，保证同步。 */
@Composable
private fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val offset by transition.animateFloat(
        initialValue = -200f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeletonOffset"
    )
    val bg = MaterialTheme.colorScheme.background
    val isLight = (bg.red * 0.299f + bg.green * 0.587f + bg.blue * 0.114f) > 0.5f
    val base = if (isLight) Color(0xFFECEEF1) else Color(0xFF333333)
    val highlight = if (isLight) Color(0xFFF8F9FB) else Color(0xFF454545)
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(offset - 300f, 0f),
        end = Offset(offset + 300f, 0f)
    )
}

/** 单个骨架块 */
@Composable
private fun ShimmerBlock(
    brush: Brush,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp)
) {
    Box(modifier.clip(shape).background(brush))
}

/**
 * 笔记卡片骨架：封面（高度错落）→ 标题 → 摘要 → 作者行，结构与 NoteFeedCard 一致。
 * @param coverHeight 封面占位高度（dp），不同卡片传不同值形成瀑布流错落感。
 */
@Composable
fun NoteCardSkeleton(coverHeight: Int = 120) {
    val brush = rememberShimmerBrush()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        ShimmerBlock(
            brush,
            Modifier.fillMaxWidth().height(coverHeight.dp),
            RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
        )
        Column(Modifier.padding(10.dp)) {
            ShimmerBlock(brush, Modifier.fillMaxWidth(0.92f).height(14.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerBlock(brush, Modifier.fillMaxWidth(0.65f).height(12.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShimmerBlock(brush, Modifier.size(20.dp), RoundedCornerShape(50))
                Spacer(Modifier.width(6.dp))
                ShimmerBlock(brush, Modifier.width(64.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
        }
    }
}

/** 课程卡片骨架：封面 → 课程名 → 教师/学期，结构与 CourseGridCard 一致。 */
@Composable
fun CourseCardSkeleton() {
    val brush = rememberShimmerBrush()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        ShimmerBlock(
            brush,
            Modifier.fillMaxWidth().height(88.dp),
            RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
        )
        Column(Modifier.padding(10.dp)) {
            ShimmerBlock(brush, Modifier.fillMaxWidth(0.85f).height(14.dp))
            Spacer(Modifier.height(8.dp))
            ShimmerBlock(brush, Modifier.fillMaxWidth(0.55f).height(11.dp), RoundedCornerShape(4.dp))
        }
    }
}
