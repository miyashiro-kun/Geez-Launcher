package com.example.gesturelauncher

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged

/** Layar "Lihat aplikasi": pencarian, buka aplikasi, dan pintasan untuk membuat gestur. */
class AppsActivity : Activity() {

    private lateinit var store: GestureStore
    private lateinit var adapter: AppAdapter
    private lateinit var subtitle: android.widget.TextView
    private val thumbs = HashMap<String, Bitmap>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(context), 16.dp(context), 20.dp(context), 0)
        }
        col.addView(Ui.tv(this, "Aplikasi", 30f, Ui.TEXT, true))
        subtitle = Ui.tv(this, "Memuat…", 14f, Ui.MUTED).apply { setPadding(0, 4.dp(context), 0, 16.dp(context)) }
        col.addView(subtitle)

        val search = Ui.searchField(this)
        col.addView(search, Ui.lp(-1, -2, b = 14.dp(this)))

        adapter = AppAdapter(this, { item -> trailingFor(item) }) { item ->
            val i = packageManager.getLaunchIntentForPackage(item.pkg)
            if (i != null) startActivity(i) else Toast.makeText(this, "Tidak bisa dibuka", Toast.LENGTH_SHORT).show()
        }
        val lv = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = 10.dp(context)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, 0, 0, 24.dp(context))
            selector = ColorDrawable(Color.TRANSPARENT)
            this.adapter = this@AppsActivity.adapter
        }
        col.addView(lv, Ui.lp(-1, 0, 1f))
        setContentView(Ui.page(this, col))

        search.doAfterTextChanged { adapter.filter(it?.toString() ?: "") }

        Thread {
            val apps = AppRepo.load(this)
            runOnUiThread {
                adapter.setItems(apps)
                subtitle.text = "${apps.size} aplikasi terpasang"
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        thumbs.clear()
        for (e in store.all()) {
            if (e.pkg in thumbs) continue
            val f = store.imageFile(e.id)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.let { thumbs[e.pkg] = it }
        }
        if (::adapter.isInitialized) adapter.refresh()
    }

    private fun trailingFor(item: AppItem): View {
        val bmp = thumbs[item.pkg]
        if (bmp != null) {
            return ImageView(this).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = Ui.shape(0xFF0F1530.toInt(), 12.dp(context).toFloat(), Ui.STROKE, 1.dp(context))
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(42.dp(context), 42.dp(context))
            }
        }
        return Ui.chip(this, "＋ Gestur", true) {
            startActivity(Intent(this, RegisterGestureActivity::class.java)
                .putExtra(RegisterGestureActivity.EXTRA_PKG, item.pkg)
                .putExtra(RegisterGestureActivity.EXTRA_LABEL, item.label))
        }
    }
}
