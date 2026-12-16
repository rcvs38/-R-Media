package com.rmedia.dashboard.contacts

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.rmedia.dashboard.data.ContactAction
import com.rmedia.dashboard.data.ContactChoice
import com.rmedia.dashboard.system.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class ContactCommand(
    val query: String,
    val action: ContactAction
)

/**
 * Türkçe konuşma komutlarındaki kişi adlarını temizler:
 * "Babamı ara", "Ahmet'i çaldır", "Ayşe'ye yaz", "Mehmet'e mesaj at".
 * İyelik/hal eklerini (-ı, -i, -u, -ü, -e, -a, -yı, -yi, -mı, -mi ...) soyar.
 * Tamamen saf Kotlin olduğu için birim testleriyle doğrulanır.
 */
object ContactNameMatcher {

    private val turkishLocale = Locale("tr", "TR")

    /** Uzun ekler önce denenir; tek harflik ekler en sonda. */
    private val suffixes = listOf(
        "larını", "lerini", "larımızı", "lerimizi",
        "sini", "sünü", "sına", "sine", "sunu", "süne",
        "yı", "yi", "yu", "yü",
        "mı", "mi", "mu", "mü",
        "nı", "ni", "nu", "nü",
        "na", "ne", "ya", "ye",
        "ım", "im", "um", "üm",
        "ın", "in", "un", "ün",
        "ı", "i", "u", "ü",
        "e", "a"
    )

    private val singleVowels = listOf("ı", "i", "u", "ü", "e", "a")

    private val fillerWords = setOf(
        "lütfen", "lutfen", "hemen", "bana", "beni", "bir", "bi", "acil",
        "bu", "şu", "su", "acaba", "bakalım", "bakalim", "da", "de", "ki",
        "şimdi", "simdi", "hadi", "haydi", "telefonla", "rehberden"
    )

    private val ignoredTargets = setOf(
        "müzik", "muzik", "muzigi", "müziği", "radyo", "harita", "navigasyon",
        "whatsapp", "ayarlar", "telefon", "mesajlar", "bildirimler", "ana ekran",
        "sesi", "ses", "rota", "yol", "google", "asistan", "kamera",
        "şarkı", "sarki", "şarkıyı", "sarkiyi", "parça", "parca", "parçayı", "parcayi",
        "spotify", "youtube", "dinle"
    )

    // "çal" KESİNLİKLE burada yok: "şarkıyı çal" / "Tarkan çal" müzik komutudur, rehber değildir.
    // Rehber araması yalnızca "ara", "çaldır", "bağlan", "telefon et" fiilleriyle tetiklenir.
    private val callVerbRegex = Regex(
        "(^|\\s)(ara|arar mısın|ararmısın|arayabilir misin|arayın|çaldır|caldir|bağlan|baglan|telefon et|telefonla)(\\s|$)"
    )
    private val messageVerbRegex = Regex(
        "(^|\\s)(mesaj at|mesaj gönder|mesaj yaz|mesaj çek|yaz|yazsana|yazıver)(\\s|$)"
    )

    fun normalizeTr(text: String): String =
        text.lowercase(turkishLocale)
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ş', 's')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace(Regex("[^a-z0-9\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Kişi adına uygulanacak ek temizleme. Girdi komut hedefi olabilecek ham ifadedir. */
    fun stripSuffixes(raw: String): String = nameCandidates(raw).firstOrNull().orEmpty()

