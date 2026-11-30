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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.vesper.player.ui.components.AmbientBackdrop
import com.vesper.player.ui.components.LocalVesperHazeState
import com.vesper.player.ui.components.VesperFloatingNavBar
import com.vesper.player.ui.components.VesperMiniPlayer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.vesper.player.ui.screens.ArtistDetailModal
import com.vesper.player.ui.screens.ConnectionsSheet
import com.vesper.player.ui.screens.FullScreenLyricsSheet
import com.vesper.player.ui.screens.HomeScreen
import com.vesper.player.ui.screens.LibraryScreen
import com.vesper.player.ui.screens.NowPlayingSheet
import com.vesper.player.ui.screens.OnboardingScreen
import com.vesper.player.ui.screens.ParametricEqSheet
import com.vesper.player.ui.screens.SearchScreen
import com.vesper.player.ui.screens.SettingsScreen
import com.vesper.player.ui.theme.VesperMotion
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.VesperTheme

@Composable
fun VesperApp(
    startInOnboarding: Boolean = false,
    viewModel: VesperViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()

    val homeListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    VesperTheme(appearance = uiState.appearance) {
        val hazeState = remember { HazeState() }
        CompositionLocalProvider(LocalVesperHazeState provides hazeState) {
        NavHost(
            navController = navController,
            startDestination = if (startInOnboarding) "onboarding" else "main",
            modifier = Modifier.fillMaxSize()
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate("main") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("main") {
                Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
            ) {
                AmbientBackdrop(activeTrack = uiState.currentTrack)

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
                    remoteResults = uiState.remoteSearchResults,
                    isSearchingRemote = uiState.isSearchingRemote,
                    remoteSearchError = uiState.remoteSearchError,
                    isImportingPlaylist = uiState.isImportingPlaylist,
                    importStatusMessage = uiState.importStatusMessage,
                    currentTrackId = uiState.currentTrack?.id,
                    listState = searchListState,
                    onSearchRemote = viewModel::searchRemote,
                    onImportPlaylistUrl = viewModel::importPlaylistUrl,
                    onClearImportStatus = viewModel::clearImportStatus,
                    onCacheTrackOffline = viewModel::cacheTrackOffline,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite
                )

                VesperTab.LIBRARY -> LibraryScreen(
                    allTracks = uiState.allTracks,
                    artists = uiState.artists,
                    musicFolders = uiState.musicFolders,
                    playlists = uiState.playlists,
                    offlineCacheMbText = uiState.offlineCacheMbText,
                    isScanningFolder = uiState.isScanningFolder,
                    currentTrackId = uiState.currentTrack?.id,
                    listState = libraryListState,
                    onAddMusicFolder = viewModel::addMusicFolder,
                    onRemoveMusicFolder = viewModel::removeMusicFolder,
                    onOpenArtist = viewModel::openArtistDetail,
                    onPlayTrack = viewModel::playTrack,
                    onToggleFavorite = viewModel::toggleFavorite
                )

                VesperTab.SETTINGS -> SettingsScreen(
                    selectedCategory = uiState.selectedSettingsCategory,
                    appearance = uiState.appearance,
                    dsp = uiState.dsp,
                    behavior = uiState.behavior,
                    feedPreferences = uiState.feedPreferences,
                    sleepTimerOption = uiState.sleepTimerOption,
                    sleepTimerRemainingMinutes = uiState.sleepTimerRemainingMinutes,
                    musicFolders = uiState.musicFolders,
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
                    onToggleFeedLanguage = viewModel::toggleFeedLanguage,
                    onSelectFeedCountry = viewModel::setFeedContentCountry,
                    onToggleFeedGenre = viewModel::toggleFeedGenre,
                    onSelectFeedPriority = viewModel::setFeedPriorityMode,
                    onShowPickedForYouChange = viewModel::setShowPickedForYouShelf,
                    onShowGenreMixesChange = viewModel::setShowGenreMixesShelf,
                    onShowRecentlyPlayedChange = viewModel::setShowRecentlyPlayedShelf,
                    onShowArtistsChange = viewModel::setShowArtistsShelf,
                    onDirectFloatPcmChange = viewModel::setDirectFloatPcm,
                    onGaplessChange = viewModel::setGaplessPlayback,
                    onCrossfadeChange = viewModel::setCrossfadeSeconds,
                    onReplayGainChange = viewModel::setReplayGainMode,
                    onCrossfeedChange = viewModel::setHeadphoneCrossfeed,
                    onSoftLimiterChange = viewModel::setSoftLimiterEnabled,
                    onOpenEqSheet = { viewModel.setEqSheetOpen(true) },
                    onSelectSleepTimer = viewModel::setSleepTimer,
                    onAutoplayChange = viewModel::setAutoplayQueue,
                    onAudioFocusChange = viewModel::setAudioFocusBehavior,
                    onRescanFolders = viewModel::rescanAllFolders,
                    offlineCacheMbText = uiState.offlineCacheMbText,
                    onClearOfflineCache = viewModel::clearOfflineCache,
                    onCacheLimitChange = viewModel::setOfflineCacheLimitGb,
                    onWifiOnlyChange = viewModel::setWifiOnlyDownloads,
                    onSwipeToSkipChange = viewModel::setSwipeArtworkToSkip,
                    onDoubleTapFavChange = viewModel::setDoubleTapArtworkToFavorite,
                    onBlurLyricsChange = viewModel::setBlurInactiveLyricsLines,
                    onLyricsTextSizeChange = viewModel::setLyricsTextSize,
                    backupStatusMessage = uiState.backupStatusMessage,
                    onExportBackup = viewModel::exportBackup,
                    onImportBackup = viewModel::importBackup,
                    onOpenConnections = { viewModel.setConnectionsSheetOpen(true) },
                    onReplayOnboarding = {
                        viewModel.replayOnboarding()
                        navController.navigate("onboarding") {
                            popUpTo("main") { inclusive = true }
                        }
                    }
                )
            }
            }

            // Floating Mini-Player Pill + Fixed-Width Floating Navbar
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
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onExpand = { viewModel.setNowPlayingExpanded(true) }
                    )
                }

                VesperFloatingNavBar(
                    selectedTab = uiState.selectedTab,
                    onSelectTab = viewModel::selectTab
                )
            }

            val reduceMotion = uiState.appearance.reduceMotion

            // Full-Screen Now Playing Sheet Overlay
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
                        playbackErrorMessage = uiState.playbackErrorMessage,
                        swipeArtworkToSkip = uiState.behavior.swipeArtworkToSkip,
                        doubleTapArtworkToFavorite = uiState.behavior.doubleTapArtworkToFavorite,
                        onDismiss = { viewModel.setNowPlayingExpanded(false) },
                        onToggleFocusMode = viewModel::toggleFocusMode,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSeekTo = viewModel::seekTo,
                        onToggleFavorite = { viewModel.toggleFavorite(track.id) },
                        onOpenFullScreenLyrics = { viewModel.setFullScreenLyricsOpen(true) },
                        onOpenEq = { viewModel.setEqSheetOpen(true) },
                        onSelectQueueTrack = viewModel::playTrack
                    )
                }
            }

            // Full-Screen Spotify-Style Lyrics Overlay
            AnimatedVisibility(
                visible = uiState.isFullScreenLyricsOpen && uiState.currentTrack != null,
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
                    FullScreenLyricsSheet(
                        track = track,
                        isPlaying = uiState.isPlaying,
                        isFetchingLyrics = uiState.isFetchingLyrics,
                        positionMs = uiState.playbackPositionMs,
                        lyricsTextSize = uiState.behavior.lyricsTextSize,
                        blurInactiveLines = uiState.behavior.blurInactiveLyricsLines,
                        onDismiss = { viewModel.setFullScreenLyricsOpen(false) },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSeekTo = viewModel::seekTo,
                        onRetryLyrics = viewModel::retryFetchLyrics
                    )
                }
            }

            // 10-Band Parametric EQ Modal Sheet
            if (uiState.isEqSheetOpen) {
                ParametricEqSheet(
                    dsp = uiState.dsp,
                    onDismiss = { viewModel.setEqSheetOpen(false) },
                    onEqEnabledChange = viewModel::setEqEnabled,
                    onPreampChange = viewModel::setPreampDb,
                    onSelectPreset = viewModel::selectEqPreset,
                    onBandGainChange = viewModel::setEqBandGain,
                    onCrossfeedChange = viewModel::setHeadphoneCrossfeed,
                    onSoftLimiterChange = viewModel::setSoftLimiterEnabled
                )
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
                    connections = uiState.connections,
                    onConnect = viewModel::connectService,
                    onSignOut = viewModel::signOutService,
                    onDismiss = { viewModel.setConnectionsSheetOpen(false) }
                )
            }
                }
            }
        }
        }
    }
}
