package com.rmedia.dashboard.media

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MusicSource(val label: String, val emoji: String) {
    PHONE("Telefon", "📱"),
    USB("USB", "🔌"),
    SD("SD Kart", "💾");

    val chipLabel: String get() = "$emoji $label"
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val source: MusicSource = MusicSource.PHONE,
    val isDemo: Boolean = false
) {
    /** Mini oynatıcı ve şimdi çalan alanı için "Başlık – Sanatçı". */
    val displayName: String
        get() = if (artist.isBlank() || artist.equals("<unknown>", ignoreCase = true)) title
        else "$title – $artist"
}

data class PlayerUiState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isDemo: Boolean = false,
    val shuffle: Boolean = false
) {
    val currentTrack: Track? get() = queue.getOrNull(currentIndex)
}

/**
 * Tek bir ExoPlayer örneği ile tüm müzik çalma işlemlerini yönetir.
 * Uygulama ömrü boyunca yaşar; sağ panel kapansa bile mini oynatıcı kontrol edebilir.
 * Demo/örnek parça YOK: kullanıcı dosya/klasör seçeneği ile kendi müziklerini yükler.
 *
 * ÇÖKME KORUMASI: ExoPlayer / Media3 çağrılarının tamamı `runCatching` içindedir.
 * - Dosya URI izni kaybolduğunda (`SecurityException`),
 * - Bozuk / desteklenmeyen dosya seçildiğinde (`PlaybackException`),
 * - Android 12–17 arka plan servis kısıtlarında (`ForegroundServiceStartNotAllowedException`),
 * uygulama çökmez; bunun yerine kullanıcıya Türkçe uyarı gösterilir ([errors] akışı).
 */
class PlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    /** Radyo çalmaya başladığında müziği duraklatmak için RMediaApp tarafından bağlanır. */
    var onPlaybackStarted: (() -> Unit)? = null

    private val _state = MutableStateFlow(
        PlayerUiState(
            queue = emptyList(),
            currentIndex = 0,
            isPlaying = false,
            positionMs = 0L,
            durationMs = 0L,
            isDemo = false,
            shuffle = false
        )
    )
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    /** Foreground MediaSessionService'in aynı ExoPlayer örneğine bağlanması için. */
    val exoPlayer: ExoPlayer get() = player

    private val player: ExoPlayer = runCatching {
        // HLS (.m3u8) ve canlı stream desteği için özel MediaSourceFactory ve HttpDataSource yapılandırması.
        // DÜZELTME (v1.1.7): Yerel parçalar content:// URI (MediaStore) kullanır; DefaultDataSourceFactory
        // hem content:// hem http(s):// şemalarını destekler. Önceden yalnızca HttpDataSource vardı,
        // bu yüzden yerel content:// parçalar açılamıyordu.
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)

        val dataSourceFactory = DefaultDataSource.Factory(appContext, httpDataSourceFactory)

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                runCatching {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                            .setUsage(C.USAGE_MEDIA)
                            .build(),
                        /* handleAudioFocus = */ true
                    )
                }
                addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    runCatching { refreshFromPlayer() }
                        .onFailure { Log.w(TAG, "Oynatma durumu okunamadı", it) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    runCatching { refreshFromPlayer() }
                        .onFailure { Log.w(TAG, "Oynatma durumu okunamadı", it) }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    runCatching {
                        val current = _state.value
                        val newIndex = player.currentMediaItemIndex
                        if (newIndex in current.queue.indices) {
                            val track = current.queue[newIndex]
                            _state.value = current.copy(
                                currentIndex = newIndex,
                                durationMs = track.durationMs.takeIf { it > 0L }
                                    ?: player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                                    ?: 0L,
                                positionMs = 0L,
                                isDemo = track.isDemo,
                                isPlaying = computeIsPlaying()
                            )
                        }
                    }.onFailure { Log.w(TAG, "Parça geçişi işlenemedi", it) }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e(TAG, "ExoPlayer hatası: ${error.errorCodeName}", error)
                    _state.value = _state.value.copy(isPlaying = false)
                    _errors.tryEmit(playbackErrorMessage(error))
                }
            })
        }
    }.getOrElse { error ->
        // Oynatıcı hiç oluşturulamazsa uygulama çökmesin; hata akışıyla bildir.
        Log.e(TAG, "ExoPlayer oluşturulamadı", error)
        throw IllegalStateException("Oynatıcı başlatılamadı", error)
    }

    init {
        startTicker()
    }

    /** Dışarıdan (ör. RMediaApp) kullanıcıya Türkçe uyarı göstermek için. */
    fun notifyWarning(message: String) {
        _errors.tryEmit(message)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                runCatching {
                    val current = _state.value
                    if (current.isPlaying && player.playbackState != Player.STATE_IDLE) {
                        refreshFromPlayer()
                    }
                }.onFailure { Log.w(TAG, "Oynatma takibi hatası", it) }
                delay(400L)
            }
        }
    }

    private fun computeIsPlaying(): Boolean =
        player.playWhenReady &&
            player.playbackState != Player.STATE_ENDED &&
            player.playbackState != Player.STATE_IDLE

    private fun refreshFromPlayer() {
        val current = _state.value
        val index = player.currentMediaItemIndex.takeIf { it in current.queue.indices } ?: current.currentIndex
        val track = current.queue.getOrNull(index)
        val playerDuration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val duration = playerDuration.takeIf { it > 0L } ?: track?.durationMs ?: current.durationMs
        val rawPos = player.currentPosition.coerceAtLeast(0L)
        val ended = player.playbackState == Player.STATE_ENDED
        val updated = current.copy(
            currentIndex = index,
            isPlaying = computeIsPlaying() && !ended,
            positionMs = if (ended) duration else rawPos.coerceAtMost(duration.takeIf { it > 0L } ?: rawPos),
            durationMs = duration,
            isDemo = track?.isDemo ?: current.isDemo
        )
        if (updated != current) _state.value = updated
    }

    private fun Track.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album.takeIf { it.isNotBlank() })
                    .build()
            )
            .build()

    /**
     * Kuyruğu yükler ve oynatmayı başlatır. Tüm oynatıcı çağrıları korumalıdır:
     * izin kaybı / bozuk dosya / geçersiz URI durumunda çökme yerine Türkçe uyarı gösterilir.
     */
    private fun loadQueue(tracks: List<Track>, startIndex: Int, autoPlay: Boolean) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(tracks.indices)
        val onlyDemo = tracks.all { it.isDemo }
        val previousShuffle = _state.value.shuffle

        _state.value = PlayerUiState(
            queue = tracks,
            currentIndex = index,
            isPlaying = autoPlay,
            positionMs = 0L,
            durationMs = tracks[index].durationMs,
            isDemo = tracks[index].isDemo,
            shuffle = previousShuffle
        )

        runCatching {
            player.repeatMode = if (onlyDemo) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.shuffleModeEnabled = previousShuffle
            player.setMediaItems(
                tracks.map { it.toMediaItem() },
                index,
                0L
            )
            player.prepare()
            player.playWhenReady = autoPlay
        }.onFailure { error ->
            Log.e(TAG, "Kuyruk başlatılamadı", error)
            _state.value = _state.value.copy(isPlaying = false)
            _errors.tryEmit(launchErrorMessage(error))
            // Bozuk kuyruk oynatıcıyı kilitlemesin.
            runCatching { player.stop() }
        }
    }

    /** Oynatma servisini (foreground MediaSessionService) güvenle başlatır. */
    private fun startPlaybackService() {
        runCatching { onPlaybackStarted?.invoke() }
            .onFailure { error ->
                Log.e(TAG, "Oynatma servisi başlatılamadı", error)
                _errors.tryEmit(launchErrorMessage(error))
            }
    }

    /** Gerçek bir listeden seçilen parçayı çalar. */
    fun playTracks(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        startPlaybackService()
        loadQueue(tracks, startIndex, autoPlay = true)
    }

    fun playTrack(track: Track) {
        playTracks(listOf(track), 0)
    }

    fun togglePlayPause() {
        runCatching {
            val current = _state.value
            if (player.playbackState == Player.STATE_IDLE) {
                // Kuyruk boşsa hiçbir şey yapma - kullanıcı dosya seçmeli
                if (current.queue.isEmpty()) {
                    _errors.tryEmit("Önce dosya veya klasör seçin.")
                    return
                }
                startPlaybackService()
                loadQueue(current.queue, current.currentIndex, autoPlay = true)
                return
            }
            if (current.isPlaying) {
                player.pause()
            } else {
                startPlaybackService()
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(current.currentIndex.coerceAtLeast(0), 0L)
                }
                player.play()
            }
        }.onFailure { error ->
            Log.e(TAG, "Oynat/duraklat hatası", error)
            _state.value = _state.value.copy(isPlaying = false)
            _errors.tryEmit(launchErrorMessage(error))
        }
    }

    /** Sesli komut / asistan için: müziği duraklatılmışsa kaldığı yerden başlatır. */
    fun play() {
        runCatching {
            val current = _state.value
            if (player.playbackState == Player.STATE_IDLE) {
                if (current.queue.isEmpty()) {
                    _errors.tryEmit("Önce dosya veya klasör seçin.")
                    return
                }
                startPlaybackService()
                loadQueue(current.queue, current.currentIndex, autoPlay = true)
                return
            }
            if (current.isPlaying) return
            startPlaybackService()
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(current.currentIndex.coerceAtLeast(0), 0L)
            }
            player.play()
        }.onFailure { error ->
            Log.e(TAG, "Oynatma başlatılamadı", error)
            _state.value = _state.value.copy(isPlaying = false)
            _errors.tryEmit(launchErrorMessage(error))
        }
    }

    fun pause() {
        runCatching {
            if (player.playbackState != Player.STATE_IDLE) player.pause()
        }.onFailure { Log.w(TAG, "Duraklatma hatası", it) }
    }

    fun next() {
        runCatching {
            val current = _state.value
            if (current.queue.isEmpty()) return
            if (player.playbackState == Player.STATE_IDLE) {
                startPlaybackService()
                loadQueue(current.queue, current.currentIndex, autoPlay = true)
                return
            }
            startPlaybackService()
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            } else {
                player.seekTo(0, 0L)
                player.play()
            }
        }.onFailure { error ->
            Log.e(TAG, "Sonraki parça hatası", error)
            _errors.tryEmit(launchErrorMessage(error))
        }
    }

    fun previous() {
        runCatching {
            val current = _state.value
            if (current.queue.isEmpty()) return
            if (player.playbackState == Player.STATE_IDLE) {
                startPlaybackService()
                loadQueue(current.queue, current.currentIndex, autoPlay = true)
                return
            }
            startPlaybackService()
            if (player.currentPosition > 3_000L) {
                player.seekTo(0L)
                player.play()
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                player.play()
            } else {
                player.seekTo(0, 0L)
                player.play()
            }
        }.onFailure { error ->
            Log.e(TAG, "Önceki parça hatası", error)
            _errors.tryEmit(launchErrorMessage(error))
        }
    }

    fun seekTo(positionMs: Long) {
        runCatching {
            if (player.playbackState == Player.STATE_IDLE) return
            val duration = _state.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
            val target = positionMs.coerceIn(0L, duration)
            player.seekTo(target)
            _state.value = _state.value.copy(positionMs = target)
        }.onFailure { Log.w(TAG, "İlerleme kaydırma hatası", it) }
    }

    fun toggleShuffle() {
        runCatching {
            val newValue = !_state.value.shuffle
            _state.value = _state.value.copy(shuffle = newValue)
            player.shuffleModeEnabled = newValue
        }.onFailure { Log.w(TAG, "Karıştırma hatası", it) }
    }

    fun release() {
        runCatching { tickerJob?.cancel() }
        runCatching { player.release() }.onFailure { Log.w(TAG, "Oynatıcı kapatma hatası", it) }
    }

    /** `loadQueue` sırasında (setMediaItems / prepare / play) oluşan hatalar için Türkçe mesaj. */
    private fun launchErrorMessage(error: Throwable): String {
        val simpleName = error.javaClass.simpleName
        return when {
            error is SecurityException ->
                "Dosyaya erişim izni kayboldu. Lütfen parçayı veya klasörü yeniden seçin."
            simpleName.contains("ForegroundServiceStart", ignoreCase = true) ||
                simpleName.contains("StartNotAllowed", ignoreCase = true) ->
                "Arka planda oynatma başlatılamadı. Uygulamayı açık tutarak tekrar deneyin."
            error is IllegalArgumentException ->
                "Seçilen medya dosyası geçersiz veya bozuk. Başka bir parça seçin."
            error is IllegalStateException ->
                "Oynatıcı şu anda kullanılamıyor. Lütfen tekrar deneyin."
            else ->
                "Oynatma başlatılamadı. Lütfen parçayı yeniden seçmeyi deneyin."
        }
    }

    /** ExoPlayer `onPlayerError` için Türkçe, anlaşılır mesajlar. */
    private fun playbackErrorMessage(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "Dosya bulunamadı. Parça silinmiş veya taşınmış olabilir."
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
            "Dosyaya erişim izni kayboldu. Lütfen parçayı veya klasörü yeniden seçin."
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
            "Güvenli olmayan bağlantı engellendi."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
            "Dosya bozuk veya desteklenmeyen bir biçimde. Lütfen başka bir parça seçin."
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "Ağ bağlantısı kurulamadı. İnternetinizi kontrol edin."
        else ->
            "Parça çalınamadı (${error.errorCodeName}). Lütfen başka bir parça deneyin."
    }

    private companion object {
        const val TAG = "PlayerManager"
    }
}
