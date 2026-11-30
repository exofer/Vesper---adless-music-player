package com.vesper.player.data.local

import android.content.Context
import android.net.Uri
import com.vesper.player.data.preferences.AppearancePreferencesRepository
import com.vesper.player.data.preferences.AudioPlaybackPreferencesRepository
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.AudioDspSettings
import com.vesper.player.domain.model.AudioFocusBehavior
import com.vesper.player.domain.model.EqPreset
import com.vesper.player.domain.model.LyricsTextSize
import com.vesper.player.domain.model.PlaybackAndBehaviorSettings
import com.vesper.player.domain.model.ReplayGainMode
import com.vesper.player.domain.model.ThemePreset
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class VesperBackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val appearance: BackupAppearance,
    val dsp: BackupDsp,
    val behavior: BackupBehavior,
    val playlists: List<BackupPlaylist> = emptyList(),
    val favoriteTrackIds: List<String> = emptyList(),
    val trackPlayCounts: Map<String, Int> = emptyMap()
)

@Serializable
data class BackupAppearance(
    val themePreset: String,
    val blurIntensityDp: Float,
    val surfaceTintOpacity: Float,
    val grainOpacity: Float,
    val specularRimBrightness: Float,
    val artworkCornerRadiusDp: Float,
    val reduceMotion: Boolean,
    val pureOledBlack: Boolean
)

@Serializable
data class BackupDsp(
    val directFloatPcm: Boolean,
    val gaplessPlayback: Boolean,
    val crossfadeSeconds: Float,
    val replayGainMode: String,
    val headphoneCrossfeed: Boolean,
    val softLimiterEnabled: Boolean,
    val eqEnabled: Boolean,
    val preampDb: Float,
    val eqPreset: String,
    val eqBandGainsDb: List<Float>
)

@Serializable
data class BackupBehavior(
    val autoplayQueue: Boolean,
    val audioFocusBehavior: String,
    val offlineCacheLimitGb: Int,
    val wifiOnlyDownloads: Boolean,
    val swipeArtworkToSkip: Boolean,
    val doubleTapArtworkToFavorite: Boolean,
    val blurInactiveLyricsLines: Boolean,
    val lyricsTextSize: String
)

@Serializable
data class BackupPlaylist(
    val id: String,
    val name: String,
    val sourceLabel: String,
    val trackIdsJson: String,
    val createdEpochMs: Long
)

