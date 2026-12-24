package com.rmedia.dashboard.system

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rmedia.dashboard.notifications.RMediaNotificationService

/** İzin durumları ve ilgili sistem ekranlarını açma yardımcıları. */
object PermissionUtils {

    /** Android 13+ için READ_MEDIA_AUDIO, altı için READ_EXTERNAL_STORAGE. */
    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /** Android 13+ için READ_MEDIA_VIDEO, altı için READ_EXTERNAL_STORAGE. */
    val videoPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /** Müzik + video taraması için birlikte istenecek izinler. */
    val mediaPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    const val microphonePermission: String = Manifest.permission.RECORD_AUDIO
    const val contactsPermission: String = Manifest.permission.READ_CONTACTS
    const val phonePermission: String = Manifest.permission.CALL_PHONE
    const val fineLocationPermission: String = Manifest.permission.ACCESS_FINE_LOCATION
    const val coarseLocationPermission: String = Manifest.permission.ACCESS_COARSE_LOCATION
    const val notificationPermission: String = Manifest.permission.POST_NOTIFICATIONS

    val locationPermissions: Array<String>
        get() = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasAudioPermission(context: Context): Boolean = hasPermission(context, audioPermission)

    fun hasVideoPermission(context: Context): Boolean = hasPermission(context, videoPermission)

    fun hasMediaPermission(context: Context): Boolean = hasAudioPermission(context) && hasVideoPermission(context)

    fun hasMicrophonePermission(context: Context): Boolean = hasPermission(context, microphonePermission)

    fun hasContactsPermission(context: Context): Boolean = hasPermission(context, contactsPermission)

    fun hasPhonePermission(context: Context): Boolean = hasPermission(context, phonePermission)

    fun hasLocationPermission(context: Context): Boolean =
        hasPermission(context, fineLocationPermission) || hasPermission(context, coarseLocationPermission)

    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** API 30+ doğrudan R-Media bildirim erişimi ekranını açar; altındaki sürümlerde genel listeyi açar. */
    fun notificationAccessIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, RMediaNotificationService::class.java).flattenToString()
                )
            }
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
    }

    fun openNotificationAccess(context: Context) {
        val detail = notificationAccessIntent(context)
        if (runCatching { context.startActivity(detail) }.isSuccess) return
        runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
    }

    fun openAppDetailsSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * Android'in Geliştirici Seçenekleri ekranını tek dokunuşla açar.
     * Kullanıcı burada "Serbest Biçimli Pencereler" / "Yeniden Boyutlandırmaya Zorla"
     * (Force resize / force activities to be resizable) seçeneklerini açabilir.
     */
    fun developerOptionsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun openDeveloperOptions(context: Context) {
        if (runCatching { context.startActivity(developerOptionsIntent()) }.isSuccess) return
        val fallback = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(fallback) }.isSuccess) return
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openTtsSettings(context: Context) {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) return
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Wi-Fi ayarlarını açar. Sistem ayarları sayfasına düşer. */
    fun openWifiSettings(context: Context) {
        val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }.getOrElse {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Ekran yayınlama / Cast ayarlarını açar. Sistem Cast ayarları sayfasına düşer. */
    fun openCastSettings(context: Context) {
        val intent = Intent("android.settings.CAST_SETTINGS").apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }.getOrElse {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
