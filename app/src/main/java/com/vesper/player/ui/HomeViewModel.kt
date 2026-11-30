package com.vesper.player.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vesper.player.data.SampleLibrary
import com.vesper.player.data.local.TrackDao
import com.vesper.player.data.local.toDomain
import com.vesper.player.data.preferences.FeedPreferencesRepository
import com.vesper.player.data.remote.HomeFeedRepository
import com.vesper.player.data.remote.HomeFeedShelf
import com.vesper.player.domain.model.FeedPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeFeedUiState(
    val feedPreferences: FeedPreferences = FeedPreferences(),
    val localizedShelves: List<HomeFeedShelf> = emptyList(),
    val isLoadingFeed: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val feedPreferencesRepository: FeedPreferencesRepository,
    private val homeFeedRepository: HomeFeedRepository,
    trackDao: TrackDao
) : ViewModel() {

    private val _shelves = MutableStateFlow<List<HomeFeedShelf>>(emptyList())
    private val _isLoading = MutableStateFlow(false)

    private val localTracksFlow = trackDao.observeAllTracks()

    val uiState: StateFlow<HomeFeedUiState> = combine(
        feedPreferencesRepository.feedPreferences,
        _shelves,
        _isLoading
    ) { prefs, shelves, loading ->
        HomeFeedUiState(
            feedPreferences = prefs,
            localizedShelves = shelves,
            isLoadingFeed = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeFeedUiState()
    )

    init {
        viewModelScope.launch {
            combine(
                feedPreferencesRepository.feedPreferences.distinctUntilChanged(),
                localTracksFlow
            ) { prefs, entities ->
                val tracks = if (entities.isEmpty()) SampleLibrary.tracks else entities.map { it.toDomain() }
                prefs to tracks
            }.collect { (prefs, tracks) ->
                if (!prefs.showPickedForYouShelf && !prefs.showGenreMixesShelf) {
                    _shelves.value = emptyList()
                    return@collect
                }
                _isLoading.value = true
                _shelves.value = runCatching {
                    homeFeedRepository.generateLocalizedShelves(prefs, tracks)
                }.getOrDefault(emptyList())
                _isLoading.value = false
            }
        }
    }

    fun refreshFeed() {
        viewModelScope.launch {
            _isLoading.value = true
            val prefs = uiState.value.feedPreferences
            _shelves.value = runCatching {
                homeFeedRepository.generateLocalizedShelves(prefs, SampleLibrary.tracks)
            }.getOrDefault(_shelves.value)
            _isLoading.value = false
        }
    }
}
