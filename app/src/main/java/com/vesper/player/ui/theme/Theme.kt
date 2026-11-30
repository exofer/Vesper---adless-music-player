package com.vesper.player.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.ThemePreset

@Immutable
data class VesperColorTokens(
    val canvasBase: Color,
    val glassSurfaceTint: Color,
    val glassElevatedTint: Color,
    val surfaceSubtle: Color,
    val hairlineBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val activeIndicator: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val isDark: Boolean
)

object VesperSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object VesperMotion {
    const val PressDurationMs = 130
    const val SheetDurationMs = 260
    const val ExitDurationMs = 200

    val EaseOutQuint = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val EaseInExit = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)
    val EaseInOutStandard = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

    fun <T> navSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 380f
    )

    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.85f,
        stiffness = 500f
    )

    fun <T> scrubberSpring(): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 420f
    )

    fun <T> backdropTween() = tween<T>(
        durationMillis = 800,
        easing = EaseInOutStandard
    )

    fun <T> sheetTween() = tween<T>(
        durationMillis = SheetDurationMs,
        easing = EaseOutQuint
    )

    fun <T> exitTween() = tween<T>(
        durationMillis = ExitDurationMs,
        easing = EaseInExit
    )
}

val LocalVesperTokens = staticCompositionLocalOf {
    tokensForPreset(ThemePreset.MIDNIGHT_FROST)
}

val LocalAppearanceSettings = staticCompositionLocalOf {
    AppearanceSettings()
}

fun tokensForPreset(preset: ThemePreset): VesperColorTokens = when (preset) {
    ThemePreset.MIDNIGHT_FROST -> VesperColorTokens(
        canvasBase = Color(0xFF080A0D),
        glassSurfaceTint = Color(0xFF12161E),
        glassElevatedTint = Color(0xFF191F2A),
        surfaceSubtle = Color.White.copy(alpha = 0.045f),
        hairlineBorder = Color.White.copy(alpha = 0.06f),
        textPrimary = Color(0xFFF3F5F9),
        textSecondary = Color(0xFF9EA7B5),
        textTertiary = Color(0xFF646D7B),
        accent = Color(0xFF8BB2DF),
        onAccent = Color(0xFF080C12),
        activeIndicator = Color(0xFF9EC1EA),
        specularTop = Color.White.copy(alpha = 0.13f),
        specularBottom = Color.White.copy(alpha = 0.02f),
        isDark = true
    )

    ThemePreset.MORNING_MIST -> VesperColorTokens(
        canvasBase = Color(0xFFEDEFF2),
        glassSurfaceTint = Color(0xFFF7F8FA),
        glassElevatedTint = Color(0xFFFFFFFF),
        surfaceSubtle = Color.Black.copy(alpha = 0.04f),
        hairlineBorder = Color.Black.copy(alpha = 0.065f),
        textPrimary = Color(0xFF12161D),
        textSecondary = Color(0xFF4F5866),
        textTertiary = Color(0xFF7B8494),
        accent = Color(0xFF2B5A87),
        onAccent = Color(0xFFFFFFFF),
        activeIndicator = Color(0xFF2B5A87),
        specularTop = Color.White.copy(alpha = 0.65f),
        specularBottom = Color.White.copy(alpha = 0.18f),
        isDark = false
    )

    ThemePreset.PURE_OLED_BLACK -> VesperColorTokens(
        canvasBase = Color(0xFF000000),
        glassSurfaceTint = Color(0xFF08090C),
        glassElevatedTint = Color(0xFF101216),
        surfaceSubtle = Color.White.copy(alpha = 0.045f),
        hairlineBorder = Color.White.copy(alpha = 0.07f),
        textPrimary = Color(0xFFF5F7FA),
        textSecondary = Color(0xFF9AA2AE),
        textTertiary = Color(0xFF636B77),
        accent = Color(0xFF8FB4DF),
        onAccent = Color(0xFF000000),
        activeIndicator = Color(0xFF8FB4DF),
        specularTop = Color.White.copy(alpha = 0.14f),
        specularBottom = Color.White.copy(alpha = 0.025f),
        isDark = true
    )

    ThemePreset.WARM_SAND -> VesperColorTokens(
        canvasBase = Color(0xFFEDE7DE),
        glassSurfaceTint = Color(0xFFF6F2EB),
        glassElevatedTint = Color(0xFFFCF9F5),
        surfaceSubtle = Color(0xFF1F1B16).copy(alpha = 0.045f),
        hairlineBorder = Color(0xFF1F1B16).copy(alpha = 0.07f),
        textPrimary = Color(0xFF1F1B16),
        textSecondary = Color(0xFF5D554B),
        textTertiary = Color(0xFF887F73),
        accent = Color(0xFF8C5A32),
        onAccent = Color(0xFFFFFFFF),
        activeIndicator = Color(0xFF8C5A32),
        specularTop = Color.White.copy(alpha = 0.60f),
        specularBottom = Color.White.copy(alpha = 0.16f),
        isDark = false
    )

    ThemePreset.SAGE_MIST -> VesperColorTokens(
        canvasBase = Color(0xFF0B110F),
        glassSurfaceTint = Color(0xFF141E1A),
        glassElevatedTint = Color(0xFF1C2924),
        surfaceSubtle = Color.White.copy(alpha = 0.045f),
        hairlineBorder = Color.White.copy(alpha = 0.06f),
        textPrimary = Color(0xFFEFF5F2),
        textSecondary = Color(0xFF9EB0A7),
        textTertiary = Color(0xFF697A72),
        accent = Color(0xFF84B89F),
        onAccent = Color(0xFF0A120E),
        activeIndicator = Color(0xFF9DCCB5),
        specularTop = Color.White.copy(alpha = 0.13f),
        specularBottom = Color.White.copy(alpha = 0.02f),
        isDark = true
    )
}

@Composable
fun VesperTheme(
    appearance: AppearanceSettings,
    content: @Composable () -> Unit
) {
    val preset = appearance.effectiveThemePreset
    val tokens = tokensForPreset(preset)

    val colorScheme = if (tokens.isDark) {
        darkColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            background = tokens.canvasBase,
            onBackground = tokens.textPrimary,
            surface = tokens.glassSurfaceTint,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.glassElevatedTint,
            onSurfaceVariant = tokens.textSecondary
        )
    } else {
        lightColorScheme(
            primary = tokens.accent,
            onPrimary = tokens.onAccent,
            background = tokens.canvasBase,
            onBackground = tokens.textPrimary,
            surface = tokens.glassSurfaceTint,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.glassElevatedTint,
            onSurfaceVariant = tokens.textSecondary
        )
    }

    CompositionLocalProvider(
        LocalVesperTokens provides tokens,
        LocalAppearanceSettings provides appearance
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VesperTypography,
            content = content
        )
    }
}
