package com.rmedia.dashboard.media

import android.content.Context
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.Result
import kotlin.runCatching

/** RadioManager: Canlı radyo yayını yönetimi (Radio-Browser API entegrasyonlu). */
class RadioManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val repo = RadioRepository()

    /** Tüm istasyonları tutan akış (filtrelenecek). */
    private val _allStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val allStations: StateFlow<List<RadioStation>> = _allStations.asStateFlow()

    /** Şu an seçili filtre. */
    enum class FilterType { TURKEY, GERMANY, WORLD, FAVORITES, SEARCH }

    private val _currentFilter = MutableStateFlow<FilterType>(FilterType.TURKEY)
    val currentFilter: StateFlow<FilterType> = _currentFilter.asStateFlow()

    /** Arama sorgusu. */
    private val _searchQuery = MutableStateFlow<String>("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Filtrelenmiş istasyon listesi. */
    private val _filteredStations = MutableStateFlow<List<RadioStation>>(emptyList())
    val filteredStations: StateFlow<List<RadioStation>> = _filteredStations.asStateFlow()

    /** Yükleniyor durumu. */
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Yükleme hatası. */
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    /** Oynatma durumu. */
    private val _state = MutableStateFlow(RadioUiState())
    val state: StateFlow<RadioUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Müzik çalmaya başladığında radyoyu duraklatmak için RMediaApp tarafından bağlanır. */
    var onPlaybackStarted: (() -> Unit)? = null

    private val player: ExoPlayer = runCatching {
        // HLS (.m3u8) ve canlı stream desteği için özel MediaSourceFactory ve HttpDataSource yapılandırması
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15000)
            .setReadTimeoutMs(15000)

        val mediaSourceFactory = DefaultMediaSourceFactory(httpDataSourceFactory)

        ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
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
    }.getOrElse { error ->
        Log.e("RadioManager", "ExoPlayer oluşturulamadı", error)
        throw IllegalStateException("Oynatıcı başlatılamadı", error)
    }

    init {
        // Başlangıçta Türkiye istasyonlarını yükle - runCatching ile güvenli başlatma
        runCatching { loadStationsForFilter(FilterType.TURKEY) }
            .onFailure { error ->
                _loadError.value = "Başlangıç yüklemesi başarısız: ${error.message}"
                _isLoading.value = false
            }
    }

    /** Filtreyi değiştir ve istasyonları yükle. */
    fun setFilter(filter: FilterType) {
        _currentFilter.value = filter
        _searchQuery.value = ""
        loadStationsForFilter(filter)
    }

    /** Arama sorgusunu ayarla ve filtrele. */
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isNotBlank()) {
            _currentFilter.value = FilterType.SEARCH
            searchStations(query)
        } else {
            loadStationsForFilter(_currentFilter.value)
        }
    }

    /** Seçili filtre için istasyonları yükle. */
    private fun loadStationsForFilter(filter: FilterType) {
        _isLoading.value = true
        _loadError.value = null

        scope.launch {
            val result = runCatching {
                when (filter) {
                    FilterType.TURKEY -> repo.getTurkeyStations()
                    FilterType.GERMANY -> repo.getGermanyStations()
                    FilterType.WORLD -> repo.getWorldStations()
                    FilterType.FAVORITES -> repo.getFavoriteStationsDetails()
                    FilterType.SEARCH -> {
                        // Search filtresi ayrı handle ediliyor
                        Result.success(emptyList())
                    }
                }
            }.getOrElse { Result.failure(it) }

            result.onSuccess { stations ->
                _allStations.value = stations
                _filteredStations.value = stations
                _isLoading.value = false
            }.onFailure { error ->
                _loadError.value = "İstasyonlar yüklenemedi: ${error.message}"
                _isLoading.value = false
                _allStations.value = emptyList()
                _filteredStations.value = emptyList()
            }
        }
    }

    /** Arama yap. */
    private fun searchStations(query: String) {
        _isLoading.value = true
        _loadError.value = null

        val currentFilter = _currentFilter.value
        val countryCode = when (currentFilter) {
            FilterType.TURKEY -> "TR"
            FilterType.GERMANY -> "DE"
            else -> null
        }

        scope.launch {
            runCatching { repo.searchStations(query, countryCode = countryCode) }
                .getOrElse { Result.failure(it) }
                .onSuccess { stations ->
                    _filteredStations.value = stations
                    _isLoading.value = false
                }
                .onFailure { error ->
                    _loadError.value = "Arama başarısız: ${error.message}"
                    _isLoading.value = false
                    _filteredStations.value = emptyList()
                }
        }
    }

    /** Favori durumunu değiştir. */
    fun toggleFavorite(station: RadioStation) {
        repo.toggleFavorite(station)
        // Favori filtresiyse listeyi yenile
        if (_currentFilter.value == FilterType.FAVORITES) {
            loadStationsForFilter(FilterType.FAVORITES)
        }
    }

    /** İstasyon favorilerde mi? */
    fun isFavorite(station: RadioStation): Boolean = repo.isFavorite(station)

    /** Tüm istasyonları getir (RadioScreen için). */
    fun getAllStations(): List<RadioStation> = _allStations.value

    /** Filtrelenmiş istasyonları getir (RadioScreen için). */
    fun getFilteredStations(): List<RadioStation> = _filteredStations.value

    /** İstasyon çal. */
    fun play(station: RadioStation) {
        onPlaybackStarted?.invoke()
        _state.value = RadioUiState(station = station, isPlaying = true, isBuffering = true, error = null)
        scope.launch {
            try {
                val mediaItem = MediaItem.Builder()
                    .setUri(station.url)
                    .setMediaId(station.id)
                    .build()
                player.setMediaItem(mediaItem)
                player.prepare()
                player.playWhenReady = true
            } catch (e: Exception) {
                _state.value = RadioUiState(station = station, error = "Oynatıcı başlatılamadı.")
            }
        }
    }

    /** İstasyonu aç/kapat (toggle). */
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

    /** Sesli komut için radyo çal (isim/şehir ile ara). */
    fun playByVoiceCommand(query: String): Boolean {
        // Önce cache'de ara
        val allStations = _allStations.value
        val match = allStations.firstOrNull { station ->
            val searchText = "${station.name} ${station.genre}".lowercase()
            val q = query.lowercase()
            searchText.contains(q)
        }

        if (match != null) {
            play(match)
            return true
        }

        // Cache'de yoksa API'de ara - runCatching ile güvenli arama
        scope.launch {
            runCatching { repo.searchStations(query) }
                .getOrElse { Result.failure(it) }
                .onSuccess { stations ->
                    val match = stations.firstOrNull()
                    match?.let { play(it) }
                }
        }
        return false
    }

    fun pause() {
        if (player.playbackState != Player.STATE_IDLE && (player.isPlaying || player.playWhenReady)) {
            player.pause()
            _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
        }
    }

    /** Mevcut çalan istasyonu durdur. */
    fun stop() {
        if (player.playbackState != Player.STATE_IDLE) {
            player.stop()
            _state.value = RadioUiState()
        }
    }

    fun release() {
        (scope.coroutineContext[Job] as? Job)?.cancel()
        player.release()
    }
}

/** Radyo arayüz durumu. */
data class RadioUiState(
    val station: RadioStation? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val error: String? = null
)