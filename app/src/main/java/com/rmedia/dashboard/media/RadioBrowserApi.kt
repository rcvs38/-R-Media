package com.rmedia.dashboard.media

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Radio-Browser API istemcisi (https://de1.api.radio-browser.info)
 * 
 * Dünyanın her yerindeki resmi radyo istasyonlarını ücretsiz ve anahtarsız çeker.
 * Resmi dokümantasyon: https://api.radio-browser.info/
 */
class RadioBrowserApi(private val client: OkHttpClient, private val gson: Gson) {

    companion object {
        /** Varsayılan API uç noktası (Almanya sunucusu - hızlı ve güvenilir). */
        const val BASE_URL = "https://de1.api.radio-browser.info/json"
        
        /** Kullanıcı ajanı - API'nin gerektirdiği formatta. */
        const val USER_AGENT = "R-Media/1.1.0 (contact: rmedia@example.com)"
    }

    /** Ülke koduna göre istasyonları getirir. */
    suspend fun getStationsByCountry(
        countryCode: String,
        limit: Int = 200,
        hideBroken: Boolean = true,
        orderBy: String = "clickcount",
        reverse: Boolean = true
    ): Result<List<RadioBrowserStation>> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/stations/bycountry/$countryCode?limit=$limit&hidebroken=${hideBroken.toString().lowercase()}&order=$orderBy&reverse=${reverse.toString().lowercase()}"
        fetchStations(url)
    }

    /** Kategoriye (tag) göre istasyonları getirir. */
    suspend fun getStationsByTag(
        tag: String,
        limit: Int = 200,
        hideBroken: Boolean = true,
        orderBy: String = "clickcount",
        reverse: Boolean = true
    ): Result<List<RadioBrowserStation>> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/stations/bytag/$tag?limit=$limit&hidebroken=${hideBroken.toString().lowercase()}&order=$orderBy&reverse=${reverse.toString().lowercase()}"
        fetchStations(url)
    }

    /** Arama sorgusuna göre istasyonları getirir. */
    suspend fun searchStations(
        query: String,
        limit: Int = 100,
        hideBroken: Boolean = true,
        countryCode: String? = null,
        languageCode: String? = null
    ): Result<List<RadioBrowserStation>> = withContext(Dispatchers.IO) {
        val encodedQuery = query.replace(" ", "%20")
        var url = "$BASE_URL/stations/search?name=$encodedQuery&limit=$limit&hidebroken=${hideBroken.toString().lowercase()}"
        if (countryCode != null && countryCode.isNotBlank()) {
            url += "&countrycode=$countryCode"
        }
        if (languageCode != null && languageCode.isNotBlank()) {
            url += "&language=$languageCode"
        }
        fetchStations(url)
    }

    /** En popüler (en çok tıklanan) istasyonları getirir. */
    suspend fun getTopStations(
        limit: Int = 100,
        hideBroken: Boolean = true
    ): Result<List<RadioBrowserStation>> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/stations/topclicks/$limit?hidebroken=${hideBroken.toString().lowercase()}"
        fetchStations(url)
    }

    /** Belirli bir UUID'e sahip istasyonu getirir. */
    suspend fun getStationByUuid(uuid: String): Result<RadioBrowserStation?> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/stations/byuuid/$uuid"
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: return@withContext Result.failure(Exception("Boş yanıt"))
            val array = gson.fromJson(body, Array<RadioBrowserStation>::class.java)
            Result.success(array.toList().firstOrNull())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchStations(url: String): Result<List<RadioBrowserStation>> {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@fetchStations Result.failure(Exception("HTTP ${response.code}"))
            val body = response.body?.string() ?: return@fetchStations Result.failure(Exception("Boş yanıt"))
            val array = gson.fromJson(body, Array<RadioBrowserStation>::class.java)
            Result.success(array.toList())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Radio-Browser API'den gelen ham istasyon verisi.
 * API dokümantasyonuna göre alanlar: https://api.radio-browser.info/#/stations/getStationsByCountry
 */
data class RadioBrowserStation(
    @SerializedName("stationuuid") val stationUuid: String,
    @SerializedName("name") val name: String,
    @SerializedName("url") val url: String,
    @SerializedName("url_resolved") val urlResolved: String?,
    @SerializedName("homepage") val homepage: String?,
    @SerializedName("favicon") val favicon: String?,
    @SerializedName("tags") val tags: String?,
    @SerializedName("country") val country: String?,
    @SerializedName("countrycode") val countryCode: String?,
    @SerializedName("state") val state: String?,
    @SerializedName("language") val language: String?,
    @SerializedName("languagecodes") val languageCodes: String?,
    @SerializedName("votes") val votes: Int?,
    @SerializedName("lastchangetime") val lastChangeTime: String?,
    @SerializedName("lastchangetime_iso8601") val lastChangeTimeIso8601: String?,
    @SerializedName("codec") val codec: String?,
    @SerializedName("bitrate") val bitrate: Int?,
    @SerializedName("hls") val hls: Int?,
    @SerializedName("lastcheckok") val lastCheckOk: Int?,
    @SerializedName("lastchecktime") val lastCheckTime: String?,
    @SerializedName("lastchecktime_iso8601") val lastCheckTimeIso8601: String?,
    @SerializedName("lastlocalchecktime") val lastLocalCheckTime: String?,
    @SerializedName("lastlocalchecktime_iso8601") val lastLocalCheckTimeIso8601: String?,
    @SerializedName("clickcount") val clickCount: Long?,
    @SerializedName("clicktrend") val clickTrend: Int?,
    @SerializedName("ssl_error") val sslError: Int?
) {
    /** Çalan URL: çözümlenmiş varsa onu, yoksa orijinal URL. */
    val playableUrl: String = urlResolved?.takeIf { it.isNotBlank() } ?: url

    /** Ülke bayrağı emojisi (basit harita). */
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

    /** Bit hızı formatlı string (örn. "128 kbps"). */
    val bitrateDisplay: String = bitrate?.let { "$it kbps" } ?: "N/A"

    /** Etiketleri liste olarak döndür. */
    val tagList: List<String> = tags?.let { it.split(",").map { it.trim() }.filter { it.isNotBlank() } } ?: emptyList()

    /** Ana tür/genre (ilk etiket). */
    val primaryGenre: String = tagList.firstOrNull() ?: country ?: "Radyo"
}

/** API istemcisi oluşturucu (DI için). */
fun createRadioBrowserApi(): RadioBrowserApi {
    val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
    val gson = Gson()
    return RadioBrowserApi(client, gson)
}