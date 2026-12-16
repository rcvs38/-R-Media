package com.rmedia.dashboard.contacts

import java.util.Locale

/** Müzik komutunun hedef uygulaması. */
enum class MusicProvider(val label: String) {
    DEFAULT("Müzik"),
    SPOTIFY("Spotify"),
    YOUTUBE_MUSIC("YouTube Music")
}

/**
 * Sesli komuttan çıkarılan müzik isteği.
 *
 * @property query Şarkı / sanatçı arama metni (ör. "Tarkan", "Sezen Aksu"). Belirtilmemişse boş.
 * @property provider Açıkça söylenen uygulama (Spotify / YouTube Music) veya yerel öncelikli DEFAULT.
 * @property wantsPlay Cümlenin gerçekten çalma/oynatma isteyip istemediği ("müzik aç" -> false).
 */
data class MusicCommand(
    val query: String,
    val provider: MusicProvider,
    val wantsPlay: Boolean
)

/**
 * Radyo komutu (Radio-Browser API için).
 */
data class RadioCommand(
    val query: String,
    val wantsPlay: Boolean = true
)

/**
 * Türkçe doğal dildeki sesli komutları sınıflandırır.
 *
 * Altın kural: "çal" kelimesi "çaldır" ile karıştırılmamalıdır.
 *  - Cümlede şarkı / müzik / parça / spotify / youtube / dinle kelimelerinden biri varsa
 *    veya cümle "çal" ile bitiyorsa bu bir MÜZİK komutudur; rehber (Contacts) aramasına asla gitmez.
 *  - Rehber araması yalnızca "ara", "çaldır", "bağlan", "telefon et" (ve mevcut mesaj komutları)
 *    geçtiğinde çalışır.
 */
object TurkishNaturalCommandParser {

    private val turkishLocale = Locale("tr", "TR")

    /** Normalize edilmiş (ASCII) müzik anahtar kökleri. */
    private val musicStems = listOf("sarki", "muzik", "parca", "spotify", "youtube", "dinle")

    /** Müzik cümlesinden sorgu kelimesi çıkarılırken atılan dolgu / komut kelimeleri. */
    private val fillerWords = setOf(
        "su", "bu", "bi", "bir", "bana", "beni", "lutfen", "hadi", "haydi",
        "simdi", "hemen", "acil", "ac", "acar", "misin", "misiniz", "musun", "musunuz",
        "da", "de", "dan", "den", "ki", "i", "u", "yi", "yu", "in", "un", "e", "a",
        "ye", "ya", "et", "eder", "edebilir", "lutfen", "bi", "tane", "adli", "isimli"
    )

    private val playVerbStems = listOf("calar", "calin", "oynat", "baslat", "dinle")

    private val contactCallPatterns = listOf(
        Regex("(^|\\s)ara(\\s|$)"),
        Regex("(^|\\s)arar(\\s+)(misin|misiniz)(\\s|$)"),
        Regex("(^|\\s)ararmisin(\\s|$)"),
        Regex("(^|\\s)ararmisiniz(\\s|$)"),
        Regex("(^|\\s)arayin(\\s|$)"),
        Regex("(^|\\s)arayabilir(\\s+)(misin|misiniz)(\\s|$)"),
        Regex("(^|\\s)caldir(\\s|$)"),
        Regex("(^|\\s)caldiralim(\\s|$)"),
        Regex("(^|\\s)caldirsana(\\s|$)"),
        Regex("(^|\\s)baglan(\\s|$)"),
        Regex("(^|\\s)baglanir(\\s+)(misin|misiniz)(\\s|$)"),
        Regex("(^|\\s)baglarmisin(\\s|$)"),
        Regex("(^|\\s)telefon(\\s+)et(\\s|$)"),
        Regex("(^|\\s)telefon(\\s+)(eder|edebilir)(\\s+)(misin|misiniz)(\\s|$)")
    )

    /** Mevcut mesaj komutları ("Ayşe'ye yaz", "Mehmet'e mesaj at") korunur. */
    private val contactMessagePatterns = listOf(
        Regex("(^|\\s)(yaz|yazsana|yaziver)(\\s|$)"),
        Regex("(^|\\s)mesaj(\\s+)(at|gonder|yaz|cek)(\\s|$)"),
        Regex("(^|\\s)mesaj(\\s+)(atsana|gondersene|yaziver)(\\s|$)")
    )

