package com.vesper.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.TrackArtwork
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular

private enum class NowPlayingDrawer {
    NONE, LYRICS, QUEUE, EQ
}

@Composable
fun NowPlayingSheet(
    track: Track,
    queueTracks: List<Track>,
    isPlaying: Boolean,
    positionMs: Long,
    isFocusMode: Boolean,
    sleepTimerMinutes: Int?,
    onDismiss: () -> Unit,
    onToggleFocusMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectQueueTrack: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    var activeDrawer by remember { mutableStateOf(NowPlayingDrawer.NONE) }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isFocusMode) 0f else 1f,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.sheetTween(),
        label = "focusChromeAlpha"
    )

    val glowColor = track.paletteSeedColors.firstOrNull()?.let { Color(it) } ?: tokens.accent

    Box(modifier = modifier.fillMaxSize()) {
        AmbientBackdrop(activeTrack = track)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = VesperSpacing.xl, vertical = VesperSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header: Dismiss chevron + Sleep Timer badge + Focus Mode toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .alpha(chromeAlpha)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse Now Playing",
                        tint = tokens.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                if (sleepTimerMinutes != null && !isFocusMode) {
                    VesperGlassSurface(shape = RoundedCornerShape(50)) {
                        Text(
                            text = "${sleepTimerMinutes}m sleep",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                VesperGlassSurface(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(40.dp)
                        .clickable(onClick = onToggleFocusMode)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isFocusMode) {
                                Icons.Rounded.VisibilityOff
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = null,
                            tint = if (isFocusMode) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isFocusMode) "Exit Focus" else "Focus Mode",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isFocusMode) tokens.accent else tokens.textPrimary
                        )
                    }
                }
            }

            // Center Artwork with color-matched ambient glow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(vertical = VesperSpacing.lg),
                contentAlignment = Alignment.Center
            ) {
                TrackArtwork(
                    track = track,
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .aspectRatio(1f)
                        .shadow(
                            elevation = 28.dp,
                            shape = RoundedCornerShape(appearance.artworkCornerRadiusDp.dp),
                            ambientColor = glowColor,
                            spotColor = glowColor
                        )
                )
            }

            // Metadata + Waveform Scrubber + Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
            ) {
                // Metadata row (hidden in Focus Mode, leaving only centered artwork, waveform, lyrics)
                AnimatedVisibility(
                    visible = !isFocusMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = tokens.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.codecStamp,
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = if (track.isLossless) tokens.accent else tokens.textTertiary
                            )
                        }

                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) {
                                    Icons.Rounded.Favorite
                                } else {
                                    Icons.Outlined.FavoriteBorder
                                },
                                contentDescription = "Toggle favorite",
                                tint = if (track.isFavorite) tokens.accent else tokens.textSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Focus Mode inline synced lyric preview
                if (isFocusMode) {
                    val activeLine = track.syncedLyrics
                        .lastOrNull { it.timestampMs <= positionMs }
                        ?.text
                        ?: "${track.title} — ${track.artist}"
                    Text(
                        text = activeLine,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Scrubbable Waveform Progress Bar + Tabular Timestamps
                WaveformScrubber(
                    peaks = track.waveformPeaks,
                    positionMs = positionMs,
                    durationMs = track.durationMs,
                    onSeekTo = onSeekTo
                )

                // Tactile Transport Controls + Bottom Drawer Triggers
                AnimatedVisibility(
                    visible = !isFocusMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onSkipPrevious,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous track",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            VesperGlassSurface(
                                shape = CircleShape,
                                elevated = true,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clickable(onClick = onTogglePlayPause)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.Rounded.PlayArrow
                                        },
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = tokens.textPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onSkipNext,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next track",
                                    tint = tokens.textPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        // Subtle Bottom Triggers: Lyrics, Queue, EQ
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DrawerTriggerButton(
                                icon = Icons.Rounded.Lyrics,
                                label = "Lyrics",
                                onClick = { activeDrawer = NowPlayingDrawer.LYRICS }
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.QueueMusic,
                                label = "Queue",
                                onClick = { activeDrawer = NowPlayingDrawer.QUEUE }
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.Equalizer,
                                label = "10-Band EQ",
                                onClick = { activeDrawer = NowPlayingDrawer.EQ }
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeDrawer != NowPlayingDrawer.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeDrawer = NowPlayingDrawer.NONE },
            containerColor = tokens.glassElevatedTint,
            contentColor = tokens.textPrimary
        ) {
            when (activeDrawer) {
                NowPlayingDrawer.LYRICS -> LyricsDrawerContent(
                    track = track,
                    positionMs = positionMs,
                    onSeekTo = onSeekTo
                )
                NowPlayingDrawer.QUEUE -> QueueDrawerContent(
                    tracks = queueTracks,
                    currentTrackId = track.id,
                    onSelectTrack = {
                        onSelectQueueTrack(it)
                        activeDrawer = NowPlayingDrawer.NONE
                    }
                )
                NowPlayingDrawer.EQ -> EqPreviewDrawerContent()
                NowPlayingDrawer.NONE -> Unit
            }
        }
    }
}

