package com.neo.launcher.models

import java.util.Locale

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String
) {
    val labelLower: String = label.lowercase(Locale.getDefault())

    /** First letters of each word, e.g. "Google Maps" -> "gm", used for quick search. */
    val initials: String = labelLower.split(' ', '-', '_', '.')
        .filter { it.isNotEmpty() }
        .map { it[0] }
        .joinToString("")
}
