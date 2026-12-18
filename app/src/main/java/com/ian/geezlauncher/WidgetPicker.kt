package com.ian.geezlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import androidx.core.widget.doAfterTextChanged

/** Pemilih widget bergaya launcher (pengganti dialog sistem). */
object WidgetPicker {
    private class Item(val info: AppWidgetProviderInfo, val label: String, val app: String)

    fun show(act: Activity, onPick: (AppWidgetProviderInfo) -> Unit) {
        val pm = act.packageManager
        val all = AppWidgetManager.getInstance(act).installedProviders.filter {
            (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 &&
                !(android.os.Build.VERSION.SDK_INT >= 28 &&
                    (it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER) != 0)
        }.map {
            val pkg = it.provider.packageName
            val app = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { pkg }
            Item(it, it.loadLabel(pm), app)
        }.sortedWith(compareBy({ it.app.lowercase() }, { it.label.lowercase() }))
        var shown = all

        Ui.sheet(act) { col, dismiss ->
            col.addView(Ui.headline(act, I18n.t("wp.title")))
            val search = Ui.search(act, I18n.t("wp.search"))
            col.addView(search.layout, Ui.lp(-1, -2, t = 14.dp(act), b = 12.dp(act)))
            val adapter = object : BaseAdapter() {
                override fun getCount() = shown.size
                override fun getItem(position: Int) = shown[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                    val item = shown[position]
                    val row = LinearLayout(act).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        background = Ui.rippleBg(act, Ui.containerHigh(act), 20)
                        setPadding(16.dp(act), 12.dp(act), 16.dp(act), 12.dp(act))
                        layoutParams = AbsListView.LayoutParams(-1, -2)
                        setOnClickListener { dismiss(); onPick(item.info) }
                        pressable()
                    }
                    val icon = item.info.loadIcon(act, act.resources.displayMetrics.densityDpi)
                    row.addView(ImageView(act).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(44.dp(act), 44.dp(act)))
                    val texts = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
                    texts.addView(Ui.body(act, item.label).apply { maxLines = 2 })
                    texts.addView(Ui.muted(act, item.app).apply { maxLines = 1 })
                    row.addView(texts, Ui.lp(0, -2, 1f, l = 16.dp(act)))
                    return row
                }
            }
            val list = ListView(act).apply {
                divider = ColorDrawable(Color.TRANSPARENT)
                dividerHeight = 8.dp(context)
                isVerticalScrollBarEnabled = false
                selector = ColorDrawable(Color.TRANSPARENT)
                isNestedScrollingEnabled = true
                this.adapter = adapter
            }
            col.addView(list, Ui.lp(-1, (act.resources.displayMetrics.heightPixels * 0.55).toInt()))
            search.edit.doAfterTextChanged {
                val q = it?.toString()?.trim() ?: ""
                shown = all.filter { i -> i.label.contains(q, true) || i.app.contains(q, true) }
                adapter.notifyDataSetChanged()
            }
        }
    }
}