@Composable
private fun WaveformScrubber(
    peaks: List<Float>,
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val safePeaks = if (peaks.isEmpty()) List(48) { 0.45f } else peaks

    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekTo((fraction * durationMs).toLong())
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekTo((fraction * durationMs).toLong())
                    }
                }
        ) {
            val barCount = safePeaks.size
            val slotWidth = size.width / barCount
            val barWidth = (slotWidth * 0.54f).coerceAtLeast(2.dp.toPx())
            val centerY = size.height / 2f
            val maxBarHeight = size.height * 0.85f

            safePeaks.forEachIndexed { index, amplitude ->
                val barFraction = (index + 0.5f) / barCount
                val isPlayed = barFraction <= progress
                val barHeight = (amplitude * maxBarHeight).coerceAtLeast(4.dp.toPx())
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val y = centerY - barHeight / 2f

                drawRoundRect(
                    color = if (isPlayed) {
                        tokens.accent
                    } else {
                        tokens.textPrimary.copy(alpha = 0.22f)
                    },
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(positionMs),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = tokens.textSecondary
            )
            Text(
                text = formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = tokens.textSecondary
            )
        }
    }
}

@Composable
private fun DrawerTriggerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tokens.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = tokens.textSecondary
        )
    }
}

@Composable
private fun LyricsDrawerContent(
    track: Track,
    positionMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val tokens = LocalVesperTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VesperSpacing.xl, vertical = VesperSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
    ) {
        Text(
            text = "Synced Lyrics",
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary
        )
        if (track.syncedLyrics.isEmpty()) {
            Text(
                text = "No local lyrics cached for this track. LRCLIB lookup is wired in Milestone 3.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
                modifier = Modifier.padding(bottom = VesperSpacing.xl)
            )
        } else {
            track.syncedLyrics.forEach { line ->
                val isCurrent = line == track.syncedLyrics.lastOrNull { it.timestampMs <= positionMs }
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrent) tokens.textPrimary else tokens.textTertiary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSeekTo(line.timestampMs) }
                        .padding(vertical = VesperSpacing.sm)
                )
            }
            Spacer(modifier = Modifier.height(VesperSpacing.lg))
        }
    }
}

@Composable
private fun QueueDrawerContent(
    tracks: List<Track>,
    currentTrackId: String,
    onSelectTrack: (Track) -> Unit
) {
    val tokens = LocalVesperTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VesperSpacing.xl, vertical = VesperSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
    ) {
        Text(
            text = "Playback Queue",
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary
        )
        tracks.take(6).forEach { item ->
            val isCurrent = item.id == currentTrackId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectTrack(item) }
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrent) tokens.accent else tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = formatDuration(item.durationMs),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = tokens.textTertiary
                )
            }
        }
        Spacer(modifier = Modifier.height(VesperSpacing.lg))
    }
}

@Composable
private fun EqPreviewDrawerContent() {
    val tokens = LocalVesperTokens.current
    val bands = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VesperSpacing.xl, vertical = VesperSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
    ) {
        Text(
            text = "10-Band Parametric EQ",
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary
        )
        Text(
            text = "Flat reference curve (0.0 dB). Real-time Media3 AudioProcessor DSP attaches in Milestone 2.",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = VesperSpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            bands.forEach { freq ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(72.dp)
                            .background(tokens.textPrimary.copy(alpha = 0.14f), RoundedCornerShape(2.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(tokens.accent, CircleShape)
                        )
                    }
                    Text(
                        text = freq,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = tokens.textTertiary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(VesperSpacing.lg))
    }
}
