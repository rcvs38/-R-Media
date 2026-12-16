package com.rmedia.dashboard

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.rmedia.dashboard.contacts.ContactResolver
import com.rmedia.dashboard.data.AppPreferences
import com.rmedia.dashboard.data.InstalledAppsRepository
import com.rmedia.dashboard.media.MusicRepository
import com.rmedia.dashboard.media.PlayerManager
import com.rmedia.dashboard.media.RMediaPlaybackService
import com.rmedia.dashboard.media.RadioManager
import com.rmedia.dashboard.media.VideoManager
import com.rmedia.dashboard.notifications.MessageStore
import com.rmedia.dashboard.speech.SpeechManager
import com.rmedia.dashboard.system.CallManager
import com.rmedia.dashboard.system.SpeedTracker
import com.rmedia.dashboard.ui.RMediaViewModel
import java.io.File
import java.lang.ref.WeakReference

/** Uygulama ömrü boyunca yaşayan tekil servisler. */
class RMediaApp : Application() {

    lateinit var prefs: AppPreferences
        private set
    lateinit var speech: SpeechManager
        private set
    lateinit var messages: MessageStore
        private set
    lateinit var musicRepository: MusicRepository
        private set
    lateinit var installedAppsRepository: InstalledAppsRepository
        private set
    lateinit var player: PlayerManager
        private set
    lateinit var video: VideoManager
        private set
    lateinit var radio: RadioManager
        private set
    lateinit var contacts: ContactResolver
        private set
    lateinit var speedTracker: SpeedTracker
        private set

    /** CallManager'ın erişebilmesi için ViewModel zayıf referansı. */
    var viewModelRef: WeakReference<RMediaViewModel>? = null
        internal set

    override fun onCreate() {
        super.onCreate()

        // En başta global çökme yakalayıcıyı kur: beklenmedik tek hatalar uygulamayı öldürmesin.
        installCrashGuard()

        prefs = AppPreferences(this)
        speech = SpeechManager(this, prefs)
        messages = MessageStore(this)
        musicRepository = MusicRepository(this)
        installedAppsRepository = InstalledAppsRepository(this)
        player = PlayerManager(this)
        video = VideoManager(this)
        radio = RadioManager(this)
        contacts = ContactResolver(this)
        speedTracker = SpeedTracker(this)

        // Aynı anda yalnızca biri çalsın: radyo başlarsa müzik duraklar, müzik başlarsa radyo duraklar.
        // Müzik başladığında foreground MediaSessionService devreye girer; direksiyon tuşları çalışır.
        player.onPlaybackStarted = {
            runCatching { radio.pause() }
                .onFailure { Log.w(TAG, "Radyo duraklatılamadı", it) }
            val serviceStarted = runCatching { RMediaPlaybackService.start(this) }
                .onFailure { Log.e(TAG, "Oynatma servisi başlatılamadı", it) }
                .getOrDefault(false)
            if (!serviceStarted) {
                player.notifyWarning(
                    "Arka planda oynatma servisi başlatılamadı. Müzik yalnızca uygulama açıkken çalar."
                )
            }
        }
        radio.onPlaybackStarted = {
            runCatching { player.pause() }
                .onFailure { Log.w(TAG, "Müzik duraklatılamadı", it) }
        }

        // GPS hız göstergesi ayarlarda açıksa uygulama açılışında izlemeye başla.
        if (prefs.gpsSpeedEnabled) {
            runCatching { speedTracker.start() }
        }

        // Gelen arama yönetimi servisini başlat (foreground, phoneCall türünde).
        // READ_PHONE_STATE izni henüz verilmediyse bile servis güvenle başlar (try-catch içinde).
        runCatching { CallManager.start(this) }

        // Otomatik ekran parlaklığı ayarı aktifse uygula.
        if (prefs.autoBrightnessEnabled) {
            applyAutoBrightness()
        }
    }

    // ------------------------------------------------------------ Global çökme kalkanı

