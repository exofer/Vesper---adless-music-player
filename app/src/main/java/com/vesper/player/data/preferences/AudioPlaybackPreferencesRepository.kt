package com.vesper.player.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.AudioFocusBehavior
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.PlaybackAndBehaviorSettings
import com.vesper.player.domain.model.ReplayGainMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vesper_audio_dsp"
)

@Singleton
class AudioPlaybackPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val DIRECT_FLOAT_PCM = booleanPreferencesKey("direct_float_pcm")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_SEC = floatPreferencesKey("crossfade_seconds")
        val REPLAY_GAIN = stringPreferencesKey("replay_gain_mode")
        val CROSSFEED = booleanPreferencesKey("headphone_crossfeed")
        val SOFT_LIMITER = booleanPreferencesKey("soft_limiter")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")

        val AUTOPLAY_QUEUE = booleanPreferencesKey("autoplay_queue")
        val AUDIO_FOCUS = stringPreferencesKey("audio_focus_behavior")
        val CACHE_LIMIT_GB = intPreferencesKey("offline_cache_limit_gb")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val SWIPE_TO_SKIP = booleanPreferencesKey("swipe_artwork_to_skip")
        val DOUBLE_TAP_FAV = booleanPreferencesKey("double_tap_favorite")
        val BLUR_INACTIVE_LYRICS = booleanPreferencesKey("blur_inactive_lyrics")
        val LYRICS_TEXT_SIZE = stringPreferencesKey("lyrics_text_size")
    }

    val dspSettings: Flow<AudioDspSettings> = context.dspDataStore.data.map { prefs ->
        val preset = EqPreset.entries.firstOrNull { it.name == prefs[Keys.EQ_PRESET] } ?: EqPreset.FLAT
        val bandsCsv = prefs[Keys.EQ_BANDS_CSV]
        val parsedBands = bandsCsv?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }
            ?: preset.bandsDb

        AudioDspSettings(
            directFloatPcm = prefs[Keys.DIRECT_FLOAT_PCM] ?: true,
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SEC] ?: 0f,
            replayGainMode = ReplayGainMode.entries.firstOrNull { it.name == prefs[Keys.REPLAY_GAIN] }
                ?: ReplayGainMode.ALBUM,
            headphoneCrossfeed = prefs[Keys.CROSSFEED] ?: false,
            softLimiterEnabled = prefs[Keys.SOFT_LIMITER] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            preampDb = prefs[Keys.PREAMP_DB] ?: 0f,
            eqPreset = preset,
            eqBandGainsDb = parsedBands
        )
    }

    val behaviorSettings: Flow<PlaybackAndBehaviorSettings> = context.dspDataStore.data.map { prefs ->
        PlaybackAndBehaviorSettings(
            autoplayQueue = prefs[Keys.AUTOPLAY_QUEUE] ?: true,
            audioFocusBehavior = AudioFocusBehavior.entries.firstOrNull { it.name == prefs[Keys.AUDIO_FOCUS] }
                ?: AudioFocusBehavior.DUCK,
            offlineCacheLimitGb = prefs[Keys.CACHE_LIMIT_GB] ?: 8,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: true,
            swipeArtworkToSkip = prefs[Keys.SWIPE_TO_SKIP] ?: true,
            doubleTapArtworkToFavorite = prefs[Keys.DOUBLE_TAP_FAV] ?: true,
            blurInactiveLyricsLines = prefs[Keys.BLUR_INACTIVE_LYRICS] ?: true,
            lyricsTextSize = LyricsTextSize.entries.firstOrNull { it.name == prefs[Keys.LYRICS_TEXT_SIZE] }
                ?: LyricsTextSize.NORMAL
        )
    }

    suspend fun setDirectFloatPcm(enabled: Boolean) = update { it[Keys.DIRECT_FLOAT_PCM] = enabled }
    suspend fun setGaplessPlayback(enabled: Boolean) = update { it[Keys.GAPLESS] = enabled }
    suspend fun setCrossfadeSeconds(seconds: Float) = update { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0f, 12f) }
    suspend fun setReplayGainMode(mode: ReplayGainMode) = update { it[Keys.REPLAY_GAIN] = mode.name }
    suspend fun setHeadphoneCrossfeed(enabled: Boolean) = update { it[Keys.CROSSFEED] = enabled }
    suspend fun setSoftLimiterEnabled(enabled: Boolean) = update { it[Keys.SOFT_LIMITER] = enabled }
    suspend fun setEqEnabled(enabled: Boolean) = update { it[Keys.EQ_ENABLED] = enabled }
    suspend fun setPreampDb(db: Float) = update { it[Keys.PREAMP_DB] = db.coerceIn(-12f, 12f) }

    suspend fun selectEqPreset(preset: EqPreset) = update { prefs ->
        prefs[Keys.EQ_PRESET] = preset.name
        if (preset != EqPreset.CUSTOM) {
            prefs[Keys.EQ_BANDS_CSV] = preset.bandsDb.joinToString(",")
        }
    }

    suspend fun setEqBandGain(index: Int, gainDb: Float) = update { prefs ->
        val current = prefs[Keys.EQ_BANDS_CSV]?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 }?.toMutableList()
            ?: EqPreset.FLAT.bandsDb.toMutableList()
        if (index in current.indices) {
            current[index] = gainDb.coerceIn(-12f, 12f)
            prefs[Keys.EQ_BANDS_CSV] = current.joinToString(",")
            prefs[Keys.EQ_PRESET] = EqPreset.CUSTOM.name
        }
    }

    suspend fun setAutoplayQueue(enabled: Boolean) = update { it[Keys.AUTOPLAY_QUEUE] = enabled }
    suspend fun setAudioFocusBehavior(behavior: AudioFocusBehavior) = update { it[Keys.AUDIO_FOCUS] = behavior.name }
    suspend fun setOfflineCacheLimitGb(gb: Int) = update { it[Keys.CACHE_LIMIT_GB] = gb.coerceIn(2, 32) }
    suspend fun setWifiOnlyDownloads(enabled: Boolean) = update { it[Keys.WIFI_ONLY] = enabled }
    suspend fun setSwipeArtworkToSkip(enabled: Boolean) = update { it[Keys.SWIPE_TO_SKIP] = enabled }
    suspend fun setDoubleTapArtworkToFavorite(enabled: Boolean) = update { it[Keys.DOUBLE_TAP_FAV] = enabled }
    suspend fun setBlurInactiveLyricsLines(enabled: Boolean) = update { it[Keys.BLUR_INACTIVE_LYRICS] = enabled }
    suspend fun setLyricsTextSize(size: LyricsTextSize) = update { it[Keys.LYRICS_TEXT_SIZE] = size.name }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dspDataStore.edit(block)
    }
}
