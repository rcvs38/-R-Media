package com.rmedia.dashboard.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.rmedia.dashboard.MainActivity
import com.rmedia.dashboard.RMediaApp

/**
 * Foreground MediaSessionService: müzik ve Türkçe mesaj okuma arka planda Android tarafından
 * sonlandırılmaz. MediaSession sayesinde direksiyon / Bluetooth kulaklık oynat-duraklat-ileri-geri
 * tuşları ExoPlayer'a iletilir; sistem medya bildirimi otomatik gösterilir.
 *
 * ÇÖKME KORUMASI (Android 12–17 / targetSdk 34):
 * `Context.startForegroundService()` çağrısından sonra sistem, servisin kısa süre içinde
 * `startForeground()` çağırmasını zorunlu tutar. Media3 (`MediaSessionService`) bu çağrıyı
 * YALNIZCA oynatma gerçekten başladığında (oynatıcı "playing" durumuna geçince) yapar.
 * Dosya URI izni kaybolduğunda, dosya bozuk olduğunda veya oynatıcı hata verdiğinde oynatma hiç
 * başlamaz; Media3 `startForeground()` çağırmaz ve sistem 5 saniye sonra uygulamayı
 * `RemoteServiceException$ForegroundServiceDidNotStartInTimeException` ile öldürür.
 *
 * Bu yüzden servis `onCreate()` ve her `onStartCommand()` çağrısında kendisi güvenli bir
 * "ön plan" bildirimiyle `startForeground()` çağırır. Oynatma başlayınca Media3 kendi medya
 * bildirimiyle bu bildirimi değiştirir; oynatma hiç başlamazsa servis kısa süre sonra kendini
 * kapatır. Böylece foreground sözleşmesi her koşulda zamanında yerine getirilir.
 */
@OptIn(UnstableApi::class)
class RMediaPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Oynatma başlamadıysa ön plan bildirimini kaldırıp servisi kapatır. */
    private val idleCheck = Runnable { stopIfNotPlaying() }

    override fun onCreate() {
        super.onCreate()

        // 1) Foreground sözleşmesi: her durumda ilk iş olarak startForeground() çağır.
        promoteToForeground()

        // 2) MediaSession oluşturulamazsa (oynatıcı yok / serbest bırakılmış) çökmeden kapan.
        val app = application as? RMediaApp
        if (app == null) {
            stopSelfSafely()
            return
        }
        val session = runCatching {
            val sessionActivity = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            MediaSession.Builder(this, app.player.exoPlayer)
                .setId("rmedia-playback")
                .setSessionActivity(sessionActivity)
                .build()
        }.onFailure { error ->
            Log.e(TAG, "MediaSession oluşturulamadı", error)
        }.getOrNull()

        if (session == null) {
            stopSelfSafely()
            return
        }
        mediaSession = session

        // Oynatma gerçekten başlamazsa (hata / izin kaybı / bozuk dosya) servis sonsuza kadar
        // ön planda kalmasın; bildirimi kaldırıp kendini kapat.
        mainHandler.postDelayed(idleCheck, IDLE_CHECK_DELAY_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService() her çağrıldığında sistem yeni bir süre sayar; her seferinde
        // startForeground() çağırmak zorunludur (servis zaten ön planda olsa bile).
        promoteToForeground()
        return runCatching { super.onStartCommand(intent, flags, startId) }
            .getOrElse { error ->
                Log.e(TAG, "onStartCommand işlenemedi", error)
                START_STICKY
            }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        runCatching {
            val player = mediaSession?.player
            if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
                stopSelfSafely()
            }
        }.onFailure {
            Log.w(TAG, "onTaskRemoved hatası", it)
            stopSelfSafely()
        }
    }

    override fun onDestroy() {
        runCatching { mainHandler.removeCallbacksAndMessages(null) }
        runCatching { mediaSession?.release() }
        mediaSession = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    /**
     * Servisi güvenli, düşük öncelikli bir bildirimle ön plana alır.
     * Sistem izin vermezse (ör. arka planda başlatma kısıtı) yalnızca loglanır; asla çökmez.
     */
    private fun promoteToForeground() {
        runCatching {
            val notification = buildPlaceholderNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    FOREGROUND_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(FOREGROUND_NOTIFICATION_ID, notification)
            }
        }.onFailure { error ->
            Log.e(TAG, "startForeground başarısız oldu", error)
        }
    }

    private fun buildPlaceholderNotification(): Notification {
        ensureNotificationChannel()
        val contentIntent = PendingIntent.getActivity(
            this,
            41,
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NEW_TASK
                )
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("R-Media")
            .setContentText("Müzik oynatma servisi hazır")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Müzik Oynatma",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "R-Media müzik oynatma servisi"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        runCatching { manager.createNotificationChannel(channel) }
    }

    private fun stopIfNotPlaying() {
        runCatching {
            val player = mediaSession?.player
            // Yalnızca oynatma hiç başlamadıysa / hata veya bitişle durduysa servisi kapat.
            // Kullanıcı normal şekilde duraklattıysa (STATE_READY) medya oturumu korunur.
            val neverStartedOrEnded = player == null ||
                player.mediaItemCount == 0 ||
                player.playbackState == Player.STATE_IDLE ||
                player.playbackState == Player.STATE_ENDED
            if (neverStartedOrEnded) {
                Log.i(TAG, "Oynatma başlamadı; oynatma servisi kapatılıyor.")
                stopSelfSafely()
            }
        }.onFailure {
            Log.w(TAG, "Boşta kalma kontrolü hatası", it)
            stopSelfSafely()
        }
    }

    private fun stopSelfSafely() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    companion object {
        private const val TAG = "RMediaPlaybackSvc"
        private const val CHANNEL_ID = "rmedia_playback_service"
        private const val FOREGROUND_NOTIFICATION_ID = 21002
        private const val IDLE_CHECK_DELAY_MS = 15_000L

        /**
         * Müzik/video başladığında servisi ön plana çıkarır.
         *
         * Android 12+ (API 31+) arka planda `startForegroundService()` çağrısı
         * `ForegroundServiceStartNotAllowedException` fırlatabilir; bu durumda düz `startService()`
         * denenir. Her iki yol da güvenlidir; başarısız olursa çökme yerine `false` döner.
         */
        fun start(context: Context): Boolean {
            val appContext = context.applicationContext
            val intent = Intent(appContext, RMediaPlaybackService::class.java)
            val foregroundStarted = runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }.onFailure { error ->
                Log.w(TAG, "Ön plan servisi başlatılamadı, startService deneniyor: ${error.message}")
            }.isSuccess
            if (foregroundStarted) return true
            return runCatching { appContext.startService(intent) != null }
                .onFailure { error ->
                    Log.e(TAG, "Oynatma servisi başlatılamadı", error)
                }
                .getOrDefault(false)
        }
    }
}
