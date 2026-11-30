package com.vesper.player.data.remote

import com.vesper.player.data.local.PlaylistDao
import com.vesper.player.data.local.PlaylistEntity
import com.vesper.player.data.local.TrackDao
import com.vesper.player.data.local.encodeTrackIdsJson
import com.vesper.player.data.local.toEntity
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sin

data class ImportedPlaylistResult(
    val playlistName: String,
    val sourceLabel: String,
    val importedCount: Int
)

@Singleton
class PlaylistImporterRepository @Inject constructor(
    private val downloader: VesperNewPipeDownloader,
    private val streamRepository: AccountlessStreamRepository,
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao
) {
    suspend fun importFromUrl(rawUrl: String): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Playlist URL cannot be empty"))
        }

        runCatching {
            NewPipe.init(downloader)
            when {
                url.contains("youtube.com", ignoreCase = true) ||
                    url.contains("youtu.be", ignoreCase = true) -> {
                    importNewPipePlaylist(ServiceList.YouTube, url, AudioSourceType.YOUTUBE_MUSIC, "YouTube Music")
                }

                url.contains("soundcloud.com", ignoreCase = true) -> {
                    importNewPipePlaylist(ServiceList.SoundCloud, url, AudioSourceType.SOUNDCLOUD, "SoundCloud")
                }

                url.contains("spotify.com", ignoreCase = true) -> {
                    importSpotifyPublicPlaylist(url)
                }

                else -> throw IllegalArgumentException("Unsupported URL. Use a YouTube Music, SoundCloud, or Spotify link.")
            }
        }
    }

    private suspend fun importNewPipePlaylist(
        service: org.schabi.newpipe.extractor.StreamingService,
        url: String,
        sourceType: AudioSourceType,
        sourceLabel: String
    ): ImportedPlaylistResult {
        val info = PlaylistInfo.getInfo(service, url)
        val playlistName = info.name?.takeIf { it.isNotBlank() } ?: "$sourceLabel Playlist"
        val tracks = info.relatedItems.mapIndexed { idx, item ->
            val title = item.name ?: "Track ${idx + 1}"
            val artist = item.uploaderName ?: "Unknown Artist"
            val durationMs = if (item.duration > 0) item.duration * 1000L else 180_000L
            createStreamTrack(
                title = title,
                artist = artist,
                album = playlistName,
                durationMs = durationMs,
                artworkUrl = item.thumbnails.firstOrNull()?.url,
                sourceUrl = item.url,
                sourceType = sourceType
            )
        }
        savePlaylist(playlistName, sourceLabel, tracks)
        return ImportedPlaylistResult(playlistName, sourceLabel, tracks.size)
    }

    private suspend fun importSpotifyPublicPlaylist(url: String): ImportedPlaylistResult {
        val embedUrl = url
            .replace("open.spotify.com/", "open.spotify.com/embed/")
            .substringBefore("?")

        val request = Request.Builder()
            .url(embedUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0.0.0")
            .build()

        val html = downloader.okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Could not load Spotify link (HTTP ${resp.code})")
            }
            resp.body?.string() ?: ""
        }

        // Extract title & track pairs from Spotify embed JSON payload
        val titleMatch = Regex(""""title":"([^"]+)"""").find(html)
        val playlistName = titleMatch?.groupValues?.getOrNull(1)?.unescapeJson() ?: "Spotify Import"

        val trackRegex = Regex(""""name":"([^"]{1,120})","subtitle":"([^"]{1,120})"""")
        val pairs = trackRegex.findAll(html)
            .map { it.groupValues[1].unescapeJson() to it.groupValues[2].unescapeJson() }
            .distinct()
            .take(30)
            .toList()

        if (pairs.isEmpty()) {
            throw IllegalStateException("No public tracks found on this Spotify link")
        }

        val resolvedTracks = mutableListOf<Track>()
        for ((trackTitle, artistName) in pairs) {
            val ytMatch = streamRepository
                .searchTracks("$trackTitle $artistName", AudioSourceType.YOUTUBE_MUSIC, limit = 1)
                .firstOrNull()
            if (ytMatch != null) {
                resolvedTracks.add(ytMatch.copy(album = playlistName))
            } else {
                resolvedTracks.add(
                    createStreamTrack(
                        title = trackTitle,
                        artist = artistName,
                        album = playlistName,
                        durationMs = 200_000L,
                        artworkUrl = null,
                        sourceUrl = null,
                        sourceType = AudioSourceType.YOUTUBE_MUSIC
                    )
                )
            }
        }

        savePlaylist(playlistName, "Spotify Import", resolvedTracks)
        return ImportedPlaylistResult(playlistName, "Spotify Import", resolvedTracks.size)
    }

    private suspend fun savePlaylist(
        name: String,
        sourceLabel: String,
        tracks: List<Track>
    ) {
        if (tracks.isNotEmpty()) {
            trackDao.upsertTracks(tracks.map { it.toEntity() })
        }
        val id = "pl_${UUID.nameUUIDFromBytes("$name:$sourceLabel:${System.currentTimeMillis()}".toByteArray())}"
        playlistDao.upsertPlaylist(
            PlaylistEntity(
                id = id,
                name = name,
                sourceLabel = sourceLabel,
                trackIdsJson = encodeTrackIdsJson(tracks.map { it.id }),
                createdEpochMs = System.currentTimeMillis()
            )
        )
    }

    private fun createStreamTrack(
        title: String,
        artist: String,
        album: String,
        durationMs: Long,
        artworkUrl: String?,
        sourceUrl: String?,
        sourceType: AudioSourceType
    ): Track {
        val seed = abs(title.hashCode() % 100)
        val peaks = List(56) { i ->
            val a = abs(sin((i * 0.37f) + seed * 1.13f))
            val b = abs(sin((i * 0.83f) + seed * 0.47f))
            (0.22f + 0.72f * (a * 0.65f + b * 0.35f)).coerceIn(0.18f, 0.98f)
        }
        return Track(
            id = "imp_${UUID.nameUUIDFromBytes("${sourceUrl ?: title}:$artist".toByteArray())}",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUrl,
            sourceUrl = sourceUrl,
            codec = "OPUS",
            bitrateKbps = 160,
            sourceType = sourceType,
            genre = "Imported",
            isLossless = false,
            paletteSeedColors = listOf(0xFF1F2836, 0xFF2E3B4E, 0xFF0E131A),
            waveformPeaks = peaks
        )
    }

    private fun String.unescapeJson(): String =
        replace("\\u0026", "&")
            .replace("\\\"", "\"")
            .replace("\\/", "/")
}
