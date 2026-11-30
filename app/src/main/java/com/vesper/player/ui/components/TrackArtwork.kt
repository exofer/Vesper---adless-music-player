package com.vesper.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens

@Composable
fun TrackArtwork(
    track: Track?,
    modifier: Modifier = Modifier,
    cornerRadiusOverride: Dp? = null
) {
    val appearance = LocalAppearanceSettings.current
    val tokens = LocalVesperTokens.current
    val radius = cornerRadiusOverride ?: appearance.artworkCornerRadiusDp.dp
    val shape = RoundedCornerShape(radius)

    val seed0 = track?.paletteSeedColors?.getOrNull(0)?.let { Color(it) } ?: tokens.glassElevatedTint
    val seed1 = track?.paletteSeedColors?.getOrNull(1)?.let { Color(it) } ?: tokens.accent.copy(alpha = 0.35f)
    val seed2 = track?.paletteSeedColors?.getOrNull(2)?.let { Color(it) } ?: tokens.canvasBase

    Box(
        modifier = modifier
            .clip(shape)
            .background(seed2)
    ) {
        if (track?.artworkUrl != null) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = "${track.title} album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(seed0, seed1, seed2),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
                // Quiet architectural horizon band
                drawRect(
                    color = Color.White.copy(alpha = 0.06f),
                    topLeft = Offset(0f, h * 0.58f),
                    size = Size(w, 1.5f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = w * 0.24f,
                    center = Offset(w * 0.5f, h * 0.44f)
                )
            }
        }
    }
}
