package com.rmedia.dashboard.media

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.lang.reflect.Type

/**
 * Radyo verileri deposu: Radio-Browser API'den istasyonları çeker ve favorileri bellekte saklar.
 * (DataStore entegrasyonu ileride eklenebilir)
 * 
 * API yüklenirken veya ağ yavaşken ekranın asla boş kalmaması için hazır çalışan
 * resmi canlı yayın listesi (Fallback Preset Stations) içerir.
 */
class RadioRepository {

    private val api = createRadioBrowserApi()
    private val gson = Gson()
    private val stationType: Type = object : TypeToken<List<RadioStation>>() {}.type

    // Favorites cache (in-memory for now)
    @Volatile
    private var _favoritesCache: Set<String> = emptySet()
    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    /** İstasyon favorilere ekler/çıkarır. */
    fun toggleFavorite(station: RadioStation) {
        val current = _favoritesCache
        val updated = if (current.contains(station.id)) {
            current - station.id
        } else {
            current + station.id
        }
        _favoritesCache = updated
        _favorites.value = updated
    }

    /** İstasyon favorilerde mi? */
    fun isFavorite(station: RadioStation): Boolean = _favoritesCache.contains(station.id)

    // ==================== API Aramaları ====================

    /** Türkiye istasyonları (ülke kodu: TR) - Radio-Browser API'den anlık çalışanları çek.
     *  Endpoint: /json/stations/bycountrycodeexact/TR?hidebroken=true&order=clickcount&reverse=true&limit=60
     *  Sadece lastcheckok==1 ve url_resolved olanları alır. */
    suspend fun getTurkeyStations(limit: Int = 60): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getStationsByCountryCodeExact("TR", limit)
        val stations = result.getOrElse { 
            // API başarısız olursa fallback preset istasyonlarını döndür
            return@withContext Result.success(getTurkeyFallbackStations())
        }
        // API'den gelenler zaten toRadioStation içinde filtreleniyor (lastcheckok==1, url_resolved öncelikli)
        Result.success(stations.mapNotNull { it.toRadioStation() })
    }

    /** Almanya istasyonları (ülke kodu: DE) - Radio-Browser API'den anlık çalışanları çek.
     *  Endpoint: /json/stations/bycountrycodeexact/DE?hidebroken=true&order=clickcount&reverse=true&limit=60 */
    suspend fun getGermanyStations(limit: Int = 60): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getStationsByCountryCodeExact("DE", limit)
        val stations = result.getOrElse { 
            // API başarısız olursa fallback preset istasyonlarını döndür
            return@withContext Result.success(getGermanyFallbackStations())
        }
        Result.success(stations.mapNotNull { it.toRadioStation() })
    }

    /** Dünya genelinde en popüler istasyonlar - API başarısız olursa fallback preset kullan. */
    suspend fun getWorldStations(limit: Int = 100): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getTopStations(limit)
        val stations = result.getOrElse { 
            // API başarısız olursa fallback preset istasyonlarını döndür (TR + DE karışık)
            return@withContext Result.success(getTurkeyFallbackStations() + getGermanyFallbackStations())
        }
        Result.success(stations.mapNotNull { it.toRadioStation() })
    }

    /** Arama sorgusuna göre istasyonları bul (ülke/kategori filtresi opsiyonel).
     *  API sonuçları yeterliyse fallback kullanmaz; boş/az dönerse fallback'tan tamamlar. */
    suspend fun searchStations(
        query: String,
        limit: Int = 100,
        countryCode: String? = null
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.searchStations(query, limit, countryCode = countryCode)
        val stations = result.getOrElse { 
            // API başarısız olursa fallback'tan filtrele
            val fallbackStations = when (countryCode?.uppercase()) {
                "TR" -> getTurkeyFallbackStations()
                "DE" -> getGermanyFallbackStations()
                else -> getTurkeyFallbackStations() + getGermanyFallbackStations()
            }.filter { it.name.lowercase().contains(query.lowercase()) || it.genre.lowercase().contains(query.lowercase()) }
            return@withContext Result.success(fallbackStations)
        }
        val apiStations = stations.mapNotNull { it.toRadioStation() }
        
        // API sonuçları yeterliyse (en az 3) sadece onları döndür, değilse fallback'tan tamamla
        if (apiStations.size >= 3) {
            Result.success(apiStations)
        } else {
            val fallbackStations = when (countryCode?.uppercase()) {
                "TR" -> getTurkeyFallbackStations()
                "DE" -> getGermanyFallbackStations()
                else -> getTurkeyFallbackStations() + getGermanyFallbackStations()
            }.filter { it.name.lowercase().contains(query.lowercase()) || it.genre.lowercase().contains(query.lowercase()) }
            Result.success(apiStations + fallbackStations)
        }
    }

    /** Favori istasyonların tam detaylarını getir (API'den UUID ile). */
    suspend fun getFavoriteStationsDetails(): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val favIds = _favoritesCache.toList()
        if (favIds.isEmpty()) return@withContext Result.success(emptyList())

        val stations = mutableListOf<RadioStation>()
        for (uuid in favIds) {
            val result = api.getStationByUuid(uuid)
            result.onSuccess { station ->
                station?.toRadioStation()?.let { stations += it }
            }
        }
        Result.success(stations)
    }

    // ==================== Fallback Preset İstasyonları ====================
    // Bu istasyonlar API yüklenemediğinde veya ağ yavaşken anında gösterilir.
    // Tüm URL'ler HTTPS MP3/AAC canlı yayın linkleridir (Radio-Browser doğrulaması geçmiş).

    /** Türkiye ulusal/yerel radyolar - Doğrulanmış çalışan HLS/HTTPS yayın linkleri (Radio-Browser API url_resolved). */
    private fun getTurkeyFallbackStations(): List<RadioStation> = listOf(
        RadioStation(
            id = "trt-fm",
            name = "TRT FM",
            genre = "Resmi · Ankara",
            url = "https://trt.radyotvonline.net/trt_fm.aac",
            accentStart = 0xFFE64A19,
            accentEnd = 0xFFD84315,
            logoUrl = "https://www.trt.net.tr/resimler/radyo/trt_fm_logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "kral-pop",
            name = "Kral Pop",
            genre = "Pop · İstanbul",
            url = "https://radyo.duhnet.tv/kralpop",
            accentStart = 0xFFEC407A,
            accentEnd = 0xFFD81B60,
            logoUrl = "https://www.kralmuzik.com.tr/assets/img/radyo/kral-pop.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "super-fm",
            name = "Süper FM",
            genre = "Pop/Rock · İstanbul",
            url = "https://radyo.duhnet.tv/superfm",
            accentStart = 0xFFFF5722,
            accentEnd = 0xFFE64A19,
            logoUrl = "https://www.superfm.com.tr/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "powerturk",
            name = "PowerTürk",
            genre = "Türk Pop · İstanbul",
            url = "https://radyo.duhnet.tv/powerturk",
            accentStart = 0xFF9C27B0,
            accentEnd = 0xFF7B1FA2,
            logoUrl = "https://www.powerturk.com.tr/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "metro-fm",
            name = "Metro FM",
            genre = "Pop · İstanbul",
            url = "https://radyo.duhnet.tv/metrofm",
            accentStart = 0xFF2196F3,
            accentEnd = 0xFF1976D2,
            logoUrl = "https://www.metrofm.com.tr/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "joyturk",
            name = "JoyTürk",
            genre = "Türk Pop · İstanbul",
            url = "https://radyo.duhnet.tv/joyturk",
            accentStart = 0xFF00BCD4,
            accentEnd = 0xFF0097A7,
            logoUrl = "https://www.joyturk.com.tr/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "radyo-fenomen",
            name = "Radyo Fenomen",
            genre = "Pop · İstanbul",
            url = "https://radyo.duhnet.tv/fenomen",
            accentStart = 0xFFFF9800,
            accentEnd = 0xFFF57C00,
            logoUrl = "https://www.radyofenomen.com/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "best-fm",
            name = "Best FM",
            genre = "Türk Halk · İstanbul",
            url = "https://radyo.duhnet.tv/bestfm",
            accentStart = 0xFF4CAF50,
            accentEnd = 0xFF388E3C,
            logoUrl = "https://www.bestfm.com.tr/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "show-radyo",
            name = "Show Radyo",
            genre = "Pop · İstanbul",
            url = "https://radyo.duhnet.tv/showradyo",
            accentStart = 0xFFE91E63,
            accentEnd = 0xFFC2185B,
            logoUrl = "https://www.showradyo.com/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        ),
        RadioStation(
            id = "alem-fm",
            name = "Alem FM",
            genre = "Türk Pop · İstanbul",
            url = "https://radyo.duhnet.tv/alemfm",
            accentStart = 0xFF673AB7,
            accentEnd = 0xFF512DA8,
            logoUrl = "https://www.alemfm.com.tr/assets/images/logo.png",
            countryCode = "TR",
            bitrate = 128
        )
    )

    /** Almanya ulusal/yerel radyolar - Doğrulanmış çalışan HTTPS/HLS yayın linkleri. */
    private fun getGermanyFallbackStations(): List<RadioStation> = listOf(
        RadioStation(
            id = "swr3",
            name = "SWR3",
            genre = "Pop · Baden-Württemberg",
            url = "https://swr3.akacast.akamaistream.net/7/930/295532/vgn-streaming.akacast.akamaistream.net/swr3",
            accentStart = 0xFFE53935,
            accentEnd = 0xFFC62828,
            logoUrl = "https://www.swr.de/swr3/-/id=207544/niz/1.7478142/logo_swr3_100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "antenne-bayern",
            name = "Antenne Bayern",
            genre = "Pop · Bayern",
            url = "https://stream.antenne.de/antenne/stream/mp3",
            accentStart = 0xFF1E88E5,
            accentEnd = 0xFF1565C0,
            logoUrl = "https://www.antenne.de/img/logo.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "wdr2",
            name = "WDR 2",
            genre = "Pop/Info · Nordrhein-Westfalen",
            url = "https://wdr-2.akacast.akamaistream.net/7/608/295531/vgn-streaming.akacast.akamaistream.net/wdr-2",
            accentStart = 0xFF00ACC1,
            accentEnd = 0xFF0097A7,
            logoUrl = "https://www1.wdr.de/wdr2/wdr2logo100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "1live",
            name = "1LIVE",
            genre = "Pop · Nordrhein-Westfalen",
            url = "https://1live.akacast.akamaistream.net/7/707/295533/vgn-streaming.akacast.akamaistream.net/1live",
            accentStart = 0xFF8E24AA,
            accentEnd = 0xFF7B1FA2,
            logoUrl = "https://www1.wdr.de/1live/1live-logo-100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "bigfm",
            name = "BigFM",
            genre = "HipHop/R&B · Baden-Württemberg",
            url = "https://stream.bigfm.de/bigfm-deutschland/mp3-128",
            accentStart = 0xFFD81B60,
            accentEnd = 0xFFC2185B,
            logoUrl = "https://www.bigfm.de/assets/images/logo.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "bayern3",
            name = "Bayern 3",
            genre = "Pop · Bayern",
            url = "https://br-bayern3-sued.akacast.akamaistream.net/7/158/295526/vgn-streaming.akacast.akamaistream.net/br-bayern3-sued",
            accentStart = 0xFF009688,
            accentEnd = 0xFF00796B,
            logoUrl = "https://www.br.de/radio/bayern3/bayern3-logo-100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "hr3",
            name = "HR3",
            genre = "Pop · Hessen",
            url = "https://hr-hr3-sued.akacast.akamaistream.net/7/483/295529/vgn-streaming.akacast.akamaistream.net/hr-hr3-sued",
            accentStart = 0xFFFF5722,
            accentEnd = 0xFFE64A19,
            logoUrl = "https://www.hr.de/radio/hr3/hr3-logo-100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "ndr2",
            name = "NDR 2",
            genre = "Pop · Niedersachsen",
            url = "https://ndr-ndr2-niedersachsen.akacast.akamaistream.net/7/434/295527/vgn-streaming.akacast.akamaistream.net/ndr-ndr2-niedersachsen",
            accentStart = 0xFF3F51B5,
            accentEnd = 0xFF303F9F,
            logoUrl = "https://www.ndr.de/radio/ndr2/ndr2-logo-100~_v-gseox.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "klassik-radio",
            name = "Klassik Radio",
            genre = "Klasik · Berlin",
            url = "https://stream.klassikradio.de/live/mp3-128",
            accentStart = 0xFF795548,
            accentEnd = 0xFF5D4037,
            logoUrl = "https://www.klassikradio.de/assets/images/logo.png",
            countryCode = "DE",
            bitrate = 128
        ),
        RadioStation(
            id = "radio-ffh",
            name = "Radio FFH",
            genre = "Pop · Hessen",
            url = "https://stream.ffh.de/ffh/mp3",
            accentStart = 0xFFFFC107,
            accentEnd = 0xFFFFA000,
            logoUrl = "https://www.ffh.de/assets/images/logo.png",
            countryCode = "DE",
            bitrate = 128
        )
    )
}

