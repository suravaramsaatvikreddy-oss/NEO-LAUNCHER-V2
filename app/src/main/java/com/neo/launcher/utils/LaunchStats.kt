package com.neo.launcher.utils

import android.content.Context
import com.neo.launcher.models.AppInfo

/** Counts launches made through NEO (private, on-device only) to power the "frequent apps" row. */
object LaunchStats {
    private const val FILE = "neo_stats"

    fun record(context: Context, packageName: String) {
        val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        sp.edit().putInt(packageName, sp.getInt(packageName, 0) + 1).apply()
    }

    fun top(context: Context, apps: List<AppInfo>, count: Int, exclude: Set<String>): List<AppInfo> {
        val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return apps
            .filter { !exclude.contains(it.packageName) }
            .distinctBy { it.packageName }
            .map { Pair(it, sp.getInt(it.packageName, 0)) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(count)
            .map { it.first }
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
