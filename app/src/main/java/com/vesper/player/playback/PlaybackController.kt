package com.vesper.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vesper.player.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackStateSnapshot(
    val activeTrackId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val usingRealPlayer: Boolean = false,
    val errorMessage: String? = null
)

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaController: MediaController? = null
    private var pendingQueue: Pair<List<Track>, String>? = null
    @Volatile
    private var suppressPollUntilMs: Long = 0L

    private val _snapshot = MutableStateFlow(PlaybackStateSnapshot())
    val snapshot: StateFlow<PlaybackStateSnapshot> = _snapshot.asStateFlow()

    private var onTrackEndedCallback: (() -> Unit)? = null
    private var onStreamForbiddenCallback: ((trackId: String, positionMs: Long) -> Unit)? = null
    private var lastForbiddenRetryTrackId: String? = null

    init {
        connectService()
        startPositionPoll()
    }

    fun setOnTrackEndedListener(listener: () -> Unit) {
        onTrackEndedCallback = listener
    }

    fun setOnStreamForbiddenListener(listener: (trackId: String, positionMs: Long) -> Unit) {
        onStreamForbiddenCallback = listener
    }

    private fun connectService() {
        val token = SessionToken(context, ComponentName(context, VesperPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            if (_snapshot.value.usingRealPlayer) {
                                _snapshot.value = _snapshot.value.copy(
                                    isPlaying = isPlaying,
                                    errorMessage = if (isPlaying) null else _snapshot.value.errorMessage
                                )
                            }
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            if (_snapshot.value.usingRealPlayer) {
                                _snapshot.value = _snapshot.value.copy(
                                    activeTrackId = mediaItem?.mediaId,
                                    positionMs = 0L,
                                    errorMessage = null
                                )
                            }
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY) {
                                suppressPollUntilMs = 0L
                                val dur = mediaController?.duration?.takeIf { it > 0L }
                                if (dur != null && _snapshot.value.usingRealPlayer) {
                                    _snapshot.value = _snapshot.value.copy(durationMs = dur)
                                }
                            } else if (playbackState == Player.STATE_ENDED && _snapshot.value.usingRealPlayer) {
                                onTrackEndedCallback?.invoke()
                            }
                        }

                        override fun onPositionDiscontinuity(
                            oldPosition: Player.PositionInfo,
                            newPosition: Player.PositionInfo,
                            reason: Int
                        ) {
                            if (reason == Player.DISCONTINUITY_REASON_SEEK && _snapshot.value.usingRealPlayer) {
                                suppressPollUntilMs = 0L
                                _snapshot.value = _snapshot.value.copy(
                                    positionMs = newPosition.positionMs.coerceAtLeast(0L)
                                )
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            val httpCode = generateSequence<Throwable>(error) { it.cause }
                                .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                                .firstOrNull()
                                ?.responseCode
                            val activeId = _snapshot.value.activeTrackId
                            if (httpCode == 403 && activeId != null && lastForbiddenRetryTrackId != activeId) {
                                lastForbiddenRetryTrackId = activeId
                                onStreamForbiddenCallback?.invoke(activeId, _snapshot.value.positionMs)
                                return
                            }
                            val detail = if (httpCode != null) {
                                "HTTP $httpCode (${error.errorCodeName})"
                            } else {
                                error.errorCodeName
                            }
                            _snapshot.value = _snapshot.value.copy(
                                isPlaying = false,
                                errorMessage = "Audio playback failed: $detail"
                            )
                        }
                    })
                    pendingQueue?.let { (tracks, startId) ->
                        pendingQueue = null
                        playQueue(tracks, startId)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun startPositionPoll() {
        scope.launch {
            while (isActive) {
                delay(250L)
                val controller = mediaController
                val snap = _snapshot.value
                if (snap.usingRealPlayer && controller != null &&
                    controller.isPlaying &&
                    controller.playbackState == Player.STATE_READY &&
                    System.currentTimeMillis() >= suppressPollUntilMs
                ) {
                    _snapshot.value = snap.copy(
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.coerceAtLeast(snap.durationMs)
                    )
                }
            }
        }
    }

    fun playQueue(tracks: List<Track>, startTrackId: String, startPositionMs: Long = 0L) {
        if (lastForbiddenRetryTrackId != startTrackId) {
            lastForbiddenRetryTrackId = null
        }
        val playable = tracks.filter { !it.mediaUri.isNullOrBlank() }
        val startTarget = tracks.firstOrNull { it.id == startTrackId }

        if (startTarget?.mediaUri.isNullOrBlank()) {
            _snapshot.value = PlaybackStateSnapshot(
                activeTrackId = startTrackId,
                isPlaying = false,
                positionMs = 0L,
                durationMs = startTarget?.durationMs ?: 0L,
                usingRealPlayer = false,
                errorMessage = "Could not resolve audio stream for this track"
            )
            return
        }

        val controller = mediaController
        if (controller == null) {
            pendingQueue = tracks to startTrackId
            _snapshot.value = PlaybackStateSnapshot(
                activeTrackId = startTrackId,
                isPlaying = false,
                positionMs = 0L,
                durationMs = startTarget?.durationMs ?: 0L,
                usingRealPlayer = false,
                errorMessage = null
            )
            return
        }

        val items = playable.map { it.toMediaItem() }
        val startIndex = playable.indexOfFirst { it.id == startTrackId }.coerceAtLeast(0)

        controller.setMediaItems(items, startIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        controller.play()

        _snapshot.value = PlaybackStateSnapshot(
            activeTrackId = startTrackId,
            isPlaying = true,
            positionMs = startPositionMs.coerceAtLeast(0L),
            durationMs = startTarget?.durationMs ?: 0L,
            usingRealPlayer = true,
            errorMessage = null
        )
    }

    fun setPlaying(play: Boolean) {
        val snap = _snapshot.value
        if (snap.usingRealPlayer) {
            mediaController?.let { if (play) it.play() else it.pause() }
            _snapshot.value = snap.copy(isPlaying = play)
        }
    }

    fun seekTo(positionMs: Long) {
        val snap = _snapshot.value
        suppressPollUntilMs = System.currentTimeMillis() + 1_500L
        if (snap.usingRealPlayer) {
            mediaController?.seekTo(positionMs)
        }
        _snapshot.value = snap.copy(positionMs = positionMs)
    }

    fun applyCrossfadeRamp(remainingMs: Long, crossfadeSeconds: Float) {
        val controller = mediaController ?: return
        if (!_snapshot.value.usingRealPlayer) return
        if (crossfadeSeconds <= 0.1f) {
            controller.volume = 1f
            return
        }
        val windowMs = (crossfadeSeconds * 1000f).toLong()
        controller.volume = if (remainingMs in 1..windowMs) {
            (remainingMs.toFloat() / windowMs.toFloat()).coerceIn(0.12f, 1f)
        } else {
            1f
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(mediaUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
