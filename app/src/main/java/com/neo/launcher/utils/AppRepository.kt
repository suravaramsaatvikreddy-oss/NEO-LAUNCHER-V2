package com.neo.launcher.utils

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.neo.launcher.models.AppInfo
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Loads and caches launchable apps via PackageManager (uses the manifest <queries> declaration). */
object AppRepository {

    private val executor = ThreadPoolExecutor(
        1, 1, 20L, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>()
    ).apply { allowCoreThreadTimeOut(true) }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var cache: List<AppInfo>? = null

    fun invalidate() {
        cache = null
    }

    /** Must be called on the main thread; the callback is always invoked on the main thread. */
    fun loadApps(context: Context, callback: (List<AppInfo>) -> Unit) {
        val cached = cache
        if (cached != null) {
            callback(cached)
            return
        }
        val appContext = context.applicationContext
        executor.execute {
            val list = queryApps(appContext)
            cache = list
            mainHandler.post { callback(list) }
        }
    }

    private fun queryApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val out = ArrayList<AppInfo>(results.size)
        for (ri in results) {
            val ai = ri.activityInfo ?: continue
            if (ai.packageName == context.packageName) continue
            if (!seen.add(ai.packageName + "/" + ai.name)) continue
            val label = ri.loadLabel(pm).toString().trim()
            out.add(AppInfo(if (label.isEmpty()) ai.packageName else label, ai.packageName, ai.name))
        }
        out.sortWith(
            compareBy<AppInfo> { it.label.lowercase(Locale.getDefault()) }.thenBy { it.packageName }
        )
        return out
    }

    fun findByPackage(apps: List<AppInfo>, packageName: String?): AppInfo? {
        if (packageName.isNullOrEmpty()) return null
        return apps.firstOrNull { it.packageName == packageName }
    }

    fun launch(context: Context, app: AppInfo, options: Bundle? = null): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try {
            context.startActivity(intent, options)
            LaunchStats.record(context, app.packageName)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }
}
