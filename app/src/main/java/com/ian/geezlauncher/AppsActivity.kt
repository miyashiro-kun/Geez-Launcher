package com.ian.geezlauncher

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton

/** Layar "Lihat aplikasi": pencarian, buka aplikasi, dan pintasan untuk membuat gestur. */
class AppsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private lateinit var adapter: AppAdapter
    private val registered = HashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(context), 4.dp(context), 16.dp(context), 0)
        }
        val search = Ui.search(this)
        col.addView(search.layout, Ui.lp(-1, -2, b = 12.dp(this)))

        adapter = AppAdapter(this, { item -> trailingFor(item) }) { item ->
            val i = packageManager.getLaunchIntentForPackage(item.pkg)
            if (i != null) startActivity(i) else Toast.makeText(this, I18n.t("apps.cant_open"), Toast.LENGTH_SHORT).show()
        }
        adapter.onLongClick = { item -> showAppMenu(item) }
        val lv = ListView(this).apply {
            divider = ColorDrawable(Color.TRANSPARENT)
            dividerHeight = 8.dp(context)
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, 0, 0, 24.dp(context))
            selector = ColorDrawable(Color.TRANSPARENT)
            this.adapter = this@AppsActivity.adapter
        }
        col.addView(lv, Ui.lp(-1, 0, 1f))
        val root = Ui.screen(this, I18n.t("apps.title"), I18n.t("apps.loading"), col)
        setContentView(root)
        val subtitle = findSubtitle(root)
        Ui.stagger(listOf(search.layout, lv), 80L)

        search.edit.doAfterTextChanged { adapter.filter(it?.toString() ?: "") }

        Thread {
            val apps = AppRepo.load(this)
            runOnUiThread {
                adapter.setItems(apps)
                subtitle?.text = I18n.t("apps.count", apps.size)
            }
        }.start()
    }

    /** Menu tahan lama: info aplikasi (dari sana juga bisa dicopot) dan pintasan gestur. */
    private fun showAppMenu(item: AppItem) {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, item.label), Ui.lp(-1, -2, b = 16.dp(this)))
            col.addView(Ui.button(this, I18n.t("apps.info"), Ui.Btn.TONAL, R.drawable.ic_info) {
                dismiss()
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + item.pkg)))
                } catch (_: Exception) {
                    Toast.makeText(this, I18n.t("apps.cant_open"), Toast.LENGTH_SHORT).show()
                }
            }, Ui.lp(-1, -2, b = 8.dp(this)))
            col.addView(Ui.button(this, I18n.t("apps.gesture"), Ui.Btn.FILLED, R.drawable.ic_add) {
                dismiss()
                startActivity(Intent(this, RegisterGestureActivity::class.java)
                    .putExtra(RegisterGestureActivity.EXTRA_PKG, item.pkg)
                    .putExtra(RegisterGestureActivity.EXTRA_LABEL, item.label))
            }, Ui.lp(-1, -2))
        }
    }

    /** Teks muted pertama pada header layar. */
    private fun findSubtitle(root: View): TextView? {
        val header = (root as LinearLayout).getChildAt(0) as LinearLayout
        val tcol = header.getChildAt(1) as LinearLayout
        return tcol.getChildAt(1) as? TextView
    }

    override fun onResume() {
        super.onResume()
        registered.clear()
        for (e in store.all()) registered.add(e.pkg)
        if (::adapter.isInitialized) adapter.refresh()
    }

    private fun trailingFor(item: AppItem): View {
        if (item.pkg in registered) {
            return Ui.badge(this, I18n.t("apps.has_gesture"))
        }
        val b: MaterialButton = Ui.button(this, I18n.t("apps.gesture"), Ui.Btn.TONAL, R.drawable.ic_add) {
            startActivity(Intent(this, RegisterGestureActivity::class.java)
                .putExtra(RegisterGestureActivity.EXTRA_PKG, item.pkg)
                .putExtra(RegisterGestureActivity.EXTRA_LABEL, item.label))
        }
        b.minHeight = 40.dp(this)
        b.insetTop = 0
        b.insetBottom = 0
        return b
    }
}
