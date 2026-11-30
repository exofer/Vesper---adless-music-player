package com.vesper.player.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.SettingsCategory
import com.vesper.player.domain.model.ThemePreset
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import com.vesper.player.ui.theme.tokensForPreset
import com.vesper.player.ui.components.VesperGlassSurface
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    selectedCategory: SettingsCategory,
    appearance: AppearanceSettings,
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
    onOpenConnections: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current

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

        // 1. Appearance & Liquid Glass (Live DataStore-persisted)
        if (showSection(SettingsCategory.APPEARANCE)) {
            item(key = "sec_appearance") {
                SettingsSectionBlock(title = "Appearance & Liquid Glass") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)) {
                        // Calm Theme Presets
                        Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.sm)) {
                            Text(
                                text = "Theme Preset",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.textPrimary
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
                            ) {
                                items(ThemePreset.entries, key = { it.name }) { preset ->
                                    ThemePresetChip(
                                        preset = preset,
                                        selected = appearance.effectiveThemePreset == preset,
                                        onClick = { onSelectThemePreset(preset) }
                                    )
                                }
                            }
                        }

                        AppearanceSliderRow(
                            label = "Glass Blur Intensity",
                            valueText = "${appearance.blurIntensityDp.roundToInt()} dp",
                            value = appearance.blurIntensityDp,
                            valueRange = 0f..40f,
                            onValueChange = onBlurChange
                        )

                        AppearanceSliderRow(
                            label = "Surface Tint Opacity",
                            valueText = "${(appearance.surfaceTintOpacity * 100).roundToInt()}%",
                            value = appearance.surfaceTintOpacity,
                            valueRange = 0.15f..0.95f,
                            onValueChange = onTintOpacityChange
                        )

                        AppearanceSliderRow(
                            label = "Etched Grain Texture",
                            valueText = "${(appearance.grainOpacity * 100).roundToInt()}%",
                            value = appearance.grainOpacity,
                            valueRange = 0f..0.06f,
                            onValueChange = onGrainOpacityChange
                        )

                        AppearanceSliderRow(
                            label = "Specular Rim Brightness",
                            valueText = "${(appearance.specularRimBrightness * 100).roundToInt()}%",
                            value = appearance.specularRimBrightness,
                            valueRange = 0f..1f,
                            onValueChange = onSpecularBrightnessChange
                        )

                        AppearanceSliderRow(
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

        // 2. Audio & DSP
        if (showSection(SettingsCategory.AUDIO_DSP)) {
            item(key = "sec_audio_dsp") {
                SettingsSectionBlock(title = "Audio & DSP") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        SettingsInfoRow("Output Mode", "Direct / Float PCM")
                        SettingsInfoRow("Gapless Playback", "Enabled")
                        SettingsInfoRow("Crossfade Duration", "0s (Gapless)")
                        SettingsInfoRow("ReplayGain", "Album")
                        SettingsInfoRow("Headphone Crossfeed", "Off")
                        SettingsInfoRow("Anti-Clipping Soft Limiter", "Enabled")
                        SettingsInfoRow("10-Band Parametric Equalizer", "Flat • Ready in Milestone 2")
                    }
                }
            }
        }

        // 3. Playback
        if (showSection(SettingsCategory.PLAYBACK)) {
            item(key = "sec_playback") {
                SettingsSectionBlock(title = "Playback & Sleep Timer") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        SettingsInfoRow("Sleep Timer", "Off")
                        SettingsInfoRow("Autoplay Queue", "Enabled")
                        SettingsInfoRow("Audio Focus", "Duck on navigation prompts")
                    }
                }
            }
        }

        // 4. Storage
        if (showSection(SettingsCategory.STORAGE)) {
            item(key = "sec_storage") {
                SettingsSectionBlock(title = "Library & Storage") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        SettingsInfoRow("Music Folders", "0 local folders selected")
                        SettingsInfoRow("Offline Cache Limit", "8 GB")
                        SettingsInfoRow("Wi-Fi Only Downloads", "Enabled")
                    }
                }
            }
        }

        // 5. Lyrics & Gestures
        if (showSection(SettingsCategory.LYRICS_GESTURES)) {
            item(key = "sec_lyrics_gestures") {
                SettingsSectionBlock(title = "Lyrics & Gestures") {
                    Column(verticalArrangement = Arrangement.spacedBy(VesperSpacing.md)) {
                        SettingsInfoRow("Swipe Artwork to Skip", "Enabled")
                        SettingsInfoRow("Double-Tap Artwork to Favorite", "Enabled")
                        SettingsInfoRow("Blur Inactive Lyrics Lines", "Enabled")
                        SettingsInfoRow("Lyrics Text Size", "Normal")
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
                        SettingsInfoRow("Portable JSON Backup", "Export / Import in Milestone 4")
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
private fun AppearanceSliderRow(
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
