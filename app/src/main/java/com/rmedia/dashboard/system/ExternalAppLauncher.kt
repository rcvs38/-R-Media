package com.rmedia.dashboard.system

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.telecom.TelecomManager
import com.rmedia.dashboard.data.MapProvider

/**
 * Harici uygulamaları (kurulu uygulamalar, Google Maps, Waze, rehber aramaları) sağ panelin
 * ekran sınırları içinde açar.
 *
 * Android'in gerçek çoklu pencere / serbest biçim API'leri kullanılır:
 *  - Sağ panelin penceredeki piksel sınırları `ActivityOptions.setLaunchBounds(Rect)` ile verilir.
 *  - Intent'e `FLAG_ACTIVITY_NEW_TASK` ve `FLAG_ACTIVITY_LAUNCH_ADJACENT` eklenir; böylece hedef
 *    uygulama yeni bir görevde, sağ panel dikdörtgenine yerleşmiş olarak açılır.
 *  - Cihaz/ROM serbest pencereyi desteklemiyorsa (veya bounds reddedilirse) normal
 *    `startActivity` çağrısına güvenli biçimde düşülür.
 */
object ExternalAppLauncher {

    fun isPackageInstalled(context: Context, packageName: String): Boolean =
        runCatching { context.packageManager.getLaunchIntentForPackage(packageName) != null }.getOrDefault(false)

    /** Kurulu bir uygulamayı sağ panel sınırlarında açar. */
    fun launchPackage(context: Context, packageName: String, bounds: Rect?): Boolean {
        val intent = runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        return launchIntentInBounds(context, intent, bounds)
    }

    /** Varsayılan çevirici (TelecomManager.getDefaultDialerPackage) uygulamasını sağ panelde açar. */
    fun launchDefaultDialer(context: Context, bounds: Rect?): Boolean {
        val telecomManager = context.getSystemService(TelecomManager::class.java)
        val defaultDialerPackage = telecomManager?.defaultDialerPackage
            ?: return false
        return launchPackage(context, defaultDialerPackage, bounds)
    }

    fun launchIntentInBounds(
        context: Context,
        intent: Intent,
        bounds: Rect?,
        adjacent: Boolean = true
    ): Boolean {
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            // 1) Serbest biçimli pencere: hesaplanan piksel Rect + NEW_TASK / LAUNCH_ADJACENT.
            val boundedIntent = Intent(intent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (adjacent) addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
            }
            val launched = runCatching {
                val options = ActivityOptions.makeBasic()
                    .setLaunchBounds(Rect(bounds))
                    .toBundle()
                context.startActivity(boundedIntent, options)
                true
            }.getOrDefault(false)
            if (launched) return true

            // 2) LAUNCH_ADJACENT bayrağı olmadan bounds denemesi.
            val boundsOnlyIntent = Intent(intent).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            val boundsOnly = runCatching {
                val options = ActivityOptions.makeBasic()
                    .setLaunchBounds(Rect(bounds))
                    .toBundle()
                context.startActivity(boundsOnlyIntent, options)
                true
            }.getOrDefault(false)
            if (boundsOnly) return true
        }

        // 3) Son çare: normal tam ekran başlatma.
        val safeIntent = Intent(intent)
        if (context !is Activity) {
            safeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(safeIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Google Maps veya Waze'i navigasyon hedefiyle sağ pencere sınırlarında açar.
     * İlgili uygulama yüklü değilse false döner.
     */
    fun launchExternalNavigation(
        context: Context,
        provider: MapProvider,
        destination: String,
        bounds: Rect?
    ): Boolean {
        val encoded = Uri.encode(destination)
        return when (provider) {
            MapProvider.GOOGLE_MAPS -> {
                val pkg = "com.google.android.apps.maps"
                if (!isPackageInstalled(context, pkg)) return false
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                    setPackage(pkg)
                }
                launchIntentInBounds(context, intent, bounds)
            }

            MapProvider.WAZE -> {
                val pkg = "com.waze"
                if (!isPackageInstalled(context, pkg)) return false
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("waze://?q=$encoded&navigate=yes")).apply {
                    setPackage(pkg)
                }
                launchIntentInBounds(context, intent, bounds)
            }
        }
    }

    /** Sağ paneldeki dahili tuş takımından sistem telefon arayüzünü açar. */
    fun openDialer(context: Context, number: String, bounds: Rect? = null): Boolean {
        val intent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        return launchIntentInBounds(context, intent, bounds)
    }
}
