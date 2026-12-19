package com.neo.launcher.adapters

import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.neo.launcher.R
import com.neo.launcher.models.AppInfo
import com.neo.launcher.utils.IconLoader

class AppAdapter(
    private val iconSizePx: Int,
    private val verticalPadPx: Int,
    private val monochrome: Boolean,
    private val spanCount: Int,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppAdapter.Holder>() {

    private var items: List<AppInfo> = emptyList()

    /** When true, the first screenful of icons fades and slides in with a small stagger. */
    var playEntrance: Boolean = false

    fun submit(list: List<AppInfo>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        view.setPadding(view.paddingLeft, verticalPadPx, view.paddingRight, verticalPadPx)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = items[position]
        val v = holder.itemView
        holder.label.text = app.label
        val lp = holder.icon.layoutParams
        lp.width = iconSizePx
        lp.height = iconSizePx
        holder.icon.layoutParams = lp
        if (monochrome) holder.icon.setColorFilter(IconLoader.monoFilter) else holder.icon.clearColorFilter()
        IconLoader.load(app, iconSizePx, holder.icon)

        v.animate().cancel()
        v.scaleX = 1f
        v.scaleY = 1f
        if (playEntrance && position < 28) {
            v.alpha = 0f
            v.translationY = iconSizePx * 0.5f
            val delay = ((position % spanCount) + (position / spanCount)) * 22L
            v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(240L).start()
        } else {
            v.alpha = 1f
            v.translationY = 0f
        }

        v.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    view.animate().scaleX(0.9f).scaleY(0.9f).setStartDelay(0L).setDuration(90L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setStartDelay(0L).setDuration(150L).start()
            }
            false
        }
        v.setOnClickListener { onAppClick(app, v) }
        v.setOnLongClickListener {
            onAppLongClick(app)
            true
        }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.app_icon)
        val label: TextView = view.findViewById(R.id.app_label)
    }
}
