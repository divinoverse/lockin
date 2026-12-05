package com.example.blocker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.example.domain.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads installed user-launchable applications using narrow PackageManager intent queries
 * (ACTION_MAIN + CATEGORY_LAUNCHER) without requiring QUERY_ALL_PACKAGES.
 */
class InstalledAppsRepository(private val context: Context) {

    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    private val labelCache = ConcurrentHashMap<String, String>()

    suspend fun loadLaunchableApps(forceRefresh: Boolean = false): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        launcherIntent,
                        PackageManager.ResolveInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, 0)
                }
            }.getOrDefault(emptyList())

            val seen = HashSet<String>()
            val result = ArrayList<InstalledAppInfo>(resolveInfos.size)

            for (ri in resolveInfos) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (!seen.add(pkg)) continue
                if (pkg == context.packageName) continue
                if (BlockingEvaluator.isCriticalSystemPackage(pkg)) continue

                val label = runCatching {
                    ri.loadLabel(pm)?.toString()?.trim().orEmpty()
                }.getOrDefault("").ifEmpty { pkg }

                labelCache[pkg] = label
                val icon = if (!forceRefresh && iconCache.containsKey(pkg)) {
                    iconCache[pkg]
                } else {
                    runCatching { ri.loadIcon(pm)?.toSafeBitmap(96) }.getOrNull()?.also {
                        iconCache[pkg] = it
                    }
                }

                result.add(
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                        categoryHint = inferCategory(pkg, label),
                        icon = icon
                    )
                )
            }
            result.sortBy { it.appName.lowercase() }
            result
        }

    fun getAppLabel(packageName: String): String {
        labelCache[packageName]?.let { return it }
        val pm = context.packageManager
        val label = runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
        }.getOrDefault("").ifEmpty {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        labelCache[packageName] = label
        return label
    }

    fun getAppIcon(packageName: String): Bitmap? {
        iconCache[packageName]?.let { return it }
        return runCatching {
            context.packageManager.getApplicationIcon(packageName).toSafeBitmap(96)
        }.getOrNull()?.also { iconCache[packageName] = it }
    }

    private fun Drawable.toSafeBitmap(sizePx: Int): Bitmap {
        if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
            return if (bitmap.width == sizePx && bitmap.height == sizePx) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, sizePx, sizePx, true)
            }
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bmp
    }

    private fun inferCategory(pkg: String, label: String): String {
        val text = "${pkg.lowercase()} ${label.lowercase()}"
        return when {
            listOf("instagram", "facebook", "twitter", "x.android", "snapchat", "tiktok", "musically",
                "reddit", "threads", "whatsapp", "telegram", "discord", "messenger", "pinterest",
                "linkedin", "wechat", "line.android").any { text.contains(it) } -> "Social"

            listOf("youtube", "netflix", "twitch", "disney", "hulu", "primevideo", "avod",
                "spotify", "vimeo", "crunchyroll", "hotstar", "mxtech", "vlc").any { text.contains(it) } -> "Video"

            listOf("game", "supercell", "roblox", "pubg", "minecraft", "ea.", "riotgames",
                "king.", "niantic", "zynga", "gameloft", "unity", "chess", "genshin").any { text.contains(it) } -> "Games"

            listOf("chrome", "firefox", "opera", "brave", "browser", "edge", "duckduckgo",
                "vivaldi", "sbrowser").any { text.contains(it) } -> "Browsers"

            else -> "General"
        }
    }
}
