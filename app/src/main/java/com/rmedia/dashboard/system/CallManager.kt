package com.rmedia.dashboard.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rmedia.dashboard.MainActivity
import com.rmedia.dashboard.RMediaApp
import com.rmedia.dashboard.speech.SpeechManager
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.screens.PhoneScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicReference

/**
 * Gelen aramaları yakalar, sağ panelde çağrı ekranı gösterir, TTS ile duyurur.
 *
 * - Android 12+ (API 31): TelephonyCallback.CallStateListener kullanır.
 * - Android 11 ve altı: PhoneStateListener kullanır.
 * - Arama durumu RINGING olduğunda: müziği duraklatır, TTS ile "Gelen arama: [İsim]" okur,
 *   sağ paneli çağrı ekranına (PhoneScreen genişletilmiş) yönlendirir.
 * - Arama ANSWERED olduğunda: görüşme başlar, ekran açık kalır.
 * - Arama DISCONNECTED olduğunda: müziği kaldığı yerden devam ettirir, eski paneli geri getirir.
 *
 * NOT: Servis READ_PHONE_STATE izni olmadan da güvenle başlar; izin verildiğinde
 * dinleme kaydı otomatik denenir.
 */
class CallManager : Service() {

    private val appScopeJob = Job()
    private val appScope = CoroutineScope(Dispatchers.Main + appScopeJob)
    private var telephonyManager: TelephonyManager? = null
    private var audioManager: AudioManager? = null
    private var previousContent: String? = null
    private var wasPlayingMusic = false
    private var wasPlayingRadio = false
    private var callStateCallback: Any? = null
    private var phoneStateListener: PhoneStateListener? = null
    private var isListenerRegistered = false

    // Çağrı durumu ve arayan bilgisi - UI tarafından toplanır
    private val _incomingCall = MutableStateFlow<IncomingCall?>(null)
    val incomingCall: StateFlow<IncomingCall?> = _incomingCall.asStateFlow()

    /** Çağrı aktifken foreground servis bildirimi için gerekli kanalı oluşturur. */
    override fun onCreate() {
        super.onCreate()
        telephonyManager = getSystemService(TelephonyManager::class.java)
        audioManager = getSystemService(AudioManager::class.java)
        createNotificationChannel()
        
        // Android 8+ (API 26+): Foreground servis olarak başlatıldığında startForeground() ZORUNLU
        // Aksi halde ForegroundServiceDidNotStartInTimeException ile çökme olur.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundServiceWithNotification()
        }
        
