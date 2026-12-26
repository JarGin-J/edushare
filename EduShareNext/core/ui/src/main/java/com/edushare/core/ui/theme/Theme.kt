package com.edushare.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edushare.core.ui.R

/** Inter 可变字体：为常用字重分别注册 variation，保证标题/正文字重对比清晰。 */
@OptIn(ExperimentalTextApi::class)
private fun interFont(weight: FontWeight) = Font(
    R.font.inter_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val InterFontFamily = FontFamily(
    interFont(FontWeight.Normal),
    interFont(FontWeight.Medium),
    interFont(FontWeight.SemiBold),
    interFont(FontWeight.Bold)
)

/**
 * 智学汇视觉规范（现代化校园知识分享社区）：
 * 暖白底 + 白色卡片 + 品牌红仅作少量强调 + 明确的深灰文字层级。
 * 卡片弱化边框与阴影、突出内容封面本身；页面统一使用 MaterialTheme.colorScheme 换肤。
 */
val BrandPrimary = Color(0xFFFF2442)       // 品牌红（仅用于按钮/选中/点赞等少量强调）
val BrandPrimaryDark = Color(0xFFE01B38)   // 深红（按下态 / 深底文字）
val BrandSecondary = Color(0xFF9B8C7E)     // 暖灰棕（次级强调，收敛饱和度避免满屏彩色）
val BrandAccent = Color(0xFFD4AF72)        // 暖沙金（点缀 / 待审核状态）

// ---- 语义色：页面直接用这些常量，避免各处硬编码 ----
/** 主背景（页面底色，暖白） */
val AppBackground = Color(0xFFFAF9F7)
/** 卡片底色（纯白，与暖白页面形成层次） */
val AppSurface = Color(0xFFFFFFFF)
/** 分区背景（次级卡片、输入框底） */
val AppSurfaceMuted = Color(0xFFF4F2EE)
/** 标题文字 */
val TextPrimary = Color(0xFF1F1D1A)
/** 正文文字 */
val TextSecondary = Color(0xFF5C5852)
/** 辅助文字（时间、计数、说明） */
val TextTertiary = Color(0xFFA09A92)
/** 分割线 */
val DividerColor = Color(0xFFEDEAE4)
/** 点赞/强调（少量点缀） */
val AccentLike = Color(0xFFFF2442)
/** 正向状态色：已加入 / 已通过 / 成功，集中定义避免各页硬编码绿色 */
val StatusSuccess = Color(0xFF2E7D32)
/** 提醒状态色：待审核 / 进行中 */
val StatusWarning = Color(0xFFB26A00)

// ---- 间距规范（统一 Token，各页面不要再硬编码这些通用值）----
/** 页面左右安全边距 */
val PagePadding = 16.dp
/** 列表卡片之间的间距 */
val CardGap = 10.dp
/** 卡片内部留白 */
val CardPadding = 12.dp
/** 内容列表（瀑布流/网格）左右边距：比页面边距略窄，让封面有更大展示空间 */
val ListPadding = 12.dp
/** 内容列表上下留白 */
val ListVerticalPadding = 10.dp
/** 微型间距（图标与文字之间） */
val SpacingXS = 4.dp
/** 小间距（紧凑元素之间） */
val SpacingSM = 8.dp
/** 中间距（常规元素之间） */
val SpacingMD = 12.dp
/** 大间距（分区之间） */
val SpacingLG = 16.dp
/** 超大间距（空态/首屏留白） */
val SpacingXL = 24.dp

// ---- 圆角 Token（统一卡片/控件圆角，与 AppShapes 同值）----
val RadiusSmall = RoundedCornerShape(6.dp)
val RadiusMedium = RoundedCornerShape(14.dp)
val RadiusLarge = RoundedCornerShape(18.dp)
val RadiusPill = RoundedCornerShape(50)

private val LightColors = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE9EC),
    onPrimaryContainer = BrandPrimaryDark,
    secondary = BrandSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1ECE4),
    onSecondaryContainer = Color(0xFF4A4038),
    tertiary = BrandAccent,
    onTertiary = Color(0xFF3E2723),
    background = AppBackground,
    onBackground = TextPrimary,
    surface = AppSurface,
    onSurface = TextPrimary,
    surfaceVariant = AppSurfaceMuted,
    onSurfaceVariant = TextSecondary,
    error = Color(0xFFD32F2F),
    onError = Color.White,
    outline = Color(0xFFDFDBD3),
    outlineVariant = DividerColor
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF5A72),
    onPrimary = Color(0xFF3E0009),
    primaryContainer = BrandPrimaryDark,
    onPrimaryContainer = Color(0xFFFFE8EC),
    secondary = Color(0xFFFF9A6B),
    onSecondary = Color(0xFF3E1B00),
    secondaryContainer = Color(0xFF8A3A00),
    onSecondaryContainer = Color(0xFFFFF0E6),
    tertiary = Color(0xFFFFD08A),
    onTertiary = Color(0xFF3E2723),
    background = Color(0xFF121212),
    onBackground = Color(0xFFECECEC),
    surface = Color(0xFF1A1A1A),
    onSurface = Color(0xFFECECEC),
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = Color(0xFFB0B0B0),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3E0000),
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF2C2C2C)
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = InterFontFamily, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = TextStyle(fontFamily = InterFontFamily, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineLarge = TextStyle(fontFamily = InterFontFamily, fontSize = 25.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontFamily = InterFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontFamily = InterFontFamily, fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = InterFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontFamily = InterFontFamily, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = InterFontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = InterFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontFamily = InterFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontFamily = InterFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = InterFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

/** 克制的统一圆角：卡片/弹层柔和但不夸张，避免「堆圆角」的廉价感 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** 按指定深浅模式取统一色板：供可局部切换深浅色的页面使用，避免与系统主题形成双色源。 */
fun eduShareColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) DarkColors else LightColors

/** 全局主题入口：跟随系统深浅色。 */
@Composable
fun EduShareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
