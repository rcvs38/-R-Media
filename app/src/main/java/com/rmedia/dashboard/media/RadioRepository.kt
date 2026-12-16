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

    /** Türkiye istasyonları (ülke kodu: TR). */
    suspend fun getTurkeyStations(limit: Int = 200): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getStationsByCountry("TR", limit)
        val stations = result.getOrElse { throw it }
        Result.success(stations.map { it.toRadioStation() }.filter { it.url.isNotBlank() })
    }

    /** Almanya istasyonları (ülke kodu: DE). */
    suspend fun getGermanyStations(limit: Int = 200): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getStationsByCountry("DE", limit)
        val stations = result.getOrElse { throw it }
        Result.success(stations.map { it.toRadioStation() }.filter { it.url.isNotBlank() })
    }

    /** Dünya genelinde en popüler istasyonlar. */
    suspend fun getWorldStations(limit: Int = 200): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.getTopStations(limit)
        val stations = result.getOrElse { throw it }
        Result.success(stations.map { it.toRadioStation() }.filter { it.url.isNotBlank() })
    }

    /** Arama sorgusuna göre istasyonları bul (ülke/kategori filtresi opsiyonel). */
    suspend fun searchStations(
        query: String,
        limit: Int = 100,
        countryCode: String? = null
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val result = api.searchStations(query, limit, countryCode = countryCode)
        val stations = result.getOrElse { throw it }
        Result.success(stations.map { it.toRadioStation() }.filter { it.url.isNotBlank() })
    }

    /** Favori istasyonların tam detaylarını getir (API'den UUID ile). */
    suspend fun getFavoriteStationsDetails(): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val favIds = _favoritesCache.toList()
        if (favIds.isEmpty()) return@withContext Result.success(emptyList())

        val stations = mutableListOf<RadioStation>()
        for (uuid in favIds) {
            val result = api.getStationByUuid(uuid)
            result.onSuccess { station ->
                station?.let { stations += it.toRadioStation() }
            }
        }
        Result.success(stations.filter { it.url.isNotBlank() })
    }
}

/** RadioBrowserStation -> RadioStation dönüşümü. */
private fun RadioBrowserStation.toRadioStation(): RadioStation {
    // Benzersiz ID: stationuuid kullan
    val id = stationUuid
    // İsim
    val name = this.name
    // Tür/Şehir: etiketler + ülke + eyalet
    val genreParts = mutableListOf<String>()
    val tagsList = tags?.let { it.split(",").map { it.trim() }.filter { it.isNotBlank() } } ?: emptyList()
    if (tagsList.isNotEmpty()) {
        genreParts += tagsList.take(2)
    }
    if (state?.isNotBlank() == true) genreParts += state!!
    if (country?.isNotBlank() == true) genreParts += country!!
    val genre = genreParts.joinToString(" · ")
    // URL
    val url = playableUrl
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