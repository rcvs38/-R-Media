package com.rmedia.dashboard.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** PackageManager'dan gerçek uygulama ikonlarını yükler ve önbelleğe alır. */
object AppIconLoader {

    private val cache = LruCache<String, ImageBitmap>(128)

    fun load(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawable.toBitmap(width = 96, height = 96)
            bitmap.asImageBitmap().also { cache.put(packageName, it) }
        }.getOrNull()
    }

    fun label(context: Context, packageName: String): String? = runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrNull()
}
