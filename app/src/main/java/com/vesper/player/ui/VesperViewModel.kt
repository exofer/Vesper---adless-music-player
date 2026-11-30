package com.vesper.player.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vesper.player.data.SampleLibrary
import com.vesper.player.data.local.FolderDao
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.data.local.LocalLibraryScanner
import com.vesper.player.data.local.TrackDao
import com.vesper.player.data.local.toDomain
import com.vesper.player.data.local.toEntity
import com.vesper.player.data.preferences.AppearancePreferencesRepository
import com.vesper.player.data.preferences.AudioPlaybackPreferencesRepository
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.AudioFocusBehavior
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.domain.model.HomeFilter
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.PlaybackAndBehaviorSettings
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.SettingsCategory
import com.vesper.player.domain.model.SleepTimerOption
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.domain.model.Track
import com.vesper.player.playback.PlaybackController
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
    val artists: List<Artist> = SampleLibrary.artists,
    val musicFolders: List<FolderEntity> = emptyList(),
    val currentTrack: Track? = SampleLibrary.tracks.firstOrNull(),
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 48_000L,
    val isNowPlayingExpanded: Boolean = false,
    val isFullScreenLyricsOpen: Boolean = false,
    val isEqSheetOpen: Boolean = false,
    val isFocusMode: Boolean = false,
    val connectedAccountsCount: Int = 0,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSeconds: Int? = null,
    val isScanningFolder: Boolean = false,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val dsp: AudioDspSettings = AudioDspSettings(),
    val behavior: PlaybackAndBehaviorSettings = PlaybackAndBehaviorSettings(),
    val activeArtistDetail: Artist? = null,
    val isConnectionsSheetOpen: Boolean = false
) {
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
    val activeArtistDetail: Artist? = null,
    val isConnectionsSheetOpen: Boolean = false
)

