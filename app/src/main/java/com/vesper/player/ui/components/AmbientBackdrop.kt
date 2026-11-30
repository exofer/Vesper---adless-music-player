package com.vesper.player.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val DefaultIdleSlate = Color(0xFF0D1117)
private val DefaultIdleIndigo = Color(0xFF141923)
private val DefaultIdleCharcoal = Color(0xFF0A0C10)

data class AmbientPalette(
    val primary: Color,
    val secondary: Color,
    val base: Color
)

suspend fun extractMutedAmbientPalette(
    bitmap: Bitmap?,
    isDark: Boolean
): AmbientPalette = withContext(Dispatchers.Default) {
    if (bitmap == null) {
        return@withContext AmbientPalette(DefaultIdleSlate, DefaultIdleIndigo, DefaultIdleCharcoal)
    }
    val palette = Palette.from(bitmap).maximumColorCount(12).generate()
    val candidates = listOfNotNull(
        palette.mutedSwatch?.rgb,
        palette.darkMutedSwatch?.rgb,
        palette.lightMutedSwatch?.rgb,
        palette.dominantSwatch?.rgb
    ).distinct()

    val c1 = candidates.getOrNull(0)?.let { toneDown(it, isDark) } ?: DefaultIdleSlate
    val c2 = candidates.getOrNull(1)?.let { toneDown(it, isDark) } ?: DefaultIdleIndigo
    val c3 = candidates.getOrNull(2)?.let { toneDown(it, isDark) } ?: DefaultIdleCharcoal
    AmbientPalette(c1, c2, c3)
}

private fun toneDown(argb: Int, isDark: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceAtMost(0.38f)
    hsl[2] = if (isDark) hsl[2].coerceIn(0.08f, 0.22f) else hsl[2].coerceIn(0.76f, 0.90f)
    return Color(ColorUtils.HSLToColor(hsl))
}

@Composable
fun AmbientBackdrop(
    activeTrack: Track?,
    artworkBitmap: Bitmap? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val preset = appearance.effectiveThemePreset

    if (preset == ThemePreset.PURE_OLED_BLACK) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        return
    }

    var extractedPalette by remember {
        mutableStateOf(
            AmbientPalette(DefaultIdleSlate, DefaultIdleIndigo, DefaultIdleCharcoal)
        )
    }

    LaunchedEffect(activeTrack?.id, artworkBitmap, tokens.isDark) {
        extractedPalette = when {
            artworkBitmap != null -> extractMutedAmbientPalette(artworkBitmap, tokens.isDark)
            activeTrack != null && activeTrack.paletteSeedColors.size >= 3 -> {
                val seeds = activeTrack.paletteSeedColors
                AmbientPalette(
                    primary = toneDown(Color(seeds[0]).toArgb(), tokens.isDark),
                    secondary = toneDown(Color(seeds[1]).toArgb(), tokens.isDark),
                    base = toneDown(Color(seeds[2]).toArgb(), tokens.isDark)
                )
            }
            tokens.isDark -> AmbientPalette(DefaultIdleSlate, DefaultIdleIndigo, DefaultIdleCharcoal)
            else -> AmbientPalette(
                primary = tokens.canvasBase,
                secondary = tokens.glassElevatedTint,
                base = tokens.canvasBase
            )
        }
    }

    val colorAnimSpec = if (appearance.reduceMotion) {
        snap<Color>()
    } else {
        VesperMotion.backdropTween()
    }

    val primaryColor by animateColorAsState(
        targetValue = extractedPalette.primary,
        animationSpec = colorAnimSpec,
        label = "ambientPrimary"
    )
    val secondaryColor by animateColorAsState(
        targetValue = extractedPalette.secondary,
        animationSpec = colorAnimSpec,
        label = "ambientSecondary"
    )
    val baseColor by animateColorAsState(
        targetValue = extractedPalette.base,
        animationSpec = colorAnimSpec,
        label = "ambientBase"
    )

    val driftPhase = if (appearance.reduceMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "ambientDrift")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "driftPhase"
        )
        phase
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBase)
    ) {
        val w = size.width
        val h = size.height
        val radiusPrimary = maxOf(w, h) * 0.78f
        val radiusSecondary = maxOf(w, h) * 0.72f

        val center1 = Offset(
            x = w * (0.28f + 0.08f * cos(driftPhase)),
            y = h * (0.22f + 0.06f * sin(driftPhase))
        )
        val center2 = Offset(
            x = w * (0.74f + 0.07f * sin(driftPhase * 0.8f)),
            y = h * (0.68f + 0.07f * cos(driftPhase * 0.8f))
        )

        drawRect(color = baseColor)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.88f), Color.Transparent),
                center = center1,
                radius = radiusPrimary
            ),
            center = center1,
            radius = radiusPrimary
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.78f), Color.Transparent),
                center = center2,
                radius = radiusSecondary
            ),
            center = center2,
            radius = radiusSecondary
        )
    }
}
