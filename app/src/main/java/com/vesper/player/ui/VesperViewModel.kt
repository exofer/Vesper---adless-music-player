package com.vesper.player.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vesper.player.data.SampleLibrary
import com.vesper.player.data.preferences.AppearancePreferencesRepository
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.HomeFilter
import com.vesper.player.domain.model.SettingsCategory
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.domain.model.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    val currentTrack: Track? = SampleLibrary.tracks.firstOrNull(),
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 48_000L,
    val isNowPlayingExpanded: Boolean = false,
    val isFocusMode: Boolean = false,
    val connectedAccountsCount: Int = 0,
    val sleepTimerRemainingMinutes: Int? = null,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val activeArtistDetail: Artist? = null,
    val isConnectionsSheetOpen: Boolean = false
) {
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

@HiltViewModel
class VesperViewModel @Inject constructor(
    private val appearanceRepository: AppearancePreferencesRepository
) : ViewModel() {

    private val _state = MutableStateFlow(VesperUiState())

    val uiState: StateFlow<VesperUiState> = combine(
        _state,
        appearanceRepository.appearanceSettings
    ) { state, appearance ->
        state.copy(appearance = appearance)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VesperUiState()
    )

    init {
        startPlaybackTicker()
    }

    private fun startPlaybackTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(500L)
                _state.update { current ->
                    val track = current.currentTrack
                    if (!current.isPlaying || track == null) {
                        current
                    } else {
                        val nextPos = current.playbackPositionMs + 500L
                        if (nextPos >= track.durationMs) {
                            advanceToNextTrack(current)
                        } else {
                            current.copy(playbackPositionMs = nextPos)
                        }
                    }
                }
            }
        }
    }

    fun selectTab(tab: VesperTab) {
        _state.update { it.copy(selectedTab = tab) }
    }

    fun selectHomeFilter(filter: HomeFilter) {
        _state.update { it.copy(selectedHomeFilter = filter) }
    }

    fun selectSettingsCategory(category: SettingsCategory) {
        _state.update { it.copy(selectedSettingsCategory = category) }
    }

    fun playTrack(track: Track) {
        val now = System.currentTimeMillis()
        _state.update { current ->
            val updatedTracks = current.allTracks.map { item ->
                if (item.id == track.id) item.copy(lastPlayedEpochMs = now) else item
            }
            val updatedTrack = updatedTracks.first { it.id == track.id }
            current.copy(
                allTracks = updatedTracks,
                currentTrack = updatedTrack,
                isPlaying = true,
                playbackPositionMs = 0L
            )
        }
    }

    fun togglePlayPause() {
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun skipNext() {
        val now = System.currentTimeMillis()
        _state.update { current ->
            advanceToNextTrack(current, timestampMs = now)
        }
    }

    fun skipPrevious() {
        _state.update { current ->
            if (current.playbackPositionMs > 3_500L) {
                current.copy(playbackPositionMs = 0L)
            } else {
                val tracks = current.allTracks
                val currentIdx = tracks.indexOfFirst { it.id == current.currentTrack?.id }
                val prevIdx = if (currentIdx <= 0) tracks.lastIndex else currentIdx - 1
                val prevTrack = tracks.getOrNull(prevIdx) ?: return@update current
                current.copy(
                    currentTrack = prevTrack,
                    playbackPositionMs = 0L,
                    isPlaying = true
                )
            }
        }
    }

    fun seekTo(positionMs: Long) {
        _state.update { current ->
            val duration = current.currentTrack?.durationMs ?: 0L
            current.copy(playbackPositionMs = positionMs.coerceIn(0L, duration))
        }
    }

    fun toggleFavorite(trackId: String) {
        _state.update { current ->
            val updatedTracks = current.allTracks.map { item ->
                if (item.id == trackId) item.copy(isFavorite = !item.isFavorite) else item
            }
            val updatedCurrent = if (current.currentTrack?.id == trackId) {
                updatedTracks.firstOrNull { it.id == trackId }
            } else {
                current.currentTrack
            }
            current.copy(
                allTracks = updatedTracks,
                currentTrack = updatedCurrent
            )
        }
    }

    fun clearRecentlyPlayed() {
        _state.update { current ->
            current.copy(
                allTracks = current.allTracks.map { it.copy(lastPlayedEpochMs = null) }
            )
        }
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _state.update {
            it.copy(
                isNowPlayingExpanded = expanded,
                isFocusMode = if (expanded) it.isFocusMode else false
            )
        }
    }

    fun toggleFocusMode() {
        _state.update { it.copy(isFocusMode = !it.isFocusMode) }
    }

    fun openArtistDetail(artist: Artist) {
        _state.update { it.copy(activeArtistDetail = artist) }
    }

    fun closeArtistDetail() {
        _state.update { it.copy(activeArtistDetail = null) }
    }

    fun setConnectionsSheetOpen(open: Boolean) {
        _state.update { it.copy(isConnectionsSheetOpen = open) }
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

    private fun advanceToNextTrack(
        current: VesperUiState,
        timestampMs: Long = System.currentTimeMillis()
    ): VesperUiState {
        val tracks = current.allTracks
        if (tracks.isEmpty()) return current
        val currentIdx = tracks.indexOfFirst { it.id == current.currentTrack?.id }
        val nextTrack = tracks[(currentIdx + 1) % tracks.size]
        val updatedTracks = tracks.map { item ->
            if (item.id == nextTrack.id) item.copy(lastPlayedEpochMs = timestampMs) else item
        }
        return current.copy(
            allTracks = updatedTracks,
            currentTrack = updatedTracks.first { it.id == nextTrack.id },
            playbackPositionMs = 0L,
            isPlaying = true
        )
    }
}