    /**
     * Bir hedef ifadeden olası adayları öncelik sırasıyla üretir.
     * Örn. "Ahmet'i" -> [ahmet]; "Babamı" -> [babami, babam, baba]; "Ayşe'ye" -> [ayse].
     */
    fun nameCandidates(raw: String): List<String> {
        val cleaned = raw.lowercase(turkishLocale)
            .replace(Regex("[^\\p{L}\\p{Nd}\\s'’]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return emptyList()

        val result = LinkedHashSet<String>()

        // 1) Kesme işareti varsa ek kesme işaretinden sonra gelir: "Ahmet'i", "Ayşe'ye".
        val apoIndex = cleaned.indexOfFirst { it == '\'' || it == '’' }
        if (apoIndex >= 0) {
            val base = normalizeTr(cleaned.substring(0, apoIndex))
            if (base.isNotBlank()) {
                result += base
                // Kesme işaretinden sonra ek gelmiş olabilir; yine de güvenli temizleme.
                stripVariants(base).forEach { result += it }
            }
            return result.toList()
        }

        val base = normalizeTr(cleaned)
        if (base.isBlank()) return emptyList()
        result += base

        // 2) Uzun ekten kısa eke doğru tek adım temizleme: "ayseye" -> "ayse", "ahmedi" -> "ahmet".
        val stripped = stripLongestSuffix(base)
        if (stripped != null && stripped.length >= 2) {
            result += stripped
            stripLongestSuffix(stripped)?.takeIf { it.length >= 2 }?.let { result += it }
        }

        // 3) Yalnızca son ünlüyü atma: "babami" -> "babam", "mehmete" -> "mehmet".
        //    Uzun ek temizlemesinden sonra eklenir ki "ayseye" -> "ayse" önce gelsin.
        val withoutVowel = stripSingleVowel(base)
        if (withoutVowel != null && withoutVowel.length >= 2) result += withoutVowel

        // 4) "mı/mi/mu/mü" iyelik+belirtme: "babami" -> "baba" (zaten stripLongestSuffix üretir).
        return result.toList()
    }

    private fun stripVariants(base: String): List<String> {
        val out = ArrayList<String>(2)
        stripLongestSuffix(base)?.takeIf { it.length >= 2 }?.let { out += it }
        stripSingleVowel(base)?.takeIf { it.length >= 2 }?.let { if (it !in out) out += it }
        return out
    }

    private fun stripLongestSuffix(word: String): String? {
        for (suffix in suffixes) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 2) {
                return word.dropLast(suffix.length)
            }
        }
        return null
    }

    private fun stripSingleVowel(word: String): String? {
        for (vowel in singleVowels) {
            if (word.endsWith(vowel) && word.length - 1 >= 2) {
                return word.dropLast(1)
            }
        }
        return null
    }

    /** "Babamı ara" / "Ahmet'i çaldır" / "Ayşe'ye yaz" komutlarını hedef + eyleme ayırır. */
    fun parseContactCommand(rawCommand: String): ContactCommand? {
        val lower = rawCommand.lowercase(turkishLocale)
            .replace(Regex("[^\\p{L}\\p{Nd}\\s'’]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (lower.isBlank()) return null

        val messageMatch = messageVerbRegex.find(lower)
        val callMatch = callVerbRegex.find(lower)

        // "yaz" mesaj eylemidir; "çaldır/ara" arama eylemidir. İkisi de varsa önce geleni kullan.
        val useMessage = messageMatch != null && (callMatch == null || messageMatch.range.first <= callMatch.range.first)
        val match = if (useMessage) messageMatch else callMatch ?: return null

        val verbStart = match.range.first
        val verbEnd = match.range.last + 1
        val action = if (useMessage) ContactAction.MESSAGE else ContactAction.CALL

        val before = cleanTarget(lower.substring(0, verbStart))
        val after = cleanTarget(lower.substring(verbEnd))
        val target = before.ifBlank { after }
        if (target.isBlank()) return null

        // "müzik çal", "ara bakalım" gibi genel ifadeler kişi komutu değildir.
        val normalizedTarget = normalizeTr(target)
        if (normalizedTarget in ignoredTargets) return null
        if (normalizedTarget == "bakalim" || normalizedTarget == "bakalım") return null

        return ContactCommand(target, action)
    }

    private fun cleanTarget(text: String): String {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val filtered = words.dropWhile { normalizeTr(it) in fillerWords }
            .dropLastWhile { normalizeTr(it) in fillerWords }
        return filtered.joinToString(" ").trim()
    }
}

/** ContactsContract üzerinden gerçek kişi ve numara eşleştirmesi yapar. */
class ContactResolver(context: Context) {

    private val appContext = context.applicationContext

    suspend fun findMatches(query: String, limit: Int = 8): List<ContactChoice> = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return@withContext emptyList()

        val queryCandidates = ContactNameMatcher.nameCandidates(query)
        if (queryCandidates.isEmpty()) return@withContext emptyList()

        val scored = ArrayList<Triple<Int, String, ContactChoice>>()
        val seenNumbers = HashSet<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID
        )

        var cursor: android.database.Cursor? = null
        try {
            cursor = appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )
            if (cursor == null) return@withContext emptyList()

            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val idIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIndex)?.trim().orEmpty()
                val number = cursor.getString(numberIndex)?.trim().orEmpty()
                if (name.isBlank() || number.isBlank()) continue

