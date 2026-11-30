package com.vesper.player.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.TrackArtwork
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.InterFontFamily
import com.vesper.player.ui.theme.LocalAppearanceSettings
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular

@Composable
fun FullScreenLyricsSheet(
    track: Track,
    isPlaying: Boolean,
    isFetchingLyrics: Boolean,
    positionMs: Long,
    lyricsTextSize: LyricsTextSize,
    blurInactiveLines: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetryLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val appearance = LocalAppearanceSettings.current
    val listState = rememberLazyListState()

    val lyrics = track.syncedLyrics
    val activeIndex = lyrics.indexOfLast { it.timestampMs <= positionMs }.coerceAtLeast(0)

    LaunchedEffect(activeIndex, lyrics.size) {
        if (lyrics.isNotEmpty() && activeIndex in lyrics.indices) {
            if (appearance.reduceMotion) {
                listState.scrollToItem(activeIndex)
            } else {
                listState.animateScrollToItem(activeIndex, scrollOffset = -180)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientBackdrop(activeTrack = track)

        // Subtle scrim for crisp readability over ambient mesh
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBase.copy(alpha = if (tokens.isDark) 0.42f else 0.35f))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: Artwork + Track Title/Artist + Close (swipe down to close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(track.id) {
                        var vDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { vDrag = 0f },
                            onVerticalDrag = { _, dragAmount -> vDrag += dragAmount },
                            onDragEnd = { if (vDrag > 90f) onDismiss() }
                        )
                    }
                    .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
                ) {
                    TrackArtwork(
                        track = track,
                        cornerRadiusOverride = 10.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
                }

                VesperGlassSurface(
                    shape = CircleShape,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close lyrics",
                            tint = tokens.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Full-Screen Spotify-style Large Synced Lyrics List
            if (lyrics.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.xl),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        Text(
                            text = if (isFetchingLyrics) "Searching LRCLIB..." else "No synced lyrics found",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = lyricsTextSize.activeSp.sp,
                            lineHeight = (lyricsTextSize.activeSp * 1.3f).sp,
                            color = tokens.textPrimary
                        )
                        if (!isFetchingLyrics) {
                            Text(
                                text = "Tap below to retry LRCLIB lookup for ${track.title}.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.textSecondary
                            )
                            VesperGlassSurface(
                                shape = RoundedCornerShape(50),
                                elevated = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onRetryLyrics)
                            ) {
                                Text(
                                    text = "Retry Lyrics",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = VesperSpacing.xl,
                        vertical = 48.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timestampMs}" }) { idx, line ->
                        val isActive = idx == activeIndex
                        val lineColor by animateColorAsState(
                            targetValue = if (isActive) tokens.textPrimary else tokens.textSecondary.copy(alpha = 0.52f),
                            animationSpec = if (appearance.reduceMotion) snap() else tween(240),
                            label = "lyricLineColor"
                        )

                        val blurModifier = if (!isActive && blurInactiveLines) {
                            Modifier.blur(1.4.dp)
                        } else {
                            Modifier
                        }

                        Text(
                            text = line.text,
                            fontFamily = InterFontFamily,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = if (isActive) lyricsTextSize.activeSp.sp else lyricsTextSize.inactiveSp.sp,
                            lineHeight = if (isActive) {
                                (lyricsTextSize.activeSp * 1.28f).sp
                            } else {
                                (lyricsTextSize.inactiveSp * 1.32f).sp
                            },
                            color = lineColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSeekTo(line.timestampMs) }
                                .then(blurModifier)
                                .alpha(if (isActive) 1f else 0.72f)
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }

            // Compact Bottom Transport Bar inside Full-Screen Lyrics
            VesperGlassSurface(
                shape = RoundedCornerShape(24.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    var isDraggingSlider by remember { mutableStateOf(false) }
                    var dragFraction by remember { mutableStateOf(0f) }
                    val currentFraction = if (isDraggingSlider) {
                        dragFraction
                    } else if (track.durationMs > 0L) {
                        (positionMs.toFloat() / track.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val displayedMs = if (isDraggingSlider) (dragFraction * track.durationMs).toLong() else positionMs

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration(displayedMs),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.textSecondary,
                            modifier = Modifier.width(42.dp)
                        )

                        Slider(
                            value = currentFraction,
                            onValueChange = { frac ->
                                isDraggingSlider = true
                                dragFraction = frac
                            },
                            onValueChangeFinished = {
                                onSeekTo((dragFraction * track.durationMs).toLong())
                                isDraggingSlider = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.accent,
                                activeTrackColor = tokens.accent,
                                inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.textSecondary,
                            modifier = Modifier.width(42.dp)
                        )

                        Spacer(modifier = Modifier.width(VesperSpacing.sm))

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .size(48.dp)
                                .background(tokens.accent, CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = tokens.onAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
