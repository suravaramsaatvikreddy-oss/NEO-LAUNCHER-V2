package com.neo.launcher.utils

import android.content.Context
import androidx.appcompat.app.AlertDialog
import com.neo.launcher.R
import com.neo.launcher.models.AppInfo

sealed class PickResult {
    object Clear : PickResult()
    object Auto : PickResult()
    class Chosen(val app: AppInfo) : PickResult()
}

object AppPicker {

    fun show(
        context: Context,
        title: String,
        apps: List<AppInfo>,
        allowAuto: Boolean,
        onResult: (PickResult) -> Unit
    ) {
        val labels = ArrayList<String>()
        labels.add("[ CLEAR SLOT ]")
        if (allowAuto) labels.add("[ AUTOMATIC ]")
        val offset = labels.size
        for (app in apps) labels.add(app.label)

        AlertDialog.Builder(context, R.style.Theme_Neo_Dialog)
            .setTitle(title)
            .setItems(labels.toTypedArray()) { _, which ->
                when {
                    which == 0 -> onResult(PickResult.Clear)
                    allowAuto && which == 1 -> onResult(PickResult.Auto)
                    else -> onResult(PickResult.Chosen(apps[which - offset]))
                }
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }
}
