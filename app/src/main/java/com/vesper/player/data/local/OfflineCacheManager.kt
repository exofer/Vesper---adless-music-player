package com.vesper.player.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.vesper.player.data.remote.AccountlessStreamRepository
import com.vesper.player.data.remote.VesperNewPipeDownloader
import com.vesper.player.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloader: VesperNewPipeDownloader,
    private val streamRepository: AccountlessStreamRepository,
    private val trackDao: TrackDao
) {
    private val cacheDir: File by lazy {
        File(context.filesDir, "vesper_offline_cache").apply { mkdirs() }
    }

    private val _cacheBytes = MutableStateFlow(calculateCacheBytes())
    val cacheBytes: StateFlow<Long> = _cacheBytes.asStateFlow()

    fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun cacheTrackOffline(
        track: Track,
        wifiOnly: Boolean,
        limitGb: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        if (wifiOnly && !isOnUnmeteredWifi()) {
            return@withContext Result.failure(IllegalStateException("Wi-Fi Only Downloads is enabled"))
        }

        val existing = track.localCachePath?.let { File(it) }?.takeIf { it.exists() }
        if (existing != null) {
            return@withContext Result.success(existing)
        }

        val limitBytes = limitGb.toLong() * 1024L * 1024L * 1024L
        if (calculateCacheBytes() >= limitBytes) {
            return@withContext Result.failure(IllegalStateException("Offline cache limit (${limitGb} GB) reached"))
        }

        runCatching {
            val resolved = streamRepository.resolvePlayableStream(track)
                ?: throw IllegalStateException("No downloadable audio stream found")

            val outFile = File(cacheDir, "${track.id}.audio")
            val request = Request.Builder().url(resolved.streamUrl).build()
            downloader.okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: throw IllegalStateException("Empty audio response")
                outFile.outputStream().use { out ->
                    body.byteStream().copyTo(out)
                }
            }
            trackDao.updateLocalCachePath(track.id, outFile.absolutePath)
            _cacheBytes.value = calculateCacheBytes()
            outFile
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        cacheDir.listFiles()?.forEach { it.delete() }
        trackDao.clearAllLocalCachePaths()
        _cacheBytes.value = 0L
    }

    private fun calculateCacheBytes(): Long =
        cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
}
