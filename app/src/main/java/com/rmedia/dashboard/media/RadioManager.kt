package com.rmedia.dashboard.media

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class RadioStation(
    val id: String,
    val name: String,
    val genre: String,
    val url: String,
    val accentStart: Long,
    val accentEnd: Long
)

data class RadioUiState(
    val station: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val error: String? = null
)

/** Radyo ekranı için internet üzerinden canlı yayın çalar. */
class RadioManager(context: Context) {

    val stations: List<RadioStation> = listOf(
        RadioStation(
            id = "hr3",
            name = "hr3",
            genre = "Pop & Rock · Frankfurt",
            url = "https://dispatcher.rndfnk.com/hr/hr3/live/mp3/128/stream.mp3",
            accentStart = 0xFFE64A19,
            accentEnd = 0xFFD81B60
        ),
        RadioStation(
            id = "ffh",
            name = "Radio FFH",
            genre = "Hit Müzik · Frankfurt",
            url = "https://streams.ffh.de/radioffh/mp3/hqlivestream.mp3",
            accentStart = 0xFFFF8F00,
            accentEnd = 0xFFE53935
        ),
        RadioStation(
            id = "hr1",
            name = "hr1",
            genre = "Haber & Müzik · Hessen",
            url = "https://dispatcher.rndfnk.com/hr/hr1/live/mp3/128/stream.mp3",
            accentStart = 0xFF1565C0,
            accentEnd = 0xFF00838F
        ),
        RadioStation(
            id = "planet",
            name = "planet radio",
            genre = "Rock & Alternatif",
            url = "https://streams.ffh.de/planetradio/mp3/hqlivestream.mp3",
            accentStart = 0xFF4527A0,
            accentEnd = 0xFF1565C0
        ),
        RadioStation(
            id = "harmony",
            name = "Harmony FM",
            genre = "Soft Pop & Chill",
            url = "https://streams.ffh.de/harmonyfm/mp3/hqlivestream.mp3",
            accentStart = 0xFF00897B,
            accentEnd = 0xFF2E7D32
        ),
        RadioStation(
            id = "powerturk",
            name = "Power Türk",
            genre = "Türkçe Pop",
            url = "https://listen.powerapp.com.tr/powerturk/mpeg/icecast.audio",
            accentStart = 0xFFD81B60,
            accentEnd = 0xFF6A1B9A
        ),
        RadioStation(
            id = "paradise",
            name = "Radio Paradise",
            genre = "Mellow Mix · Dünya",
            url = "https://stream.radioparadise.com/mp3-128",
            accentStart = 0xFF0277BD,
            accentEnd = 0xFF00ACC1
        ),
        RadioStation(
            id = "fip",
            name = "FIP",
            genre = "Eclectic · Paris",
            url = "https://icecast.radiofrance.fr/fip-midfi.mp3",
            accentStart = 0xFFC2185B,
            accentEnd = 0xFFE64A19
        )
    )

    /** Müzik çalmaya başladığında radyoyu duraklatmak için RMediaApp tarafından bağlanır. */
    var onPlaybackStarted: (() -> Unit)? = null

    private val _state = MutableStateFlow(RadioUiState())
    val state: StateFlow<RadioUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            /* handleAudioFocus = */ true
        )
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val current = _state.value
                _state.value = when (playbackState) {
                    Player.STATE_BUFFERING -> current.copy(isBuffering = true, isPlaying = false, error = null)
                    Player.STATE_READY -> current.copy(isBuffering = false, isPlaying = player.playWhenReady, error = null)
                    Player.STATE_ENDED -> current.copy(isBuffering = false, isPlaying = false)
                    else -> current.copy(isBuffering = false)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val current = _state.value
                _state.value = current.copy(
                    isPlaying = isPlaying,
                    isBuffering = !isPlaying && player.playbackState == Player.STATE_BUFFERING,
                    error = if (isPlaying) null else current.error
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    error = "Yayına bağlanılamadı. İnternetinizi kontrol edin."
                )
                _messages.tryEmit("Radyo yayını açılamadı.")
            }
        })
    }

    fun toggle(station: RadioStation) {
        val current = _state.value
        if (current.station?.id == station.id && player.playbackState != Player.STATE_IDLE) {
            if (player.isPlaying || player.playWhenReady) {
                player.pause()
                _state.value = current.copy(isPlaying = false, isBuffering = false)
            } else {
                onPlaybackStarted?.invoke()
                _state.value = current.copy(isPlaying = true, isBuffering = true, error = null)
                player.play()
            }
            return
        }
        play(station)
    }

    fun play(station: RadioStation) {
        onPlaybackStarted?.invoke()
        _state.value = RadioUiState(station = station, isPlaying = true, isBuffering = true, error = null)
        runCatching {
            player.setMediaItem(MediaItem.Builder().setUri(station.url).setMediaId(station.id).build())
            player.prepare()
            player.playWhenReady = true
        }.onFailure {
            _state.value = RadioUiState(station = station, error = "Oynatıcı başlatılamadı.")
        }
    }

    fun pause() {
        if (player.playbackState != Player.STATE_IDLE && (player.isPlaying || player.playWhenReady)) {
            player.pause()
            _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
        }
    }

    fun release() {
        player.release()
    }
}
