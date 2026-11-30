package com.vesper.player.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.EQ_BAND_FREQUENCIES_HZ
import com.vesper.player.domain.model.ReplayGainMode
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

@OptIn(UnstableApi::class)
@Singleton
class VesperDspAudioProcessor @Inject constructor() : BaseAudioProcessor() {

    @Volatile
    private var settings: AudioDspSettings = AudioDspSettings()

    @Volatile
    private var replayGainDb: Float = 0f

    private var sampleRate: Int = 44100
    private var channelCount: Int = 2

    // 10 bands x max 2 channels (stereo) biquad coefficients & delay states
    private val b0 = FloatArray(10)
    private val b1 = FloatArray(10)
    private val b2 = FloatArray(10)
    private val a1 = FloatArray(10)
    private val a2 = FloatArray(10)

    private val x1 = Array(10) { FloatArray(8) }
    private val x2 = Array(10) { FloatArray(8) }
    private val y1 = Array(10) { FloatArray(8) }
    private val y2 = Array(10) { FloatArray(8) }

    // Simple 1-pole low-pass state for headphone crossfeed
    private var crossfeedLpLeft = 0f
    private var crossfeedLpRight = 0f

    fun updateSettings(newSettings: AudioDspSettings) {
        settings = newSettings
        recomputeBiquadCoefficients()
    }

