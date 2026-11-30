package com.vesper.player.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.EQ_BAND_FREQUENCIES_HZ
import com.vesper.player.domain.model.EQ_BAND_LABELS
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.ui.theme.LocalVesperTokens
import com.vesper.player.ui.theme.VesperSpacing
import com.vesper.player.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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
    var activeBandIndex by remember { mutableIntStateOf(-1) }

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
                    val readout = if (activeBandIndex in 0..9) {
                        val gain = dsp.eqBandGainsDb.getOrElse(activeBandIndex) { 0f }
                        "${EQ_BAND_LABELS[activeBandIndex]} Hz · %+.1f dB".format(gain)
                    } else {
                        "Biquad DSP · ${dsp.eqPreset.label}"
                    }
                    Text(
                        text = readout,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = if (activeBandIndex in 0..9) tokens.accent else tokens.textSecondary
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
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) tokens.accent else tokens.surfaceSubtle)
                            .clickable {
                                activeBandIndex = -1
                                onSelectPreset(preset)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) tokens.onAccent else tokens.textSecondary
                        )
                    }
                }
            }

            // Interactive Bode Frequency-Response Curve (20 Hz – 20 kHz, -12 to +12 dB)
            BiquadResponseCurve(
                gainsDb = dsp.eqBandGainsDb,
                enabled = dsp.eqEnabled,
                activeBandIndex = activeBandIndex,
                onActiveBandChange = { activeBandIndex = it },
                onBandGainChange = onBandGainChange
            )

            // Band Frequency Labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                EQ_BAND_LABELS.forEachIndexed { idx, label ->
                    val gain = dsp.eqBandGainsDb.getOrElse(idx) { 0f }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { activeBandIndex = idx }
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (idx == activeBandIndex) tokens.accent else tokens.textTertiary
                        )
                        Text(
                            text = "%+.0f".format(gain),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = if (abs(gain) >= 0.4f) tokens.textPrimary else tokens.textTertiary.copy(alpha = 0.6f)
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
private fun BiquadResponseCurve(
    gainsDb: List<Float>,
    enabled: Boolean,
    activeBandIndex: Int,
    onActiveBandChange: (Int) -> Unit,
    onBandGainChange: (Int, Float) -> Unit
) {
    val tokens = LocalVesperTokens.current
    val haptics = LocalHapticFeedback.current
    val latestGains by rememberUpdatedState(gainsDb)

    val minLog = remember { ln(20.0) }
    val maxLog = remember { ln(20_000.0) }
    val bandPositions = remember {
        EQ_BAND_FREQUENCIES_HZ.map { freq ->
            ((ln(freq.toDouble()) - minLog) / (maxLog - minLog)).toFloat()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(tokens.surfaceSubtle)
            .border(1.dp, tokens.hairlineBorder, RoundedCornerShape(16.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        val xFrac = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val selected = bandPositions.indices.minByOrNull { idx ->
                            abs(bandPositions[idx] - xFrac)
                        } ?: 0
                        onActiveBandChange(selected)

                        var wasSnappedZero = abs(latestGains.getOrElse(selected) { 0f }) < 0.05f
                        fun updateGain(yPx: Float) {
                            val pad = 16.dp.toPx()
                            val usableH = (size.height - 2f * pad).coerceAtLeast(1f)
                            val norm = ((yPx - pad) / usableH).coerceIn(0f, 1f)
                            var db = (12f - norm * 24f).coerceIn(-12f, 12f)
                            if (abs(db) < 0.45f) {
                                db = 0f
                                if (!wasSnappedZero) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    wasSnappedZero = true
                                }
                            } else {
                                wasSnappedZero = false
                            }
                            onBandGainChange(selected, db)
                        }

                        updateGain(down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateGain(change.position.y)
                        }
                    }
                }
        ) {
            val padY = 16.dp.toPx()
            val usableH = size.height - 2f * padY
            val zeroY = padY + usableH * 0.5f

            // Horizontal dB grid (+6, 0, -6 dB)
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                val y = padY + usableH * frac
                drawLine(
                    color = if (frac == 0.5f) tokens.textPrimary.copy(alpha = 0.16f) else tokens.hairlineBorder,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (frac == 0.5f) 1.dp.toPx() else 0.5.dp.toPx()
                )
            }

            // Vertical band grid lines
            bandPositions.forEach { xFrac ->
                val x = xFrac * size.width
                drawLine(
                    color = tokens.hairlineBorder,
                    start = Offset(x, padY * 0.5f),
                    end = Offset(x, size.height - padY * 0.5f),
                    strokeWidth = 0.5.dp.toPx()
                )
            }

            // Compute real biquad summed magnitude response across 96 log-spaced points
            val curveColor = if (enabled) tokens.accent else tokens.textTertiary
            val steps = 96
            val linePath = Path()
            val fillPath = Path()

            for (i in 0..steps) {
                val frac = i.toFloat() / steps.toFloat()
                val freq = kotlin.math.exp(minLog + frac * (maxLog - minLog))
                val db = if (enabled) computeSummedBiquadDb(freq, gainsDb) else 0f
                val clampedDb = db.coerceIn(-12f, 12f)
                val x = frac * size.width
                val y = padY + ((12f - clampedDb) / 24f) * usableH

                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, zeroY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (i == steps) {
                    fillPath.lineTo(x, zeroY)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        curveColor.copy(alpha = 0.22f),
                        curveColor.copy(alpha = 0.02f)
                    )
                )
            )
            drawPath(
                path = linePath,
                color = curveColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // 10 interactive band nodes
            bandPositions.forEachIndexed { idx, xFrac ->
                val gain = if (enabled) gainsDb.getOrElse(idx) { 0f } else 0f
                val x = xFrac * size.width
                val y = padY + ((12f - gain.coerceIn(-12f, 12f)) / 24f) * usableH
                val isSelected = idx == activeBandIndex

                if (isSelected) {
                    drawCircle(
                        color = curveColor.copy(alpha = 0.25f),
                        radius = 12.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
                drawCircle(
                    color = tokens.glassElevatedTint,
                    radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
                    center = Offset(x, y)
                )
                drawCircle(
                    color = curveColor,
                    radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
                    center = Offset(x, y),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

private fun computeSummedBiquadDb(freqHz: Double, gainsDb: List<Float>): Float {
    val sr = 48000.0
    val q = 1.41421356
    val w = 2.0 * PI * freqHz / sr
    val cosW = cos(w)
    val sinW = sin(w)

    var totalDb = 0.0
    for (band in 0 until 10) {
        val gainDb = gainsDb.getOrElse(band) { 0f }.toDouble()
        if (abs(gainDb) < 0.05) continue

        val f0 = EQ_BAND_FREQUENCIES_HZ[band].toDouble().coerceAtMost(sr * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * f0 / sr
        val sinO = sin(omega)
        val cosO = cos(omega)
        val alpha = sinO / (2.0 * q)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        when (band) {
            0 -> {
                val beta = sqrt(a) * 2.0 * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosO + beta)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosO)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosO - beta)
                a0 = (a + 1.0) + (a - 1.0) * cosO + beta
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosO)
                a2 = (a + 1.0) + (a - 1.0) * cosO - beta
            }
            9 -> {
                val beta = sqrt(a) * 2.0 * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosO + beta)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosO)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosO - beta)
                a0 = (a + 1.0) - (a - 1.0) * cosO + beta
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosO)
                a2 = (a + 1.0) - (a - 1.0) * cosO - beta
            }
            else -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosO
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosO
                a2 = 1.0 - alpha / a
            }
        }

        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0

        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)
        val numRe = nb0 + nb1 * cosW + nb2 * cos2W
        val numIm = -nb1 * sinW - nb2 * sin2W
        val denRe = 1.0 + na1 * cosW + na2 * cos2W
        val denIm = -na1 * sinW - na2 * sin2W

        val magSq = (numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm).coerceAtLeast(1e-12)
        totalDb += 10.0 * log10(magSq.coerceAtLeast(1e-12))
    }
    return totalDb.toFloat()
}

@Composable
private fun QuickDspChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalVesperTokens.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.surfaceSubtle)
            .border(
                width = 1.dp,
                color = if (active) tokens.accent.copy(alpha = 0.65f) else tokens.hairlineBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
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
