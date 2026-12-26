package com.edushare.core.ui.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edushare.core.ui.theme.RadiusMedium
import com.edushare.core.ui.theme.SpacingLG
import com.edushare.core.ui.theme.SpacingMD
import com.edushare.core.ui.theme.SpacingSM
import com.edushare.core.ui.theme.SpacingXL
import com.edushare.core.ui.theme.StatusSuccess

/**
 * 全局统一的状态反馈组件（加载 / 空 / 错误 / 成功）。
 *
 * 各 Feature 页面不再各自手写 CircularProgressIndicator + "加载失败" + Snackbar 等散乱样式，
 * 统一复用这里的 [FullScreenLoading] / [FullScreenError] / [SuccessNotice]，
 * 以及 Components.kt 中的 [EmptyState] / [ErrorBanner] / [LoadingBox]。
 *
 * 颜色默认取 MaterialTheme.colorScheme（跟随深浅色主题）；
 * 阅读页等自带局部明暗主题的页面可通过 [textColor] / [indicatorColor] / [contentColor] 传入局部文字色。
 */
@Composable
fun FullScreenLoading(
    modifier: Modifier = Modifier,
    text: String = "加载中…",
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // 复用品牌脉冲加载，保持与各列表内联加载态一致
        LoadingDots(text = text, textColor = textColor, indicatorColor = indicatorColor)
    }
}

/** 品牌三圆点脉冲加载（与 LoadingBox 同源，独立出来供整屏与内联两种场景复用）。 */
@Composable
private fun LoadingDots(text: String, textColor: Color, indicatorColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "stateLoading").let { transition ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(0, 1, 2).forEach { index ->
                    androidx.compose.runtime.key(index) {
                        val scale by transition.animateFloat(
                            initialValue = 0.55f, targetValue = 1f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = androidx.compose.animation.core.tween(
                                    620, delayMillis = index * 140,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                ),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "state-dot-scale-$index"
                        )
                        val alpha by transition.animateFloat(
                            initialValue = 0.35f, targetValue = 1f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = androidx.compose.animation.core.tween(
                                    620, delayMillis = index * 140,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                ),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "state-dot-alpha-$index"
                        )
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(11.dp)
                                .clip(RoundedCornerShape(50))
                                .graphicsLayer {
                                    scaleX = scale; scaleY = scale; this.alpha = alpha
                                }
                                .background(indicatorColor)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(SpacingLG))
        Text(text, style = MaterialTheme.typography.bodySmall, color = textColor)
    }
}

/** 整屏错误态：居中标题 + 说明 + 品牌红主按钮重试。 */
@Composable
fun FullScreenError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "加载失败",
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    descriptionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column(
        modifier.fillMaxSize().padding(SpacingXL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall,
            color = contentColor, textAlign = TextAlign.Center)
        Spacer(Modifier.height(SpacingSM))
        Text(message, style = MaterialTheme.typography.bodySmall,
            color = descriptionColor, textAlign = TextAlign.Center)
        Spacer(Modifier.height(SpacingLG))
        Button(onClick = onRetry) { Text("重试") }
    }
}

/**
 * 成功状态提示：柔和绿底细条，替代各页 `BrandTag(it, color = Color(0xFF2E7D32))` 的散乱写法。
 * 用于「已收藏 / 已关注 / 已保存」等轻量操作反馈，不阻塞内容。
 */
@Composable
fun SuccessNotice(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RadiusMedium,
        color = StatusSuccess.copy(alpha = 0.12f)
    ) {
        Text(
            message,
            style = MaterialTheme.typography.labelMedium,
            color = StatusSuccess,
            modifier = Modifier.padding(horizontal = SpacingMD, vertical = SpacingSM)
        )
    }
}
