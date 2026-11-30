package com.vesper.player.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vesper.player.data.SampleLibrary
import com.vesper.player.data.local.FolderDao
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.data.local.LocalLibraryScanner
import com.vesper.player.data.local.OfflineCacheManager
import com.vesper.player.data.local.PlaylistDao
import com.vesper.player.data.local.PlaylistEntity
import com.vesper.player.data.local.PortableBackupRepository
import com.vesper.player.data.local.TrackDao
import com.vesper.player.data.local.toDomain
import com.vesper.player.data.local.toEntity
import com.vesper.player.data.preferences.AppearancePreferencesRepository
import com.vesper.player.data.preferences.AudioPlaybackPreferencesRepository
import com.vesper.player.data.preferences.ConnectionService
import com.vesper.player.data.preferences.ConnectionState
import com.vesper.player.data.preferences.ConnectionsRepository
import com.vesper.player.data.preferences.FeedPreferencesRepository
import com.vesper.player.data.remote.AccountlessStreamRepository
import com.vesper.player.data.remote.HomeFeedRepository
import com.vesper.player.data.remote.HomeFeedShelf
import com.vesper.player.data.remote.LrclibLyricsRepository
import com.vesper.player.data.remote.PlaylistImporterRepository
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.AudioFocusBehavior
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.domain.model.FeedPreferences
import com.vesper.player.domain.model.FeedPriorityMode
import com.vesper.player.domain.model.HomeFilter
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.PlaybackAndBehaviorSettings
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.SettingsCategory
import com.vesper.player.domain.model.SleepTimerOption
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.domain.model.Track
import com.vesper.player.playback.PlaybackController
import com.vesper.player.playback.PlaybackStateSnapshot
import com.vesper.player.playback.VesperDspAudioProcessor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class VesperTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
    SETTINGS("Settings")
}

data class VesperUiState(
    val selectedTab: VesperTab = VesperTab.HOME,
    val selectedHomeFilter: HomeFilter = HomeFilter.ALL,
    val selectedSettingsCategory: SettingsCategory = SettingsCategory.ALL,
    val allTracks: List<Track> = SampleLibrary.tracks,
    val remoteSearchResults: List<Track> = emptyList(),
    val isSearchingRemote: Boolean = false,
    val remoteSearchError: String? = null,
    val artists: List<Artist> = SampleLibrary.artists,
    val musicFolders: List<FolderEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val connections: List<ConnectionState> = emptyList(),
    val offlineCacheBytes: Long = 0L,
    val isImportingPlaylist: Boolean = false,
    val importStatusMessage: String? = null,
    val backupStatusMessage: String? = null,
    val playbackErrorMessage: String? = null,
    val isFetchingLyrics: Boolean = false,
    val currentTrack: Track? = SampleLibrary.tracks.firstOrNull(),
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 48_000L,
    val isNowPlayingExpanded: Boolean = false,
    val isFullScreenLyricsOpen: Boolean = false,
    val isEqSheetOpen: Boolean = false,
    val isFocusMode: Boolean = false,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSeconds: Int? = null,
    val isScanningFolder: Boolean = false,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val dsp: AudioDspSettings = AudioDspSettings(),
    val behavior: PlaybackAndBehaviorSettings = PlaybackAndBehaviorSettings(),
    val feedPreferences: FeedPreferences = FeedPreferences(),
    val homeFeedShelves: List<HomeFeedShelf> = emptyList(),
    val activeArtistDetail: Artist? = null,
    val isConnectionsSheetOpen: Boolean = false
) {
    val connectedAccountsCount: Int
        get() = connections.count { it.isConnected }

    val offlineCacheMbText: String
        get() {
            val mb = offlineCacheBytes / (1024f * 1024f)
            return if (mb < 1f && offlineCacheBytes > 0L) "< 1 MB" else "${mb.toInt()} MB"
        }

    val sleepTimerRemainingMinutes: Int?
        get() = when {
            sleepTimerOption == SleepTimerOption.END_OF_TRACK -> -1
            sleepTimerRemainingSeconds != null -> ((sleepTimerRemainingSeconds + 59) / 60).coerceAtLeast(1)
            else -> null
        }

    val filteredTracks: List<Track>
        get() = when (selectedHomeFilter) {
            HomeFilter.ALL -> allTracks
            HomeFilter.LOSSLESS -> allTracks.filter { it.isLossless }
            HomeFilter.FAVORITES -> allTracks.filter { it.isFavorite }
            HomeFilter.AMBIENT -> allTracks.filter { it.genre.equals("Ambient", ignoreCase = true) }
            HomeFilter.ELECTRONIC -> allTracks.filter { it.genre.equals("Electronic", ignoreCase = true) }
            HomeFilter.LOCAL -> allTracks.filter { it.sourceType == AudioSourceType.LOCAL }
        }

    val recentlyPlayedTracks: List<Track>
        get() = filteredTracks
            .filter { it.lastPlayedEpochMs != null }
            .sortedByDescending { it.lastPlayedEpochMs }
}

