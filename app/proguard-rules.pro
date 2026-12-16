# R-Media R8 / ProGuard kuralları

# Media3 / ExoPlayer (kütüphane kendi tüketici kurallarını da taşır)
-dontwarn androidx.media3.**
-keep class androidx.media3.common.util.** { *; }

# NotificationListenerService sistem tarafından manifest üzerinden bağlanır
-keep class com.rmedia.dashboard.notifications.RMediaNotificationService { *; }

# Kotlin coroutines / Flow gereksinimleri
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# TTS ve Recognizer intentleri için ekstra güvenlik
-keep class com.rmedia.dashboard.speech.** { *; }

# Gson (JSON serileştirme/seri kaldırma) - RadioBrowser API veri modelleri için tam koruma
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keep class com.rmedia.dashboard.media.RadioBrowserStation { *; }
-keep class com.rmedia.dashboard.media.RadioStation { *; }
-keep class com.rmedia.dashboard.media.** { *; }

# OkHttp
-dontwarn okhttp3.**
-keep class okhttp3.** { *; }

# Okio
-dontwarn okio.**
-keep class okio.** { *; }
