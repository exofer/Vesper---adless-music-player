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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vesper.player.data.local.FolderEntity
import com.vesper.player.domain.model.AVAILABLE_CONTENT_REGIONS
import com.vesper.player.domain.model.AVAILABLE_MUSIC_GENRES
import com.vesper.player.domain.model.AVAILABLE_MUSIC_LANGUAGES
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.AudioFocusBehavior
import com.vesper.player.domain.model.FeedPreferences
import com.vesper.player.domain.model.FeedPriorityMode
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.PlaybackAndBehaviorSettings
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.SettingsCategory
import com.vesper.player.domain.model.SleepTimerOption
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import com.vesper.player.ui.theme.tokensForPreset
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    selectedCategory: SettingsCategory,
    appearance: AppearanceSettings,
    dsp: AudioDspSettings,
    behavior: PlaybackAndBehaviorSettings,
    feedPreferences: FeedPreferences,
    sleepTimerOption: SleepTimerOption,
    sleepTimerRemainingMinutes: Int?,
    musicFolders: List<FolderEntity>,
    listState: LazyListState,
    onSelectCategory: (SettingsCategory) -> Unit,
    onSelectThemePreset: (ThemePreset) -> Unit,
    onBlurChange: (Float) -> Unit,
    onTintOpacityChange: (Float) -> Unit,
    onGrainOpacityChange: (Float) -> Unit,
    onSpecularBrightnessChange: (Float) -> Unit,
    onArtworkRadiusChange: (Float) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onPureOledChange: (Boolean) -> Unit,
    onToggleFeedLanguage: (String) -> Unit,
    onSelectFeedCountry: (String) -> Unit,
    onToggleFeedGenre: (String) -> Unit,
    onSelectFeedPriority: (FeedPriorityMode) -> Unit,
    onShowPickedForYouChange: (Boolean) -> Unit,
    onShowGenreMixesChange: (Boolean) -> Unit,
    onShowRecentlyPlayedChange: (Boolean) -> Unit,
    onShowArtistsChange: (Boolean) -> Unit,
    onDirectFloatPcmChange: (Boolean) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onCrossfadeChange: (Float) -> Unit,
    onReplayGainChange: (ReplayGainMode) -> Unit,
    onCrossfeedChange: (Boolean) -> Unit,
    onSoftLimiterChange: (Boolean) -> Unit,
    onOpenEqSheet: () -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onAudioFocusChange: (AudioFocusBehavior) -> Unit,
    onRescanFolders: () -> Unit,
    offlineCacheMbText: String,
    onClearOfflineCache: () -> Unit,
    onCacheLimitChange: (Int) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onSwipeToSkipChange: (Boolean) -> Unit,
    onDoubleTapFavChange: (Boolean) -> Unit,
    onBlurLyricsChange: (Boolean) -> Unit,
    onLyricsTextSizeChange: (LyricsTextSize) -> Unit,
    backupStatusMessage: String?,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onOpenConnections: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    fun showSection(category: SettingsCategory): Boolean =
        selectedCategory == SettingsCategory.ALL || selectedCategory == category

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = VesperSpacing.lg, bottom = 168.dp),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
    ) {
        item(key = "settings_header") {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall,
                color = tokens.textPrimary,
                modifier = Modifier.padding(horizontal = VesperSpacing.lg)
            )
        }

        item(key = "settings_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = VesperSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                items(SettingsCategory.entries, key = { it.name }) { category ->
                    FilterPill(
                        label = category.label,
                        selected = category == selectedCategory,
                        onClick = { onSelectCategory(category) }
                    )
                }
            }
        }

        // 1. Appearance & Liquid Glass
        if (showSection(SettingsCategory.APPEARANCE)) {
            item(key = "sec_appearance") {
                SettingsSectionBlock(title = "Appearance & Liquid Glass") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Theme Preset",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(ThemePreset.entries, key = { it.name }) { preset ->
                                    ThemePresetChip(
                                        preset = preset,
                                        selected = appearance.effectiveThemePreset == preset,
                                        onClick = { onSelectThemePreset(preset) }
                                    )
                                }
                            }
                        }

                        SettingsSliderRow(
                            label = "Glass Blur Intensity",
                            valueText = "${appearance.blurIntensityDp.roundToInt()} dp",
                            value = appearance.blurIntensityDp,
                            valueRange = 0f..40f,
                            onValueChange = onBlurChange
                        )

                        SettingsSliderRow(
                            label = "Surface Tint Opacity",
                            valueText = "${(appearance.surfaceTintOpacity * 100).roundToInt()}%",
                            value = appearance.surfaceTintOpacity,
                            valueRange = 0.15f..0.95f,
                            onValueChange = onTintOpacityChange
                        )

                        SettingsSliderRow(
                            label = "Etched Grain Texture",
                            valueText = "${(appearance.grainOpacity * 100).roundToInt()}%",
                            value = appearance.grainOpacity,
                            valueRange = 0f..0.06f,
                            onValueChange = onGrainOpacityChange
                        )

                        SettingsSliderRow(
                            label = "Specular Rim Brightness",
                            valueText = "${(appearance.specularRimBrightness * 100).roundToInt()}%",
                            value = appearance.specularRimBrightness,
                            valueRange = 0f..1f,
                            onValueChange = onSpecularBrightnessChange
                        )

                        SettingsSliderRow(
                            label = "Artwork Corner Radius",
                            valueText = "${appearance.artworkCornerRadiusDp.roundToInt()} dp",
                            value = appearance.artworkCornerRadiusDp,
                            valueRange = 0f..32f,
                            onValueChange = onArtworkRadiusChange
                        )

                        SettingsToggleRow(
                            title = "Reduce Motion",
                            subtitle = "Disable ambient backdrop drift and spring travel",
                            checked = appearance.reduceMotion,
                            onCheckedChange = onReduceMotionChange
                        )

                        SettingsToggleRow(
                            title = "Pure OLED Black",
                            subtitle = "True #000000 canvas with thin glass borders",
                            checked = appearance.pureOledBlack,
                            onCheckedChange = onPureOledChange
                        )
                    }
                }
            }
        }

        // 2. Audio & DSP (Live Media3 AudioProcessor)
        if (showSection(SettingsCategory.AUDIO_DSP)) {
            item(key = "sec_audio_dsp") {
                SettingsSectionBlock(title = "Audio & DSP") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        SettingsToggleRow(
                            title = "Direct / Float PCM",
                            subtitle = "32-bit floating-point AudioSink pipeline",
                            checked = dsp.directFloatPcm,
                            onCheckedChange = onDirectFloatPcmChange
                        )

                        SettingsToggleRow(
                            title = "Gapless Playback",
                            subtitle = "Seamless sample-accurate track transitions",
                            checked = dsp.gaplessPlayback,
                            onCheckedChange = onGaplessChange
                        )

                        SettingsSliderRow(
                            label = "Crossfade Duration",
                            valueText = if (dsp.crossfadeSeconds < 0.5f) "Off" else "${dsp.crossfadeSeconds.roundToInt()}s",
                            value = dsp.crossfadeSeconds,
                            valueRange = 0f..12f,
                            onValueChange = onCrossfadeChange
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "ReplayGain",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(ReplayGainMode.entries, key = { it.name }) { mode ->
                                    FilterPill(
                                        label = mode.label,
                                        selected = dsp.replayGainMode == mode,
                                        onClick = { onReplayGainChange(mode) }
                                    )
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = "Headphone Crossfeed",
                            subtitle = "Subtle stereo-to-binaural blend for reduced ear fatigue",
                            checked = dsp.headphoneCrossfeed,
                            onCheckedChange = onCrossfeedChange
                        )

                        SettingsToggleRow(
                            title = "Anti-Clipping Soft Limiter",
                            subtitle = "Smooth tanh saturation above 0.90 FS",
                            checked = dsp.softLimiterEnabled,
                            onCheckedChange = onSoftLimiterChange
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenEqSheet)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "10-Band Parametric Equalizer",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${dsp.eqPreset.label} • Preamp %+.1f dB".format(dsp.preampDb),
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Open EQ",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
        }

        // 3. Playback & Sleep Timer
        if (showSection(SettingsCategory.PLAYBACK)) {
            item(key = "sec_playback") {
                SettingsSectionBlock(title = "Playback & Sleep Timer") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Sleep Timer",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                if (sleepTimerRemainingMinutes != null) {
                                    Text(
                                        text = if (sleepTimerRemainingMinutes < 0) "End of track" else "${sleepTimerRemainingMinutes}m left",
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = tokens.accent
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(SleepTimerOption.entries, key = { it.name }) { option ->
                                    FilterPill(
                                        label = option.label,
                                        selected = sleepTimerOption == option,
                                        onClick = { onSelectSleepTimer(option) }
                                    )
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = "Autoplay Queue",
                            subtitle = "Advance automatically to the next track",
                            checked = behavior.autoplayQueue,
                            onCheckedChange = onAutoplayChange
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Audio Focus",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(AudioFocusBehavior.entries, key = { it.name }) { focus ->
                                    FilterPill(
                                        label = focus.label,
                                        selected = behavior.audioFocusBehavior == focus,
                                        onClick = { onAudioFocusChange(focus) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Storage
        if (showSection(SettingsCategory.STORAGE)) {
            item(key = "sec_storage") {
                SettingsSectionBlock(title = "Library & Storage") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onRescanFolders)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Music Folders",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "${musicFolders.size} local folders tracked",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Rescan",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }

                        SettingsSliderRow(
                            label = "Offline Cache Limit",
                            valueText = "${behavior.offlineCacheLimitGb} GB",
                            value = behavior.offlineCacheLimitGb.toFloat(),
                            valueRange = 2f..32f,
                            onValueChange = { onCacheLimitChange(it.roundToInt()) }
                        )

                        SettingsToggleRow(
                            title = "Wi-Fi Only Downloads",
                            subtitle = "Pause offline caching on metered cellular links",
                            checked = behavior.wifiOnlyDownloads,
                            onCheckedChange = onWifiOnlyChange
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onClearOfflineCache)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Offline Audio Cache",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "$offlineCacheMbText used",
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Clear Cache",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
        }

        // 5. Lyrics & Gestures
        if (showSection(SettingsCategory.LYRICS_GESTURES)) {
            item(key = "sec_lyrics_gestures") {
                SettingsSectionBlock(title = "Lyrics & Gestures") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        SettingsToggleRow(
                            title = "Swipe Artwork to Skip",
                            subtitle = "Horizontal swipe on Now Playing artwork",
                            checked = behavior.swipeArtworkToSkip,
                            onCheckedChange = onSwipeToSkipChange
                        )

                        SettingsToggleRow(
                            title = "Double-Tap Artwork to Favorite",
                            subtitle = "Quickly favorite the active track",
                            checked = behavior.doubleTapArtworkToFavorite,
                            onCheckedChange = onDoubleTapFavChange
                        )

                        SettingsToggleRow(
                            title = "Blur Inactive Lyrics Lines",
                            subtitle = "Soft focus blur on non-active lyric lines",
                            checked = behavior.blurInactiveLyricsLines,
                            onCheckedChange = onBlurLyricsChange
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Lyrics Text Size",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(LyricsTextSize.entries, key = { it.name }) { size ->
                                    FilterPill(
                                        label = size.label,
                                        selected = behavior.lyricsTextSize == size,
                                        onClick = { onLyricsTextSizeChange(size) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Accounts & Backup
        if (showSection(SettingsCategory.ACCOUNTS_BACKUP)) {
            item(key = "sec_accounts_backup") {
                SettingsSectionBlock(title = "Optional Accounts & Portable Backup") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenConnections)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Optional Connections",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "YouTube Music, Spotify, SoundCloud, Last.fm",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Portable JSON Backup",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = backupStatusMessage ?: "Playlists, EQ presets, favorites & appearance",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (backupStatusMessage != null) tokens.accent else tokens.textSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                Text(
                                    text = "Export",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { exportBackupLauncher.launch("vesper-backup.json") }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                                Text(
                                    text = "Import",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.textPrimary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { importBackupLauncher.launch(arrayOf("application/json")) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Home Feed & Taste
        if (showSection(SettingsCategory.HOME_FEED)) {
            item(key = "sec_home_feed") {
                var regionMenuOpen by remember { mutableStateOf(false) }
                val regionLabel = AVAILABLE_CONTENT_REGIONS
                    .firstOrNull { it.code == feedPreferences.contentCountry }?.label
                    ?: "Auto / Device Region"

                SettingsSectionBlock(title = "Home Feed & Taste") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Music Languages",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AVAILABLE_MUSIC_LANGUAGES.forEach { lang ->
                                    val selected = lang in feedPreferences.selectedLanguages
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) tokens.accent else tokens.surfaceSubtle)
                                            .clickable { onToggleFeedLanguage(lang) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = lang,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) tokens.onAccent else tokens.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { regionMenuOpen = true }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Content Region",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = regionLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textSecondary
                                    )
                                }
                                Text(
                                    text = "Change",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accent
                                )
                            }
                            DropdownMenu(
                                expanded = regionMenuOpen,
                                onDismissRequest = { regionMenuOpen = false },
                                containerColor = tokens.glassElevatedTint
                            ) {
                                AVAILABLE_CONTENT_REGIONS.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                color = if (option.code == feedPreferences.contentCountry) {
                                                    tokens.accent
                                                } else {
                                                    tokens.textPrimary
                                                }
                                            )
                                        },
                                        onClick = {
                                            onSelectFeedCountry(option.code)
                                            regionMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Preferred Genres & Vibes",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AVAILABLE_MUSIC_GENRES.forEach { genre ->
                                    val selected = genre in feedPreferences.selectedGenres
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (selected) tokens.accent else tokens.surfaceSubtle)
                                            .clickable { onToggleFeedGenre(genre) }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) tokens.onAccent else tokens.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Home Feed Priority",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                                items(FeedPriorityMode.entries, key = { it.name }) { mode ->
                                    FilterPill(
                                        label = mode.label,
                                        selected = feedPreferences.feedPriorityMode == mode,
                                        onClick = { onSelectFeedPriority(mode) }
                                    )
                                }
                            }
                        }

                        SettingsToggleRow(
                            title = "Picked For You Shelf",
                            subtitle = "Localized picks based on your languages",
                            checked = feedPreferences.showPickedForYouShelf,
                            onCheckedChange = onShowPickedForYouChange
                        )
                        SettingsToggleRow(
                            title = "Genre Mixes Shelves",
                            subtitle = "Mixes for your selected genres and vibes",
                            checked = feedPreferences.showGenreMixesShelf,
                            onCheckedChange = onShowGenreMixesChange
                        )
                        SettingsToggleRow(
                            title = "Recently Played Shelf",
                            subtitle = "Show recent listening history on Home",
                            checked = feedPreferences.showRecentlyPlayedShelf,
                            onCheckedChange = onShowRecentlyPlayedChange
                        )
                        SettingsToggleRow(
                            title = "Artists Shelf",
                            subtitle = "Show artists carousel on Home",
                            checked = feedPreferences.showArtistsShelf,
                            onCheckedChange = onShowArtistsChange
                        )
                    }
                }
            }
        }

        // 8. About
        if (showSection(SettingsCategory.ABOUT)) {
            item(key = "sec_about") {
                SettingsSectionBlock(title = "About") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onReplayOnboarding)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Replay Onboarding",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = "Revisit theme, language, folder, and audio setup",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textSecondary
                                )
                            }
                            Text(
                                text = "Launch",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    val tokens = LocalVesperTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VesperSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = tokens.textPrimary
        )
        VesperGlassSurface(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(VesperSpacing.lg)) {
                content()
            }
        }
    }
}

@Composable
private fun ThemePresetChip(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalVesperTokens.current
    val previewTokens = tokensForPreset(preset)

    VesperGlassSurface(
        shape = RoundedCornerShape(14.dp),
        elevated = selected,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, tokens.accent, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(previewTokens.canvasBase, CircleShape)
                    .border(1.dp, previewTokens.accent, CircleShape)
            )
            Text(
                text = preset.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tokens.textPrimary else tokens.textSecondary
            )
        }
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalVesperTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.textPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = tokens.accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.14f)
            )
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tokens = LocalVesperTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = VesperSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = VesperSpacing.md),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tokens.onAccent,
                checkedTrackColor = tokens.accent,
                uncheckedThumbColor = tokens.textSecondary,
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = tokens.textTertiary
            )
        )
    }
}

@Composable
private fun SettingsInfoRow(
    label: String,
    value: String
) {
    val tokens = LocalVesperTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.textPrimary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = tokens.textSecondary
        )
    }
}