private data class LocalEphemeralState(
    val selectedTab: VesperTab = VesperTab.HOME,
    val selectedHomeFilter: HomeFilter = HomeFilter.ALL,
    val selectedSettingsCategory: SettingsCategory = SettingsCategory.ALL,
    val currentTrackId: String? = SampleLibrary.tracks.firstOrNull()?.id,
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 48_000L,
    val isNowPlayingExpanded: Boolean = false,
    val isFullScreenLyricsOpen: Boolean = false,
    val isEqSheetOpen: Boolean = false,
    val isFocusMode: Boolean = false,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSeconds: Int? = null,
    val isScanningFolder: Boolean = false,
    val remoteSearchResults: List<Track> = emptyList(),
    val isSearchingRemote: Boolean = false,
    val remoteSearchError: String? = null,
    val isImportingPlaylist: Boolean = false,
    val importStatusMessage: String? = null,
    val backupStatusMessage: String? = null,
    val playbackErrorMessage: String? = null,
    val isFetchingLyrics: Boolean = false,
    val activeArtistDetail: Artist? = null,
    val isConnectionsSheetOpen: Boolean = false
)

private data class PrefsBundle(
    val appearance: AppearanceSettings,
    val dsp: AudioDspSettings,
    val behavior: PlaybackAndBehaviorSettings,
    val connections: List<ConnectionState>,
    val feedPreferences: FeedPreferences
)

private data class DataBundle(
    val tracks: List<Track>,
    val folders: List<FolderEntity>,
    val playlists: List<PlaylistEntity>,
    val cacheBytes: Long
)