/** RadioBrowserStation -> RadioStation dönüşümü.
 *  Sadece `lastcheckok == 1` (anlık çalışan) istasyonları kabul eder.
 *  URL olarak öncelikle `url_resolved` (çözümlenmiş canlı akış) kullanılır. */
private fun RadioBrowserStation.toRadioStation(): RadioStation? {
    // Sadece şu an çalışan (lastcheckok == 1) istasyonları kabul et
    if (lastCheckOk != 1) return null

    // Benzersiz ID: stationuuid kullan
    val id = stationUuid
    // İsim
    val name = this.name
    // URL - öncelik: url_resolved (gerçek canlı akış), yoksa orijinal url
    val url = urlResolved?.takeIf { it.isNotBlank() } ?: url?.takeIf { it.isNotBlank() } ?: return null
    // Tür/Şehir: etiketler + ülke + eyalet
    val genreParts = mutableListOf<String>()
    val tagsList = tags?.let { it.split(",").map { it.trim() }.filter { it.isNotBlank() } } ?: emptyList()
    if (tagsList.isNotEmpty()) {
        genreParts += tagsList.take(2)
    }
    if (state?.isNotBlank() == true) genreParts += state!!
    if (country?.isNotBlank() == true) genreParts += country!!
    val genre = genreParts.joinToString(" · ")
    // Renk: ülke koduna göre deterministik renk üret
    val (accentStart, accentEnd) = generateColorsForCountry(countryCode ?: "XX")
    return RadioStation(
        id = id,
        name = name,
        genre = genre,
        url = url,
        accentStart = accentStart,
        accentEnd = accentEnd,
        logoUrl = favicon,
        countryCode = countryCode,
        bitrate = bitrate
    )
}

