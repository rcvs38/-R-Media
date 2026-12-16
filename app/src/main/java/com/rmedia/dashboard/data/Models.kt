package com.rmedia.dashboard.data

import com.rmedia.dashboard.media.VideoTrack

/** R-Media'nın sabit (gömülü) altı uygulaması. Kart sırası bu enum sırasıyla eşleşir. */
enum class BuiltInApp(
    val slotId: String,
    val title: String,
    val startArgb: Long,
    val endArgb: Long
) {
    MUSIC("builtin:music", "Müzik", 0xFFD81B60, 0xFF880E4F),
    MAPS("builtin:maps", "Maps", 0xFF0288D1, 0xFF00ACC1),
    PHONE("builtin:phone", "Telefon", 0xFF2E7D32, 0xFF43A047),
    MESSAGES("builtin:messages", "Mesajlar", 0xFF5E35B1, 0xFF8E24AA),
    RADIO("builtin:radio", "Radyo", 0xFFE64A19, 0xFFD84315),
    WHATSAPP("builtin:whatsapp", "WhatsApp", 0xFF1B5E20, 0xFF2E7D32);

    companion object {
        fun fromSlotId(id: String): BuiltInApp? = entries.firstOrNull { it.slotId == id }
    }
}

data class AppSlot(
    val id: String,
    val title: String,
    val builtin: BuiltInApp? = null,
    val packageName: String? = null,
    val startArgb: Long = 0xFF5C6BC0,
    val endArgb: Long = 0xFF283593
) {
    val isExternal: Boolean get() = builtin == null && !packageName.isNullOrBlank()
}

fun BuiltInApp.toSlot(): AppSlot = AppSlot(
    id = slotId,
    title = title,
    builtin = this,
    packageName = null,
    startArgb = startArgb,
    endArgb = endArgb
)

fun externalSlot(packageName: String, label: String): AppSlot {
    val (start, end) = externalGradientFor(packageName)
    return AppSlot(
        id = "pkg:$packageName",
        title = label,
        builtin = null,
        packageName = packageName,
        startArgb = start,
        endArgb = end
    )
}

private val externalGradients = listOf(
    0xFFD81B60L to 0xFF880E4FL,
    0xFF0288D1L to 0xFF00ACC1L,
    0xFF5E35B1L to 0xFF8E24AAL,
    0xFFE64A19L to 0xFFD84315L,
    0xFF2E7D32L to 0xFF43A047L,
    0xFF00897BL to 0xFF00695CL,
    0xFF3949ABL to 0xFF1A237EL,
    0xFFC2185BL to 0xFF6A1B9AL,
    0xFF0097A7L to 0xFF006064L,
    0xFFF4511EL to 0xFFBF360CL,
    0xFF6A1B9AL to 0xFF4527A0L,
    0xFF00838FL to 0xFF004D40L
)

fun externalGradientFor(packageName: String): Pair<Long, Long> {
    val index = (packageName.hashCode() and 0x7fffffff) % externalGradients.size
    return externalGradients[index]
}

data class InstalledApp(
    val packageName: String,
    val label: String
)

/** Sağ panelde gösterilebilecek içerikler. */
sealed interface RightContent {
    data object Home : RightContent
    data class App(val app: BuiltInApp) : RightContent
    data class External(val packageName: String, val label: String) : RightContent
    data class Video(val video: VideoTrack) : RightContent
    data class AppPicker(val slotIndex: Int, val slotTitle: String = "") : RightContent
    data object Settings : RightContent
    data object Notifications : RightContent
    data object AllApps : RightContent
    data object Parking : RightContent

    /** Sağ üstteki başlık. */
    val title: String
        get() = when (this) {
            Home -> ""
            is App -> app.title
            is External -> label
            is Video -> "Video · ${video.title}"
            is AppPicker -> "Uygulama Seç / Değiştir"
            Settings -> "Ayarlar"
            Notifications -> "Bildirimler"
            AllApps -> "Tüm Uygulamalar"
            Parking -> "Park Yeri"
        }
}

enum class VoiceMode { ASSISTANT, DESTINATION }

enum class MapProvider { GOOGLE_MAPS, WAZE }

/** "Hey Google" butonunun varsayılan olarak hangi asistanı açacağı. */
enum class AssistantEngine(val label: String, val emoji: String) {
    RMEDIA("R-Media Asistanı", "🤖"),
    GOOGLE("Google Asistan", "✨");

    companion object {
        fun fromName(name: String?): AssistantEngine =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: RMEDIA
    }
}

/** Sesli Asistan Modu: R-Media nasıl davranacak? */
enum class VoiceAssistantMode(val label: String, val description: String, val emoji: String) {
    HYBRID_SMART(
        "Hibrit Akıllı Mod",
        "Araç içi ve donanım komutlarını R-Media kendi Türkçe motoruyla anında uygular; genel soruları Google Asistan/Gemini'ye aktarır.",
        "🤖🧠"
    ),
    GOOGLE_DIRECT(
        "Doğrudan Google Asistan / Gemini",
        "\"Hey Google\" veya mikrofon tuşuna basıldığında doğrudan cihazdaki Google Uygulamasını başlatır.",
        "✨"
    ),
    EXTERNAL_PLUGIN(
        "Harici Ses Eklentisi (AutoVoice / Toppal)",
        "Cihazda yüklü olan üçüncü parti sesli kontrol/asistan uygulamasını tetikler.",
        "🔌"
    );

    companion object {
        fun fromName(name: String?): VoiceAssistantMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: HYBRID_SMART
    }
}

/** Rehberden bulunan kişi. */
data class ContactChoice(
    val name: String,
    val number: String,
    val photoUri: String? = null
)

enum class ContactAction { CALL, MESSAGE }

/** Rehberde birden fazla eşleşme olduğunda ekranda gösterilen büyük seçim kartları. */
data class ContactPrompt(
    val query: String,
    val action: ContactAction,
    val choices: List<ContactChoice>
)
