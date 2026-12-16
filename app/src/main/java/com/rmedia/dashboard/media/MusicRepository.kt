package com.rmedia.dashboard.media

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class RemovableVolume(
    val id: String,
    val uuid: String?,
    val path: String?,
    val source: MusicSource,
    val description: String
)

/** Telefon / USB / SD karttan bulunan gerçek video dosyası. */
data class VideoTrack(
    val id: String,
    val title: String,
    val durationMs: Long,
    val uri: Uri,
    val source: MusicSource = MusicSource.PHONE
) {
    val displayName: String get() = title
}

private val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "flac", "wav", "m4a", "ogg")
private val SUPPORTED_VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "avi")

/**
 * Gerçek müzik dosyalarını StorageManager (çıkarılabilir USB / SD kart birimleri) ve
 * MediaStore (ses kayıtları) üzerinden bulur. Kopyalama yapmaz; içerik URI'ları döndürür.
 */
class MusicRepository(context: Context) {

    private val appContext = context.applicationContext

    /** Takılı, bağlanmış USB ve SD kart birimlerini StorageManager'dan okur. */
    fun removableVolumes(): List<RemovableVolume> {
        val manager = appContext.getSystemService(StorageManager::class.java) ?: return emptyList()
        return runCatching {
            manager.storageVolumes.mapNotNull { volume ->
                if (volume.isPrimary || !volume.isRemovable) return@mapNotNull null
                if (volume.state != Environment.MEDIA_MOUNTED) return@mapNotNull null
                val description = runCatching { volume.getDescription(appContext) }.getOrNull().orEmpty()
                val source = classifyVolume(description)
                RemovableVolume(
                    id = volume.uuid ?: description.ifBlank { volume.toString() },
                    uuid = volume.uuid,
                    path = volumePath(volume),
                    source = source,
                    description = description
                )
            }
        }.getOrElse { emptyList() }
    }

    /** Belirtilen kaynaktaki (Telefon / USB / SD Kart) tüm çalınabilir parçaları döndürür. */
    suspend fun loadTracks(source: MusicSource): List<Track> = withContext(Dispatchers.IO) {
        when (source) {
            MusicSource.PHONE -> loadPhoneTracks()
            MusicSource.USB, MusicSource.SD -> loadRemovableTracks(source)
        }
    }

    /** Belirtilen kaynaktaki (Telefon / USB / SD Kart) tüm video dosyalarını döndürür. */
    suspend fun loadVideos(source: MusicSource): List<VideoTrack> = withContext(Dispatchers.IO) {
        when (source) {
            MusicSource.PHONE -> loadPhoneVideos()
            MusicSource.USB, MusicSource.SD -> loadRemovableVideos(source)
        }
    }