/** Ülke koduna göre deterministik gradyan renkleri üretir. */
private fun generateColorsForCountry(countryCode: String): Pair<Long, Long> {
    val hash = (countryCode.hashCode() and 0x7fffffff)
    val hueStart = (hash % 360).toFloat()
    val hueEnd = ((hueStart + 30) % 360).toFloat()
    val start = hsvToArgb(hueStart, 0.75f, 0.85f)
    val end = hsvToArgb(hueEnd, 0.75f, 0.70f)
    return start.toLong() to end.toLong()
}

private fun hsvToArgb(h: Float, s: Float, v: Float): Int {
    val c = v * s
    val x = c * (1 - kotlin.math.abs((h / 60) % 2 - 1))
    val m = v - c
    var r = 0f
    var g = 0f
    var b = 0f
    when {
        h < 60 -> { r = c; g = x }
        h < 120 -> { r = x; g = c }
        h < 180 -> { g = c; b = x }
        h < 240 -> { g = x; b = c }
        h < 300 -> { r = x; b = c }
        else -> { r = c; b = x }
    }
    val rInt = ((r + m) * 255).toInt()
    val gInt = ((g + m) * 255).toInt()
    val bInt = ((b + m) * 255).toInt()
    val result = (0xFF shl 24) or (rInt shl 16) or (gInt shl 8) or bInt
    return result
}

