package com.neo.launcher.utils

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import com.neo.launcher.models.AppInfo
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Small, bounded, off-main-thread icon loader shared by the home screen and the drawer. */
object IconLoader {

    private val executor = ThreadPoolExecutor(
        2, 2, 20L, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>()
    ).apply { allowCoreThreadTimeOut(true) }

    private val handler = Handler(Looper.getMainLooper())

    private val maxBytes: Int =
        (Runtime.getRuntime().maxMemory() / 16L).toInt().coerceIn(1024 * 1024, 6 * 1024 * 1024)

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** Greyscale filter used for the monochrome icon look. */
    val monoFilter: ColorMatrixColorFilter =
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    fun clear() {
        cache.evictAll()
    }

    fun load(app: AppInfo, sizePx: Int, target: ImageView) {
        val key = app.packageName + "/" + app.activityName + "@" + sizePx
        target.tag = key
        val cached = cache.get(key)
        if (cached != null) {
            target.setImageBitmap(cached)
            return
        }
        target.setImageDrawable(null)
        val pm = target.context.applicationContext.packageManager
        executor.execute {
            val bitmap = try {
                val drawable = pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(Canvas(bmp))
                bmp
            } catch (e: Exception) {
                null
            }
            if (bitmap != null) {
                cache.put(key, bitmap)
                handler.post {
                    if (target.tag == key) target.setImageBitmap(bitmap)
                }
            }
        }
    }
}