                val score = matchScore(name, queryCandidates)
                if (score <= 0) continue

                val key = number.filter { it.isDigit() }
                if (key.isNotBlank() && !seenNumbers.add(key)) continue

                val contactId = cursor.getLong(idIndex)
                val photoUri = runCatching {
                    ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId).toString()
                }.getOrNull()

                scored += Triple(score, name, ContactChoice(name = name, number = number, photoUri = photoUri))
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        } finally {
            cursor?.close()
        }

        scored.sortedWith(
            compareByDescending<Triple<Int, String, ContactChoice>> { it.first }
                .thenBy { ContactNameMatcher.normalizeTr(it.second) }
        ).map { it.third }.take(limit)
    }

    /**
     * 100+: tam ad eşleşmesi, 70+: ad adayla başlıyor, 50+: ad adayı içeriyor.
     * İlk adaylar (ham hedef, kesme işareti öncesi) daha yüksek puan alır.
     */
    /**
     * Bildirim göndericisi telefon numarasıysa rehberdeki kayıtlı adı bulur.
     * READ_CONTACTS izni yoksa veya eşleşme yoksa null döner.
     */
    fun resolveNameByNumber(number: String?): String? {
        val clean = number?.trim().orEmpty()
        if (clean.isBlank()) return null
        if (!PermissionUtils.hasContactsPermission(appContext)) return null
        val digits = clean.filter { it.isDigit() }
        if (digits.length < 5) return null
        val candidates = linkedSetOf(clean, digits, if (clean.startsWith("+")) clean else "+$digits")
        var cursor: android.database.Cursor? = null
        return try {
            for (candidate in candidates) {
                cursor?.close()
                cursor = appContext.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    "${ContactsContract.CommonDataKinds.Phone.NUMBER} = ?",
                    arrayOf(candidate),
                    null
                )
                if (cursor != null && cursor!!.moveToFirst()) {
                    val name = cursor!!.getString(0)?.trim().orEmpty()
                    if (name.isNotBlank()) return name
                }
            }
            // Biçim farklıysa (boşluk/ülke kodu) son 9 hane üzerinden tara.
            cursor?.close()
            cursor = appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )
            val tail = digits.takeLast(9)
            val c = cursor
            if (c != null && tail.length >= 7) {
                while (c.moveToNext()) {
                    val rawNumber = c.getString(1)?.filter { it.isDigit() }.orEmpty()
                    if (rawNumber.endsWith(tail)) {
                        val name = c.getString(0)?.trim().orEmpty()
                        if (name.isNotBlank()) return name
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            cursor?.close()
        }
    }

    /** Sesli yanıt için kişi adından telefon numarası bulmaya çalışır. */
    suspend fun findNumberByName(name: String): String? {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return null
        if (cleaned.any { it.isDigit() } && cleaned.length >= 5) return cleaned
        return findMatches(cleaned, limit = 1).firstOrNull()?.number
    }

    internal fun matchScore(displayName: String, candidates: List<String>): Int {
        val name = ContactNameMatcher.normalizeTr(displayName)
        if (name.isBlank()) return 0
        var best = 0
        candidates.forEachIndexed { index, candidate ->
            if (candidate.isBlank()) return@forEachIndexed
            val penalty = (index * 3).coerceAtMost(20)
            val score = when {
                name == candidate -> 120 - penalty
                name.startsWith(candidate) && candidate.length >= 2 -> 85 - penalty
                candidate.length >= 3 && name.contains(candidate) -> 60 - penalty
                candidate.length >= 5 && candidate.startsWith(name) && name.length >= 3 -> 40 - penalty
                else -> 0
            }
            if (score > best) best = score
        }
        return best
    }
}
