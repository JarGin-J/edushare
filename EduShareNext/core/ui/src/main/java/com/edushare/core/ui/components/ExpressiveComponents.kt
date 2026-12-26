package com.edushare.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * 连续曲率圆角（squircle / G2 连续）：相比普通圆弧圆角，边到角的曲率过渡更平滑，
 * 视觉上更接近 iOS / M3 Expressive 的柔和质感。exponent 越大越接近方形圆角。
 */
class SquircleShape(private val exponent: Float = 4f) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val a = size.width / 2f
        val b = size.height / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val n = 2f / exponent
        val steps = 72
        val path = Path()
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * (Math.PI * 2).toFloat()
            val ct = cos(t)
            val st = sin(t)
            val x = cx + a * sign(ct) * abs(ct).pow(n)
            val y = cy + b * sign(st) * abs(st).pow(n)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** 预置的 squircle 形状，供卡片、按钮直接复用。 */
val Squircle = SquircleShape()
val SquircleSmall = SquircleShape(exponent = 3.2f)

/**
 * Expressive 弹性按压：按下缩放、松手回弹（spring），给按钮/卡片更"活"的触感。
 * 不依赖 material3 ripple，可与任意组件叠加使用。
 */
fun Modifier.expressiveClickable(
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    this
        .pointerInput(enabled) {
            detectTapGestures(
                onPress = {
                    if (enabled) {
                        scope.launch {
                            scale.animateTo(0.93f, spring(dampingRatio = 0.5f, stiffness = 420f))
                        }
                        tryAwaitRelease()
                        scope.launch {
                            scale.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 320f))
                        }
                    }
                },
                onTap = { if (enabled) onClick() }
            )
        }
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
}
