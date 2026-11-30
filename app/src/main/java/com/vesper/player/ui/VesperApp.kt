package com.vesper.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.VesperFloatingNavBar
import com.vesper.player.ui.components.VesperMiniPlayer
import com.vesper.player.ui.screens.ArtistDetailModal
import com.vesper.player.ui.screens.ConnectionsSheet
import com.vesper.player.ui.screens.HomeScreen
import com.vesper.player.ui.screens.LibraryScreen
import com.vesper.player.ui.screens.NowPlayingSheet
import com.vesper.player.ui.screens.SearchScreen
import com.vesper.player.ui.screens.SettingsScreen
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.VesperTheme

@Composable
fun VesperApp(
    viewModel: VesperViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val homeListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    val isActiveTabScrolling = when (uiState.selectedTab) {
        VesperTab.HOME -> homeListState.isScrollInProgress
        VesperTab.SEARCH -> searchListState.isScrollInProgress
        VesperTab.LIBRARY -> libraryListState.isScrollInProgress
        VesperTab.SETTINGS -> settingsListState.isScrollInProgress
    }

    VesperTheme(appearance = uiState.appearance) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Breathing 3-color radial mesh backdrop derived from active track
            AmbientBackdrop(activeTrack = uiState.currentTrack)

            // Strictly 4 Primary Navigation Tabs
            when (uiState.selectedTab) {
                VesperTab.HOME -> HomeScreen(
                    uiState = uiState,
                    listState = homeListState,
                    onSelectFilter = viewModel::selectHomeFilter,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onClearRecentlyPlayed = viewModel::clearRecentlyPlayed,
                    onOpenArtist = viewModel::openArtistDetail,
                    onOpenConnections = { viewModel.setConnectionsSheetOpen(true) }
                )

                VesperTab.SEARCH -> SearchScreen(
                    allTracks = uiState.allTracks,
                    currentTrackId = uiState.currentTrack?.id,
                    listState = searchListState,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite
                )

                VesperTab.LIBRARY -> LibraryScreen(
                    allTracks = uiState.allTracks,
                    currentTrackId = uiState.currentTrack?.id,
                    listState = libraryListState,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite
                )

                VesperTab.SETTINGS -> SettingsScreen(
                    selectedCategory = uiState.selectedSettingsCategory,
                    appearance = uiState.appearance,
                    listState = settingsListState,
                    onSelectCategory = viewModel::selectSettingsCategory,
                    onSelectThemePreset = viewModel::setThemePreset,
                    onBlurChange = viewModel::setBlurIntensityDp,
                    onTintOpacityChange = viewModel::setSurfaceTintOpacity,
                    onGrainOpacityChange = viewModel::setGrainOpacity,
                    onSpecularBrightnessChange = viewModel::setSpecularRimBrightness,
                    onArtworkRadiusChange = viewModel::setArtworkCornerRadiusDp,
                    onReduceMotionChange = viewModel::setReduceMotion,
                    onPureOledChange = viewModel::setPureOledBlack,
                    onOpenConnections = { viewModel.setConnectionsSheetOpen(true) }
                )
            }

            // Floating Mini-Player Pill + Auto-Minimizing Icon-Only Floating Navbar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = VesperSpacing.lg, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                uiState.currentTrack?.let { activeTrack ->
                    VesperMiniPlayer(
                        track = activeTrack,
                        isPlaying = uiState.isPlaying,
                        positionMs = uiState.playbackPositionMs,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onExpand = { viewModel.setNowPlayingExpanded(true) }
                    )
                }

                VesperFloatingNavBar(
                    selectedTab = uiState.selectedTab,
                    isScrolling = isActiveTabScrolling,
                    onSelectTab = viewModel::selectTab
                )
            }

            // Full-Screen Now Playing Sheet Overlay
            val reduceMotion = uiState.appearance.reduceMotion
            AnimatedVisibility(
                visible = uiState.isNowPlayingExpanded && uiState.currentTrack != null,
                enter = if (reduceMotion) fadeIn(snap()) else slideInVertically(
                    animationSpec = VesperMotion.sheetTween(),
                    initialOffsetY = { it }
                ) + fadeIn(animationSpec = VesperMotion.sheetTween()),
                exit = if (reduceMotion) fadeOut(snap()) else slideOutVertically(
                    animationSpec = VesperMotion.sheetTween(),
                    targetOffsetY = { it }
                ) + fadeOut(animationSpec = VesperMotion.sheetTween())
            ) {
                uiState.currentTrack?.let { track ->
                    NowPlayingSheet(
                        track = track,
                        queueTracks = uiState.allTracks,
                        isPlaying = uiState.isPlaying,
                        positionMs = uiState.playbackPositionMs,
                        isFocusMode = uiState.isFocusMode,
                        sleepTimerMinutes = uiState.sleepTimerRemainingMinutes,
                        onDismiss = { viewModel.setNowPlayingExpanded(false) },
                        onToggleFocusMode = viewModel::toggleFocusMode,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSeekTo = viewModel::seekTo,
                        onToggleFavorite = { viewModel.toggleFavorite(track.id) },
                        onSelectQueueTrack = viewModel::playTrack
                    )
                }
            }

            // Artist Detail Modal Sheet
            uiState.activeArtistDetail?.let { artist ->
                ArtistDetailModal(
                    artist = artist,
                    tracks = uiState.allTracks,
                    currentTrackId = uiState.currentTrack?.id,
                    onDismiss = viewModel::closeArtistDetail,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite
                )
            }

            // Optional Connections Sheet
            if (uiState.isConnectionsSheetOpen) {
                ConnectionsSheet(
                    onDismiss = { viewModel.setConnectionsSheetOpen(false) }
                )
            }
        }
    }
}
