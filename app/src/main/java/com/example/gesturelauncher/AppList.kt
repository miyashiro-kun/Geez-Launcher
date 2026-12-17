package com.example.gesturelauncher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout

data class AppItem(val pkg: String, val label: String, val icon: Drawable?)

object AppRepo {
    fun load(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}

class AppAdapter(
    private val ctx: Context,
    private val trailing: ((AppItem) -> View?)?,
    private val onClick: (AppItem) -> Unit
) : BaseAdapter() {

    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()

    fun setItems(l: List<AppItem>) { all = l; shown = l; notifyDataSetChanged() }

    fun filter(q: String) {
        val s = q.trim()
        shown = if (s.isEmpty()) all else all.filter { it.label.contains(s, ignoreCase = true) }
        notifyDataSetChanged()
    }

    fun refresh() = notifyDataSetChanged()

    override fun getCount() = shown.size
    override fun getItem(position: Int) = shown[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val item = shown[position]
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.shape(Ui.CARD, 20.dp(ctx).toFloat(), Ui.STROKE, 1.dp(ctx))
            setPadding(14.dp(ctx), 10.dp(ctx), 14.dp(ctx), 10.dp(ctx))
            layoutParams = AbsListView.LayoutParams(-1, -2)
            setOnClickListener { onClick(item) }
            pressable()
        }
        val icon = ImageView(ctx).apply { setImageDrawable(item.icon) }
        row.addView(icon, LinearLayout.LayoutParams(44.dp(ctx), 44.dp(ctx)))
        row.addView(Ui.tv(ctx, item.label, 16f).apply { setPadding(16.dp(ctx), 0, 8.dp(ctx), 0); maxLines = 1 },
            LinearLayout.LayoutParams(0, -2, 1f))
        trailing?.invoke(item)?.let { row.addView(it) }
        return row
    }
}
