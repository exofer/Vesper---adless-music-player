package com.vesper.player.data.local

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sin

@Singleton
class LocalLibraryScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trackDao: TrackDao,
    private val folderDao: FolderDao
) {
    private val supportedExtensions = setOf("flac", "wav", "alac", "m4a", "mp3", "ogg", "opus", "aac", "aiff")
    private val losslessExtensions = setOf("flac", "wav", "alac", "aiff")

    suspend fun addAndScanFolder(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
        val folderName = root.name ?: "Local Music"
        val scannedTracks = mutableListOf<TrackEntity>()

        scanDirectory(root, scannedTracks)

        if (scannedTracks.isNotEmpty()) {
            trackDao.upsertTracks(scannedTracks)
        }
        folderDao.upsertFolder(
            FolderEntity(
                treeUri = treeUri.toString(),
                displayName = folderName,
                trackCount = scannedTracks.size,
                lastScannedEpochMs = System.currentTimeMillis()
            )
        )
        scannedTracks.size
    }

    suspend fun rescanFolder(treeUriString: String): Int =
        addAndScanFolder(Uri.parse(treeUriString))

    private fun scanDirectory(dir: DocumentFile, output: MutableList<TrackEntity>) {
        dir.listFiles().forEach { file ->
            if (file.isDirectory) {
                scanDirectory(file, output)
            } else if (file.isFile) {
                val name = file.name ?: return@forEach
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext in supportedExtensions) {
                    extractTrackEntity(file, ext)?.let { output.add(it) }
                }
            }
        }
    }

    private fun extractTrackEntity(file: DocumentFile, ext: String): TrackEntity? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, file.uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: file.name?.substringBeforeLast('.')
                ?: "Untitled"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }
                ?: "Local Folder"
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() }
                ?: "Local"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: 180_000L
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull()
            val sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                ?.toIntOrNull()

            val codec = ext.uppercase()
            val isLossless = ext in losslessExtensions
            val seed = abs(title.hashCode() % 100)
            val peaks = List(56) { i ->
                val a = abs(sin((i * 0.37f) + seed * 1.13f))
                val b = abs(sin((i * 0.83f) + seed * 0.47f))
                (0.22f + 0.72f * (a * 0.65f + b * 0.35f)).coerceIn(0.18f, 0.98f)
            }

            Track(
                id = "loc_${UUID.nameUUIDFromBytes(file.uri.toString().toByteArray())}",
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                artworkUrl = null,
                mediaUri = file.uri.toString(),
                codec = codec,
                sampleRateHz = sampleRate ?: if (isLossless) 44_100 else null,
                bitDepth = if (isLossless) 16 else null,
                bitrateKbps = if (!isLossless) bitrateBps?.div(1000) else null,
                sourceType = AudioSourceType.LOCAL,
                genre = genre,
                isLossless = isLossless,
                paletteSeedColors = listOf(0xFF1E2936, 0xFF2C3A4A, 0xFF0E1318),
                waveformPeaks = peaks
            ).toEntity()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
