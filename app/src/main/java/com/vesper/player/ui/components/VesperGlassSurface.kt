package com.vesper.player.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens

private const val GRAIN_AGSL_SHADER = """
    uniform float uAlpha;
    float hash12(vec2 p) {
        vec3 p3  = fract(vec3(p.xyx) * 0.1031);
        p3 += dot(p3, p3.yzx + 33.33);
        return fract((p3.x + p3.y) * p3.z);
    }
    half4 main(float2 fragCoord) {
        float n = hash12(fragCoord);
        return half4(half3(n), half(uAlpha * n));
    }
"""

@Composable
fun VesperGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    blurOverrideDp: Dp? = null,
    tintOpacityOverride: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val density = LocalDensity.current

    val effectiveBlurDp = (blurOverrideDp?.value ?: appearance.blurIntensityDp).coerceIn(0f, 40f)
    val effectiveTintOpacity = (tintOpacityOverride ?: appearance.surfaceTintOpacity).coerceIn(0.15f, 0.95f)
    val baseTint = if (elevated) tokens.glassElevatedTint else tokens.glassSurfaceTint
    val rimScale = appearance.specularRimBrightness.coerceIn(0f, 1f)

    val specularBrush = Brush.verticalGradient(
        colors = listOf(
            tokens.specularTop.copy(alpha = tokens.specularTop.alpha * rimScale),
            tokens.specularBottom.copy(alpha = tokens.specularBottom.alpha * rimScale)
        )
    )

    val blurRadiusPx = with(density) { effectiveBlurDp.dp.toPx() }
    val backdropBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadiusPx > 0.5f) {
        Modifier.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
    } else {
        Modifier
    }

    val grainBrush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && appearance.grainOpacity > 0.001f) {
        remember(appearance.grainOpacity) {
            val shader = RuntimeShader(GRAIN_AGSL_SHADER).apply {
                setFloatUniform("uAlpha", appearance.grainOpacity.coerceIn(0f, 0.06f))
            }
            ShaderBrush(shader)
        }
    } else {
        null
    }

    Box(
        modifier = modifier
            .clip(shape)
    ) {
        // Frosted backdrop layer (blurred on API 31+, clean translucent fallback on API 29-30)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(backdropBlurModifier)
                .background(baseTint.copy(alpha = effectiveTintOpacity))
        )

        // Subtle procedural AGSL micro-noise grain (API 33+)
        if (grainBrush != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(brush = grainBrush)
            }
        }

        // 1.dp hairline specular inner border
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(width = 1.dp, brush = specularBrush, shape = shape)
        )

        content()
    }
}
