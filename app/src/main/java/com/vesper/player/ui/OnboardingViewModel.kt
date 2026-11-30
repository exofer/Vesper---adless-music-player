package com.vesper.player.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vesper.player.data.local.FolderDao
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.data.local.LocalLibraryScanner
import com.vesper.player.data.preferences.AppearancePreferencesRepository
import com.vesper.player.data.preferences.AudioPlaybackPreferencesRepository
import com.vesper.player.data.preferences.FeedPreferencesRepository
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.FeedPreferences
import com.vesper.player.domain.model.FeedPriorityMode
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.ThemePreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val appearance: AppearanceSettings = AppearanceSettings(),
    val feedPreferences: FeedPreferences = FeedPreferences(),
    val dspSettings: AudioDspSettings = AudioDspSettings(),
    val trackedFolders: List<FolderEntity> = emptyList(),
    val isScanningFolder: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val appearanceRepository: AppearancePreferencesRepository,
    private val feedPreferencesRepository: FeedPreferencesRepository,
    private val audioPrefsRepository: AudioPlaybackPreferencesRepository,
    private val localScanner: LocalLibraryScanner,
    folderDao: FolderDao
) : ViewModel() {

    private val isScanning = MutableStateFlow(false)

    val uiState: StateFlow<OnboardingUiState> = combine(
        appearanceRepository.appearanceSettings,
        feedPreferencesRepository.feedPreferences,
        audioPrefsRepository.dspSettings,
        folderDao.observeFolders(),
        isScanning
    ) { appearance, feedPrefs, dsp, folders, scanning ->
        OnboardingUiState(
            appearance = appearance,
            feedPreferences = feedPrefs,
            dspSettings = dsp,
            trackedFolders = folders,
            isScanningFolder = scanning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OnboardingUiState()
    )

    fun selectThemePreset(preset: ThemePreset) {
        viewModelScope.launch { appearanceRepository.setThemePreset(preset) }
    }

    fun setGlassBlurDp(blurDp: Float) {
        viewModelScope.launch { appearanceRepository.setBlurIntensityDp(blurDp) }
    }

    fun toggleLanguage(language: String) {
        viewModelScope.launch { feedPreferencesRepository.toggleLanguage(language) }
    }

    fun setContentCountry(countryCode: String) {
        viewModelScope.launch { feedPreferencesRepository.setContentCountry(countryCode) }
    }

    fun toggleGenre(genre: String) {
        viewModelScope.launch { feedPreferencesRepository.toggleGenre(genre) }
    }

    fun setFeedPriorityMode(mode: FeedPriorityMode) {
        viewModelScope.launch { feedPreferencesRepository.setFeedPriorityMode(mode) }
    }

    fun addMusicFolder(treeUri: Uri) {
        viewModelScope.launch {
            isScanning.value = true
            localScanner.addAndScanFolder(treeUri)
            isScanning.value = false
        }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { audioPrefsRepository.setGaplessPlayback(enabled) }
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPrefsRepository.setReplayGainMode(
                if (enabled) ReplayGainMode.ALBUM else ReplayGainMode.OFF
            )
        }
    }

    fun skipOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            feedPreferencesRepository.saveSkipDefaults()
            onDone()
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            feedPreferencesRepository.setOnboardingCompleted(true)
            onDone()
        }
    }
}
