package com.vesper.player.data.remote

import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sin

data class ResolvedStream(
    val streamUrl: String,
    val codec: String,
    val bitrateKbps: Int?
)

data class RemoteSearchOutcome(
    val tracks: List<Track>,
    val errorMessage: String? = null
)

@Singleton
class AccountlessStreamRepository @Inject constructor(
    private val downloader: VesperNewPipeDownloader
) {
    @Volatile
    private var initialized = false

    fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(downloader, Localization("en", "US"))
                    initialized = true
                }
            }
        }
    }

    suspend fun searchTracks(
        query: String,
        source: AudioSourceType?,
        limit: Int = 12
    ): RemoteSearchOutcome = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext RemoteSearchOutcome(emptyList())
        ensureInit()

        val results = mutableListOf<Track>()
        val errors = mutableListOf<String>()

        if (source == null || source == AudioSourceType.YOUTUBE_MUSIC) {
            val ytResult = runCatching {
                val ytService = ServiceList.YouTube
                val items = runCatching {
                    val musicExtractor = ytService.getSearchExtractor(query, listOf("music_songs"), "")
                    SearchInfo.getInfo(musicExtractor).relatedItems
                        .filterIsInstance<StreamInfoItem>()
                }.getOrElse { emptyList() }

                val finalItems = if (items.isNotEmpty()) {
                    items
                } else {
                    val generalExtractor = ytService.getSearchExtractor(query)
                    SearchInfo.getInfo(generalExtractor).relatedItems
                        .filterIsInstance<StreamInfoItem>()
                }

                finalItems.take(limit).map { it.toDomainTrack(AudioSourceType.YOUTUBE_MUSIC) }
            }

            ytResult.onSuccess { results.addAll(it) }
            ytResult.onFailure { err ->
                errors.add("YouTube Music: ${err.message ?: err.javaClass.simpleName}")
            }
        }

        if (source == null || source == AudioSourceType.SOUNDCLOUD) {
            val scResult = runCatching {
                val scService = ServiceList.SoundCloud
                val extractor = scService.getSearchExtractor(query)
                SearchInfo.getInfo(extractor).relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .take(limit)
                    .map { it.toDomainTrack(AudioSourceType.SOUNDCLOUD) }
            }

            scResult.onSuccess { results.addAll(it) }
            scResult.onFailure { err ->
                errors.add("SoundCloud: ${err.message ?: err.javaClass.simpleName}")
            }
        }

        RemoteSearchOutcome(
            tracks = results,
            errorMessage = if (results.isEmpty() && errors.isNotEmpty()) errors.joinToString(" • ") else null
        )
    }

    suspend fun resolvePlayableStream(track: Track): ResolvedStream? = withContext(Dispatchers.IO) {
        val pageUrl = track.sourceUrl ?: return@withContext null
        ensureInit()

        val service = when (track.sourceType) {
            AudioSourceType.YOUTUBE_MUSIC -> ServiceList.YouTube
            AudioSourceType.SOUNDCLOUD -> ServiceList.SoundCloud
            AudioSourceType.LOCAL -> return@withContext null
        }

        runCatching {
            val info = StreamInfo.getInfo(service, pageUrl)
            val bestAudio = info.audioStreams
                .filter { !it.content.isNullOrBlank() }
                .maxByOrNull { scoreAudioStream(it) }
                ?: return@runCatching null

            ResolvedStream(
                streamUrl = bestAudio.content,
                codec = bestAudio.format?.name?.uppercase() ?: "OPUS",
                bitrateKbps = bestAudio.averageBitrate.takeIf { it > 0 }
            )
        }.getOrNull()
    }

    private fun scoreAudioStream(stream: AudioStream): Int {
        val formatBonus = when (stream.format?.name?.lowercase()) {
            "opus", "webma_opus" -> 50
            "m4a" -> 30
            else -> 10
        }
        return stream.averageBitrate.coerceAtLeast(0) + formatBonus
    }

    private fun StreamInfoItem.toDomainTrack(sourceType: AudioSourceType): Track {
        val titleText = name ?: "Untitled"
        val artistText = uploaderName ?: "Unknown Artist"
        val durationMs = if (duration > 0) duration * 1000L else 180_000L
        val seed = abs(titleText.hashCode() % 100)
        val peaks = List(56) { i ->
            val a = abs(sin((i * 0.37f) + seed * 1.13f))
            val b = abs(sin((i * 0.83f) + seed * 0.47f))
            (0.22f + 0.72f * (a * 0.65f + b * 0.35f)).coerceIn(0.18f, 0.98f)
        }
        val thumbUrl = thumbnails.firstOrNull()?.url

        return Track(
            id = "${sourceType.name.lowercase()}_${UUID.nameUUIDFromBytes((url ?: titleText).toByteArray())}",
            title = titleText,
            artist = artistText,
            album = if (sourceType == AudioSourceType.YOUTUBE_MUSIC) "YouTube Music" else "SoundCloud",
            durationMs = durationMs,
            artworkUrl = thumbUrl,
            mediaUri = null,
            sourceUrl = url,
            codec = "OPUS",
            bitrateKbps = 160,
            sourceType = sourceType,
            genre = if (sourceType == AudioSourceType.YOUTUBE_MUSIC) "Stream" else "SoundCloud",
            isLossless = false,
            paletteSeedColors = listOf(0xFF1F2836, 0xFF2E3B4E, 0xFF0E131A),
            waveformPeaks = peaks
        )
    }
}