    /**
     * Yakalanmayan tüm hataları loglar.
     *
     * - Arka plan iş parçacıklarındaki hatalar süreci öldürmez; uygulama çalışmaya devam eder.
     * - Ana iş parçacığındaki hatalar (ör. Compose / sistem geri çağrısı) sistemin
     *   "R-Media geschlossen" çökme penceresini göstermesine izin vermeden uygulamayı
     *   kısa süre içinde otomatik olarak yeniden başlatır.
     * - Aynı hata kısa sürede 3 kez tekrarlanırsa (kalıcı başlangıç hatası) sonsuz yeniden
     *   başlatma döngüsüne girmemek için sistemin varsayılan davranışına bırakılır.
     */
    private fun installCrashGuard() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                Log.e(
                    CRASH_TAG,
                    "Yakalanmayan hata (${thread.name}): ${throwable.javaClass.name}: ${throwable.message}",
                    throwable
                )
                appendCrashLog(thread, throwable)
            }

            val isMainThread = runCatching { thread === Looper.getMainLooper().thread }.getOrDefault(false)
            if (!isMainThread) {
                // Arka plan iş parçacığı: süreci öldürme, sadece logla ve devam et.
                return@setDefaultUncaughtExceptionHandler
            }

            val shouldRestart = runCatching { reserveRestartSlot() }.getOrDefault(false)
            if (shouldRestart) {
                runCatching {
                    Log.w(CRASH_TAG, "Uygulama çökme penceresi gösterilmeden yeniden başlatılıyor.")
                    scheduleRestart()
                }
                // Mevcut süreç sağlıksız (ana döngü ölmüş); alarmla temiz bir süreç başlatılır.
                runCatching { Process.killProcess(Process.myPid()) }
                return@setDefaultUncaughtExceptionHandler
            }

            // Kalıcı hata döngüsü: sistemin varsayılan davranışına bırak.
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
            }
        }
    }

    /** Çökme bilgisini uygulama özel klasörüne yazar (kullanıcı verisi dışında, teşhis için). */
    private fun appendCrashLog(thread: Thread, throwable: Throwable) {
        val file = File(filesDir, CRASH_LOG_FILE)
        val text = buildString {
            appendLine("==== ${System.currentTimeMillis()} (${thread.name}) ====")
            appendLine(throwable.javaClass.name + ": " + throwable.message)
            appendLine(throwable.stackTraceToString())
        }
        file.appendText(text)
        // Log dosyası sınırsız büyümesin.
        if (file.length() > CRASH_LOG_MAX_BYTES) {
            val tail = file.readText().takeLast((CRASH_LOG_MAX_BYTES / 2).toInt())
            file.writeText(tail)
        }
    }

    /**
     * 2 dakika içinde en fazla 3 otomatik yeniden başlatmaya izin verir.
     * Daha fazlası kalıcı bir hata olduğunu gösterir; sonsuz döngüyü engeller.
     */
    private fun reserveRestartSlot(): Boolean {
        val prefs = getSharedPreferences(CRASH_GUARD_PREFS, Context.MODE_PRIVATE)
        val now = SystemClock.elapsedRealtime()
        val recent = prefs.getString(KEY_RESTART_TIMES, "")
            .orEmpty()
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { now - it in 0..RESTART_WINDOW_MS }
            .toMutableList()
        if (recent.size >= MAX_RESTARTS_IN_WINDOW) {
            prefs.edit().putString(KEY_RESTART_TIMES, recent.joinToString(",")).apply()
            return false
        }
        recent += now
        prefs.edit().putString(KEY_RESTART_TIMES, recent.joinToString(",")).apply()
        return true
    }

    /**
     * Uygulamayı temiz bir süreçte yeniden açmayı planlar.
     * AlarmManager üzerinden PendingIntent kullanmak, Android 10+ arka plan
     * etkinlik başlatma kısıtlarını da güvenle aşar.
     */
    private fun scheduleRestart() {
        val restartIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            RESTART_REQUEST_CODE,
            restartIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = getSystemService(AlarmManager::class.java)
        if (alarmManager != null) {
            val triggerAt = SystemClock.elapsedRealtime() + RESTART_DELAY_MS
            runCatching { alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent) }
                .onFailure { error ->
                    Log.w(CRASH_TAG, "Alarm ile yeniden başlatma planlanamadı", error)
                }
        } else {
            runCatching { startActivity(restartIntent) }
        }
    }

    override fun onTerminate() {
        // Yalnızca test/emülatör süreç sonlanmalarında çağrılır; kaynakları düzgün bırakır.
        runCatching { speedTracker.stop() }
        runCatching { player.release() }
        runCatching { video.release() }
        runCatching { radio.release() }
        runCatching { speech.shutdown() }
        super.onTerminate()
    }

    /** Gece sürüşü için otomatik ekran parlaklığı kontrolü. */
    fun applyAutoBrightness() {
        val contentResolver = contentResolver
        val currentMode = android.provider.Settings.System.getInt(
            contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
            android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        )
        if (currentMode != android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
            runCatching {
                android.provider.Settings.System.putInt(
                    contentResolver,
                    android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                    android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                )
            }
        }
    }

    /** Otonom parlaklığı kapat (manuel mod). */
    fun disableAutoBrightness() {
        runCatching {
            android.provider.Settings.System.putInt(
                contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
        }
    }

    private companion object {
        const val TAG = "RMediaApp"
        const val CRASH_TAG = "RMediaCrash"
        const val CRASH_LOG_FILE = "rmedia_crash_log.txt"
        const val CRASH_LOG_MAX_BYTES = 64 * 1024L
        const val CRASH_GUARD_PREFS = "rmedia_crash_guard"
        const val KEY_RESTART_TIMES = "restart_times_ms"
        const val MAX_RESTARTS_IN_WINDOW = 3
        const val RESTART_WINDOW_MS = 120_000L
        const val RESTART_DELAY_MS = 800L
        const val RESTART_REQUEST_CODE = 4242
    }
}
