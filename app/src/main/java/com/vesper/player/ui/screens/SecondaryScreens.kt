package com.vesper.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular

@Composable
fun SearchScreen(
    allTracks: List<Track>,
    currentTrackId: String?,
    listState: LazyListState,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    var query by remember { mutableStateOf("") }
    var selectedSource by remember { mutableStateOf<AudioSourceType?>(null) }

    val results = remember(query, selectedSource, allTracks) {
        allTracks.filter { track ->
            val matchesSource = selectedSource == null || track.sourceType == selectedSource
            val matchesQuery = query.isBlank() ||
                track.title.contains(query, ignoreCase = true) ||
                track.artist.contains(query, ignoreCase = true) ||
                track.album.contains(query, ignoreCase = true)
            matchesSource && matchesQuery
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = VesperSpacing.lg, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
    ) {
        item(key = "search_header") {
            Text(
                text = "Search",
                style = MaterialTheme.typography.displaySmall,
                color = tokens.textPrimary,
                modifier = Modifier.padding(horizontal = VesperSpacing.lg)
            )
        }

        item(key = "search_bar") {
            VesperGlassSurface(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Tracks, artists, albums",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.textTertiary
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.textPrimary),
                            cursorBrush = SolidColor(tokens.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item(key = "source_filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                item {
                    FilterPill(
                        label = "All",
                        selected = selectedSource == null,
                        onClick = { selectedSource = null }
                    )
                }
                item {
                    FilterPill(
                        label = "Local",
                        selected = selectedSource == AudioSourceType.LOCAL,
                        onClick = { selectedSource = AudioSourceType.LOCAL }
                    )
                }
                item {
                    FilterPill(
                        label = "YouTube Music",
                        selected = selectedSource == AudioSourceType.YOUTUBE_MUSIC,
                        onClick = { selectedSource = AudioSourceType.YOUTUBE_MUSIC }
                    )
                }
                item {
                    FilterPill(
                        label = "SoundCloud",
                        selected = selectedSource == AudioSourceType.SOUNDCLOUD,
                        onClick = { selectedSource = AudioSourceType.SOUNDCLOUD }
                    )
                }
            }
        }

        item(key = "playlist_import_trigger") {
            VesperGlassSurface(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import Playlist URL",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Spotify, YouTube Music, or SoundCloud link (Milestone 3)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        items(results, key = { "search_${it.id}" }) { track ->
            TrackRowItem(
                track = track,
                isActive = track.id == currentTrackId,
                onClick = { onPlayTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                modifier = Modifier.padding(horizontal = VesperSpacing.lg)
            )
        }
    }
}

@Composable
fun LibraryScreen(
    allTracks: List<Track>,
    musicFolders: List<FolderEntity>,
    isScanningFolder: Boolean,
    currentTrackId: String?,
    listState: LazyListState,
    onAddMusicFolder: (Uri) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val segments = listOf("Tracks", "Artists", "Albums", "Playlists", "Folders")
    var selectedSegment by remember { mutableStateOf("Tracks") }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAddMusicFolder(uri)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = VesperSpacing.lg, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
    ) {
        item(key = "library_title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                    color = tokens.textPrimary
                )
                VesperGlassSurface(shape = RoundedCornerShape(50)) {
                    Text(
                        text = "${musicFolders.size} folders",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item(key = "library_segments") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                items(segments, key = { it }) { segment ->
                    FilterPill(
                        label = segment,
                        selected = segment == selectedSegment,
                        onClick = { selectedSegment = segment }
                    )
                }
            }
        }

        item(key = "add_folder_btn") {
            VesperGlassSurface(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg)
                    .clickable(enabled = !isScanningFolder) {
                        folderPickerLauncher.launch(null)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
                ) {
                    if (isScanningFolder) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isScanningFolder) "Scanning folder..." else "Add Local Folder",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "Select FLAC, WAV, ALAC, OPUS, or MP3 directories",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
        }

        if (selectedSegment == "Folders") {
            items(musicFolders, key = { it.treeUri }) { folder ->
                VesperGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = folder.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = "${folder.trackCount} tracks",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = tokens.accent
                        )
                    }
                }
            }
        } else {
            items(allTracks, key = { "lib_tab_${it.id}" }) { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(track) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    modifier = Modifier.padding(horizontal = VesperSpacing.lg)
                )
            }
        }
    }
}

@Composable
fun ArtistDetailModal(
    artist: Artist,
    tracks: List<Track>,
    currentTrackId: String?,
    onDismiss: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val artistTracks = tracks.filter { it.artist.equals(artist.name, ignoreCase = true) }
        .ifEmpty { tracks.take(3) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.glassElevatedTint,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
            verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.textPrimary
                )
                Text(
                    text = "${artist.primaryGenre} • ${artistTracks.size} tracks",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = tokens.textSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                VesperGlassSurface(
                    shape = RoundedCornerShape(50),
                    elevated = true,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            artistTracks.firstOrNull()?.let {
                                onPlayTrack(it)
                                onDismiss()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Play All",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textPrimary
                        )
                    }
                }

                VesperGlassSurface(
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            artistTracks.randomOrNull()?.let {
                                onPlayTrack(it)
                                onDismiss()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.textSecondary
                        )
                    }
                }
            }

            artistTracks.forEach { track ->
                TrackRowItem(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(track) },
                    onToggleFavorite = { onToggleFavorite(track.id) }
                )
            }

            Spacer(modifier = Modifier.height(VesperSpacing.lg))
        }
    }
}

@Composable
fun ConnectionsSheet(
    onDismiss: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val services = listOf(
        "YouTube Music" to "Accountless stream extraction active",
        "SoundCloud" to "Accountless stream extraction active",
        "Spotify" to "Public playlist link import ready",
        "Last.fm / ListenBrainz" to "Optional scrobbling disconnected"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.glassElevatedTint,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VesperSpacing.xl, vertical = VesperSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
        ) {
            Text(
                text = "Optional Connections",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.textPrimary
            )
            Text(
                text = "Vesper runs 100% accountless by default. Connect a service only if you want private library sync or scrobbling.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
            services.forEach { (name, status) ->
                VesperGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(VesperSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(VesperSpacing.lg))
        }
    }
}
