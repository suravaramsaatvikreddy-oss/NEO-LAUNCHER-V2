package com.neo.launcher.utils

import android.content.Context
import android.content.Intent
import android.widget.Toast

fun Context.dpF(value: Float): Float = value * resources.displayMetrics.density

fun Context.dpI(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

fun Context.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

object Wallpapers {
    /** Opens the system wallpaper chooser, if the device provides one. */
    fun openPicker(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_SET_WALLPAPER)
            context.startActivity(Intent.createChooser(intent, "Wallpaper"))
        } catch (e: Exception) {
            context.toast("No wallpaper picker available on this device")
        }
    }
}
