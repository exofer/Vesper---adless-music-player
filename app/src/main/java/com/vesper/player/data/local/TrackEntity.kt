package com.vesper.player.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.LyricLine
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String?,
    val mediaUri: String?,
    val sourceUrl: String?,
    val localCachePath: String?,
    val codec: String,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val bitrateKbps: Int?,
    val sourceType: String,
    val genre: String,
    val isLossless: Boolean,
    val isFavorite: Boolean,
    val lastPlayedEpochMs: Long?,
    val playCount: Int,
    val paletteSeedsJson: String,
    val waveformJson: String,
    val syncedLyricsJson: String
)

@Entity(tableName = "music_folders")
data class FolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val trackCount: Int,
    val lastScannedEpochMs: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sourceLabel: String,
    val trackIdsJson: String,
    val createdEpochMs: Long
)

@Serializable
data class SerializableLyricLine(
    val timestampMs: Long,
    val text: String
)

private val dbJson = Json { ignoreUnknownKeys = true }

fun encodeLyricsJson(lines: List<LyricLine>): String =
    dbJson.encodeToString(lines.map { SerializableLyricLine(it.timestampMs, it.text) })

fun encodeTrackIdsJson(ids: List<String>): String = dbJson.encodeToString(ids)

fun decodeTrackIdsJson(json: String): List<String> =
    runCatching { dbJson.decodeFromString<List<String>>(json) }.getOrDefault(emptyList())

fun TrackEntity.toDomain(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUrl = artworkUrl,
    mediaUri = mediaUri,
    sourceUrl = sourceUrl,
    localCachePath = localCachePath,
    codec = codec,
    sampleRateHz = sampleRateHz,
    bitDepth = bitDepth,
    bitrateKbps = bitrateKbps,
    sourceType = AudioSourceType.entries.firstOrNull { it.name == sourceType } ?: AudioSourceType.LOCAL,
    genre = genre,
    isLossless = isLossless,
    isFavorite = isFavorite,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playCount = playCount,
    paletteSeedColors = runCatching { dbJson.decodeFromString<List<Long>>(paletteSeedsJson) }
        .getOrDefault(emptyList()),
    waveformPeaks = runCatching { dbJson.decodeFromString<List<Float>>(waveformJson) }
        .getOrDefault(emptyList()),
    syncedLyrics = runCatching {
        dbJson.decodeFromString<List<SerializableLyricLine>>(syncedLyricsJson)
            .map { LyricLine(it.timestampMs, it.text) }
    }.getOrDefault(emptyList())
)

fun Track.toEntity(): TrackEntity = TrackEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    artworkUrl = artworkUrl,
    mediaUri = mediaUri,
    sourceUrl = sourceUrl,
    localCachePath = localCachePath,
    codec = codec,
    sampleRateHz = sampleRateHz,
    bitDepth = bitDepth,
    bitrateKbps = bitrateKbps,
    sourceType = sourceType.name,
    genre = genre,
    isLossless = isLossless,
    isFavorite = isFavorite,
    lastPlayedEpochMs = lastPlayedEpochMs,
    playCount = playCount,
    paletteSeedsJson = dbJson.encodeToString(paletteSeedColors),
    waveformJson = dbJson.encodeToString(waveformPeaks),
    syncedLyricsJson = encodeLyricsJson(syncedLyrics)
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun getTrackCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query("UPDATE tracks SET lastPlayedEpochMs = :epochMs, playCount = playCount + 1 WHERE id = :trackId")
    suspend fun markPlayed(trackId: String, epochMs: Long)

    @Query("UPDATE tracks SET syncedLyricsJson = :lyricsJson WHERE id = :trackId")
    suspend fun updateSyncedLyrics(trackId: String, lyricsJson: String)

    @Query("UPDATE tracks SET localCachePath = :cachePath WHERE id = :trackId")
    suspend fun updateLocalCachePath(trackId: String, cachePath: String?)

    @Query("UPDATE tracks SET localCachePath = NULL")
    suspend fun clearAllLocalCachePaths()

    @Query("UPDATE tracks SET lastPlayedEpochMs = NULL")
    suspend fun clearRecentlyPlayed()

    @Query("DELETE FROM tracks WHERE id LIKE 'trk_%'")
    suspend fun deleteSampleTracks()
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM music_folders ORDER BY displayName ASC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Query("DELETE FROM music_folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdEpochMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)
}