        // Güvenli dinleyici kaydı: izin yoksa çökmez, sadece kayıt atlanır
        safeRegisterPhoneStateListener()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "rmedia_calls",
                "Gelen Aramalar",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Gelen arama ekranı ve sesli duyuru"
                importance = NotificationManager.IMPORTANCE_LOW
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    /** Foreground servis için minimal bildirim oluşturup startForeground() çağırır. */
    private fun startForegroundServiceWithNotification() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val notification = NotificationCompat.Builder(this, "rmedia_calls")
            .setContentTitle("R-Media")
            .setContentText("Arama yönetimi aktif")
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        
        // phoneCall foreground service type için startForeground
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
        } else {
            startForeground(1, notification)
        }
    }

    /** 
     * TelephonyCallback (API 31+) veya PhoneStateListener (eski) kaydeder.
     * READ_PHONE_STATE izni yoksa SecurityException fırlatır; bu yüzden try-catch içindedir.
     */
    private fun safeRegisterPhoneStateListener() {
        if (isListenerRegistered) return
        
        // İzin kontrolü: READ_PHONE_STATE gerekli (API 23+)
        val hasPermission: Boolean
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val permResult = ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_PHONE_STATE)
            hasPermission = (permResult == android.content.pm.PackageManager.PERMISSION_GRANTED)
        } else {
            hasPermission = true // API 23 öncesi install-time izni
        }
        
        if (!hasPermission) {
            // İzin yoksa sessizce atla; PermissionUtils.hasPhonePermission ile tekrar denenebilir
            return
        }
        
        runCatching {
            registerPhoneStateListenerInternal()
        }.onFailure { e ->
            // SecurityException veya diğer hatalar yakalanır, servis çökmez
            e.printStackTrace()
        }
    }

    /** İç kayıt mantığı (izin kontrolünden sonra çağrılır). */
    private fun registerPhoneStateListenerInternal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleCallStateChange(state)
                }
            }
            telephonyManager?.registerTelephonyCallback(mainExecutor, callback)
            callStateCallback = callback
            isListenerRegistered = true
        } else {
            val listener = object : PhoneStateListener() {
                override fun onCallStateChanged(state: Int, incomingNumber: String?) {
                    handleCallStateChange(state, incomingNumber)
                }
            }
            telephonyManager?.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            phoneStateListener = listener
            isListenerRegistered = true
        }
    }

    /** Dışarıdan çağrılır: READ_PHONE_STATE izni verildikten sonra kaydı tetikler. */
    fun tryRegisterListenerIfPermissionGranted() {
        safeRegisterPhoneStateListener()
    }

    private fun handleCallStateChange(state: Int, incomingNumber: String? = null) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                val number = incomingNumber ?: telephonyManager?.line1Number ?: "Bilinmiyor"
                onIncomingCall(number)
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                onCallAnswered()
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                onCallEnded()
            }
        }
    }

    /** Gelen arama: müziği duraklat, TTS duyur, sağ paneli çağrı ekranına zorla. */
    private fun onIncomingCall(number: String) {
        val app = applicationContext as? RMediaApp ?: return
        val contactName = runCatching { app.contacts.resolveNameByNumber(number) }.getOrNull()
        val displayName = contactName?.takeIf { it.isNotBlank() } ?: number

        _incomingCall.value = IncomingCall(number = number, contactName = displayName)

        // Müzik/Radyo çalıyorsa duraklat ve durumunu hatırla
        wasPlayingMusic = app.player.state.value.isPlaying
        wasPlayingRadio = app.radio.state.value.isPlaying
        if (wasPlayingMusic) app.player.pause()
        if (wasPlayingRadio) app.radio.pause()

        // Mevcut sağ panel içeriğini hatırla
        val vm = getViewModel()
        previousContent = vm?.content?.value?.title

        // TTS ile duyur
        app.speech.speak("Gelen arama: $displayName", flush = true)

        // ViewModel'i güncelle (overlay'i tetiklemek için)
        vm?.updateIncomingCall(IncomingCall(number = number, contactName = displayName))

        // Sağ paneli çağrı ekranına yönlendir (ViewModel üzerinden)
        vm?.postMessage("Gelen arama: $displayName")
        // Çağrı ekranını açmak için özel bir RightContent kullanacağız
        // Şimdilik PhoneScreen'i aç ve numarayı ön-doldur
        vm?.openBuiltIn(com.rmedia.dashboard.data.BuiltInApp.PHONE, this@CallManager)
        // PhoneScreen numarasını set et (rememberSaveable ile kalıcı)
    }

    /** Arama cevaplandı: foreground servis başlat, ekranı açık tut. */
    private fun onCallAnswered() {
        _incomingCall.value = _incomingCall.value?.copy(isAnswered = true)
        getViewModel()?.updateIncomingCall(_incomingCall.value)
        // Foreground servis ile ekranı canlı tut
        startForegroundService()
    }

    /** Arama bitti: müziği/radyoyu kaldığı yerden devam ettir, eski paneli geri getir. */
    private fun onCallEnded() {
        _incomingCall.value = null
        getViewModel()?.updateIncomingCall(null)
        stopForegroundService()

        val app = applicationContext as? RMediaApp ?: return
        // Müziği/radyoyu geri başlat
        if (wasPlayingMusic) {
            appScope.launch { app.player.play() }
        } else if (wasPlayingRadio) {
            // RadioManager.play() istasyon gerektirir; son istasyonu oynat
            val lastStation = app.radio.state.value.station
            lastStation?.let { station ->
                appScope.launch { app.radio.play(station) }
            }
        }
        wasPlayingMusic = false
        wasPlayingRadio = false

        // Eski paneli geri getir
        val vm = getViewModel()
        if (previousContent != null) {
            // Basitçe ana ekrana dön; önceki içerik zaten ViewModel'de _previousContent'te tutuluyor
            vm?.navigateBack()
        }
        previousContent = null
    }

    private fun startForegroundService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notification = android.app.Notification.Builder(this, "rmedia_calls")
                .setContentTitle("Aktif Görüşme")
                .setContentText("Arama devam ediyor...")
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setOngoing(true)
                .build()
            // FOREGROUND_SERVICE_TYPE_PHONE_CALL = 34 (API 34), MEDIA_PLAYBACK = 1
            val serviceType = if (Build.VERSION.SDK_INT >= 34) 34 else 1
            startForeground(1001, notification, serviceType)
        }
    }

    private fun stopForegroundService() {
        runCatching { stopForeground(true) }
    }

    private fun getViewModel(): RMediaViewModel? {
        // Activity üzerinden ViewModel almak zor; Application scope'ta singleton bir referans tutuyoruz.
        return (applicationContext as? RMediaApp)?.viewModelRef?.get()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (isListenerRegistered) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    callStateCallback?.let { telephonyManager?.unregisterTelephonyCallback(it as TelephonyCallback) }
                } else {
                    phoneStateListener?.let { telephonyManager?.listen(it, PhoneStateListener.LISTEN_NONE) }
                }
            }
        }
        appScopeJob.cancel()
        super.onDestroy()
    }

    /** Arayan bilgisi veri sınıfı. */
    data class IncomingCall(
        val number: String,
        val contactName: String,
        val isAnswered: Boolean = false
    )

    companion object {
        /** Uygulama içinde CallManager'ı başlatmak için. */
        fun start(context: Context) {
            val intent = Intent(context, CallManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}