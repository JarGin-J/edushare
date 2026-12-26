package com.edushare.core.ui.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import android.graphics.RuntimeShader

/**
 * 液态玻璃 / 流光背景（视觉升级）。
 * - API 33+：用 AGSL RuntimeShader 生成柔和流光 shader，配合模糊做玻璃质感。
 * - API 33 以下：安全降级为无 shader（调用方仍可叠加普通半透明背景），不崩溃。
 *
 * 作为可选工具组件提供，不强制接入关键页面，避免低版本设备风险。
 */
fun Modifier.liquidGlass(tint: Color = Color.White): Modifier = composed {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        graphicsLayer {
            renderEffect = createGlassRenderEffect(tint)
        }
    } else {
        this
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createGlassRenderEffect(tint: Color): RenderEffect? {
    val shader = RuntimeShader(GLASS_SHADER)
    shader.setFloatUniform("iTime", 0f)
    shader.setColorUniform("iTint", tint.toArgb())
    return try {
        // createRuntimeShaderEffect 是 android.graphics.RenderEffect（API 33）的静态方法，
        // 不是 androidx.compose.ui.graphics.RenderEffect，故用全限定名调用后转 Compose 类型。
        android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "iImage")
            .asComposeRenderEffect()
    } catch (t: Throwable) {
        null
    }
}

private const val GLASS_SHADER = """
uniform shader iImage;
uniform float iTime;
uniform vec4 iTint;
half4 main(float2 p) {
    half4 base = iImage.eval(p);
    float wave = 0.5 + 0.5 * sin(p.x * 0.02 + iTime);
    return half4(mix(base.rgb, iTint.rgb, 0.12 + 0.08 * wave), base.a);
}
"""
