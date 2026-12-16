package com.rmedia.dashboard.notifications

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class MessageKind { WHATSAPP, TELEGRAM, SMS, OTHER }

data class MessageItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val read: Boolean = false,
    val demo: Boolean = false
) {
    val kind: MessageKind get() = MessageChannels.kind(packageName)
}

object MessageChannels {

    val whatsAppPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b"
    )

    val telegramPackages = setOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.telegram.messenger.beta",
        "org.telegram.plus",
        "org.thunderdog.challegram",
        "tw.nekomimi.nekogram",
        "org.telegram.BifToGram",
        "org.telegram.messenger.birdgram"
    )

    val smsPackages = setOf(
        "sms",
        "com.google.android.apps.messaging",
        "com.android.messaging",
        "com.android.mms",
        "com.samsung.android.messaging",
        "com.samsung.android.messaging.bixby",
        "com.sonyericsson.conversations",
        "com.textra",
        "com.motorola.messaging",
        "com.oneplus.messaging",
        "com.coloros.mms",
        "com.oppo.mms",
        "com.miui.smsextra",
        "com.miui.smsextra.overlay",
        "com.huawei.message",
        "com.hihonor.message",
        "com.android.contacts",
        "com.asus.message",
        "com.lge.message",
        "com.zoho.mail",
        "com.microsoft.office.outlook"
    )

    fun isWhatsApp(pkg: String): Boolean = pkg in whatsAppPackages

    fun isTelegram(pkg: String): Boolean = pkg in telegramPackages || pkg.startsWith("org.telegram.")

    fun isSms(pkg: String): Boolean =
        pkg in smsPackages || pkg.contains("mms", ignoreCase = true) || pkg.contains("messaging", ignoreCase = true)

    fun kind(pkg: String): MessageKind = when {
        isWhatsApp(pkg) -> MessageKind.WHATSAPP
        isTelegram(pkg) -> MessageKind.TELEGRAM
        isSms(pkg) -> MessageKind.SMS
        else -> MessageKind.OTHER
    }

    /** Bilinen mesajlaşma paketleri + sistemin MESSAGE kategorisiyle işaretlediği bildirimler. */
    fun isMessagingPackage(pkg: String): Boolean =
        isWhatsApp(pkg) || isTelegram(pkg) || isSms(pkg)
}

/**
 * Yakalanan mesaj bildirimlerinin kalıcı deposu.
 * NotificationListenerService (aynı süreç) yeni mesaj ekler, arayüz StateFlow ile anında güncellenir.
 */
class MessageStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("rmedia_messages", Context.MODE_PRIVATE)
    private val lock = Any()

    private val _messages = MutableStateFlow<List<MessageItem>>(emptyList())
    val messages: StateFlow<List<MessageItem>> = _messages.asStateFlow()

    init {
        load()
    }

    private fun load() {
        val raw = prefs.getString(KEY_MESSAGES, null)
        if (raw == null) {
            _messages.value = emptyList()
            return
        }
        val parsed = runCatching {
            val array = JSONArray(raw)
            val list = ArrayList<MessageItem>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list += MessageItem(
                    id = obj.optString("id"),
                    packageName = obj.optString("packageName"),
                    appLabel = obj.optString("appLabel"),
                    sender = obj.optString("sender"),
                    text = obj.optString("text"),
                    timestamp = obj.optLong("timestamp", 0L),
                    read = obj.optBoolean("read", false),
                    demo = obj.optBoolean("demo", false)
                )
            }
            list
        }.getOrElse { emptyList() }
        _messages.value = parsed.sortedByDescending { it.timestamp }
    }

    /**
     * Yeni bildirim mesajı ekler. Aynı kimlikle ikinci kez eklenmez.
     * @return mesaj gerçekten eklendiyse true
     */
    fun addIncoming(
        packageName: String,
        appLabel: String,
        sender: String,
        text: String,
        timestamp: Long,
        id: String
    ): Boolean = synchronized(lock) {
        val current = _messages.value
        if (current.any { it.id == id }) return false

        val item = MessageItem(
            id = id,
            packageName = packageName,
            appLabel = appLabel,
            sender = sender.trim().ifBlank { appLabel },
            text = text.trim(),
            timestamp = timestamp,
            read = false,
            demo = false
        )
        val updated = (listOf(item) + current)
            .sortedByDescending { it.timestamp }
            .take(MAX_MESSAGES)
        _messages.value = updated
        persist(updated)
        true
    }

    fun markAllRead() = updateAll { it.copy(read = true) }

    fun markRead(id: String) = updateAll { if (it.id == id) it.copy(read = true) else it }

    fun markReadWhere(predicate: (MessageItem) -> Boolean) =
        updateAll { if (predicate(it)) it.copy(read = true) else it }

    fun clearAll() = synchronized(lock) {
        _messages.value = emptyList()
        persist(emptyList())
    }

    fun remove(id: String) = updateAll { if (it.id == id) it else it }

    private fun updateAll(transform: (MessageItem) -> MessageItem) = synchronized(lock) {
        val updated = _messages.value.map(transform)
        _messages.value = updated
        persist(updated)
    }

    private fun persist(items: List<MessageItem>) {
        val array = JSONArray()
        items.forEach { m ->
            array.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("packageName", m.packageName)
                    put("appLabel", m.appLabel)
                    put("sender", m.sender)
                    put("text", m.text)
                    put("timestamp", m.timestamp)
                    put("read", m.read)
                    put("demo", m.demo)
                }
            )
        }
        prefs.edit().putString(KEY_MESSAGES, array.toString()).apply()
    }

    private companion object {
        const val KEY_MESSAGES = "captured_messages_v1"
        const val MAX_MESSAGES = 120
    }
}
