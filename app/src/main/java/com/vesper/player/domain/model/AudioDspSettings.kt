package com.vesper.player.domain.model

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album")
}

enum class AudioFocusBehavior(val label: String) {
    DUCK("Duck on prompts"),
    PAUSE("Pause on interruption")
}

enum class LyricsTextSize(val label: String, val activeSp: Float, val inactiveSp: Float) {
    SMALL("Small", 22f, 18f),
    NORMAL("Normal", 26f, 21f),
    LARGE("Large", 30f, 24f)
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_15("15m", 15),
    MIN_30("30m", 30),
    MIN_45("45m", 45),
    MIN_60("60m", 60),
    END_OF_TRACK("End of Track", -1)
}

enum class EqPreset(val label: String, val bandsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    WARM_STUDIO("Warm Studio", listOf(3.0f, 2.4f, 1.5f, 0.5f, 0f, -0.5f, 0.4f, 1.2f, 1.8f, 1.4f)),
    DEEP_BASS("Deep Bass", listOf(6.0f, 5.0f, 3.5f, 1.5f, 0f, -0.5f, 0f, 0.8f, 1.2f, 1.0f)),
    VOCAL_ACOUSTIC("Vocal & Acoustic", listOf(-2.0f, -1.5f, -0.5f, 0.8f, 2.2f, 3.5f, 3.0f, 1.8f, 0.8f, 0.4f)),
    V_SHAPE_CLUB("V-Shape", listOf(5.0f, 4.0f, 1.8f, -1.2f, -2.0f, -1.5f, 0.8f, 2.8f, 4.2f, 4.5f)),
    LATE_NIGHT("Late Night", listOf(3.5f, 2.5f, 1.0f, 0f, 1.2f, 1.5f, 1.0f, 0.5f, 1.5f, 2.0f)),
    TREBLE_AIR("Treble Air", listOf(-0.5f, 0f, 0f, 0f, 0.5f, 1.2f, 2.4f, 3.8f, 4.8f, 5.2f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
}

val EQ_BAND_FREQUENCIES_HZ = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
val EQ_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

data class AudioDspSettings(
    val directFloatPcm: Boolean = true,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Float = 0f,
    val replayGainMode: ReplayGainMode = ReplayGainMode.ALBUM,
    val headphoneCrossfeed: Boolean = false,
    val softLimiterEnabled: Boolean = true,
    val eqEnabled: Boolean = true,
    val preampDb: Float = 0f,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandGainsDb: List<Float> = EqPreset.FLAT.bandsDb
)

data class PlaybackAndBehaviorSettings(
    val autoplayQueue: Boolean = true,
    val audioFocusBehavior: AudioFocusBehavior = AudioFocusBehavior.DUCK,
    val offlineCacheLimitGb: Int = 8,
    val wifiOnlyDownloads: Boolean = true,
    val swipeArtworkToSkip: Boolean = true,
    val doubleTapArtworkToFavorite: Boolean = true,
    val blurInactiveLyricsLines: Boolean = true,
    val lyricsTextSize: LyricsTextSize = LyricsTextSize.NORMAL
)