    fun setTrackReplayGainDb(gainDb: Float) {
        replayGainDb = gainDb
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        val current = settings
        val eqActive = current.eqEnabled && current.eqBandGainsDb.any { kotlin.math.abs(it) >= 0.05f }
        val crossfeedActive = current.headphoneCrossfeed && inputAudioFormat.channelCount == 2
        val preampActive = kotlin.math.abs(current.preampDb) >= 0.05f
        if (!eqActive && !crossfeedActive && !preampActive) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channelCount = inputAudioFormat.channelCount.coerceIn(1, 8)
        recomputeBiquadCoefficients()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val current = settings
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val sampleCount = inputBuffer.remaining() / bytesPerSample
        val outBuffer = replaceOutputBuffer(inputBuffer.remaining())

        val effectiveReplayGain = if (current.replayGainMode == ReplayGainMode.OFF) 0f else replayGainDb
        val totalPreampDb = current.preampDb + effectiveReplayGain
        val eqActive = current.eqEnabled && current.eqBandGainsDb.any { kotlin.math.abs(it) >= 0.05f }
        val crossfeedActive = current.headphoneCrossfeed && channelCount == 2
        val limiterActive = current.softLimiterEnabled

        // Bit-perfect pass-through when EQ is flat, crossfeed is off, and preamp is 0 dB
        if (!eqActive && !crossfeedActive && kotlin.math.abs(totalPreampDb) < 0.05f) {
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        val preampLinear = 10f.pow(totalPreampDb / 20f)

        // Crossfeed 700 Hz 1-pole lowpass coefficient
        val cfAlpha = (1f - kotlin.math.exp((-2.0 * PI * 700.0) / sampleRate)).toFloat()

        var frameSamples = 0
        var leftCache = 0f

        for (i in 0 until sampleCount) {
            var sample = if (encoding == C.ENCODING_PCM_FLOAT) {
                inputBuffer.float
            } else {
                inputBuffer.short / 32768f
            }

            val ch = i % channelCount

            // Preamp + ReplayGain
            sample *= preampLinear

            // 10-Band Parametric Biquad EQ
            if (eqActive) {
                for (band in 0 until 10) {
                    val x0 = sample
                    val y0 = b0[band] * x0 + b1[band] * x1[band][ch] + b2[band] * x2[band][ch] -
                        a1[band] * y1[band][ch] - a2[band] * y2[band][ch]
                    x2[band][ch] = x1[band][ch]
                    x1[band][ch] = x0
                    y2[band][ch] = y1[band][ch]
                    y1[band][ch] = y0
                    sample = y0
                }
            }

            if (crossfeedActive) {
                if (ch == 0) {
                    leftCache = sample
                } else {
                    val right = sample
                    crossfeedLpLeft += cfAlpha * (leftCache - crossfeedLpLeft)
                    crossfeedLpRight += cfAlpha * (right - crossfeedLpRight)

                    val outL = leftCache * 0.85f + crossfeedLpRight * 0.24f
                    val outR = right * 0.85f + crossfeedLpLeft * 0.24f

                    writeSample(outBuffer, applyLimiter(outL, limiterActive), encoding)
                    writeSample(outBuffer, applyLimiter(outR, limiterActive), encoding)
                    frameSamples += 2
                }
            } else {
                writeSample(outBuffer, applyLimiter(sample, limiterActive), encoding)
                frameSamples++
            }
        }

        outBuffer.flip()
    }

    private fun applyLimiter(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample.coerceIn(-1f, 1f)
        val absVal = kotlin.math.abs(sample)
        if (absVal <= 0.90f) return sample
        val sign = if (sample >= 0f) 1f else -1f
        val excess = (absVal - 0.90f) / 0.10f
        return sign * (0.90f + 0.10f * tanh(excess))
    }

    private fun writeSample(buffer: ByteBuffer, value: Float, encoding: Int) {
        val clamped = value.coerceIn(-1f, 1f)
        if (encoding == C.ENCODING_PCM_FLOAT) {
            buffer.putFloat(clamped)
        } else {
            val s = (clamped * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer.putShort(s)
        }
    }

    override fun onFlush() {
        clearStates()
    }

    override fun onReset() {
        clearStates()
    }

    private fun clearStates() {
        for (b in 0 until 10) {
            x1[b].fill(0f)
            x2[b].fill(0f)
            y1[b].fill(0f)
            y2[b].fill(0f)
        }
        crossfeedLpLeft = 0f
        crossfeedLpRight = 0f
    }

    private fun recomputeBiquadCoefficients() {
        val gains = settings.eqBandGainsDb
        val sr = sampleRate.toDouble().coerceAtLeast(8000.0)
        val q = 1.41421356 // ~1 octave peaking Q

        for (band in 0 until 10) {
            val gainDb = gains.getOrElse(band) { 0f }.toDouble()
            if (kotlin.math.abs(gainDb) < 0.05) {
                b0[band] = 1f
                b1[band] = 0f
                b2[band] = 0f
                a1[band] = 0f
                a2[band] = 0f
                continue
            }

            val freq = EQ_BAND_FREQUENCIES_HZ[band].toDouble().coerceAtMost(sr * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val omega = 2.0 * PI * freq / sr
            val sinOmega = sin(omega)
            val cosOmega = cos(omega)
            val alpha = sinOmega / (2.0 * q)

            val b0d: Double
            val b1d: Double
            val b2d: Double
            val a0d: Double
            val a1d: Double
            val a2d: Double

            when (band) {
                0 -> { // Low shelf
                    val beta = sqrt(a) * 2.0 * alpha
                    b0d = a * ((a + 1.0) - (a - 1.0) * cosOmega + beta)
                    b1d = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosOmega)
                    b2d = a * ((a + 1.0) - (a - 1.0) * cosOmega - beta)
                    a0d = (a + 1.0) + (a - 1.0) * cosOmega + beta
                    a1d = -2.0 * ((a - 1.0) + (a + 1.0) * cosOmega)
                    a2d = (a + 1.0) + (a - 1.0) * cosOmega - beta
                }
                9 -> { // High shelf
                    val beta = sqrt(a) * 2.0 * alpha
                    b0d = a * ((a + 1.0) + (a - 1.0) * cosOmega + beta)
                    b1d = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosOmega)
                    b2d = a * ((a + 1.0) + (a - 1.0) * cosOmega - beta)
                    a0d = (a + 1.0) - (a - 1.0) * cosOmega + beta
                    a1d = 2.0 * ((a - 1.0) - (a + 1.0) * cosOmega)
                    a2d = (a + 1.0) - (a - 1.0) * cosOmega - beta
                }
                else -> { // Peaking EQ
                    b0d = 1.0 + alpha * a
                    b1d = -2.0 * cosOmega
                    b2d = 1.0 - alpha * a
                    a0d = 1.0 + alpha / a
                    a1d = -2.0 * cosOmega
                    a2d = 1.0 - alpha / a
                }
            }

            b0[band] = (b0d / a0d).toFloat()
            b1[band] = (b1d / a0d).toFloat()
            b2[band] = (b2d / a0d).toFloat()
            a1[band] = (a1d / a0d).toFloat()
            a2[band] = (a2d / a0d).toFloat()
        }
    }
}