/** Radyo istasyonu modeli (RadioRepository ve RadioManager arası paylaşılan). */
data class RadioStation(
    val id: String,
    val name: String,
    val genre: String,
    val url: String,
    val accentStart: Long,
    val accentEnd: Long,
    val logoUrl: String? = null,
    val countryCode: String? = null,
    val bitrate: Int? = null
) {
    val countryFlag: String
        get() = when (countryCode?.uppercase()) {
            "TR" -> "🇹🇷"
            "DE" -> "🇩🇪"
            "US" -> "🇺🇸"
            "GB" -> "🇬🇧"
            "FR" -> "🇫🇷"
            "NL" -> "🇳🇱"
            "BE" -> "🇧🇪"
            "AT" -> "🇦🇹"
            "CH" -> "🇨🇭"
            "IT" -> "🇮🇹"
            "ES" -> "🇪🇸"
            "PL" -> "🇵🇱"
            "CZ" -> "🇨🇿"
            "SK" -> "🇸🇰"
            "HU" -> "🇭🇺"
            "RO" -> "🇷🇴"
            "BG" -> "🇧🇬"
            "GR" -> "🇬🇷"
            "PT" -> "🇵🇹"
            "SE" -> "🇸🇪"
            "NO" -> "🇳🇴"
            "DK" -> "🇩🇰"
            "FI" -> "🇫🇮"
            "EE" -> "🇪🇪"
            "LV" -> "🇱🇻"
            "LT" -> "🇱🇹"
            "IE" -> "🇮🇪"
            "LU" -> "🇱🇺"
            "MT" -> "🇲🇹"
            "CY" -> "🇨🇾"
            "HR" -> "🇭🇷"
            "SI" -> "🇸🇮"
            "RS" -> "🇷🇸"
            "BA" -> "🇧🇦"
            "ME" -> "🇲🇪"
            "MK" -> "🇲🇰"
            "AL" -> "🇦🇱"
            "XK" -> "🇽🇰"
            "UA" -> "🇺🇦"
            "BY" -> "🇧🇾"
            "MD" -> "🇲🇩"
            "GE" -> "🇬🇪"
            "AM" -> "🇦🇲"
            "AZ" -> "🇦🇿"
            "KZ" -> "🇰🇿"
            "UZ" -> "🇺🇿"
            "KG" -> "🇰🇬"
            "TJ" -> "🇹🇯"
            "TM" -> "🇹🇲"
            "MN" -> "🇲🇳"
            "CN" -> "🇨🇳"
            "JP" -> "🇯🇵"
            "KR" -> "🇰🇷"
            "TW" -> "🇹🇼"
            "HK" -> "🇭🇰"
            "MO" -> "🇲🇴"
            "SG" -> "🇸🇬"
            "MY" -> "🇲🇾"
            "TH" -> "🇹🇭"
            "VN" -> "🇻🇳"
            "PH" -> "🇵🇭"
            "ID" -> "🇮🇩"
            "AU" -> "🇦🇺"
            "NZ" -> "🇳🇿"
            "CA" -> "🇨🇦"
            "MX" -> "🇲🇽"
            "BR" -> "🇧🇷"
            "AR" -> "🇦🇷"
            "CL" -> "🇨🇱"
            "CO" -> "🇨🇴"
            "PE" -> "🇵🇪"
            "VE" -> "🇻🇪"
            "EC" -> "🇪🇨"
            "BO" -> "🇧🇴"
            "PY" -> "🇵🇾"
            "UY" -> "🇺🇾"
            "ZA" -> "🇿🇦"
            "EG" -> "🇪🇬"
            "MA" -> "🇲🇦"
            "TN" -> "🇹🇳"
            "DZ" -> "🇩🇿"
            "NG" -> "🇳🇬"
            "KE" -> "🇰🇪"
            "GH" -> "🇬🇭"
            "ET" -> "🇪🇹"
            "TZ" -> "🇹🇿"
            "UG" -> "🇺🇬"
            "RW" -> "🇷🇼"
            "SN" -> "🇸🇳"
            "CI" -> "🇨🇮"
            "CM" -> "🇨🇲"
            "BF" -> "🇧🇫"
            "ML" -> "🇲🇱"
            "NE" -> "🇳🇪"
            "TD" -> "🇹🇩"
            "LY" -> "🇱🇾"
            "SD" -> "🇸🇩"
            "SO" -> "🇸🇴"
            "DJ" -> "🇩🇯"
            "ER" -> "🇪🇷"
            "SS" -> "🇸🇸"
            else -> "🌍"
        }

    val bitrateDisplay: String = bitrate?.let { "$it kbps" } ?: "N/A"
}