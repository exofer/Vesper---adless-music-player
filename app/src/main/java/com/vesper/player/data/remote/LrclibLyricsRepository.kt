package com.vesper.player.data.remote

import com.vesper.player.data.local.TrackDao
import com.vesper.player.data.local.encodeLyricsJson
import com.vesper.player.domain.model.LyricLine
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class LrclibRecord(
    val syncedLyrics: String? = null,
    val plainLyrics: String? = null
)

@Singleton
class LrclibLyricsRepository @Inject constructor(
    private val downloader: VesperNewPipeDownloader,
    private val trackDao: TrackDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchAndCacheLyrics(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        if (track.syncedLyrics.isNotEmpty()) return@withContext track.syncedLyrics

        val fetched = runCatching {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", track.title)
                .addQueryParameter("artist_name", track.artist)
                .addQueryParameter("album_name", track.album)
                .addQueryParameter("duration", (track.durationMs / 1000L).toString())
                .build()

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "VesperPlayer/1.0 (https://github.com/exofer/Vesper---adless-music-player)")
                .build()

            downloader.okHttpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val record = json.decodeFromString<LrclibRecord>(body)
                    parseRecord(record)
                } else {
                    searchFallback(track)
                }
            }
        }.getOrDefault(emptyList())

        if (fetched.isNotEmpty()) {
            trackDao.updateSyncedLyrics(track.id, encodeLyricsJson(fetched))
        }
        fetched
    }

    private fun searchFallback(track: Track): List<LyricLine> {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "${track.title} ${track.artist}")
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "VesperPlayer/1.0 (https://github.com/exofer/Vesper---adless-music-player)")
            .build()

        return downloader.okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val list = json.decodeFromString<List<LrclibRecord>>(body)
            list.firstNotNullOfOrNull { record ->
                parseRecord(record).takeIf { it.isNotEmpty() }
            } ?: emptyList()
        }
    }

    private fun parseRecord(record: LrclibRecord): List<LyricLine> {
        val lrc = record.syncedLyrics
        if (!lrc.isNullOrBlank()) {
            val parsed = parseLrc(lrc)
            if (parsed.isNotEmpty()) return parsed
        }
        val plain = record.plainLyrics
        if (!plain.isNullOrBlank()) {
            return plain.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, line -> LyricLine(timestampMs = idx * 4_000L, text = line) }
        }
        return emptyList()
    }

    fun parseLrc(lrcContent: String): List<LyricLine> {
        val lineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
        val result = mutableListOf<LyricLine>()

        lrcContent.lineSequence().forEach { rawLine ->
            val match = lineRegex.find(rawLine.trim()) ?: return@forEach
            val minutes = match.groupValues[1].toLongOrNull() ?: 0L
            val seconds = match.groupValues[2].toLongOrNull() ?: 0L
            val fracRaw = match.groupValues[3]
            val millis = when (fracRaw.length) {
                0 -> 0L
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                result.add(
                    LyricLine(
                        timestampMs = minutes * 60_000L + seconds * 1_000L + millis,
                        text = text
                    )
                )
            }
        }
        return result.sortedBy { it.timestampMs }
    }
}