    /** Küçük harfe çevirir, Türkçe harfleri ASCII karşılığına indirger, noktalama işaretlerini temizler. */
    fun normalize(text: String): String =
        text.lowercase(turkishLocale)
            .replace('ı', 'i')
            .replace('ş', 's')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace(Regex("[^a-z0-9\\s]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun normalizedWords(text: String): List<String> =
        normalize(text).split(' ').filter { it.isNotBlank() }

    /**
     * Cümle bir radyo komutu mu? (radyo, fm, istasyon, frekans, station, radio kelimeleri içerir).
     */
    fun isRadioIntent(rawCommand: String): Boolean {
        val words = normalizedWords(rawCommand)
        if (words.isEmpty()) return false

        val radioStems = listOf("radyo", "fm", "istasyon", "frekans", "station", "radio")
        return words.any { word -> radioStems.any { stem -> word.startsWith(stem) } }
    }

    /**
     * Cümle bir müzik komutu mu? (şarkı / müzik / parça / spotify / youtube / dinle içerir
     * veya "çal" ile biter). "çaldır" ve radyo bu kontrolün dışındadır.
     */
    fun isMusicIntent(rawCommand: String): Boolean {
        if (isRadioIntent(rawCommand)) return false

        val words = normalizedWords(rawCommand)
        if (words.isEmpty()) return false

        if (words.any { word -> musicStems.any { stem -> word.startsWith(stem) } }) return true
        if (words.any { word -> word == "cal" || word == "calin" || word.startsWith("calar") }) return true

        // Örn. "Tarkan çal" / "Şu şarkıyı çal" / "Müzik çal"
        val last = words.last()
        return last == "cal"
    }

    /** Cümlede gerçek bir arama çağrısı fiili var mı? ("çal" dahil DEĞİL.) */
    fun isContactCallCommand(rawCommand: String): Boolean {
        val norm = normalize(rawCommand)
        if (norm.isBlank()) return false
        return contactCallPatterns.any { it.containsMatchIn(norm) }
    }

    fun isContactMessageCommand(rawCommand: String): Boolean {
        val norm = normalize(rawCommand)
        if (norm.isBlank()) return false
        return contactMessagePatterns.any { it.containsMatchIn(norm) }
    }

    /** Rehber erişimi gerektiren komut mu? Müzik ve radyo komutları her zaman hariçtir. */
    fun isContactIntent(rawCommand: String): Boolean {
        if (isMusicIntent(rawCommand)) return false
        if (isRadioIntent(rawCommand)) return false
        return isContactCallCommand(rawCommand) || isContactMessageCommand(rawCommand)
    }

    /**
     * Müzik komutunu ayrıştırır. Müzik niyeti yoksa null döner.
     * "çal" ve "çaldır" ayrımı burada da korunur.
     */
    fun parseMusicCommand(rawCommand: String): MusicCommand? {
        if (!isMusicIntent(rawCommand)) return null

        val words = normalizedWords(rawCommand)
        val provider = when {
            words.any { it.startsWith("spotify") } -> MusicProvider.SPOTIFY
            words.any { it.startsWith("youtube") || it == "ytm" } -> MusicProvider.YOUTUBE_MUSIC
            else -> MusicProvider.DEFAULT
        }

        return MusicCommand(
            query = extractSearchQuery(rawCommand),
            provider = provider,
            wantsPlay = hasPlayVerb(rawCommand)
        )
    }

    /**
     * Rehber / mesaj komutu ayrıştırır. Yalnızca rehber tetikleyicileri ("ara", "çaldır",
     * "bağlan", "telefon et") veya mevcut mesaj fiilleri varsa ve cümle müzik komutu değilse çalışır.
     */
    fun parseContactCommand(rawCommand: String): ContactCommand? {
        if (isMusicIntent(rawCommand)) return null
        if (!isContactIntent(rawCommand)) return null
        return runCatching { ContactNameMatcher.parseContactCommand(rawCommand) }.getOrNull()
    }

    private fun hasPlayVerb(rawCommand: String): Boolean {
        val words = normalizedWords(rawCommand)
        return words.any { word ->
            word == "cal" ||
                word == "calin" ||
                word == "oynat" ||
                word == "devam" ||
                playVerbStems.any { stem -> word.startsWith(stem) }
        }
    }

    /** Komuttan şarkı / sanatçı adını çıkarır ("Spotify'da Tarkan çal" -> "Tarkan"). */
    fun extractSearchQuery(rawCommand: String): String {
        val rawTokens = rawCommand.trim().split(Regex("\\s+"))
        val kept = ArrayList<String>()
        for (rawToken in rawTokens) {
            val token = rawToken.trim { !it.isLetterOrDigit() && it != '\'' && it != '’' }
            if (token.isBlank()) continue

            val normWords = normalize(token).split(' ').filter { it.isNotBlank() }
            if (normWords.isEmpty() || normWords.all { isQueryFiller(it) }) continue

            val base = token.substringBefore('\'').substringBefore('’')
                .trim { !it.isLetterOrDigit() }
            if (base.isNotBlank()) kept += base
        }
        return kept.joinToString(" ").trim()
    }

    private fun isQueryFiller(word: String): Boolean {
        if (word in fillerWords) return true
        if (musicStems.any { stem -> word.startsWith(stem) }) return true
        if (word == "cal" || word == "calin" || word == "oynat" || word == "devam") return true
        if (playVerbStems.any { stem -> word.startsWith(stem) }) return true
        return false
    }

    /**
     * Yerel listedeki bir parçanın sorguyla eşleşme puanı (0 = eşleşme yok).
     * Başlık, sanatçı ve "başlık sanatçı" birleşimi Türkçe karakterlerden bağımsız karşılaştırılır.
     */
    fun matchScore(query: String, title: String, artist: String): Int {
        val q = normalize(query)
        if (q.isBlank()) return 0
        val qTokens = q.split(' ').filter { it.isNotBlank() }
        val fields = listOf(title, artist, "$title $artist")
            .map { normalize(it) }
            .filter { it.isNotBlank() }

        var best = 0
        for (field in fields) {
            val fieldTokens = field.split(' ').filter { it.isNotBlank() }
            val score = when {
                field == q -> 100
                field.startsWith(q) -> 85
                field.contains(q) -> 70
                qTokens.all { qt ->
                    fieldTokens.any { ft ->
                        ft == qt || ft.startsWith(qt) || (ft.length >= 4 && qt.startsWith(ft))
                    }
                } -> 55
                else -> 0
            }
            if (score > best) best = score
        }
        return best
    }

    /**
     * Radyo komutunu ayrıştırır. Radyo niyeti yoksa null döner.
     * "Kral FM aç", "TRT FM çal", "SWR3 çal", "Radyo aç" gibi komutlar.
     */
    fun parseRadioCommand(rawCommand: String): RadioCommand? {
        if (!isRadioIntent(rawCommand)) return null

        val words = normalizedWords(rawCommand)
        val wantsPlay = words.any { word ->
            word == "cal" ||
                word == "calin" ||
                word == "oynat" ||
                word == "baslat" ||
                word == "ac" ||
                word == "acil" ||
                word.startsWith("calar") ||
                word.startsWith("oynat")
        }

        // Sorguyu çıkar (radyo/istasyon/fm/frekans/station/radio kelimelerini ve filler kelimeleri at)
        val query = extractRadioQuery(rawCommand)

        return RadioCommand(query = query, wantsPlay = wantsPlay || query.isNotBlank())
    }

    private fun extractRadioQuery(rawCommand: String): String {
        val rawTokens = rawCommand.trim().split(Regex("\\s+"))
        val kept = ArrayList<String>()
        val radioStopWords = setOf("radyo", "fm", "istasyon", "frekans", "station", "radio",
            "cal", "calin", "oynat", "baslat", "ac", "acil", "calar", "oynat",
            "su", "bu", "bi", "bir", "bana", "beni", "lutfen", "hadi", "haydi",
            "simdi", "hemen", "acil", "ac", "acar", "misin", "misiniz", "musun", "musunuz",
            "da", "de", "dan", "den", "ki", "i", "u", "yi", "yu", "in", "un", "e", "a",
            "ye", "ya", "et", "eder", "edebilir", "bi", "tane", "adli", "isimli")

        for (rawToken in rawTokens) {
            val token = rawToken.trim { !it.isLetterOrDigit() && it != '\'' && it != '’' }
            if (token.isBlank()) continue

            val normWords = normalize(token).split(' ').filter { it.isNotBlank() }
            if (normWords.isEmpty() || normWords.all { it in radioStopWords }) continue

            val base = token.substringBefore('\'').substringBefore('’')
                .trim { !it.isLetterOrDigit() }
            if (base.isNotBlank()) kept += base
        }
        return kept.joinToString(" ").trim()
    }
}
