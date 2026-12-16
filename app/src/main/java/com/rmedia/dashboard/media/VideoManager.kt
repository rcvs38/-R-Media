package com.rmedia.dashboard.media

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VideoUiState(
    val video: VideoTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

/**
 * Sağ paneldeki video oynatımı için Media3 ExoPlayer sarmalayıcısı.
 * Video, `PlayerView` (RESIZE_MODE_FIT) ile kenardan kenara tam sığdırılır.
 */
class VideoManager(context: Context) {

    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null

    private val _state = MutableStateFlow(VideoUiState())
    val state: StateFlow<VideoUiState> = _state.asStateFlow()

    val currentPlayer: ExoPlayer? get() = player

    fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val created = ExoPlayer.Builder(appContext).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true
            )
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val duration = duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _state.value.durationMs
                    _state.value = _state.value.copy(
                        durationMs = duration,
                        positionMs = currentPosition.coerceAtLeast(0L),
                        isPlaying = isPlaying && playbackState != Player.STATE_ENDED
                    )
                }
            })
        }
        player = created
        return created
    }

    fun play(video: VideoTrack) {
        val p = ensurePlayer()
        runCatching {
            p.setMediaItem(
                MediaItem.Builder()
                    .setUri(video.uri)
                    .setMediaId(video.id)
                    .build()
            )
            p.prepare()
            p.playWhenReady = true
        }
        _state.value = VideoUiState(
            video = video,
            isPlaying = true,
            positionMs = 0L,
            durationMs = video.durationMs
        )
    }

    fun togglePlayPause() {
        val p = player ?: return
        runCatching {
            if (p.isPlaying) {
                p.pause()
            } else {
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                p.play()
            }
        }
    }

    /** Oynatma sırasında ilerleme çubuğu için güncel konumu duruma yansıtır. */
    fun syncPosition() {
        val p = player ?: return
        val current = _state.value
        if (current.video == null) return
        val duration = p.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: current.durationMs
        _state.value = current.copy(
            positionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            isPlaying = p.isPlaying
        )
    }

    fun seekTo(positionMs: Long) {
        val p = player ?: return
        val duration = _state.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = positionMs.coerceIn(0L, duration)
        runCatching { p.seekTo(target) }
        _state.value = _state.value.copy(positionMs = target)
    }

    /** Video içeriğinden çıkılınca oynatmayı durdurur; oynatıcı örneği yeniden kullanılabilir kalır. */
    fun stop() {
        player?.let { p ->
            runCatching {
                p.stop()
                p.clearMediaItems()
            }
        }
        _state.value = VideoUiState()
    }

    fun release() {
        player?.let { p -> runCatching { p.release() } }
        player = null
        _state.value = VideoUiState()
    }
}