@Singleton
class PortableBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appearanceRepo: AppearancePreferencesRepository,
    private val audioPrefsRepo: AudioPlaybackPreferencesRepository,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val appearance: AppearanceSettings = appearanceRepo.appearanceSettings.first()
            val dsp: AudioDspSettings = audioPrefsRepo.dspSettings.first()
            val behavior: PlaybackAndBehaviorSettings = audioPrefsRepo.behaviorSettings.first()
            val tracks = trackDao.observeAllTracks().first()
            val playlists = playlistDao.observePlaylists().first()

            val payload = VesperBackupPayload(
                appearance = BackupAppearance(
                    themePreset = appearance.themePreset.name,
                    blurIntensityDp = appearance.blurIntensityDp,
                    surfaceTintOpacity = appearance.surfaceTintOpacity,
                    grainOpacity = appearance.grainOpacity,
                    specularRimBrightness = appearance.specularRimBrightness,
                    artworkCornerRadiusDp = appearance.artworkCornerRadiusDp,
                    reduceMotion = appearance.reduceMotion,
                    pureOledBlack = appearance.pureOledBlack
                ),
                dsp = BackupDsp(
                    directFloatPcm = dsp.directFloatPcm,
                    gaplessPlayback = dsp.gaplessPlayback,
                    crossfadeSeconds = dsp.crossfadeSeconds,
                    replayGainMode = dsp.replayGainMode.name,
                    headphoneCrossfeed = dsp.headphoneCrossfeed,
                    softLimiterEnabled = dsp.softLimiterEnabled,
                    eqEnabled = dsp.eqEnabled,
                    preampDb = dsp.preampDb,
                    eqPreset = dsp.eqPreset.name,
                    eqBandGainsDb = dsp.eqBandGainsDb
                ),
                behavior = BackupBehavior(
                    autoplayQueue = behavior.autoplayQueue,
                    audioFocusBehavior = behavior.audioFocusBehavior.name,
                    offlineCacheLimitGb = behavior.offlineCacheLimitGb,
                    wifiOnlyDownloads = behavior.wifiOnlyDownloads,
                    swipeArtworkToSkip = behavior.swipeArtworkToSkip,
                    doubleTapArtworkToFavorite = behavior.doubleTapArtworkToFavorite,
                    blurInactiveLyricsLines = behavior.blurInactiveLyricsLines,
                    lyricsTextSize = behavior.lyricsTextSize.name
                ),
                playlists = playlists.map {
                    BackupPlaylist(it.id, it.name, it.sourceLabel, it.trackIdsJson, it.createdEpochMs)
                },
                favoriteTrackIds = tracks.filter { it.isFavorite }.map { it.id },
                trackPlayCounts = tracks.filter { it.playCount > 0 }.associate { it.id to it.playCount }
            )

            val encoded = json.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Could not open backup destination")

            "Exported ${playlists.size} playlists & ${tracks.count { it.isFavorite }} favorites"
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader().readText()
            } ?: throw IllegalStateException("Could not read backup file")

            val payload = json.decodeFromString<VesperBackupPayload>(raw)

            ThemePreset.entries.firstOrNull { it.name == payload.appearance.themePreset }
                ?.let { appearanceRepo.setThemePreset(it) }
            appearanceRepo.setBlurIntensityDp(payload.appearance.blurIntensityDp)
            appearanceRepo.setSurfaceTintOpacity(payload.appearance.surfaceTintOpacity)
            appearanceRepo.setGrainOpacity(payload.appearance.grainOpacity)
            appearanceRepo.setSpecularRimBrightness(payload.appearance.specularRimBrightness)
            appearanceRepo.setArtworkCornerRadiusDp(payload.appearance.artworkCornerRadiusDp)
            appearanceRepo.setReduceMotion(payload.appearance.reduceMotion)
            appearanceRepo.setPureOledBlack(payload.appearance.pureOledBlack)

            audioPrefsRepo.setDirectFloatPcm(payload.dsp.directFloatPcm)
            audioPrefsRepo.setGaplessPlayback(payload.dsp.gaplessPlayback)
            audioPrefsRepo.setCrossfadeSeconds(payload.dsp.crossfadeSeconds)
            ReplayGainMode.entries.firstOrNull { it.name == payload.dsp.replayGainMode }
                ?.let { audioPrefsRepo.setReplayGainMode(it) }
            audioPrefsRepo.setHeadphoneCrossfeed(payload.dsp.headphoneCrossfeed)
            audioPrefsRepo.setSoftLimiterEnabled(payload.dsp.softLimiterEnabled)
            audioPrefsRepo.setEqEnabled(payload.dsp.eqEnabled)
            audioPrefsRepo.setPreampDb(payload.dsp.preampDb)
            EqPreset.entries.firstOrNull { it.name == payload.dsp.eqPreset }
                ?.let { audioPrefsRepo.selectEqPreset(it) }
            payload.dsp.eqBandGainsDb.forEachIndexed { idx, gain ->
                audioPrefsRepo.setEqBandGain(idx, gain)
            }

            audioPrefsRepo.setAutoplayQueue(payload.behavior.autoplayQueue)
            AudioFocusBehavior.entries.firstOrNull { it.name == payload.behavior.audioFocusBehavior }
                ?.let { audioPrefsRepo.setAudioFocusBehavior(it) }
            audioPrefsRepo.setOfflineCacheLimitGb(payload.behavior.offlineCacheLimitGb)
            audioPrefsRepo.setWifiOnlyDownloads(payload.behavior.wifiOnlyDownloads)
            audioPrefsRepo.setSwipeArtworkToSkip(payload.behavior.swipeArtworkToSkip)
            audioPrefsRepo.setDoubleTapArtworkToFavorite(payload.behavior.doubleTapArtworkToFavorite)
            audioPrefsRepo.setBlurInactiveLyricsLines(payload.behavior.blurInactiveLyricsLines)
            LyricsTextSize.entries.firstOrNull { it.name == payload.behavior.lyricsTextSize }
                ?.let { audioPrefsRepo.setLyricsTextSize(it) }

            payload.playlists.forEach { pl ->
                playlistDao.upsertPlaylist(
                    PlaylistEntity(
                        id = pl.id,
                        name = pl.name,
                        sourceLabel = pl.sourceLabel,
                        trackIdsJson = pl.trackIdsJson,
                        createdEpochMs = pl.createdEpochMs
                    )
                )
            }
            payload.favoriteTrackIds.forEach { id ->
                trackDao.setFavorite(id, true)
            }

            "Imported ${payload.playlists.size} playlists & settings"
        }
    }
}
