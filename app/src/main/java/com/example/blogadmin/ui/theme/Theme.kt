package com.example.blogadmin.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blogadmin.R
import kotlinx.coroutines.launch

/**
 * 博客前端的语义色（src/app/globals.css 的 :root / .dark）。
 * 黑白极简的 zinc 色板，组件只引用语义色，不直接写具体颜色。
 */
@Immutable
data class AppPalette(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val cardForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    /** 比 border 更淡的细分隔线 */
    val line: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val destructive: Color,
    val destructiveForeground: Color,
    /** 正常 / 在线 */
    val success: Color,
    /** 警告 */
    val warning: Color,
)

val LightPalette = AppPalette(
    background = Color(0xFFFFFFFF),
    foreground = Color(0xFF09090B),
    card = Color(0xFFFFFFFF),
    cardForeground = Color(0xFF09090B),
    muted = Color(0xFFF4F4F5),
    mutedForeground = Color(0xFF71717B),
    border = Color(0xFFE4E4E7),
    line = Color(0xFFEEEEF0),
    primary = Color(0xFF09090B),
    primaryForeground = Color(0xFFFAFAFA),
    secondary = Color(0xFFF4F4F5),
    secondaryForeground = Color(0xFF18181B),
    destructive = Color(0xFFE40014),
    destructiveForeground = Color(0xFFFFFFFF),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
)

val DarkPalette = AppPalette(
    background = Color(0xFF09090B),
    foreground = Color(0xFFFAFAFA),
    card = Color(0xFF18181B),
    cardForeground = Color(0xFFFAFAFA),
    muted = Color(0xFF27272A),
    mutedForeground = Color(0xFF9F9FA9),
    border = Color(0xFF27272A),
    line = Color(0xFF27272A),
    primary = Color(0xFFFAFAFA),
    primaryForeground = Color(0xFF09090B),
    secondary = Color(0xFF27272A),
    secondaryForeground = Color(0xFFFAFAFA),
    destructive = Color(0xFFBF000F),
    destructiveForeground = Color(0xFFFAFAFA),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** 组件里取色：palette.foreground、palette.border … */
val palette: AppPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalPalette.current

/** 按下时的底色：半透明中性灰，白底、黑底按钮、深色卡片上都看得见。 */
val AppPalette.press: Color get() = mutedForeground.copy(alpha = 0.12f)

/**
 * 全局点击反馈：按下时直接盖一层静态底色，松开立刻消失，没有任何动画（不画水波纹）。
 *
 * 必须提供在 [MaterialTheme] 内部 —— M3 的 MaterialTheme 自己会提供 LocalIndication（rememberRipple），
 * 放在它外面会被覆盖，水波纹又会回来。
 */
private class PressIndication(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressNode(interactionSource, color)

    override fun equals(other: Any?): Boolean = other is PressIndication && other.color == color

    override fun hashCode(): Int = color.hashCode()

    private class PressNode(
        private val interactionSource: InteractionSource,
        private val color: Color,
    ) : Modifier.Node(), DrawModifierNode {
        private var pressCount = 0
        private var pressed = false

        override fun onAttach() {
            pressCount = 0
            pressed = false
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> pressCount++
                        is PressInteraction.Release, is PressInteraction.Cancel -> pressCount--
                    }
                    val now = pressCount > 0
                    if (now != pressed) {
                        pressed = now
                        invalidateDraw()
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (pressed) drawRect(color)
        }
    }
}

/** 与博客一致的字体：正文 Geist Sans，代码与数字 Geist Mono。 */
val GeistSans = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

val GeistMono = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
)

private fun sans(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = GeistSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

val AppTypography = Typography(
    displaySmall = sans(30, 36, FontWeight.SemiBold),
    headlineMedium = sans(24, 32, FontWeight.SemiBold),
    headlineSmall = sans(20, 28, FontWeight.SemiBold),
    titleLarge = sans(18, 26, FontWeight.SemiBold),
    titleMedium = sans(16, 24, FontWeight.Medium),
    titleSmall = sans(14, 20, FontWeight.Medium),
    bodyLarge = sans(16, 26),
    bodyMedium = sans(14, 22),
    bodySmall = sans(13, 20),
    labelLarge = sans(14, 20, FontWeight.Medium),
    labelMedium = sans(12, 16, FontWeight.Medium),
    labelSmall = sans(11, 16, FontWeight.Medium),
)

/** 等宽小字：用于 slug、数字、时间等元信息（博客里的 font-mono text-xs）。 */
val MonoSmall = TextStyle(
    fontFamily = GeistMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 18.sp,
)

val MonoMedium = TextStyle(
    fontFamily = GeistMono,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 20.sp,
)

/** shadcn/ui 的圆角体系：--radius 0.5rem，rounded-md 再减 2px。 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun BlogAdminTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkPalette else LightPalette
    // Material 的配色只给仍在使用的 Material 组件（例如富文本编辑器内部）兜底
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.primaryForeground,
            secondary = colors.secondary,
            onSecondary = colors.secondaryForeground,
            background = colors.background,
            onBackground = colors.foreground,
            surface = colors.card,
            onSurface = colors.foreground,
            surfaceVariant = colors.muted,
            onSurfaceVariant = colors.mutedForeground,
            outline = colors.border,
            error = colors.destructive,
            onError = colors.destructiveForeground,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.primaryForeground,
            secondary = colors.secondary,
            onSecondary = colors.secondaryForeground,
            background = colors.background,
            onBackground = colors.foreground,
            surface = colors.card,
            onSurface = colors.foreground,
            surfaceVariant = colors.muted,
            onSurfaceVariant = colors.mutedForeground,
            outline = colors.border,
            error = colors.destructive,
            onError = colors.destructiveForeground,
        )
    }

    val indication = remember(colors) { PressIndication(colors.press) }

    CompositionLocalProvider(LocalPalette provides colors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
        ) {
            // 全局点击反馈：按下只有即时的底色变化，没有水波纹。
            // 放在 MaterialTheme 内部，否则会被 M3 自己提供的 rememberRipple 覆盖。
            CompositionLocalProvider(LocalIndication provides indication) {
                content()
            }
        }
    }
}
