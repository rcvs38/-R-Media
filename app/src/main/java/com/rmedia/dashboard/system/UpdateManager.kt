package com.rmedia.dashboard.system

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * GitHub Releases tabanlı uygulama içi güncelleme yöneticisi.
 *
 * - GitHub API (https://api.github.com/repos/rcvs38/-R-Media/releases/latest) üzerinden en son sürümü kontrol eder.
 * - Mevcut sürümden daha yeni bir sürüm varsa APK indirir.
 * - İndirme ilerlemesini callback ile bildirir.
 * - İndirme tamamlandığında FileProvider + Intent.ACTION_VIEW ile sistem paket yükleyicisini açar.
 */
class UpdateManager private constructor(
    private val context: Context,
    private val githubOwner: String,
    private val githubRepo: String,
    private val currentVersionName: String,
    private val currentVersionCode: Int
) {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaTypeOrNull()

    data class ReleaseInfo(
        val tagName: String,
        val versionName: String,
        val versionCode: Int,
        val releaseNotes: String,
        val apkDownloadUrl: String,
        val publishedAt: String,
        val isPrerelease: Boolean
    )

    sealed interface UpdateResult {
        data class UpdateAvailable(val release: ReleaseInfo) : UpdateResult
        object UpToDate : UpdateResult
        data class Error(val message: String) : UpdateResult
    }

    /** GitHub Releases API'den en son sürüm bilgisini çeker. */
    suspend fun checkForUpdate(): UpdateResult = withContext(Dispatchers.IO) {
        try {
            val apiUrl = "https://api.github.com/repos/$githubOwner/$githubRepo/releases/latest"
            val request = Request.Builder()
                .url(apiUrl)
                .addHeader("Accept", "application/vnd.github.v3+json")
                .addHeader("User-Agent", "R-Media-UpdateManager")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateResult.Error("GitHub API hatası: ${response.code} ${response.message}")
                }
                val body = response.body?.string() ?: return@withContext UpdateResult.Error("Boş yanıt alındı")
                parseReleaseJson(body)
            }
        } catch (e: Exception) {
            UpdateResult.Error("Güncelleme kontrolü başarısız: ${e.message}")
        }
    }

    private fun parseReleaseJson(json: String): UpdateResult {
        try {
            val jsonObj = org.json.JSONObject(json)

            val tagName = jsonObj.getString("tag_name")
            val releaseNotes = jsonObj.getString("body")
            val publishedAt = jsonObj.getString("published_at")
            val isPrerelease = jsonObj.getBoolean("prerelease")

            // APK asset'ini bul
            val assets = jsonObj.getJSONArray("assets")
            var apkDownloadUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.getString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkDownloadUrl = asset.getString("browser_download_url")
                    break
                }
            }
            if (apkDownloadUrl.isBlank()) {
                return UpdateResult.Error("Release'de APK dosyası bulunamadı")
            }

            // Versiyon bilgilerini çıkar (tag_name: v1.0.0 veya 1.0.0 formatında olabilir)
            val versionName = tagName.removePrefix("v").removePrefix("V")
            val versionCode = versionNameToCode(versionName)

            val release = ReleaseInfo(
                tagName = tagName,
                versionName = versionName,
                versionCode = versionCode,
                releaseNotes = if (releaseNotes.isBlank()) "Yayın notu yok." else releaseNotes,
                apkDownloadUrl = apkDownloadUrl,
                publishedAt = publishedAt,
                isPrerelease = isPrerelease
            )

            // Versiyon karşılaştırması
            if (versionCode > currentVersionCode) {
                return UpdateResult.UpdateAvailable(release)
            } else {
                return UpdateResult.UpToDate
            }
        } catch (e: Exception) {
            return UpdateResult.Error("JSON ayrıştırma hatası: ${e.message}")
        }
    }

    private fun versionNameToCode(versionName: String): Int {
        // "1.0.0" -> 10000, "1.2.3" -> 10203 formatında basit bir kod üretimi
        val parts = versionName.split(".").map { it.toIntOrNull() ?: 0 }
        var code = 0
        for ((index, part) in parts.withIndex()) {
            code = code * 100 + part
        }
        // Eksik basamakları doldur (örn. 1.0 -> 10000)
        while (parts.size < 3) {
            code *= 100
        }
        return code
    }

    /**
     * APK'yı indirir ve kurulum için Intent döndürür.
     * progressCallback: (indirilenBaytoplamBayt, toplamBayt) -> Unit
     */
    suspend fun downloadAndPrepareInstall(
        release: ReleaseInfo,
        progressCallback: (Long, Long) -> Unit
    ): Result<Intent> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .addHeader("Accept", "application/vnd.android.package-archive")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(Exception("İndirme hatası: ${response.code} ${response.message}"))
                }

                val body = response.body ?: return@withContext Result.failure(Exception("Boş yanıt gövdesi"))
                val contentLength = body.contentLength()
                val fileName = "R-Media-${release.versionName}.apk"

                // Cache dizinine kaydet
                val cacheDir = File(context.cacheDir, "updates")
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val apkFile = File(cacheDir, fileName)

                var downloaded = 0L
                val source = body.byteStream()
                val sink = FileOutputStream(apkFile)
                val buffer = ByteArray(8192)
                var read: Int
                while (source.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    downloaded += read
                    progressCallback(downloaded, contentLength)
                }
                sink.flush()
                sink.close()
                source.close()

                // FileProvider URI'si oluştur
                val apkUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )

                // Kurulum Intent'i
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }

                // Intent'in işlenebilir olup olmadığını kontrol et
                if (installIntent.resolveActivity(context.packageManager) == null) {
                    return@withContext Result.failure(Exception("Paket yükleyici bulunamadı"))
                }

                Result.success(installIntent)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: UpdateManager? = null

        fun getInstance(
            context: Context,
            githubOwner: String = "rcvs38",
            githubRepo: String = "-R-Media",
            currentVersionName: String = "1.0.0",
            currentVersionCode: Int = 1
        ): UpdateManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: UpdateManager(
                    context.applicationContext,
                    githubOwner,
                    githubRepo,
                    currentVersionName,
                    currentVersionCode
                ).also { INSTANCE = it }
            }
        }

        fun resetInstance() {
            INSTANCE = null
        }
    }
}