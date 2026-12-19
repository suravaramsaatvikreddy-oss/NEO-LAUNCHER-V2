package com.neo.launcher.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore

/** Resolves the system's default Phone / Messages / Camera / Browser for the automatic dock. */
object DefaultApps {

    fun resolveDockDefault(context: Context, slot: Int): String? {
        val pm = context.packageManager
        val intent: Intent = when (slot) {
            0 -> Intent(Intent.ACTION_DIAL)
            1 -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            2 -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            3 -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
            else -> return null
        }
        val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val pkg = resolved?.activityInfo?.packageName
        if (pkg != null && pkg != "android") return pkg
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo?.packageName }
            .firstOrNull { it != null && it != "android" }
    }
}