@HiltViewModel
class VesperViewModel @Inject constructor(
    private val appearanceRepository: AppearancePreferencesRepository,
    private val audioPrefsRepository: AudioPlaybackPreferencesRepository,
    private val trackDao: TrackDao,
    private val folderDao: FolderDao,
    private val localScanner: LocalLibraryScanner,
    private val playbackController: PlaybackController,
    private val dspProcessor: VesperDspAudioProcessor
) : ViewModel() {

    private val _local = MutableStateFlow(LocalEphemeralState())
    private var sleepTimerJob: Job? = null

    private val tracksFlow = trackDao.observeAllTracks().map { entities ->
        if (entities.isEmpty()) SampleLibrary.tracks else entities.map { it.toDomain() }
    }

    val uiState: StateFlow<VesperUiState> = combine(
        _local,
        tracksFlow,
        folderDao.observeFolders(),
        appearanceRepository.appearanceSettings,
        audioPrefsRepository.dspSettings,
        audioPrefsRepository.behaviorSettings,
        playbackController.snapshot
    ) { args ->
        val local = args[0] as LocalEphemeralState
        @Suppress("UNCHECKED_CAST")
        val tracks = args[1] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val folders = args[2] as List<FolderEntity>
        val appearance = args[3] as AppearanceSettings
        val dsp = args[4] as AudioDspSettings
        val behavior = args[5] as PlaybackAndBehaviorSettings
        val playerSnap = args[6] as com.vesper.player.playback.PlaybackStateSnapshot

        val effectiveTrackId = if (playerSnap.usingRealPlayer && playerSnap.activeTrackId != null) {
            playerSnap.activeTrackId
        } else {
            local.currentTrackId
        }
        val currentTrack = tracks.firstOrNull { it.id == effectiveTrackId } ?: tracks.firstOrNull()
        val effectiveIsPlaying = if (playerSnap.usingRealPlayer) playerSnap.isPlaying else local.isPlaying
        val effectivePosition = if (playerSnap.usingRealPlayer) playerSnap.positionMs else local.playbackPositionMs

        val derivedArtists = tracks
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
            allTracks = tracks,
            artists = if (derivedArtists.isNotEmpty()) derivedArtists else SampleLibrary.artists,
            musicFolders = folders,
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
            appearance = appearance,
            dsp = dsp,
            behavior = behavior,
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
        startPreviewTicker()
        playbackController.setOnTrackEndedListener {
            onTrackCompleted()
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
        val tracks = uiState.value.allTracks
        playbackController.playQueue(tracks, track.id)
        _local.update {
            it.copy(
                currentTrackId = track.id,
                isPlaying = true,
                playbackPositionMs = 0L
            )
        }
        viewModelScope.launch {
            trackDao.markPlayed(track.id, System.currentTimeMillis())
        }
    }

    fun togglePlayPause() {
        val next = !uiState.value.isPlaying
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
        val duration = uiState.value.currentTrack?.durationMs ?: 0L
        val clamped = positionMs.coerceIn(0L, duration)
        playbackController.seekTo(clamped)
        _local.update { it.copy(playbackPositionMs = clamped) }
    }

    fun toggleFavorite(trackId: String) {
        val track = uiState.value.allTracks.firstOrNull { it.id == trackId } ?: return
        viewModelScope.launch {
            trackDao.setFavorite(trackId, !track.isFavorite)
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

    // Sleep Timer
    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _local.update { it.copy(sleepTimerOption = option, sleepTimerRemainingSeconds = null) }
            return
        }
        if (option == SleepTimerOption.END_OF_TRACK) {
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

    // Appearance Preferences
    fun setThemePreset(preset: ThemePreset) = viewModelScope.launch {
        appearanceRepository.setThemePreset(preset)
    }

    fun setBlurIntensityDp(value: Float) = viewModelScope.launch {
        appearanceRepository.setBlurIntensityDp(value)
    }

    fun setSurfaceTintOpacity(value: Float) = viewModelScope.launch {
        appearanceRepository.setSurfaceTintOpacity(value)
    }

    fun setGrainOpacity(value: Float) = viewModelScope.launch {
        appearanceRepository.setGrainOpacity(value)
    }

    fun setSpecularRimBrightness(value: Float) = viewModelScope.launch {
        appearanceRepository.setSpecularRimBrightness(value)
    }

    fun setArtworkCornerRadiusDp(value: Float) = viewModelScope.launch {
        appearanceRepository.setArtworkCornerRadiusDp(value)
    }

    fun setReduceMotion(enabled: Boolean) = viewModelScope.launch {
        appearanceRepository.setReduceMotion(enabled)
    }

    fun setPureOledBlack(enabled: Boolean) = viewModelScope.launch {
        appearanceRepository.setPureOledBlack(enabled)
    }

    // Audio & DSP Preferences
    fun setDirectFloatPcm(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setDirectFloatPcm(enabled)
    }

    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setGaplessPlayback(enabled)
    }

    fun setCrossfadeSeconds(seconds: Float) = viewModelScope.launch {
        audioPrefsRepository.setCrossfadeSeconds(seconds)
    }

    fun setReplayGainMode(mode: ReplayGainMode) = viewModelScope.launch {
        audioPrefsRepository.setReplayGainMode(mode)
    }

    fun setHeadphoneCrossfeed(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setHeadphoneCrossfeed(enabled)
    }

    fun setSoftLimiterEnabled(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setSoftLimiterEnabled(enabled)
    }

    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setEqEnabled(enabled)
    }

    fun setPreampDb(db: Float) = viewModelScope.launch {
        audioPrefsRepository.setPreampDb(db)
    }

    fun selectEqPreset(preset: EqPreset) = viewModelScope.launch {
        audioPrefsRepository.selectEqPreset(preset)
    }

    fun setEqBandGain(index: Int, gainDb: Float) = viewModelScope.launch {
        audioPrefsRepository.setEqBandGain(index, gainDb)
    }

    // Playback, Storage, Lyrics & Gestures Preferences
    fun setAutoplayQueue(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setAutoplayQueue(enabled)
    }

    fun setAudioFocusBehavior(behavior: AudioFocusBehavior) = viewModelScope.launch {
        audioPrefsRepository.setAudioFocusBehavior(behavior)
    }

    fun setOfflineCacheLimitGb(gb: Int) = viewModelScope.launch {
        audioPrefsRepository.setOfflineCacheLimitGb(gb)
    }

    fun setWifiOnlyDownloads(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setWifiOnlyDownloads(enabled)
    }

    fun setSwipeArtworkToSkip(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setSwipeArtworkToSkip(enabled)
    }

    fun setDoubleTapArtworkToFavorite(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setDoubleTapArtworkToFavorite(enabled)
    }

    fun setBlurInactiveLyricsLines(enabled: Boolean) = viewModelScope.launch {
        audioPrefsRepository.setBlurInactiveLyricsLines(enabled)
    }

    fun setLyricsTextSize(size: LyricsTextSize) = viewModelScope.launch {
        audioPrefsRepository.setLyricsTextSize(size)
    }
}
