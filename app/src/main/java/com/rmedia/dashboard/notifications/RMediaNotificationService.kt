package com.rmedia.dashboard.notifications

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.rmedia.dashboard.RMediaApp

/**
 * WhatsApp, Telegram ve SMS bildirimlerini dinler.
 * Yeni mesaj geldiğinde MessageStore'a yazar ve ayar açıksa Türkçe (tr-TR) olarak otomatik okur.
 *
 * Sistem bu servisi yalnızca kullanıcı "Bildirim Erişimi" iznini verdikten sonra bağlar.
 */
class RMediaNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val app = application as? RMediaApp ?: return
        runCatching { handleNotification(sbn, app) }
            .onFailure { Log.w(TAG, "Bildirim işlenemedi: ${it.message}") }
    }

    private fun handleNotification(sbn: StatusBarNotification, app: RMediaApp) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        if (sbn.isOngoing) return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras ?: return
        val isKnownChannel = MessageChannels.isMessagingPackage(pkg)
        val isMessageCategory = notification.category == Notification.CATEGORY_MESSAGE
        if (!isKnownChannel && !isMessageCategory) return

        val extracted = extractContent(pkg, extras) ?: return
        val (senderRaw, text) = extracted
        if (text.isBlank()) return

        val appLabel = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: channelLabel(pkg)

        // Gönderen bir telefon numarasıysa rehberdeki gerçek isimle eşleştir.
        val resolvedSender = runCatching { app.contacts.resolveNameByNumber(senderRaw) }.getOrNull()
        val sender = resolvedSender?.takeIf { it.isNotBlank() }
            ?: senderRaw.trim().ifBlank { appLabel }

        // Aynı bildirim yeniden yayınlandığında (ör. ilerleme güncellemesi) mükerrer okumayı önle.
        val eventTime = if (notification.`when` > 0L) notification.`when` else sbn.postTime
        val stableKey = sbn.key ?: "$pkg|$sender|$eventTime"
        val id = "$stableKey|$eventTime|${text.hashCode()}"

        val timestamp = eventTime.takeIf { it in (System.currentTimeMillis() - 7 * 24 * 3600_000L)..(System.currentTimeMillis() + 60_000L) }
            ?: System.currentTimeMillis()

        val added = app.messages.addIncoming(
            packageName = pkg,
            appLabel = appLabel,
            sender = sender,
            text = text,
            timestamp = timestamp,
            id = id
        )

        if (added && app.prefs.autoRead) {
            // Akıcı ve anlaşılır Türkçe okuma:
            // "WhatsApp mesajı geldi. Anne: Akşam yemeğe geliyor musun?"
            val intro = when (MessageChannels.kind(pkg)) {
                MessageKind.WHATSAPP -> "WhatsApp mesajı geldi."
                MessageKind.TELEGRAM -> "Telegram mesajı geldi."
                MessageKind.SMS -> "Yeni mesaj geldi."
                MessageKind.OTHER -> "Yeni bildirim geldi."
            }
            app.speech.speak("$intro $sender: $text", flush = true)
        }
    }

    /** Bildirim başlığı ve gövdesini çıkarır. MessagingStyle ve BigText desteğiyle. */
    private fun extractContent(pkg: String, extras: Bundle): Pair<String, String>? {
        var title = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

        var text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?.takeIf { it.isNotBlank() }

        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (text.isNullOrBlank() && !lines.isNullOrEmpty()) {
            text = lines.lastOrNull { it.isNotBlank() }?.toString()
        }

        // MessagingStyle: birden fazla mesajın en yenisi ve göndericisi
        val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (rawMessages != null && rawMessages.isNotEmpty()) {
            val last = rawMessages.lastOrNull() as? Bundle
            if (last != null) {
                val msgText = last.getCharSequence("text")?.toString()
                val msgSender = last.getCharSequence("sender")?.toString()
                if (!msgText.isNullOrBlank() && (text.isNullOrBlank() || msgText.length >= (text?.length ?: 0))) {
                    text = msgText
                }
                if (!msgSender.isNullOrBlank() && (title.isNullOrBlank() || title == msgText)) {
                    title = msgSender
                }
            }
        }

        if (title.isNullOrBlank()) title = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        if (text.isNullOrBlank()) return null

        // WhatsApp grup bildirimlerinde başlık "Grup: Gönderen" olabilir; olduğu gibi korunur.
        if (title.isNullOrBlank() || title == text) {
            title = if (MessageChannels.isWhatsApp(pkg)) {
                "WhatsApp"
            } else if (MessageChannels.isTelegram(pkg)) {
                "Telegram"
            } else {
                "Mesaj"
            }
        }

        return title.toString().trim() to text.toString().trim()
    }

    private fun channelLabel(pkg: String): String = when (MessageChannels.kind(pkg)) {
        MessageKind.WHATSAPP -> "WhatsApp"
        MessageKind.TELEGRAM -> "Telegram"
        MessageKind.SMS -> "Mesajlar"
        MessageKind.OTHER -> "Mesaj"
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Bildirim erişimi bağlandı")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.i(TAG, "Bildirim erişimi kesildi")
    }

    private companion object {
        const val TAG = "RMediaNotification"
    }
}
