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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.EQ_BAND_LABELS
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.ui.components.VesperGlassSurface
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular

@Composable
fun ParametricEqSheet(
    dsp: AudioDspSettings,
    onDismiss: () -> Unit,
    onEqEnabledChange: (Boolean) -> Unit,
    onPreampChange: (Float) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onCrossfeedChange: (Boolean) -> Unit,
    onSoftLimiterChange: (Boolean) -> Unit
) {
    val tokens = LocalVesperTokens.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.glassElevatedTint,
        contentColor = tokens.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VesperSpacing.lg, vertical = VesperSpacing.md),
            verticalArrangement = Arrangement.spacedBy(VesperSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "10-Band Parametric EQ",
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Float PCM biquad DSP • ${dsp.eqPreset.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textSecondary
                    )
                }
                Switch(
                    checked = dsp.eqEnabled,
                    onCheckedChange = onEqEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = tokens.onAccent,
                        checkedTrackColor = tokens.accent
                    )
                )
            }

            // EQ Preset Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.sm)
            ) {
                items(EqPreset.entries, key = { it.name }) { preset ->
                    val selected = dsp.eqPreset == preset
                    VesperGlassSurface(
                        shape = RoundedCornerShape(12.dp),
                        elevated = selected,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (selected) {
                                    Modifier.border(1.dp, tokens.accent, RoundedCornerShape(12.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectPreset(preset) }
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) tokens.accent else tokens.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Preamp Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Preamp",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "%+.1f dB".format(dsp.preampDb),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = tokens.accent
                    )
                }
                Slider(
                    value = dsp.preampDb,
                    onValueChange = onPreampChange,
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.accent,
                        activeTrackColor = tokens.accent,
                        inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.14f)
                    )
                )
            }

            // 10 Interactive Vertical Sliders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EQ_BAND_LABELS.forEachIndexed { index, label ->
                    val gain = dsp.eqBandGainsDb.getOrElse(index) { 0f }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "%+.0f".format(gain),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (kotlin.math.abs(gain) > 0.2f) tokens.accent else tokens.textTertiary
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Slider(
                                value = gain,
                                onValueChange = { onBandGainChange(index, it) },
                                valueRange = -12f..12f,
                                enabled = dsp.eqEnabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accent,
                                    activeTrackColor = tokens.accent,
                                    inactiveTrackColor = tokens.textPrimary.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        rotationZ = 270f
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    }
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(
                                            Constraints(
                                                minWidth = constraints.minHeight,
                                                maxWidth = constraints.maxHeight,
                                                minHeight = constraints.minWidth,
                                                maxHeight = constraints.maxWidth
                                            )
                                        )
                                        layout(placeable.height, placeable.width) {
                                            placeable.place(
                                                -(placeable.width - placeable.height) / 2,
                                                -(placeable.height - placeable.width) / 2
                                            )
                                        }
                                    }
                                    .width(128.dp)
                            )
                        }

                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = tokens.textSecondary
                        )
                    }
                }
            }

            // Crossfeed + Soft Limiter Quick Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VesperSpacing.md)
            ) {
                QuickDspChip(
                    label = "Crossfeed",
                    active = dsp.headphoneCrossfeed,
                    onClick = { onCrossfeedChange(!dsp.headphoneCrossfeed) },
                    modifier = Modifier.weight(1f)
                )
                QuickDspChip(
                    label = "Soft Limiter",
                    active = dsp.softLimiterEnabled,
                    onClick = { onSoftLimiterChange(!dsp.softLimiterEnabled) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(VesperSpacing.md))
        }
    }
}

@Composable
private fun QuickDspChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    VesperGlassSurface(
        shape = RoundedCornerShape(14.dp),
        elevated = active,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (active) {
                    Modifier.border(1.dp, tokens.accent, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textPrimary
            )
            Text(
                text = if (active) "On" else "Off",
                style = MaterialTheme.typography.labelMedium,
                color = if (active) tokens.accent else tokens.textTertiary
            )
        }
    }
}