@HiltViewModel
class VesperViewModel @Inject constructor(
    private val appearanceRepository: AppearancePreferencesRepository,
    private val audioPrefsRepository: AudioPlaybackPreferencesRepository,
    private val connectionsRepository: ConnectionsRepository,
    private val feedPreferencesRepository: FeedPreferencesRepository,
    private val homeFeedRepository: HomeFeedRepository,
    private val trackDao: TrackDao,
    private val folderDao: FolderDao,
    private val playlistDao: PlaylistDao,
    private val localScanner: LocalLibraryScanner,
    private val streamRepository: AccountlessStreamRepository,
    private val playlistImporter: PlaylistImporterRepository,
    private val lyricsRepository: LrclibLyricsRepository,
    private val offlineCacheManager: OfflineCacheManager,
    private val portableBackupRepository: PortableBackupRepository,
    private val playbackController: PlaybackController,
    private val dspProcessor: VesperDspAudioProcessor
) : ViewModel() {

    private val _local = MutableStateFlow(LocalEphemeralState())
    private val _homeFeedShelves = MutableStateFlow<List<HomeFeedShelf>>(emptyList())
    private var sleepTimerJob: Job? = null
    private var searchJob: Job? = null

    private val tracksFlow = trackDao.observeAllTracks().map { entities ->
        if (entities.isEmpty()) SampleLibrary.tracks else entities.map { it.toDomain() }
    }

    private val prefsFlow = combine(
        appearanceRepository.appearanceSettings,
        audioPrefsRepository.dspSettings,
        audioPrefsRepository.behaviorSettings,
        connectionsRepository.connections,
        feedPreferencesRepository.feedPreferences
    ) { appearance, dsp, behavior, connections, feedPrefs ->
        PrefsBundle(appearance, dsp, behavior, connections, feedPrefs)
    }

    private val dataFlow = combine(
        tracksFlow,
        folderDao.observeFolders(),
        playlistDao.observePlaylists(),
        offlineCacheManager.cacheBytes,
        _homeFeedShelves
    ) { tracks, folders, playlists, cacheBytes, _ ->
        DataBundle(tracks, folders, playlists, cacheBytes)
    }

    val uiState: StateFlow<VesperUiState> = combine(
        _local,
        prefsFlow,
        dataFlow,
        playbackController.snapshot
    ) { local, prefs, data, playerSnap ->
        val shelfTracks = _homeFeedShelves.value.flatMap { it.tracks }
        val allKnownTracks = (data.tracks + local.remoteSearchResults + shelfTracks).distinctBy { it.id }
        val effectiveTrackId = if (playerSnap.usingRealPlayer && playerSnap.activeTrackId != null) {
            playerSnap.activeTrackId
        } else {
            local.currentTrackId
        }
        val rawTrack = allKnownTracks.firstOrNull { it.id == effectiveTrackId }
            ?: data.tracks.firstOrNull()
        val currentTrack = if (rawTrack != null && playerSnap.usingRealPlayer && playerSnap.durationMs > 0L) {
            rawTrack.copy(durationMs = playerSnap.durationMs)
        } else {
            rawTrack
        }
        val effectiveIsPlaying = if (playerSnap.usingRealPlayer) playerSnap.isPlaying else local.isPlaying
        val effectivePosition = if (playerSnap.usingRealPlayer) playerSnap.positionMs else local.playbackPositionMs

        val derivedArtists = data.tracks
            .groupBy { it.artist }
            .map { (name, artistTracks) ->
                Artist(
                    id = "art_${name.lowercase().replace(" ", "_")}",
                    name = name,
                    trackCount = artistTracks.size,
                    primaryGenre = artistTracks.firstOrNull()?.genre ?: "Music",
                    accentColorHex = artistTracks.firstOrNull()?.paletteSeedColors?.firstOrNull() ?: 0xFF4F6D8A
                )
            }
            .sortedByDescending { it.trackCount }

        VesperUiState(
            selectedTab = local.selectedTab,
            selectedHomeFilter = local.selectedHomeFilter,
            selectedSettingsCategory = local.selectedSettingsCategory,
            allTracks = data.tracks,
            remoteSearchResults = local.remoteSearchResults,
            isSearchingRemote = local.isSearchingRemote,
            remoteSearchError = local.remoteSearchError,
            artists = if (derivedArtists.isNotEmpty()) derivedArtists else SampleLibrary.artists,
            musicFolders = data.folders,
            playlists = data.playlists,
            connections = prefs.connections,
            offlineCacheBytes = data.cacheBytes,
            isImportingPlaylist = local.isImportingPlaylist,
            importStatusMessage = local.importStatusMessage,
            backupStatusMessage = local.backupStatusMessage,
            playbackErrorMessage = playerSnap.errorMessage,
            isFetchingLyrics = local.isFetchingLyrics,
            currentTrack = currentTrack,
            isPlaying = effectiveIsPlaying,
            playbackPositionMs = effectivePosition,
            isNowPlayingExpanded = local.isNowPlayingExpanded,
            isFullScreenLyricsOpen = local.isFullScreenLyricsOpen,
            isEqSheetOpen = local.isEqSheetOpen,
            isFocusMode = local.isFocusMode,
            sleepTimerOption = local.sleepTimerOption,
            sleepTimerRemainingSeconds = local.sleepTimerRemainingSeconds,
            isScanningFolder = local.isScanningFolder,
            appearance = prefs.appearance,
            dsp = prefs.dsp,
            behavior = prefs.behavior,
            feedPreferences = prefs.feedPreferences,
            homeFeedShelves = _homeFeedShelves.value,
            activeArtistDetail = local.activeArtistDetail,
            isConnectionsSheetOpen = local.isConnectionsSheetOpen
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VesperUiState()
    )

    init {
        seedDatabaseIfEmpty()
        observeDspSettings()
        observeFeedPreferences()
        startPreviewTicker()
        playbackController.setOnTrackEndedListener {
            onTrackCompleted()
        }
        playbackController.setOnStreamForbiddenListener { trackId, resumePosMs ->
            val track = (uiState.value.allTracks + uiState.value.remoteSearchResults)
                .firstOrNull { it.id == trackId }
                ?: uiState.value.currentTrack
            if (track != null) {
                playTrackAt(track.copy(mediaUri = null), startPositionMs = resumePosMs)
            }
        }
    }

    private fun observeFeedPreferences() {
        viewModelScope.launch {
            combine(
                feedPreferencesRepository.feedPreferences,
                tracksFlow
            ) { prefs, tracks -> prefs to tracks }
                .collect { (prefs, tracks) ->
                    if (!prefs.showPickedForYouShelf && !prefs.showGenreMixesShelf) {
                        _homeFeedShelves.value = emptyList()
                    } else {
                        _homeFeedShelves.value = runCatching {
                            homeFeedRepository.generateLocalizedShelves(prefs, tracks)
                        }.getOrDefault(emptyList())
                    }
                }
        }
    }

    private fun seedDatabaseIfEmpty() {
        viewModelScope.launch {
            if (trackDao.getTrackCount() == 0) {
                trackDao.upsertTracks(SampleLibrary.tracks.map { it.toEntity() })
            }
        }
    }

    private fun observeDspSettings() {
        viewModelScope.launch {
            audioPrefsRepository.dspSettings.collect { dsp ->
                dspProcessor.updateSettings(dsp)
            }
        }
    }

    private fun startPreviewTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(500L)
                val state = uiState.value
                val track = state.currentTrack
                if (playbackController.snapshot.value.usingRealPlayer) {
                    if (track != null) {
                        val remaining = (track.durationMs - state.playbackPositionMs).coerceAtLeast(0L)
                        playbackController.applyCrossfadeRamp(remaining, state.dsp.crossfadeSeconds)
                    }
                    continue
                }

                if (!state.isPlaying || track == null) continue
                val nextPos = state.playbackPositionMs + 500L
                if (nextPos >= track.durationMs) {
                    onTrackCompleted()
                } else {
                    _local.update { it.copy(playbackPositionMs = nextPos) }
                }
            }
        }
    }

    private fun onTrackCompleted() {
        val state = uiState.value
        if (state.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
            playbackController.setPlaying(false)
            _local.update {
                it.copy(
                    isPlaying = false,
                    sleepTimerOption = SleepTimerOption.OFF,
                    sleepTimerRemainingSeconds = null
                )
            }
            return
        }
        if (state.behavior.autoplayQueue) {
            skipNext()
        } else {
            playbackController.setPlaying(false)
            _local.update { it.copy(isPlaying = false, playbackPositionMs = 0L) }
        }
    }

    fun selectTab(tab: VesperTab) {
        _local.update { it.copy(selectedTab = tab) }
    }

    fun selectHomeFilter(filter: HomeFilter) {
        _local.update { it.copy(selectedHomeFilter = filter) }
    }

    fun selectSettingsCategory(category: SettingsCategory) {
        _local.update { it.copy(selectedSettingsCategory = category) }
    }

    fun playTrack(track: Track) {
        playTrackAt(track, 0L)
    }

    fun playTrackAt(track: Track, startPositionMs: Long) {
        viewModelScope.launch {
            // Prefer cached local file if present, else existing mediaUri, else resolve stream URL
            val trackWithSource = if (track.mediaUri.isNullOrBlank() && track.sourceUrl.isNullOrBlank()) {
                val match = streamRepository.searchTracks(
                    query = "${track.title} ${track.artist}",
                    source = AudioSourceType.YOUTUBE_MUSIC,
                    limit = 1
                ).tracks.firstOrNull()
                if (match != null) {
                    track.copy(
                        sourceUrl = match.sourceUrl,
                        artworkUrl = track.artworkUrl ?: match.artworkUrl
                    )
                } else {
                    track
                }
            } else {
                track
            }

            val playableTrack = when {
                !trackWithSource.localCachePath.isNullOrBlank() ->
                    trackWithSource.copy(mediaUri = "file://${trackWithSource.localCachePath}")
                !trackWithSource.mediaUri.isNullOrBlank() && !isStreamUrlExpired(trackWithSource.mediaUri) ->
                    trackWithSource
                !trackWithSource.sourceUrl.isNullOrBlank() -> {
                    val resolved = streamRepository.resolvePlayableStream(trackWithSource)
                    if (resolved != null) {
                        trackWithSource.copy(
                            mediaUri = resolved.streamUrl,
                            codec = resolved.codec,
                            bitrateKbps = resolved.bitrateKbps ?: trackWithSource.bitrateKbps
                        )
                    } else {
                        trackWithSource
                    }
                }
                else -> trackWithSource
            }

            // Persist track metadata into Room without ephemeral googlevideo stream URLs
            val persistableTrack = if (playableTrack.sourceType != AudioSourceType.LOCAL &&
                playableTrack.localCachePath.isNullOrBlank()
            ) {
                playableTrack.copy(mediaUri = null)
            } else {
                playableTrack
            }
            trackDao.upsertTracks(listOf(persistableTrack.toEntity()))
            trackDao.markPlayed(playableTrack.id, System.currentTimeMillis())

            val queue = (listOf(playableTrack) + uiState.value.allTracks).distinctBy { it.id }
            playbackController.playQueue(queue, playableTrack.id, startPositionMs)

            _local.update {
                it.copy(
                    currentTrackId = playableTrack.id,
                    isPlaying = true,
                    playbackPositionMs = startPositionMs
                )
            }

            if (playableTrack.syncedLyrics.isEmpty()) {
                fetchLyricsForTrack(playableTrack)
            }
        }
    }

    private fun isStreamUrlExpired(mediaUri: String): Boolean {
        val expireSec = Regex("""[?&]expire=(\d+)""").find(mediaUri)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: return false
        val nowSec = System.currentTimeMillis() / 1000L
        return nowSec >= (expireSec - 300L)
    }

    fun togglePlayPause() {
        val state = uiState.value
        val next = !state.isPlaying
        if (next && !playbackController.snapshot.value.usingRealPlayer && state.currentTrack != null) {
            playTrack(state.currentTrack)
            return
        }
        playbackController.setPlaying(next)
        _local.update { it.copy(isPlaying = next) }
    }

    fun skipNext() {
        val tracks = uiState.value.allTracks
        if (tracks.isEmpty()) return
        val currentIdx = tracks.indexOfFirst { it.id == uiState.value.currentTrack?.id }
        val nextTrack = tracks[(currentIdx + 1) % tracks.size]
        playTrack(nextTrack)
    }

    fun skipPrevious() {
        val state = uiState.value
        if (state.playbackPositionMs > 3_500L) {
            seekTo(0L)
        } else {
            val tracks = state.allTracks
            if (tracks.isEmpty()) return
            val currentIdx = tracks.indexOfFirst { it.id == state.currentTrack?.id }
            val prevIdx = if (currentIdx <= 0) tracks.lastIndex else currentIdx - 1
            playTrack(tracks[prevIdx])
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = (uiState.value.currentTrack?.durationMs ?: 0L).coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, duration)
        playbackController.seekTo(clamped)
        _local.update { it.copy(playbackPositionMs = clamped) }
    }

    fun toggleFavorite(trackId: String) {
        val track = (uiState.value.allTracks + uiState.value.remoteSearchResults)
            .firstOrNull { it.id == trackId } ?: return
        viewModelScope.launch {
            trackDao.upsertTracks(listOf(track.copy(isFavorite = !track.isFavorite).toEntity()))
        }
    }

    fun clearRecentlyPlayed() {
        viewModelScope.launch {
            trackDao.clearRecentlyPlayed()
        }
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _local.update {
            it.copy(
                isNowPlayingExpanded = expanded,
                isFocusMode = if (expanded) it.isFocusMode else false,
                isFullScreenLyricsOpen = if (expanded) it.isFullScreenLyricsOpen else false
            )
        }
    }

    fun setFullScreenLyricsOpen(open: Boolean) {
        _local.update { it.copy(isFullScreenLyricsOpen = open) }
        if (open) {
            uiState.value.currentTrack?.let { track ->
                if (track.syncedLyrics.isEmpty()) {
                    fetchLyricsForTrack(track)
                }
            }
        }
    }

    fun retryFetchLyrics() {
        uiState.value.currentTrack?.let { fetchLyricsForTrack(it) }
    }

    private fun fetchLyricsForTrack(track: Track) {
        viewModelScope.launch {
            _local.update { it.copy(isFetchingLyrics = true) }
            lyricsRepository.fetchAndCacheLyrics(track)
            _local.update { it.copy(isFetchingLyrics = false) }
        }
    }

    fun setEqSheetOpen(open: Boolean) {
        _local.update { it.copy(isEqSheetOpen = open) }
    }

    fun toggleFocusMode() {
        _local.update { it.copy(isFocusMode = !it.isFocusMode) }
    }

    fun openArtistDetail(artist: Artist) {
        _local.update { it.copy(activeArtistDetail = artist) }
    }

    fun closeArtistDetail() {
        _local.update { it.copy(activeArtistDetail = null) }
    }

    fun setConnectionsSheetOpen(open: Boolean) {
        _local.update { it.copy(isConnectionsSheetOpen = open) }
    }

    // Accountless Remote Search (YouTube Music & SoundCloud via NewPipeExtractor)
    fun searchRemote(query: String, source: AudioSourceType?) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _local.update {
                it.copy(
                    remoteSearchResults = emptyList(),
                    isSearchingRemote = false,
                    remoteSearchError = null
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            _local.update { it.copy(isSearchingRemote = true, remoteSearchError = null) }
            val outcome = streamRepository.searchTracks(query, source)
            _local.update {
                it.copy(
                    remoteSearchResults = outcome.tracks,
                    isSearchingRemote = false,
                    remoteSearchError = outcome.errorMessage
                )
            }
        }
    }

    // Playlist URL Importer (Spotify, YouTube Music, SoundCloud)
    fun importPlaylistUrl(url: String) {
        viewModelScope.launch {
            _local.update { it.copy(isImportingPlaylist = true, importStatusMessage = null) }
            val result = playlistImporter.importFromUrl(url)
            _local.update {
                it.copy(
                    isImportingPlaylist = false,
                    importStatusMessage = result.fold(
                        onSuccess = { res -> "Imported ${res.importedCount} tracks from ${res.playlistName}" },
                        onFailure = { err -> err.message ?: "Import failed" }
                    )
                )
            }
        }
    }

    fun clearImportStatus() {
        _local.update { it.copy(importStatusMessage = null) }
    }

    // Offline Cache
    fun cacheTrackOffline(track: Track) {
        viewModelScope.launch {
            val behavior = uiState.value.behavior
            offlineCacheManager.cacheTrackOffline(
                track = track,
                wifiOnly = behavior.wifiOnlyDownloads,
                limitGb = behavior.offlineCacheLimitGb
            )
        }
    }

    fun clearOfflineCache() {
        viewModelScope.launch {
            offlineCacheManager.clearCache()
        }
    }

    // Optional Connections
    fun connectService(service: ConnectionService, credential: String) {
        viewModelScope.launch {
            connectionsRepository.connect(service, credential)
        }
    }

    fun signOutService(service: ConnectionService) {
        viewModelScope.launch {
            connectionsRepository.signOutAndClear(service)
        }
    }

    // Sleep Timer
    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF || option == SleepTimerOption.END_OF_TRACK) {
            _local.update { it.copy(sleepTimerOption = option, sleepTimerRemainingSeconds = null) }
            return
        }
        val totalSec = (option.minutes ?: 15) * 60
        _local.update { it.copy(sleepTimerOption = option, sleepTimerRemainingSeconds = totalSec) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining--
                _local.update { it.copy(sleepTimerRemainingSeconds = remaining) }
            }
            if (remaining <= 0) {
                playbackController.setPlaying(false)
                _local.update {
                    it.copy(
                        isPlaying = false,
                        sleepTimerOption = SleepTimerOption.OFF,
                        sleepTimerRemainingSeconds = null
                    )
                }
            }
        }
    }

    // SAF Local Library Folder Management
    fun addMusicFolder(treeUri: Uri) {
        viewModelScope.launch {
            _local.update { it.copy(isScanningFolder = true) }
            localScanner.addAndScanFolder(treeUri)
            _local.update { it.copy(isScanningFolder = false) }
        }
    }

    fun rescanAllFolders() {
        val folders = uiState.value.musicFolders
        if (folders.isEmpty()) return
        viewModelScope.launch {
            _local.update { it.copy(isScanningFolder = true) }
            folders.forEach { localScanner.rescanFolder(it.treeUri) }
            _local.update { it.copy(isScanningFolder = false) }
        }
    }

    fun removeMusicFolder(treeUri: String) {
        viewModelScope.launch {
            folderDao.deleteFolder(treeUri)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = portableBackupRepository.exportToUri(uri)
            _local.update {
                it.copy(
                    backupStatusMessage = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "Backup export failed" }
                    )
                )
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = portableBackupRepository.importFromUri(uri)
            _local.update {
                it.copy(
                    backupStatusMessage = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "Backup import failed" }
                    )
                )
            }
        }
    }

    // Appearance Preferences
    fun setThemePreset(preset: ThemePreset) = viewModelScope.launch { appearanceRepository.setThemePreset(preset) }
    fun setBlurIntensityDp(value: Float) = viewModelScope.launch { appearanceRepository.setBlurIntensityDp(value) }
    fun setSurfaceTintOpacity(value: Float) = viewModelScope.launch { appearanceRepository.setSurfaceTintOpacity(value) }
    fun setGrainOpacity(value: Float) = viewModelScope.launch { appearanceRepository.setGrainOpacity(value) }
    fun setSpecularRimBrightness(value: Float) = viewModelScope.launch { appearanceRepository.setSpecularRimBrightness(value) }
    fun setArtworkCornerRadiusDp(value: Float) = viewModelScope.launch { appearanceRepository.setArtworkCornerRadiusDp(value) }
    fun setReduceMotion(enabled: Boolean) = viewModelScope.launch { appearanceRepository.setReduceMotion(enabled) }
    fun setPureOledBlack(enabled: Boolean) = viewModelScope.launch { appearanceRepository.setPureOledBlack(enabled) }

    // Audio & DSP Preferences
    fun setDirectFloatPcm(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setDirectFloatPcm(enabled) }
    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setGaplessPlayback(enabled) }
    fun setCrossfadeSeconds(seconds: Float) = viewModelScope.launch { audioPrefsRepository.setCrossfadeSeconds(seconds) }
    fun setReplayGainMode(mode: ReplayGainMode) = viewModelScope.launch { audioPrefsRepository.setReplayGainMode(mode) }
    fun setHeadphoneCrossfeed(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setHeadphoneCrossfeed(enabled) }
    fun setSoftLimiterEnabled(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setSoftLimiterEnabled(enabled) }
    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setEqEnabled(enabled) }
    fun setPreampDb(db: Float) = viewModelScope.launch { audioPrefsRepository.setPreampDb(db) }
    fun selectEqPreset(preset: EqPreset) = viewModelScope.launch { audioPrefsRepository.selectEqPreset(preset) }
    fun setEqBandGain(index: Int, gainDb: Float) = viewModelScope.launch { audioPrefsRepository.setEqBandGain(index, gainDb) }

    // Playback, Storage, Lyrics & Gestures Preferences
    fun setAutoplayQueue(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setAutoplayQueue(enabled) }
    fun setAudioFocusBehavior(behavior: AudioFocusBehavior) = viewModelScope.launch { audioPrefsRepository.setAudioFocusBehavior(behavior) }
    fun setOfflineCacheLimitGb(gb: Int) = viewModelScope.launch { audioPrefsRepository.setOfflineCacheLimitGb(gb) }
    fun setWifiOnlyDownloads(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setWifiOnlyDownloads(enabled) }
    fun setSwipeArtworkToSkip(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setSwipeArtworkToSkip(enabled) }
    fun setDoubleTapArtworkToFavorite(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setDoubleTapArtworkToFavorite(enabled) }
    fun setBlurInactiveLyricsLines(enabled: Boolean) = viewModelScope.launch { audioPrefsRepository.setBlurInactiveLyricsLines(enabled) }
    fun setLyricsTextSize(size: LyricsTextSize) = viewModelScope.launch { audioPrefsRepository.setLyricsTextSize(size) }

    // Home Feed & Onboarding Preferences
    fun toggleFeedLanguage(language: String) = viewModelScope.launch { feedPreferencesRepository.toggleLanguage(language) }
    fun setFeedContentCountry(code: String) = viewModelScope.launch { feedPreferencesRepository.setContentCountry(code) }
    fun toggleFeedGenre(genre: String) = viewModelScope.launch { feedPreferencesRepository.toggleGenre(genre) }
    fun setFeedPriorityMode(mode: FeedPriorityMode) = viewModelScope.launch { feedPreferencesRepository.setFeedPriorityMode(mode) }
    fun setShowPickedForYouShelf(show: Boolean) = viewModelScope.launch { feedPreferencesRepository.setShowPickedForYouShelf(show) }
    fun setShowGenreMixesShelf(show: Boolean) = viewModelScope.launch { feedPreferencesRepository.setShowGenreMixesShelf(show) }
    fun setShowRecentlyPlayedShelf(show: Boolean) = viewModelScope.launch { feedPreferencesRepository.setShowRecentlyPlayedShelf(show) }
    fun setShowArtistsShelf(show: Boolean) = viewModelScope.launch { feedPreferencesRepository.setShowArtistsShelf(show) }
    fun replayOnboarding() = viewModelScope.launch { feedPreferencesRepository.setOnboardingCompleted(false) }
}
