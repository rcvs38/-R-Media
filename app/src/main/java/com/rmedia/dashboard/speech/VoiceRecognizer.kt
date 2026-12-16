package com.rmedia.dashboard.speech

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.rmedia.dashboard.data.VoiceMode

/**
 * Google SpeechRecognizer tabanlı Türkçe ses tanıma.
 *
 * - Çevrimiçi: LANGUAGE_MODEL_FREE_FORM + tr-TR, en fazla 5 aday sonuç.
 * - Çevrimiçi tanıma başarısız olursa (ağ yok / zaman aşımı / eşleşme yok) aynı istek
 *   EXTRA_PREFER_OFFLINE ile bir kez daha denenir; cihaz üzerindeki tanıma motoruyla
 *   temel komutlar (müzik, ses, rota, rehber arama) internetsiz de çalışır.
 * - Araç Bluetooth mikrofonu (SCO) varsa otomatik önceliklendir; yoksa en yüksek hassasiyetli
 *   ses tanıma kanalı (MediaRecorder.AudioSource.VOICE_RECOGNITION) kullanılır.
 */
class VoiceRecognizer(private val context: Context) {

    interface Callbacks {
        fun onResults(results: List<String>, mode: VoiceMode)
        fun onFailure(reason: String, mode: VoiceMode)
    }

    private var recognizer: SpeechRecognizer? = null
    private var activeMode: VoiceMode = VoiceMode.ASSISTANT
    private var callbacks: Callbacks? = null
    private var offlineAttempt = false
    private var prompt: String = ""

    fun isAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun start(mode: VoiceMode, prompt: String, callbacks: Callbacks): Boolean {
        val engine = recognizer ?: runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
            ?: return false
        recognizer = engine
        this.activeMode = mode
        this.callbacks = callbacks
        this.prompt = prompt
        this.offlineAttempt = false
        return runCatching {
            engine.setRecognitionListener(listener)
            startListening(engine, offline = false)
        }.getOrDefault(false)
    }

    private fun startListening(engine: SpeechRecognizer, offline: Boolean): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            if (offline) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            // En yüksek hassasiyetli ses tanıma kanalı kullan (Bluetooth SCO öncelikli)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, MediaRecorder.AudioSource.VOICE_RECOGNITION)
            }
        }
        return runCatching { engine.startListening(intent) }.isSuccess
    }

    fun cancel() {
        runCatching { recognizer?.cancel() }
    }

    fun destroy() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        callbacks = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onResults(results: Bundle?) {
            runCatching {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (list.isEmpty()) {
                    handleFailure(SpeechRecognizer.ERROR_NO_MATCH)
                } else {
                    callbacks?.onResults(list, activeMode)
                }
            }.onFailure { Log.e(TAG, "Ses tanıma sonucu işlenemedi", it) }
        }

        override fun onError(error: Int) {
            runCatching { handleFailure(error) }
                .onFailure { Log.e(TAG, "Ses tanıma hatası işlenemedi", it) }
        }
    }

    private fun handleFailure(error: Int) {
        val engine = recognizer
        if (!offlineAttempt && engine != null && error in offlineFallbackErrors) {
            offlineAttempt = true
            if (startListening(engine, offline = true)) return
        }
        runCatching { callbacks?.onFailure(describeError(error), activeMode) }
            .onFailure { Log.e(TAG, "Ses tanıma hatası geri bildirimi başarısız", it) }
    }

    private fun describeError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "ses kaydı hatası"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "mikrofon izni yok"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "internet bağlantısı yok"
        SpeechRecognizer.ERROR_NO_MATCH -> "söylenenler anlaşılamadı"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "konuşma tanıma meşgul"
        SpeechRecognizer.ERROR_SERVER -> "sunucuya ulaşılamadı"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ses algılanamadı"
        else -> "konuşma tanıma hatası"
    }

    private companion object {
        const val TAG = "VoiceRecognizer"
        val offlineFallbackErrors = setOf(
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_CLIENT
        )
    }
}
