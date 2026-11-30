package com.vesper.player.data.remote

import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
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
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var initialized = false

    @Volatile
    private var activeLanguageCode: String = "en"

    @Volatile
    private var activeCountryCode: String = "US"

    fun ensureInit() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    NewPipe.init(
                        downloader,
                        Localization(activeLanguageCode, activeCountryCode),
                        ContentCountry(activeCountryCode)
                    )
                    initialized = true
                }
            }
        }
    }

    fun configureRegion(languages: Set<String>, contentCountryCode: String) {
        val langCode = mapLanguageToIso(languages.firstOrNull() ?: "English")
        val resolvedCountry = if (contentCountryCode == "AUTO" || contentCountryCode == "GLOBAL") {
            java.util.Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"
        } else {
            contentCountryCode
        }
        activeLanguageCode = langCode
        activeCountryCode = resolvedCountry
        synchronized(this) {
            val localization = Localization(langCode, resolvedCountry)
            val country = ContentCountry(resolvedCountry)
            if (!initialized) {
                NewPipe.init(downloader, localization, country)
                initialized = true
            } else {
                NewPipe.setPreferredLocalization(localization)
                NewPipe.setPreferredContentCountry(country)
            }
        }
    }

    private fun mapLanguageToIso(language: String): String = when (language.lowercase()) {
        "hindi" -> "hi"
        "punjabi" -> "pa"
        "tamil" -> "ta"
        "telugu" -> "te"
        "spanish" -> "es"
        "korean" -> "ko"
        "japanese" -> "ja"
        "french" -> "fr"
        else -> "en"
    }

    suspend fun searchTracks(
        query: String,
        source: AudioSourceType?,
        limit: Int = 15
    ): RemoteSearchOutcome = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext RemoteSearchOutcome(emptyList())
        ensureInit()

        val results = mutableListOf<Track>()
        val errors = mutableListOf<String>()

        if (source == null || source == AudioSourceType.YOUTUBE_MUSIC) {
            val ytMusicResult = runCatching { searchYouTubeMusicInnerTube(query, limit) }
            ytMusicResult.onSuccess { tracks ->
                if (tracks.isNotEmpty()) {
                    results.addAll(tracks)
                } else {
                    // Fallback to NewPipeExtractor YouTube search
                    runCatching {
                        val extractor = ServiceList.YouTube.getSearchExtractor(query)
                        SearchInfo.getInfo(extractor).relatedItems
                            .filterIsInstance<StreamInfoItem>()
                            .take(limit)
                            .map { it.toDomainTrack(AudioSourceType.YOUTUBE_MUSIC) }
                    }.onSuccess { results.addAll(it) }
                        .onFailure { err -> errors.add("YouTube Music: ${err.message ?: err.javaClass.simpleName}") }
                }
            }.onFailure { err ->
                // Fallback to NewPipeExtractor YouTube search if InnerTube fails
                runCatching {
                    val extractor = ServiceList.YouTube.getSearchExtractor(query)
                    SearchInfo.getInfo(extractor).relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .take(limit)
                        .map { it.toDomainTrack(AudioSourceType.YOUTUBE_MUSIC) }
                }.onSuccess { results.addAll(it) }
                    .onFailure { errors.add("YouTube Music: ${err.message ?: err.javaClass.simpleName}") }
            }
        }

        if (source == null || source == AudioSourceType.SOUNDCLOUD) {
            runCatching {
                val extractor = ServiceList.SoundCloud.getSearchExtractor(query)
                SearchInfo.getInfo(extractor).relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .take(limit)
                    .map { it.toDomainTrack(AudioSourceType.SOUNDCLOUD) }
            }.onSuccess { results.addAll(it) }
                .onFailure { err ->
                    if (source == AudioSourceType.SOUNDCLOUD) {
                        errors.add("SoundCloud: ${err.message ?: err.javaClass.simpleName}")
                    }
                }
        }

        RemoteSearchOutcome(
            tracks = results.distinctBy { it.id },
            errorMessage = if (results.isEmpty() && errors.isNotEmpty()) errors.joinToString(" • ") else null
        )
    }

    private fun searchYouTubeMusicInnerTube(query: String, limit: Int): List<Track> {
        val escapedQuery = query.replace("\\", "\\\\").replace("\"", "\\\"")
        val payload = """
            {
              "context": {
                "client": {
                  "clientName": "WEB_REMIX",
                  "clientVersion": "1.20241127.01.00",
                  "hl": "en",
                  "gl": "US"
                }
              },
              "query": "$escapedQuery",
              "params": "EgWKAQIIAWoMEAMQBBAJEAoQBRAV"
            }
        """.trimIndent()

        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
            .header("Origin", "https://music.youtube.com")
            .build()

        val body = downloader.okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }

        val root = json.parseToJsonElement(body)
        val renderers = mutableListOf<JsonObject>()
        collectMusicRenderers(root, renderers)

        return renderers.mapNotNull { renderer ->
            parseMusicRenderer(renderer)
        }.distinctBy { it.id }.take(limit)
    }

    private fun collectMusicRenderers(element: JsonElement, out: MutableList<JsonObject>) {
        when (element) {
            is JsonObject -> {
                val item = element["musicResponsiveListItemRenderer"]?.jsonObject
                if (item != null) {
                    out.add(item)
                } else {
                    element.values.forEach { collectMusicRenderers(it, out) }
                }
            }
            is JsonArray -> element.forEach { collectMusicRenderers(it, out) }
            else -> Unit
        }
    }

    private fun parseMusicRenderer(renderer: JsonObject): Track? {
        val videoId = renderer["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.content
            ?: renderer["overlay"]?.jsonObject
                ?.get("musicItemThumbnailOverlayRenderer")?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("musicPlayButtonRenderer")?.jsonObject
                ?.get("playNavigationEndpoint")?.jsonObject
                ?.get("watchEndpoint")?.jsonObject
                ?.get("videoId")?.jsonPrimitive?.content
            ?: return null

        val flexColumns = renderer["flexColumns"]?.jsonArray ?: return null
        val title = flexColumns.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject
            ?.get("runs")?.jsonArray
            ?.firstOrNull()?.jsonObject
            ?.get("text")?.jsonPrimitive?.content
            ?: return null

        val subtitleRuns = flexColumns.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject
            ?.get("runs")?.jsonArray
            ?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
            ?: emptyList()

        val artist = subtitleRuns.firstOrNull { it != " • " && it != " & " && !it.contains(":") }
            ?: "YouTube Music"
        val durationText = subtitleRuns.lastOrNull { Regex("""^\d+:\d{2}(?::\d{2})?$""").matches(it.trim()) }
        val durationMs = durationText?.let { parseDurationMs(it.trim()) } ?: 210_000L

        val thumbUrl = renderer["thumbnail"]?.jsonObject
            ?.get("musicThumbnailRenderer")?.jsonObject
            ?.get("thumbnail")?.jsonObject
            ?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject
            ?.get("url")?.jsonPrimitive?.content

        val pageUrl = "https://www.youtube.com/watch?v=$videoId"
        return buildStreamTrack(
            id = "ytm_$videoId",
            title = title,
            artist = artist,
            album = "YouTube Music",
            durationMs = durationMs,
            artworkUrl = thumbUrl,
            sourceUrl = pageUrl,
            sourceType = AudioSourceType.YOUTUBE_MUSIC
        )
    }

    private fun parseDurationMs(mmss: String): Long {
        val parts = mmss.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 210_000L
        }
    }

    suspend fun resolvePlayableStream(track: Track): ResolvedStream? = withContext(Dispatchers.IO) {
        val pageUrl = track.sourceUrl ?: return@withContext null
        ensureInit()

        val service = when (track.sourceType) {
            AudioSourceType.YOUTUBE_MUSIC -> ServiceList.YouTube
            AudioSourceType.SOUNDCLOUD -> ServiceList.SoundCloud
            AudioSourceType.LOCAL -> return@withContext null
        }

        // Primary for YouTube: iOS 20.10.4 player endpoint (direct unencrypted AAC stream URLs)
        if (track.sourceType == AudioSourceType.YOUTUBE_MUSIC) {
            val videoId = Regex("""[?&]v=([a-zA-Z0-9_-]{11})""").find(pageUrl)?.groupValues?.getOrNull(1)
            if (videoId != null) {
                resolveViaIosPlayer(videoId)?.takeIf { verifyStreamUrl(it.streamUrl) }?.let { return@withContext it }
                resolveViaAndroidVrPlayer(videoId)?.takeIf { verifyStreamUrl(it.streamUrl) }?.let { return@withContext it }
            }
        }

        // Fallback: NewPipeExtractor StreamInfo
        val newPipeStream = runCatching {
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

        if (newPipeStream != null && verifyStreamUrl(newPipeStream.streamUrl)) return@withContext newPipeStream

        // Last resort for YouTube: SoundCloud stream fallback
        if (track.sourceType == AudioSourceType.YOUTUBE_MUSIC) {
            val scFallback = runCatching {
                val extractor = ServiceList.SoundCloud.getSearchExtractor("${track.title} ${track.artist}")
                SearchInfo.getInfo(extractor).relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .firstOrNull()
                    ?.url
            }.getOrNull()
            if (!scFallback.isNullOrBlank()) {
                val scStream = runCatching {
                    val info = StreamInfo.getInfo(ServiceList.SoundCloud, scFallback)
                    val best = info.audioStreams
                        .filter { !it.content.isNullOrBlank() }
                        .maxByOrNull { scoreAudioStream(it) }
                    best?.let {
                        ResolvedStream(
                            streamUrl = it.content,
                            codec = it.format?.name?.uppercase() ?: "OPUS",
                            bitrateKbps = it.averageBitrate.takeIf { br -> br > 0 }
                        )
                    }
                }.getOrNull()
                if (scStream != null) return@withContext scStream
            }
        }
        null
    }

    private fun resolveViaIosPlayer(videoId: String): ResolvedStream? {
        return runCatching {
            val clientVersion = "20.10.4"
            val userAgent = "com.google.ios.youtube/$clientVersion (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
            val payload = """
                {
                  "context": {
                    "client": {
                      "clientName": "IOS",
                      "clientVersion": "$clientVersion",
                      "deviceMake": "Apple",
                      "deviceModel": "iPhone16,2",
                      "osName": "iPhone",
                      "osVersion": "18.3.2.22D82",
                      "hl": "en",
                      "gl": "US"
                    }
                  },
                  "videoId": "$videoId",
                  "contentCheckOk": true,
                  "racyCheckOk": true
                }
            """.trimIndent()

            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", userAgent)
                .header("X-Youtube-Client-Name", "5")
                .header("X-Youtube-Client-Version", clientVersion)
                .build()

            val body = downloader.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }

            val root = json.parseToJsonElement(body).jsonObject
            val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.content
            if (status != "OK") return@runCatching null

            val formats = root["streamingData"]?.jsonObject?.get("adaptiveFormats")?.jsonArray
                ?: return@runCatching null

            val audioFormat = formats
                .map { it.jsonObject }
                .filter {
                    val mime = it["mimeType"]?.jsonPrimitive?.content.orEmpty()
                    val url = it["url"]?.jsonPrimitive?.content
                    mime.startsWith("audio/mp4") && !url.isNullOrBlank()
                }
                .maxByOrNull { it["bitrate"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0 }
                ?: return@runCatching null

            val streamUrl = audioFormat["url"]?.jsonPrimitive?.content ?: return@runCatching null
            val bitrate = audioFormat["bitrate"]?.jsonPrimitive?.content?.toIntOrNull()?.div(1000)
            ResolvedStream(
                streamUrl = streamUrl,
                codec = "AAC",
                bitrateKbps = bitrate
            )
        }.getOrNull()
    }

    private fun resolveViaAndroidVrPlayer(videoId: String): ResolvedStream? {
        return runCatching {
            val payload = """
                {
                  "context": {
                    "client": {
                      "clientName": "ANDROID_VR",
                      "clientVersion": "1.60.19",
                      "deviceMake": "Oculus",
                      "deviceModel": "Quest 3",
                      "androidSdkVersion": 32,
                      "hl": "en",
                      "gl": "US"
                    }
                  },
                  "videoId": "$videoId"
                }
            """.trimIndent()

            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header(
                    "User-Agent",
                    "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
                )
                .build()

            val body = downloader.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string().orEmpty()
            }

            val root = json.parseToJsonElement(body).jsonObject
            val formats = root["streamingData"]?.jsonObject?.get("adaptiveFormats")?.jsonArray
                ?: return@runCatching null

            val audioFormat = formats
                .map { it.jsonObject }
                .filter {
                    val mime = it["mimeType"]?.jsonPrimitive?.content.orEmpty()
                    val url = it["url"]?.jsonPrimitive?.content
                    mime.startsWith("audio/") && !url.isNullOrBlank()
                }
                .maxByOrNull { it["bitrate"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0 }
                ?: return@runCatching null

            val streamUrl = audioFormat["url"]?.jsonPrimitive?.content ?: return@runCatching null
            val mime = audioFormat["mimeType"]?.jsonPrimitive?.content.orEmpty()
            val bitrate = audioFormat["bitrate"]?.jsonPrimitive?.content?.toIntOrNull()?.div(1000)
            ResolvedStream(
                streamUrl = streamUrl,
                codec = if (mime.contains("opus", ignoreCase = true)) "OPUS" else "AAC",
                bitrateKbps = bitrate
            )
        }.getOrNull()
    }

    private fun verifyStreamUrl(url: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgentForStreamUrl(url))
                .header("Range", "bytes=0-1")
                .build()
            downloader.okHttpClient.newCall(req).execute().use { resp ->
                resp.code in 200..299
            }
        }.getOrDefault(false)
    }

    companion object {
        fun userAgentForStreamUrl(url: String): String {
            val parsed = runCatching { android.net.Uri.parse(url) }.getOrNull()
            val host = parsed?.host.orEmpty()
            val clientParam = parsed?.getQueryParameter("c")?.uppercase()
            return when {
                host.contains("googlevideo.com") && clientParam == "IOS" ->
                    "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
                host.contains("googlevideo.com") && clientParam == "ANDROID_VR" ->
                    "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
                host.contains("googlevideo.com") && clientParam == "ANDROID" ->
                    "com.google.android.youtube/19.29.37 (Linux; U; Android 11) gzip"
                else ->
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            }
        }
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
        val thumbUrl = thumbnails.firstOrNull()?.url
        val id = "${sourceType.name.lowercase()}_${UUID.nameUUIDFromBytes((url ?: titleText).toByteArray())}"
        return buildStreamTrack(
            id = id,
            title = titleText,
            artist = artistText,
            album = if (sourceType == AudioSourceType.YOUTUBE_MUSIC) "YouTube Music" else "SoundCloud",
            durationMs = durationMs,
            artworkUrl = thumbUrl,
            sourceUrl = url,
            sourceType = sourceType
        )
    }

    private fun buildStreamTrack(
        id: String,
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
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            artworkUrl = artworkUrl,
            mediaUri = null,
            sourceUrl = sourceUrl,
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
