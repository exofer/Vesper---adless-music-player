package com.vesper.player.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vesper.player.R
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.HomeFilter
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.VesperUiState
import com.vesper.player.ui.components.TrackArtwork
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular

@Composable
fun HomeScreen(
    uiState: VesperUiState,
    listState: LazyListState,
    onSelectFilter: (HomeFilter) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onClearRecentlyPlayed: () -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenConnections: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = VesperSpacing.lg, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.xl)
    ) {
        // Top Header: Vesper wordmark + unobtrusive Accountless status pill
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.vesper_logo),
                        contentDescription = "Vesper logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                    )
                    Text(
                        text = "Vesper",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.textPrimary
                    )
                }

                VesperGlassSurface(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(36.dp)
                        .clickable(onClick = onOpenConnections)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(tokens.accent, CircleShape)
                        )
                        Text(
                            text = if (uiState.connectedAccountsCount == 0) {
                                "Accountless"
                            } else {
                                "${uiState.connectedAccountsCount} connected"
                            },
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        // Interactive Category Filter Pills
        item(key = "filter_pills") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                items(HomeFilter.entries, key = { it.name }) { filter ->
                    val selected = filter == uiState.selectedHomeFilter
                    FilterPill(
                        label = filter.label,
                        selected = selected,
                        onClick = { onSelectFilter(filter) }
                    )
                }
            }
        }

        // Dynamic Recently Played Shelf
        if (uiState.recentlyPlayedTracks.isNotEmpty()) {
            item(key = "recently_played") {
                Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VesperSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recently Played",
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClearRecentlyPlayed)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
                    ) {
                        items(uiState.recentlyPlayedTracks, key = { it.id }) { track ->
                            RecentlyPlayedCard(
                                track = track,
                                isActive = track.id == uiState.currentTrack?.id,
                                onClick = { onPlayTrack(track) }
                            )
                        }
                    }
                }
            }
        }

        // Separate Artists Section
        item(key = "artists") {
            Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                Text(
                    text = "Artists",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(horizontal = VesperSpacing.lg)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
                ) {
                    items(uiState.artists, key = { it.id }) { artist ->
                        ArtistAvatarItem(
                            artist = artist,
                            onClick = { onOpenArtist(artist) }
                        )
                    }
                }
            }
        }

        // Filtered Library Shelf
        item(key = "library_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.selectedHomeFilter == HomeFilter.ALL) {
                        "Library"
                    } else {
                        uiState.selectedHomeFilter.label
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.textPrimary
                )
                Text(
                    text = "${uiState.filteredTracks.size} tracks",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = tokens.textTertiary
                )
            }
        }

        items(uiState.filteredTracks, key = { "lib_${it.id}" }) { track ->
            TrackRowItem(
                track = track,
                isActive = track.id == uiState.currentTrack?.id,
                onClick = { onPlayTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                modifier = Modifier.padding(horizontal = VesperSpacing.lg)
            )
        }
    }
}

@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current

    if (selected) {
        Box(
            modifier = modifier
                .height(36.dp)
                .clip(RoundedCornerShape(50))
                .background(tokens.accent)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.onAccent
            )
        }
    } else {
        VesperGlassSurface(
            shape = RoundedCornerShape(50),
            modifier = modifier
                .height(36.dp)
                .clickable(onClick = onClick)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun RecentlyPlayedCard(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current

    VesperGlassSurface(
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        elevated = isActive
    ) {
        Column(
            modifier = Modifier.padding(VesperSpacing.md),
            verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
        ) {
            TrackArtwork(
                track = track,
                cornerRadiusOverride = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = track.codec,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = if (track.isLossless) tokens.accent else tokens.textTertiary
                )
                Text(
                    text = formatRelativeTime(track.lastPlayedEpochMs),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = tokens.textTertiary
                )
            }
        }
    }
}

@Composable
private fun ArtistAvatarItem(
    artist: Artist,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val initials = artist.name
        .split(" ")
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")

    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = VesperSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
    ) {
        VesperGlassSurface(
            shape = CircleShape,
            modifier = Modifier.size(68.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(artist.accentColorHex).copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = artist.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${artist.trackCount} tracks",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = tokens.textTertiary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TrackRowItem(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current

    VesperGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        elevated = isActive
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VesperSpacing.md, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtwork(
                track = track,
                cornerRadiusOverride = 10.dp,
                modifier = Modifier.size(48.dp)
            )

            Spacer(modifier = Modifier.width(VesperSpacing.md))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Now playing",
                            tint = tokens.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) tokens.accent else tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "${track.artist} • ${track.codecStamp}",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = tokens.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = tokens.textTertiary,
                modifier = Modifier.padding(horizontal = VesperSpacing.sm)
            )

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
                    contentDescription = if (track.isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (track.isFavorite) tokens.accent else tokens.textTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

private fun formatRelativeTime(epochMs: Long?): String {
    if (epochMs == null) return ""
    val diffMs = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    return when {
        minutes < 2L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        else -> "${hours / 24L}d ago"
    }
}
