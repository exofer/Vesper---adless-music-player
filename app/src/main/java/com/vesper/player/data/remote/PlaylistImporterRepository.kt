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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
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
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun importFromUrl(rawUrl: String): Result<ImportedPlaylistResult> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Playlist URL cannot be empty"))
        }

        runCatching {
            streamRepository.ensureInit()
            when {
                url.contains("youtube.com", ignoreCase = true) ||
                    url.contains("youtu.be", ignoreCase = true) -> {
                    val normalized = url.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
                    importNewPipePlaylist(ServiceList.YouTube, normalized, AudioSourceType.YOUTUBE_MUSIC, "YouTube Music")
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
        if (tracks.isEmpty()) {
            throw IllegalStateException("No playable tracks found in $sourceLabel playlist")
        }
        savePlaylist(playlistName, sourceLabel, tracks)
        return ImportedPlaylistResult(playlistName, sourceLabel, tracks.size)
    }

    private suspend fun importSpotifyPublicPlaylist(url: String): ImportedPlaylistResult {
        val cleaned = url
            .substringBefore("?")
            .replace(Regex("/intl-[a-zA-Z-]+/"), "/")
        val embedUrl = if (cleaned.contains("/embed/")) {
            cleaned
        } else {
            cleaned.replace("open.spotify.com/", "open.spotify.com/embed/")
        }

        val request = Request.Builder()
            .url(embedUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            )
            .build()

        val html = downloader.okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Could not load Spotify link (HTTP ${resp.code})")
            }
            resp.body?.string() ?: ""
        }

        val nextDataMatch = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)
            ?.groupValues
            ?.getOrNull(1)

        var playlistName = "Spotify Import"
        val pairs = mutableListOf<Pair<String, String>>()

        if (!nextDataMatch.isNullOrBlank()) {
            runCatching {
                val root = json.parseToJsonElement(nextDataMatch).jsonObject
                val entity = root["props"]?.jsonObject
                    ?.get("pageProps")?.jsonObject
                    ?.get("state")?.jsonObject
                    ?.get("data")?.jsonObject
                    ?.get("entity")?.jsonObject

                entity?.get("name")?.jsonPrimitive?.content?.let { playlistName = it }
                entity?.get("title")?.jsonPrimitive?.content?.let { playlistName = it }

                val trackList = entity?.get("trackList")?.jsonArray
                trackList?.forEach { elem ->
                    val obj = elem.jsonObject
                    val t = obj["title"]?.jsonPrimitive?.content
                        ?: obj["name"]?.jsonPrimitive?.content
                    val a = obj["subtitle"]?.jsonPrimitive?.content
                        ?: obj["artists"]?.jsonArray?.firstOrNull()?.jsonObject?.get("name")?.jsonPrimitive?.content
                        ?: "Unknown Artist"
                    if (!t.isNullOrBlank()) {
                        pairs.add(t to a.replace('\u00A0', ' '))
                    }
                }
            }
        }

        if (pairs.isEmpty()) {
            val titleMatch = Regex(""""title":"([^"]+)"""").find(html)
            playlistName = titleMatch?.groupValues?.getOrNull(1)?.unescapeJson() ?: playlistName

            val trackRegex = Regex(""""(?:title|name)":"([^"]{1,120})","subtitle":"([^"]{1,120})"""")
            trackRegex.findAll(html)
                .map { it.groupValues[1].unescapeJson() to it.groupValues[2].unescapeJson() }
                .distinct()
                .take(30)
                .toCollection(pairs)
        }

        if (pairs.isEmpty()) {
            throw IllegalStateException("No public tracks found on this Spotify link")
        }

        val resolvedTracks = mutableListOf<Track>()
        for ((trackTitle, artistName) in pairs.take(30)) {
            val outcome = streamRepository.searchTracks(
                query = "$trackTitle $artistName",
                source = AudioSourceType.YOUTUBE_MUSIC,
                limit = 1
            )
            val ytMatch = outcome.tracks.firstOrNull()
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
            .replace("\\u00a0", " ")
            .replace("\\\"", "\"")
            .replace("\\/", "/")
}
