package com.rmedia.dashboard.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/** Telefonda yükü olan, uygulama çekmecesinde görünen tüm uygulamaları listeler. */
class InstalledAppsRepository(context: Context) {

    private val appContext = context.applicationContext

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = appContext.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }

            val ownPackage = appContext.packageName
            val seen = HashSet<String>()
            val apps = ArrayList<InstalledApp>(resolved.size)
            for (info in resolved) {
                val activityInfo = info.activityInfo ?: continue
                val pkg = activityInfo.packageName ?: continue
                if (pkg == ownPackage || !seen.add(pkg)) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                apps += InstalledApp(pkg, label)
            }

            val collator = Collator.getInstance(Locale("tr", "TR")).apply {
                strength = Collator.PRIMARY
            }
            apps.sortWith { a, b ->
                val byLabel = collator.compare(a.label, b.label)
                if (byLabel != 0) byLabel else a.packageName.compareTo(b.packageName)
            }
            apps
        }.getOrElse { emptyList() }
    }
}
