package com.vesper.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.vector.ImageVector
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

@Composable
fun NowPlayingSheet(
    track: Track,
    queueTracks: List<Track>,
    isPlaying: Boolean,
    positionMs: Long,
    isFocusMode: Boolean,
    sleepTimerMinutes: Int?,
    playbackErrorMessage: String?,
    swipeArtworkToSkip: Boolean,
    doubleTapArtworkToFavorite: Boolean,
    onDismiss: () -> Unit,
    onToggleFocusMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenFullScreenLyrics: () -> Unit,
    onOpenEq: () -> Unit,
    onSelectQueueTrack: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    var showQueueSheet by remember { mutableStateOf(false) }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isFocusMode) 0f else 1f,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.sheetTween(),
        label = "focusChromeAlpha"
    )

    val glowColor = track.paletteSeedColors.firstOrNull()?.let { Color(it) } ?: tokens.accent

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(track.id) {
                var vDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { vDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> vDrag += dragAmount },
                    onDragEnd = {
                        if (vDrag > 120f) onDismiss()
                        else if (vDrag < -120f) onOpenFullScreenLyrics()
                    }
                )
            }
    ) {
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
                            text = if (sleepTimerMinutes < 0) "End of track" else "${sleepTimerMinutes}m sleep",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.accent,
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

            // Center Artwork with color-matched ambient glow + optional gestures
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(vertical = VesperSpacing.lg),
                contentAlignment = Alignment.Center
            ) {
                val gestureModifier = Modifier
                    .then(
                        if (doubleTapArtworkToFavorite) {
                            Modifier.pointerInput(track.id) {
                                detectTapGestures(onDoubleTap = { onToggleFavorite() })
                            }
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (swipeArtworkToSkip) {
                            Modifier.pointerInput(track.id) {
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                                    onDragEnd = {
                                        if (totalDrag < -90f) onSkipNext()
                                        else if (totalDrag > 90f) onSkipPrevious()
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )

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
                        .then(gestureModifier)
                )
            }

            // Metadata + Waveform Scrubber + Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
            ) {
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

                // Focus Mode inline synced lyric preview (tap to open Full-Screen Lyrics)
                if (isFocusMode) {
                    val activeLine = track.syncedLyrics
                        .lastOrNull { it.timestampMs <= positionMs }
                        ?.text
                        ?: "${track.title} — ${track.artist}"
                    Text(
                        text = activeLine,
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenFullScreenLyrics)
                            .padding(vertical = 4.dp)
                    )
                }

                WaveformScrubber(
                    peaks = track.waveformPeaks,
                    positionMs = positionMs,
                    durationMs = track.durationMs,
                    onSeekTo = onSeekTo
                )

                if (!playbackErrorMessage.isNullOrBlank() && !isFocusMode) {
                    Text(
                        text = playbackErrorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accent
                    )
                }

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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DrawerTriggerButton(
                                icon = Icons.Rounded.Lyrics,
                                label = "Lyrics",
                                onClick = onOpenFullScreenLyrics
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.QueueMusic,
                                label = "Queue",
                                onClick = { showQueueSheet = true }
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.Equalizer,
                                label = "10-Band EQ",
                                onClick = onOpenEq
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = tokens.glassElevatedTint,
            contentColor = tokens.textPrimary
        ) {
            QueueDrawerContent(
                tracks = queueTracks,
                currentTrackId = track.id,
                onSelectTrack = {
                    onSelectQueueTrack(it)
                    showQueueSheet = false
                }
            )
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
    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableStateOf(positionMs) }

    val displayedPositionMs = if (isDragging) dragPositionMs else positionMs
    val progress = if (durationMs > 0L) {
        (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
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
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            dragPositionMs = (fraction * durationMs).toLong()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            dragPositionMs = (fraction * durationMs).toLong()
                        },
                        onDragEnd = {
                            onSeekTo(dragPositionMs)
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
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
                text = formatDuration(displayedPositionMs),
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
    icon: ImageVector,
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
        tracks.take(8).forEach { item ->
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
