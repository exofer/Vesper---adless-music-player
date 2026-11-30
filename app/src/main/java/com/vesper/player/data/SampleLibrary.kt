package com.vesper.player.data

import com.vesper.player.domain.model.Artist
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.LyricLine
import com.vesper.player.domain.model.Track
import kotlin.math.abs
import kotlin.math.sin

object SampleLibrary {

    private fun generateWaveform(seed: Int, count: Int = 56): List<Float> =
        List(count) { i ->
            val a = abs(sin((i * 0.37f) + seed * 1.13f))
            val b = abs(sin((i * 0.83f) + seed * 0.47f))
            (0.22f + 0.72f * (a * 0.65f + b * 0.35f)).coerceIn(0.18f, 0.98f)
        }

    val tracks: List<Track> = listOf(
        Track(
            id = "trk_01",
            title = "Submerged Concrete",
            artist = "Nils Frahm",
            album = "Spaces",
            durationMs = 284_000L,
            artworkUrl = null,
            codec = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            sourceType = AudioSourceType.LOCAL,
            genre = "Ambient",
            isLossless = true,
            isFavorite = true,
            lastPlayedEpochMs = 1_764_470_000_000L,
            paletteSeedColors = listOf(0xFF1A2636, 0xFF283442, 0xFF10151C),
            waveformPeaks = generateWaveform(1),
            syncedLyrics = listOf(
                LyricLine(0L, "Instrumental — Upright felt piano & tape delay"),
                LyricLine(42_000L, "Room resonance decays at 2.4 seconds"),
                LyricLine(118_000L, "Harmonic overtones settle into low pass")
            )
        ),
        Track(
            id = "trk_02",
            title = "Kiasmos — Blurred",
            artist = "Kiasmos",
            album = "Swept",
            durationMs = 312_000L,
            artworkUrl = null,
            codec = "FLAC",
            sampleRateHz = 48_000,
            bitDepth = 24,
            sourceType = AudioSourceType.LOCAL,
            genre = "Electronic",
            isLossless = true,
            isFavorite = true,
            lastPlayedEpochMs = 1_764_466_400_000L,
            paletteSeedColors = listOf(0xFF242E38, 0xFF39424B, 0xFF12161B),
            waveformPeaks = generateWaveform(2),
            syncedLyrics = listOf(
                LyricLine(0L, "Analog kick enters on bar 9"),
                LyricLine(64_000L, "String quartet sustain swells"),
                LyricLine(152_000L, "Filter opens across stereo field")
            )
        ),
        Track(
            id = "trk_03",
            title = "Harbor Fog (Live at Reykjavik)",
            artist = "Ólafur Arnalds",
            album = "Re:member",
            durationMs = 246_000L,
            artworkUrl = null,
            codec = "ALAC",
            sampleRateHz = 44_100,
            bitDepth = 16,
            sourceType = AudioSourceType.LOCAL,
            genre = "Ambient",
            isLossless = true,
            isFavorite = false,
            lastPlayedEpochMs = 1_764_461_000_000L,
            paletteSeedColors = listOf(0xFF1F2B2E, 0xFF2F3E42, 0xFF0E1315),
            waveformPeaks = generateWaveform(3)
        ),
        Track(
            id = "trk_04",
            title = "Nightfall on 4th",
            artist = "Floating Points",
            album = "Cascade",
            durationMs = 338_000L,
            artworkUrl = null,
            codec = "OPUS",
            bitrateKbps = 160,
            sourceType = AudioSourceType.YOUTUBE_MUSIC,
            genre = "Electronic",
            isLossless = false,
            isFavorite = true,
            lastPlayedEpochMs = 1_764_454_000_000L,
            paletteSeedColors = listOf(0xFF2E241E, 0xFF3D3129, 0xFF14110F),
            waveformPeaks = generateWaveform(4)
        ),
        Track(
            id = "trk_05",
            title = "Glassworks Opening",
            artist = "Hania Rani",
            album = "Esja",
            durationMs = 219_000L,
            artworkUrl = null,
            codec = "WAV",
            sampleRateHz = 96_000,
            bitDepth = 24,
            sourceType = AudioSourceType.LOCAL,
            genre = "Ambient",
            isLossless = true,
            isFavorite = false,
            lastPlayedEpochMs = 1_764_445_000_000L,
            paletteSeedColors = listOf(0xFF262A34, 0xFF353B47, 0xFF101318),
            waveformPeaks = generateWaveform(5)
        ),
        Track(
            id = "trk_06",
            title = "Tape Loop No. 4",
            artist = "Four Tet",
            album = "Three",
            durationMs = 264_000L,
            artworkUrl = null,
            codec = "OPUS",
            bitrateKbps = 160,
            sourceType = AudioSourceType.SOUNDCLOUD,
            genre = "Electronic",
            isLossless = false,
            isFavorite = false,
            lastPlayedEpochMs = null,
            paletteSeedColors = listOf(0xFF222D28, 0xFF303F38, 0xFF0F1412),
            waveformPeaks = generateWaveform(6)
        ),
        Track(
            id = "trk_07",
            title = "Sirenian Shores",
            artist = "Rival Consoles",
            album = "Now Is",
            durationMs = 295_000L,
            artworkUrl = null,
            codec = "FLAC",
            sampleRateHz = 48_000,
            bitDepth = 24,
            sourceType = AudioSourceType.LOCAL,
            genre = "Electronic",
            isLossless = true,
            isFavorite = true,
            lastPlayedEpochMs = null,
            paletteSeedColors = listOf(0xFF2D252C, 0xFF3E333C, 0xFF131014),
            waveformPeaks = generateWaveform(7)
        ),
        Track(
            id = "trk_08",
            title = "Low Tide at Skagen",
            artist = "Nils Frahm",
            album = "Music for Animals",
            durationMs = 351_000L,
            artworkUrl = null,
            codec = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            sourceType = AudioSourceType.LOCAL,
            genre = "Ambient",
            isLossless = true,
            isFavorite = false,
            lastPlayedEpochMs = null,
            paletteSeedColors = listOf(0xFF1E2833, 0xFF2C3845, 0xFF0E1318),
            waveformPeaks = generateWaveform(8)
        )
    )

    val artists: List<Artist> = listOf(
        Artist("art_01", "Nils Frahm", 14, "Ambient", 0xFF4F6D8A),
        Artist("art_02", "Kiasmos", 9, "Electronic", 0xFF5D7688),
        Artist("art_03", "Ólafur Arnalds", 11, "Ambient", 0xFF5A7876),
        Artist("art_04", "Floating Points", 8, "Electronic", 0xFF8A6B52),
        Artist("art_05", "Hania Rani", 6, "Ambient", 0xFF667085),
        Artist("art_06", "Rival Consoles", 7, "Electronic", 0xFF7D6278)
    )
}
