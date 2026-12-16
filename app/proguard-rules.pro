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
