package com.vesper.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing

@Composable
fun VesperMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val rawProgress = if (track.durationMs > 0L) {
        (positionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.scrubberSpring(),
        label = "miniProgress"
    )
    val playBtnInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playBtnInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.95f else 1f,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.pressSpring(),
        label = "miniPlayScale"
    )

    VesperGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(track.id) {
                var dragDelta = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragDelta = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        dragDelta += dragAmount
                        if (!triggered && dragDelta < -32f) {
                            triggered = true
                            onExpand()
                        }
                    }
                )
            }
            .pointerInput(track.id) {
                var hDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { hDrag = 0f },
                    onHorizontalDrag = { _, dragAmount -> hDrag += dragAmount },
                    onDragEnd = {
                        if (hDrag < -72f) onSkipNext()
                        else if (hDrag > 72f) onSkipPrevious()
                    }
                )
            }
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(20.dp),
        elevated = true
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.md, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    track = track,
                    cornerRadiusOverride = 10.dp,
                    modifier = Modifier.size(40.dp)
                )

                Spacer(modifier = Modifier.width(VesperSpacing.md))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(VesperSpacing.sm))

                IconButton(
                    onClick = onTogglePlayPause,
                    interactionSource = playBtnInteraction,
                    modifier = Modifier
                        .size(44.dp)
                        .scale(playScale)
                        .clip(CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = tokens.textPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .offset(x = if (isPlaying) 0.dp else 1.dp)
                    )
                }
            }

            // Hairline progress bar along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(tokens.textPrimary.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.dp)
                        .background(tokens.accent)
                )
            }
        }
    }
}