    private fun loadPhoneTracks(): List<Track> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        return queryAudio(collection, selection = null, selectionArgs = null, source = MusicSource.PHONE)
    }

    private fun loadRemovableTracks(source: MusicSource): List<Track> {
        val volumes = removableVolumes().filter { it.source == source }
        if (volumes.isEmpty()) return emptyList()

        val collected = LinkedHashMap<Uri, Track>()
        for (volume in volumes) {
            val tracks = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                loadVolumeApi29(volume, source)
            } else {
                loadVolumeLegacy(volume, source)
            }
            tracks.forEach { collected.putIfAbsent(it.uri, it) }
        }

        val collator = Collator.getInstance(Locale("tr", "TR")).apply { strength = Collator.PRIMARY }
        return collected.values.sortedWith { a, b ->
            val byTitle = collator.compare(a.title, b.title)
            if (byTitle != 0) byTitle else collator.compare(a.artist, b.artist)
        }
    }

    private fun loadVolumeApi29(volume: RemovableVolume, source: MusicSource): List<Track> {
        val uuid = volume.uuid ?: return emptyList()
        val volumeName = runCatching {
            MediaStore.getExternalVolumeNames(appContext).firstOrNull { it.equals(uuid, ignoreCase = true) }
        }.getOrNull() ?: uuid
        val collection = runCatching { MediaStore.Audio.Media.getContentUri(volumeName) }.getOrNull()
            ?: return emptyList()
        return runCatching {
            queryAudio(collection, selection = null, selectionArgs = null, source = source)
        }.getOrElse { emptyList() }
    }

    private fun loadVolumeLegacy(volume: RemovableVolume, source: MusicSource): List<Track> {
        val path = volume.path ?: return emptyList()
        @Suppress("DEPRECATION")
        val dataColumn = MediaStore.Audio.Media.DATA
        return runCatching {
            queryAudio(
                collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                selection = "$dataColumn LIKE ?",
                selectionArgs = arrayOf("$path/%"),
                source = source
            )
        }.getOrElse { emptyList() }
    }

    private fun queryAudio(
        collection: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
        source: MusicSource
    ): List<Track> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DISPLAY_NAME
        )

        // IS_MUSIC filtresi bazı cihazlarda flac/wav/ogg dosyalarını dışarıda bırakır;
        // bunun yerine desteklenen uzantıları (mp3, flac, wav, m4a, ogg) doğrudan tararız.
        val effectiveSelection = selection
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val tracks = ArrayList<Track>()
        var cursor: Cursor? = null
        try {
            cursor = appContext.contentResolver.query(
                collection,
                projection,
                effectiveSelection,
                selectionArgs,
                sortOrder
            )
            if (cursor == null) return emptyList()

            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val displayIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.getString(displayIndex)?.trim().orEmpty()
                val extension = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                if (extension.isNotBlank() && extension !in SUPPORTED_AUDIO_EXTENSIONS) continue
                val title = cursor.getString(titleIndex)?.trim().orEmpty()
                    .ifBlank { displayName.substringBeforeLast('.')?.trim().orEmpty() }
                    .ifBlank { "Bilinmeyen parça" }
                val artistRaw = cursor.getString(artistIndex)?.trim().orEmpty()
                val artist = if (artistRaw.isBlank() || artistRaw.equals("<unknown>", true)) {
                    "Bilinmeyen sanatçı"
                } else {
                    artistRaw
                }
                val album = cursor.getString(albumIndex)?.trim().orEmpty()
                val duration = cursor.getLong(durationIndex).coerceAtLeast(0L)
                // Çok kısa bildirim/uyarı seslerini listeleme.
                if (duration in 1..4_999) continue

                tracks += Track(
                    id = "ms:$uri",
                    title = title,
                    artist = artist,
                    album = if (album.equals("<unknown>", true)) "" else album,
                    durationMs = duration,
                    uri = uri,
                    source = source,
                    isDemo = false
                )
            }
        } finally {
            cursor?.close()
        }
        return tracks
    }

    // ------------------------------------------------------------------ Videolar

    private fun loadPhoneVideos(): List<VideoTrack> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        return queryVideo(collection, selection = null, selectionArgs = null, source = MusicSource.PHONE)
    }

    private fun loadRemovableVideos(source: MusicSource): List<VideoTrack> {
        val volumes = removableVolumes().filter { it.source == source }
        if (volumes.isEmpty()) return emptyList()

        val collected = LinkedHashMap<Uri, VideoTrack>()
        for (volume in volumes) {
            val videos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val uuid = volume.uuid ?: continue
                val volumeName = runCatching {
                    MediaStore.getExternalVolumeNames(appContext).firstOrNull { it.equals(uuid, ignoreCase = true) }
                }.getOrNull() ?: uuid
                val collection = runCatching { MediaStore.Video.Media.getContentUri(volumeName) }.getOrNull()
                    ?: continue
                runCatching {
                    queryVideo(collection, selection = null, selectionArgs = null, source = source)
                }.getOrElse { emptyList() }
            } else {
                val path = volume.path ?: continue
                @Suppress("DEPRECATION")
                val dataColumn = MediaStore.Video.Media.DATA
                runCatching {
                    queryVideo(
                        collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        selection = "$dataColumn LIKE ?",
                        selectionArgs = arrayOf("$path/%"),
                        source = source
                    )
                }.getOrElse { emptyList() }
            }
            videos.forEach { collected.putIfAbsent(it.uri, it) }
        }

        val collator = Collator.getInstance(Locale("tr", "TR")).apply { strength = Collator.PRIMARY }
        return collected.values.sortedWith { a, b -> collator.compare(a.title, b.title) }
    }

    private fun queryVideo(
        collection: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
        source: MusicSource
    ): List<VideoTrack> {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DISPLAY_NAME
        )
        val sortOrder = "${MediaStore.Video.Media.TITLE} COLLATE NOCASE ASC"
        val videos = ArrayList<VideoTrack>()
        var cursor: Cursor? = null
        try {
            cursor = appContext.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )
            if (cursor == null) return emptyList()

            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val durationIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val displayIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.getString(displayIndex)?.trim().orEmpty()
                val extension = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                if (extension.isNotBlank() && extension !in SUPPORTED_VIDEO_EXTENSIONS) continue
                val title = cursor.getString(titleIndex)?.trim().orEmpty()
                    .ifBlank { displayName.substringBeforeLast('.')?.trim().orEmpty() }
                    .ifBlank { "Bilinmeyen video" }
                val duration = cursor.getLong(durationIndex).coerceAtLeast(0L)
                videos += VideoTrack(
                    id = "vid:$uri",
                    title = title,
                    durationMs = duration,
                    uri = uri,
                    source = source
                )
            }
        } catch (_: Exception) {
            return videos
        } finally {
            cursor?.close()
        }
        return videos
    }

    private fun classifyVolume(description: String): MusicSource {
        val d = description.lowercase(Locale("tr", "TR"))
        return when {
            d.contains("usb") || d.contains("otg") -> MusicSource.USB
            else -> MusicSource.SD
        }
    }

    private fun volumePath(volume: StorageVolume): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return runCatching { volume.directory?.absolutePath }.getOrNull()
        }
        return runCatching {
            val method = StorageVolume::class.java.getMethod("getPathFile")
            (method.invoke(volume) as? java.io.File)?.absolutePath
        }.getOrNull() ?: runCatching {
            val method = StorageVolume::class.java.getMethod("getPath")
            method.invoke(volume) as? String
        }.getOrNull()
    }
}
