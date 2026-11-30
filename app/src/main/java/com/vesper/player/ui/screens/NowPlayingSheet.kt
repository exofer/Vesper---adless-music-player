package com.vesper.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.LocalVesperHazeState
import com.vesper.player.ui.components.TrackArtwork
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import kotlin.math.sin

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

    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.95f else 1f,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.pressSpring(),
        label = "npPlayScale"
    )

    val npHazeState = remember { HazeState() }

    CompositionLocalProvider(LocalVesperHazeState provides npHazeState) {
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
        AmbientBackdrop(
            activeTrack = track,
            modifier = Modifier.hazeSource(state = npHazeState)
        )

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

                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isFocusMode) tokens.surfaceSubtle else Color.Transparent)
                        .clickable(onClick = onToggleFocusMode)
                        .padding(horizontal = 12.dp),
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
                        text = if (isFocusMode) "Exit Focus" else "Focus",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isFocusMode) tokens.accent else tokens.textSecondary
                    )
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
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(appearance.artworkCornerRadiusDp.dp),
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f)
                        )
                        .then(gestureModifier)
                )
            }

            // Metadata + Waveform Scrubber + Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = chromeAlpha },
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
                            onClick = { if (!isFocusMode) onToggleFavorite() },
                            enabled = !isFocusMode,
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

                    // Focus Mode inline synced lyric preview overlaid in the same slot (zero layout jump)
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
                                .align(Alignment.CenterStart)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenFullScreenLyrics)
                                .padding(vertical = 4.dp)
                        )
                    }
                }

                WaveformScrubber(
                    trackId = track.id,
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

                Column(
                    modifier = Modifier.graphicsLayer { alpha = chromeAlpha },
                    verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
                ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (!isFocusMode) onSkipPrevious() },
                                enabled = !isFocusMode,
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
                                    .scale(playScale)
                                    .clickable(
                                        enabled = !isFocusMode,
                                        interactionSource = playInteraction,
                                        indication = null,
                                        onClick = onTogglePlayPause
                                    )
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
                                        modifier = Modifier
                                            .size(34.dp)
                                            .offset(x = if (isPlaying) 0.dp else 2.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { if (!isFocusMode) onSkipNext() },
                                enabled = !isFocusMode,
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
                                onClick = { if (!isFocusMode) onOpenFullScreenLyrics() }
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.QueueMusic,
                                label = "Queue",
                                onClick = { if (!isFocusMode) showQueueSheet = true }
                            )
                            DrawerTriggerButton(
                                icon = Icons.Rounded.Equalizer,
                                label = "10-Band EQ",
                                onClick = { if (!isFocusMode) onOpenEq() }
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
    trackId: String,
    peaks: List<Float>,
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val haptics = LocalHapticFeedback.current
    var isDragging by remember(trackId) { mutableStateOf(false) }
    var dragPositionMs by remember(trackId) { mutableLongStateOf(positionMs) }
    var lastHapticBar by remember(trackId) { mutableIntStateOf(-1) }
    val latestDurationMs by rememberUpdatedState(durationMs)

    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = if (appearance.reduceMotion) snap() else VesperMotion.scrubberSpring(),
        label = "scrubberLift"
    )

    val displayedPositionMs = if (isDragging) dragPositionMs else positionMs
    val progress = if (durationMs > 0L) {
        (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val safePeaks = remember(trackId, peaks) {
        if (peaks.isNotEmpty()) {
            peaks
        } else {
            val seed = abs(trackId.hashCode() % 100)
            List(56) { i ->
                val a = abs(sin((i * 0.37f) + seed * 1.13f))
                val b = abs(sin((i * 0.83f) + seed * 0.47f))
                (0.22f + 0.72f * (a * 0.65f + b * 0.35f)).coerceIn(0.18f, 0.98f)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(trackId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        val dur = latestDurationMs.coerceAtLeast(1L)
                        val startFrac = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragPositionMs = (startFrac * dur).toLong()
                        lastHapticBar = (startFrac * safePeaks.size).toInt()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            val activeDur = latestDurationMs.coerceAtLeast(1L)
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            dragPositionMs = (frac * activeDur).toLong()
                            val barIdx = (frac * safePeaks.size).toInt()
                            if (barIdx != lastHapticBar) {
                                lastHapticBar = barIdx
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        onSeekTo(dragPositionMs)
                        isDragging = false
                        lastHapticBar = -1
                    }
                }
        ) {
            val barCount = safePeaks.size
            val slotWidth = size.width / barCount
            val barWidth = (slotWidth * 0.52f).coerceAtLeast(2.dp.toPx())
            val centerY = size.height / 2f
            val maxBarHeight = size.height * 0.80f

            safePeaks.forEachIndexed { index, amplitude ->
                val barFraction = (index + 0.5f) / barCount
                val isPlayed = barFraction <= progress
                val dist = kotlin.math.abs(barFraction - progress)
                val proximityBoost = if (dragLift > 0.01f && dist < 0.09f) {
                    val norm = 1f - (dist / 0.09f)
                    1f + (0.24f * norm * dragLift)
                } else {
                    1f
                }
                val barHeight = (amplitude * maxBarHeight * proximityBoost)
                    .coerceIn(4.dp.toPx(), size.height * 0.96f)
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val y = centerY - barHeight / 2f

                drawRoundRect(
                    color = if (isPlayed) {
                        tokens.accent
                    } else {
                        tokens.textPrimary.copy(alpha = 0.20f)
                    },
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }

            // Crisp 2dp playhead hairline
            val playheadX = (progress * size.width).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
            val playheadHeight = size.height * (0.72f + 0.24f * dragLift)
            drawRoundRect(
                color = tokens.textPrimary.copy(alpha = 0.72f + 0.28f * dragLift),
                topLeft = Offset(playheadX - 1.dp.toPx(), centerY - playheadHeight / 2f),
                size = Size(2.dp.toPx(), playheadHeight),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(displayedPositionMs),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = if (isDragging) tokens.accent else tokens.textSecondary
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
