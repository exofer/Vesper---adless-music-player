package com.vesper.player.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.data.local.PlaylistEntity
import com.vesper.player.data.local.decodeTrackIdsJson
import com.vesper.player.data.preferences.ConnectionService
import com.vesper.player.data.preferences.ConnectionState
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    allTracks: List<Track>,
    remoteResults: List<Track>,
    isSearchingRemote: Boolean,
    remoteSearchError: String?,
    isImportingPlaylist: Boolean,
    importStatusMessage: String?,
    currentTrackId: String?,
    listState: LazyListState,
    onSearchRemote: (String, AudioSourceType?) -> Unit,
    onImportPlaylistUrl: (String) -> Unit,
    onClearImportStatus: () -> Unit,
    onCacheTrackOffline: (Track) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    var query by remember { mutableStateOf("") }
    var selectedSource by remember { mutableStateOf<AudioSourceType?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var playlistUrlInput by remember { mutableStateOf("") }

    // Debounced accountless NewPipeExtractor search
    LaunchedEffect(query, selectedSource) {
        if (query.trim().length >= 2 && selectedSource != AudioSourceType.LOCAL) {
            delay(450L)
            onSearchRemote(query.trim(), selectedSource)
        } else if (query.isBlank()) {
            onSearchRemote("", selectedSource)
        }
    }

    val localResults = remember(query, selectedSource, allTracks) {
        allTracks.filter { track ->
            val matchesSource = selectedSource == null || track.sourceType == selectedSource
            val matchesQuery = query.isBlank() ||
                track.title.contains(query, ignoreCase = true) ||
                track.artist.contains(query, ignoreCase = true) ||
                track.album.contains(query, ignoreCase = true)
            matchesSource && matchesQuery
        }
    }

    val combinedResults = remember(localResults, remoteResults, selectedSource) {
        if (selectedSource == AudioSourceType.LOCAL) {
            localResults
        } else {
            (localResults + remoteResults).distinctBy { it.id }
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfaceSubtle)
                    .border(1.dp, tokens.hairlineBorder, RoundedCornerShape(14.dp))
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
                                text = "Local, YouTube Music, SoundCloud",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.textTertiary
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (query.isNotBlank() && selectedSource != AudioSourceType.LOCAL) {
                                        onSearchRemote(query.trim(), selectedSource)
                                    }
                                }
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.textPrimary),
                            cursorBrush = SolidColor(tokens.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (isSearchingRemote) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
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
                    .clickable {
                        onClearImportStatus()
                        showImportDialog = true
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isImportingPlaylist) {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isImportingPlaylist) "Importing playlist..." else "Import Playlist URL",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.textPrimary
                        )
                        Text(
                            text = importStatusMessage ?: "Public Spotify, YouTube Music, or SoundCloud link",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (importStatusMessage != null) tokens.accent else tokens.textSecondary
                        )
                    }
                }
            }
        }

        if (!remoteSearchError.isNullOrBlank()) {
            item(key = "search_error") {
                VesperGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VesperSpacing.lg)
                ) {
                    Text(
                        text = remoteSearchError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(VesperSpacing.md)
                    )
                }
            }
        } else if (query.isNotBlank() && !isSearchingRemote && combinedResults.isEmpty()) {
            item(key = "search_empty") {
                Text(
                    text = "No matching tracks found for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(horizontal = VesperSpacing.lg)
                )
            }
        }

        items(combinedResults, key = { "search_${it.id}" }) { track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackRowItem(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onPlayTrack(track) },
                    onToggleFavorite = { onToggleFavorite(track.id) },
                    modifier = Modifier.weight(1f)
                )
                if (track.sourceType != AudioSourceType.LOCAL && track.sourceUrl != null) {
                    IconButton(
                        onClick = { onCacheTrackOffline(track) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (track.localCachePath != null) {
                                Icons.Rounded.DownloadDone
                            } else {
                                Icons.Rounded.Download
                            },
                            contentDescription = "Cache offline",
                            tint = if (track.localCachePath != null) tokens.accent else tokens.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = tokens.glassElevatedTint,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textSecondary,
            title = { Text("Import Playlist URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                    Text("Paste a public Spotify, YouTube Music, or SoundCloud playlist URL.")
                    OutlinedTextField(
                        value = playlistUrlInput,
                        onValueChange = { playlistUrlInput = it },
                        singleLine = true,
                        placeholder = { Text("https://...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onImportPlaylistUrl(playlistUrlInput)
                        playlistUrlInput = ""
                        showImportDialog = false
                    }
                ) {
                    Text("Import", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}

@Composable
fun LibraryScreen(
    allTracks: List<Track>,
    artists: List<Artist>,
    musicFolders: List<FolderEntity>,
    playlists: List<PlaylistEntity>,
    offlineCacheMbText: String,
    isScanningFolder: Boolean,
    currentTrackId: String?,
    listState: LazyListState,
    onAddMusicFolder: (Uri) -> Unit,
    onRemoveMusicFolder: (String) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    val segments = listOf("Tracks", "Artists", "Albums", "Playlists", "Folders")
    var selectedSegment by remember { mutableStateOf("Tracks") }

    val albums = remember(allTracks) {
        allTracks.groupBy { it.album to it.artist }
            .map { (key, tracks) -> Triple(key.first, key.second, tracks) }
            .sortedBy { it.first }
    }
    val totalPlays = remember(allTracks) { allTracks.sumOf { it.playCount } }
    val losslessCount = remember(allTracks) { allTracks.count { it.isLossless } }
    val favoritesCount = remember(allTracks) { allTracks.count { it.isFavorite } }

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
                        text = "Offline: $offlineCacheMbText",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = tokens.textSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item(key = "library_stats") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                LibraryStatCard("Tracks", "${allTracks.size}", Modifier.weight(1f))
                LibraryStatCard("Lossless", "$losslessCount", Modifier.weight(1f))
                LibraryStatCard("Favorites", "$favoritesCount", Modifier.weight(1f))
                LibraryStatCard("Plays", "$totalPlays", Modifier.weight(1f))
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

        when (selectedSegment) {
            "Artists" -> {
                items(artists, key = { "lib_art_${it.id}" }) { artist ->
                    VesperGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VesperSpacing.lg)
                            .clickable { onOpenArtist(artist) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = artist.primaryGenre,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "${artist.trackCount} tracks",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
            "Albums" -> {
                items(albums, key = { "lib_alb_${it.first}_${it.second}" }) { (album, artist, tracks) ->
                    VesperGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VesperSpacing.lg)
                            .clickable { tracks.firstOrNull()?.let(onPlayTrack) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "${tracks.size} tracks",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
            "Folders" -> {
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
                            Column(modifier = Modifier.weight(1f)) {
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
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRemoveMusicFolder(folder.treeUri) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            "Playlists" -> {
                items(playlists, key = { it.id }) { playlist ->
                    val ids = decodeTrackIdsJson(playlist.trackIdsJson)
                    VesperGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = VesperSpacing.lg)
                            .clickable {
                                val firstTrack = allTracks.firstOrNull { it.id in ids }
                                if (firstTrack != null) onPlayTrack(firstTrack)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = VesperSpacing.lg, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = playlist.sourceLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "${ids.size} tracks",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
            else -> {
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
}

@Composable
private fun LibraryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    VesperGlassSurface(
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = tokens.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textTertiary
            )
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
    connections: List<ConnectionState>,
    onConnect: (ConnectionService, String) -> Unit,
    onSignOut: (ConnectionService) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    var editingService by remember { mutableStateOf<ConnectionService?>(null) }
    var credentialInput by remember { mutableStateOf("") }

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
                text = "Vesper runs 100% accountless by default. Connect a token only if you want private sync or scrobbling.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
            connections.forEach { item ->
                VesperGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(VesperSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.service.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = if (item.isConnected) {
                                    "Connected (${item.accountLabel})"
                                } else {
                                    item.service.hint
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (item.isConnected) tokens.accent else tokens.textSecondary
                            )
                        }

                        if (item.isConnected) {
                            Text(
                                text = "Sign Out & Clear Session",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSignOut(item.service) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        } else {
                            Text(
                                text = "Connect",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        credentialInput = ""
                                        editingService = item.service
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(VesperSpacing.lg))
        }
    }

    editingService?.let { service ->
        AlertDialog(
            onDismissRequest = { editingService = null },
            containerColor = tokens.glassElevatedTint,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textSecondary,
            title = { Text("Connect ${service.label}") },
            text = {
                OutlinedTextField(
                    value = credentialInput,
                    onValueChange = { credentialInput = it },
                    singleLine = true,
                    placeholder = { Text(service.hint) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConnect(service, credentialInput)
                        editingService = null
                    }
                ) {
                    Text("Save", color = tokens.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingService = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}
