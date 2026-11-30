package com.vesper.player.domain.model

enum class AudioSourceType {
    LOCAL,
    YOUTUBE_MUSIC,
    SOUNDCLOUD
}

enum class HomeFilter(val label: String) {
    ALL("All"),
    LOSSLESS("Lossless"),
    FAVORITES("Favorites"),
    AMBIENT("Ambient"),
    ELECTRONIC("Electronic"),
    LOCAL("Local")
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val mediaUri: String? = null,
    val sourceUrl: String? = null,
    val localCachePath: String? = null,
    val codec: String,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val bitrateKbps: Int? = null,
    val sourceType: AudioSourceType = AudioSourceType.LOCAL,
    val genre: String,
    val isLossless: Boolean,
    val isFavorite: Boolean = false,
    val lastPlayedEpochMs: Long? = null,
    val playCount: Int = 0,
    val paletteSeedColors: List<Long> = emptyList(),
    val waveformPeaks: List<Float> = emptyList(),
    val syncedLyrics: List<LyricLine> = emptyList()
) {
    val codecStamp: String
        get() = when {
            bitDepth != null && sampleRateHz != null -> {
                val khz = if (sampleRateHz % 1000 == 0) {
                    "${sampleRateHz / 1000}kHz"
                } else {
                    String.format("%.1fkHz", sampleRateHz / 1000f)
                }
                "$codec • ${bitDepth}-bit/$khz"
            }
            bitrateKbps != null -> "$codec • ${bitrateKbps}kbps"
            else -> codec
        }
}

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class Artist(
    val id: String,
    val name: String,
    val trackCount: Int,
    val primaryGenre: String,
    val accentColorHex: Long
)
