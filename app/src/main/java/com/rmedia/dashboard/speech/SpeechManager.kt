package com.rmedia.dashboard.speech

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.rmedia.dashboard.data.AppPreferences
import com.rmedia.dashboard.system.PermissionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Android TextToSpeech sarmalayıcısı.
 *
 * - Cihazdaki tüm tr-TR seslerini tarar ve Voice.QUALITY_VERY_HIGH (Google Neural Türkçe)
 *   olan sesi otomatik seçer.
 * - Konuşma hızı 0.98f, ton 1.0f: akıcı, doğal insan tonu.
 * - Konuşma ve asistan dinleme sırasında AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK ile odak alır,
 *   müziğin sesi otomatik kısılır; iş bitince odak bırakılır ve müzik eski seviyesine döner.
 */
class SpeechManager(
    context: Context,
    private val prefs: AppPreferences
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<Pair<String, Boolean>>()

    /** null: ses motoru hazırlanıyor, true: tr-TR hazır, false: tr-TR bulunamadı / motor yok. */
    private val _languageAvailable = MutableStateFlow<Boolean?>(null)
    val languageAvailable: StateFlow<Boolean?> = _languageAvailable.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    /** Seçilen Türkçe sesin adı (ör. tr-tr-x-... Neural). */
    private val _selectedVoice = MutableStateFlow<String?>(null)
    val selectedVoice: StateFlow<String?> = _selectedVoice.asStateFlow()

    private val _selectedVoiceQuality = MutableStateFlow<Int?>(null)
    val selectedVoiceQuality: StateFlow<Int?> = _selectedVoiceQuality.asStateFlow()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { }

    private val duckFocusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
    }

    @Volatile
    private var hasDuckFocus = false

    init {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                // Constructor tamamlanıp tts alanı atandıktan sonra işle.
                mainHandler.post { handleInit(status) }
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    abandonDuckFocus()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    abandonDuckFocus()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                    abandonDuckFocus()
                }
            })
        }.onFailure {
            Log.w(TAG, "TextToSpeech başlatılamadı: ${it.message}")
            _languageAvailable.value = false
        }
    }

    private fun handleInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            _languageAvailable.value = false
            pending.clear()
            return
        }

        val turkish = Locale("tr", "TR")
        var available = false
        runCatching {
            // 1) Cihazdaki tüm sesler arasından en yüksek kaliteli Türkçe sesi bul.
            val voices = engine.voices.orEmpty().toList()
            val best = pickBestTurkishVoice(voices)
            if (best != null) {
                val applied = runCatching { engine.voice = best }.isSuccess
                _selectedVoice.value = best.name
                _selectedVoiceQuality.value = best.quality
                val languageResult: Int = runCatching { engine.setLanguage(best.locale) }.getOrDefault(TextToSpeech.LANG_MISSING_DATA)
                available = applied && (languageResult != TextToSpeech.LANG_MISSING_DATA) &&
                    (languageResult != TextToSpeech.LANG_NOT_SUPPORTED)
            }
            if (!available) {
                // 2) Ses listesi alınamadıysa doğrudan tr-TR dilini seç.
                val result: Int = runCatching { engine.setLanguage(turkish) }.getOrDefault(TextToSpeech.LANG_MISSING_DATA)
                available = (result != TextToSpeech.LANG_MISSING_DATA) &&
                    (result != TextToSpeech.LANG_NOT_SUPPORTED)
                if (available) {
                    _selectedVoice.value = engine.voice?.name
                    _selectedVoiceQuality.value = engine.voice?.quality
                }
            }
        }.onFailure { available = false }

        _languageAvailable.value = available
        if (!available) {
            runCatching { engine.setLanguage(Locale.getDefault()) }
        }
        // Doğal insan tonu: hız 0.98, ton 1.0.
        runCatching { engine.setSpeechRate(prefs.speechRate.coerceIn(0.5f, 2.0f)) }
        runCatching { engine.setPitch(1.0f) }
        ready = true

        while (pending.isNotEmpty()) {
            val (text, flush) = pending.removeFirst()
            speakNow(text, flush)
        }
    }

    /**
     * Türkçe sesler arasından kalite puanı en yüksek olanı seçer.
     * Voice.QUALITY_VERY_HIGH (500) Google Neural Türkçe sesi önceliklidir; "legacy" sesler sona atılır.
     */
    internal fun pickBestTurkishVoice(voices: List<Voice>): Voice? {
        if (voices.isEmpty()) return null
        return voices
            .filter { it.locale.language.equals("tr", ignoreCase = true) }
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenBy { if (it.name.contains("legacy", ignoreCase = true)) 1 else 0 }
                    .thenBy { if (it.locale.country.equals("TR", ignoreCase = true)) 0 else 1 }
                    .thenBy { if (it.isNetworkConnectionRequired) 1 else 0 }
                    .thenBy { it.name }
            )
            .firstOrNull()
    }

    private fun requestDuckFocus() {
        val manager = audioManager ?: return
        if (hasDuckFocus) return
        val result = runCatching { manager.requestAudioFocus(duckFocusRequest) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        hasDuckFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonDuckFocus() {
        val manager = audioManager ?: return
        if (!hasDuckFocus) return
        hasDuckFocus = false
        runCatching { manager.abandonAudioFocusRequest(duckFocusRequest) }
    }

    /** Asistan dinlemeye başlarken müziği kısar. */
    fun beginListeningFocus() {
        requestDuckFocus()
    }

    /** Asistan dinleme bitince müzik sesini eski seviyesine döndürür. */
    fun endListeningFocus() {
        if (!_isSpeaking.value) abandonDuckFocus()
    }

    /**
     * Sesli komut / asistan dinlemesi başlarken: müzik sesini kısar (duck) ve
     * araç Bluetooth mikrofonu bağlıysa SCO kanalını başlatır.
     */
    fun beginVoiceCapture() {
        requestDuckFocus()
        startBluetoothScoIfConnected()
    }

    /** Dinleme bitince SCO kanalını kapatır ve müziğin sesini eski haline döndürür. */
    fun endVoiceCapture() {
        stopBluetoothSco()
        if (!_isSpeaking.value) abandonDuckFocus()
    }

    /** Bluetooth kulaklık / araç kiti mikrofonu bağlı mı? */
    fun hasBluetoothMicConnected(): Boolean {
        val manager = audioManager ?: return false
        val inputs = runCatching { manager.getDevices(AudioManager.GET_DEVICES_INPUTS) }.getOrNull().orEmpty()
        if (inputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !PermissionUtils.hasPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT)
        ) {
            return false
        }
        return runCatching {
            val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
            val adapter = bluetoothManager?.adapter ?: return@runCatching false
            adapter.isEnabled && adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED
        }.getOrDefault(false)
    }

    private fun startBluetoothScoIfConnected() {
        val manager = audioManager ?: return
        if (!hasBluetoothMicConnected()) return
        runCatching {
            manager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            manager.startBluetoothSco()
            @Suppress("DEPRECATION")
            manager.isBluetoothScoOn = true
        }
    }

    private fun stopBluetoothSco() {
        val manager = audioManager ?: return
        runCatching {
            @Suppress("DEPRECATION")
            if (manager.isBluetoothScoOn) {
                @Suppress("DEPRECATION")
                manager.stopBluetoothSco()
                @Suppress("DEPRECATION")
                manager.isBluetoothScoOn = false
            }
            if (manager.mode == AudioManager.MODE_IN_COMMUNICATION) {
                manager.mode = AudioManager.MODE_NORMAL
            }
        }
    }

    /** Metni Türkçe okur. [flush] true ise mevcut okumayı keser, false ise sıraya ekler. */
    fun speak(text: String, flush: Boolean = true) {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return
        if (!ready) {
            if (pending.size >= 6) pending.removeFirst()
            pending.addLast(clean to flush)
            return
        }
        speakNow(clean, flush)
    }

    private fun speakNow(text: String, flush: Boolean) {
        val engine = tts ?: return
        requestDuckFocus()
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val id = "rmedia-${System.nanoTime()}"
        runCatching { engine.speak(text, mode, null, id) }
            .onFailure {
                _isSpeaking.value = false
                abandonDuckFocus()
            }
    }

    fun stop() {
        pending.clear()
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        abandonDuckFocus()
    }

    fun setSpeechRate(rate: Float) {
        val safe = rate.coerceIn(0.5f, 2.0f)
        prefs.speechRate = safe
        if (ready) runCatching { tts?.setSpeechRate(safe) }
    }

    fun testVoice() {
        speak(
            "Merhaba! R-Media Türkçe sesli okuma testi başarılı. İyi yolculuklar dilerim.",
            flush = true
        )
    }

    fun shutdown() {
        ready = false
        pending.clear()
        abandonDuckFocus()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }

    private companion object {
        const val TAG = "RMediaSpeech"
    }
}
