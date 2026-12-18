package com.ian.geezlauncher

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton

class RegisterGestureActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LABEL = "label"
    }

    private lateinit var store: GestureStore
    private lateinit var canvas: GestureCanvasView
    private lateinit var saveBtn: MaterialButton
    private lateinit var status: TextView
    private var presetPkg: String? = null
    private var presetLabel: String? = null
    private lateinit var flash: EdgeFlashView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        presetPkg = intent.getStringExtra(EXTRA_PKG)
        presetLabel = intent.getStringExtra(EXTRA_LABEL)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(context), 4.dp(context), 16.dp(context), 16.dp(context))
        }
        canvas = GestureCanvasView(this)
        col.addView(canvas, Ui.lp(-1, 0, 1f, b = 12.dp(this)))

        status = Ui.muted(this, "").apply { setPadding(8.dp(context), 0, 8.dp(context), 12.dp(context)) }
        col.addView(status)

        val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        row.addView(Ui.iconButton(this, R.drawable.ic_refresh, "Ulangi dari awal", tonal = true) { canvas.clear() },
            Ui.lp(-2, -2, r = 8.dp(this)))
        row.addView(Ui.iconButton(this, R.drawable.ic_undo, "Urungkan goresan terakhir", tonal = true) { canvas.undo() },
            Ui.lp(-2, -2, r = 12.dp(this)))
        saveBtn = Ui.button(this, if (presetPkg != null) "Simpan gestur" else "Pilih aplikasi",
            Ui.Btn.FILLED, R.drawable.ic_add) { onSave() }
        row.addView(saveBtn, Ui.lp(0, -2, 1f))
        col.addView(row)

        canvas.onChanged = { refreshState() }
        refreshState()

        val sub = if (presetLabel != null) "Untuk $presetLabel · boleh beberapa goresan"
        else "Boleh beberapa goresan, mis. G lalu T"
        flash = EdgeFlashView(this)
        setContentView(android.widget.FrameLayout(this).apply {
            addView(Ui.screen(this@RegisterGestureActivity, "Daftarkan gestur", sub, col), android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(flash, android.widget.FrameLayout.LayoutParams(-1, -1))
        })
        Ui.stagger(listOf(canvas, status, row), 80L)
    }

    private fun refreshState() {
        val n = canvas.strokes().size
        val ok = n > 0 && GestureRecognizer.totalLength(canvas.strokes()) > 120f
        saveBtn.isEnabled = ok
        status.text = when {
            n == 0 -> "Belum ada goresan"
            !ok -> "$n goresan · terlalu pendek, gambar lebih besar"
            else -> "$n goresan · jumlah dan urutan goresan harus sama saat dipakai"
        }
    }

    private fun onSave() {
        val stroke = ArrayList(canvas.strokes())
        val norm = GestureRecognizer.normalizeStrokes(stroke)
        for (e in store.all()) {
            if (GestureRecognizer.distanceTolerant(norm, e.strokes) < 0.12f) {
                flash.flash(EdgeLightPrefs.errorColor(this))
                Toast.makeText(this, "Terlalu mirip dengan gestur untuk ${e.label}. Gambar yang berbeda.", Toast.LENGTH_LONG).show()
                return
            }
        }
        val pkg = presetPkg
        if (pkg != null) {
            store.add(stroke, pkg, presetLabel ?: pkg)
            savedAndClose()
        } else {
            pickApp(stroke)
        }
    }

    /** Gestur tersimpan: kedip edge light (bukan toast), lalu tutup layar. */
    private fun savedAndClose() {
        flash.flash(EdgeLightPrefs.addColor(this))
        window.decorView.postDelayed({ if (!isFinishing) finish() }, 450)
    }

    private fun pickApp(stroke: List<List<android.graphics.PointF>>) {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, "Pilih aplikasi"))
            val search = Ui.search(this)
            col.addView(search.layout, Ui.lp(-1, -2, t = 14.dp(this), b = 12.dp(this)))
            val adapter = AppAdapter(this, null) { item ->
                store.add(stroke, item.pkg, item.label)
                dismiss()
                savedAndClose()
            }
            val lv = ListView(this).apply {
                divider = ColorDrawable(Color.TRANSPARENT)
                dividerHeight = 8.dp(context)
                isVerticalScrollBarEnabled = false
                selector = ColorDrawable(Color.TRANSPARENT)
                isNestedScrollingEnabled = true
                this.adapter = adapter
            }
            col.addView(lv, Ui.lp(-1, (resources.displayMetrics.heightPixels * 0.5).toInt()))
            search.edit.doAfterTextChanged { adapter.filter(it?.toString() ?: "") }
            Thread {
                val apps = AppRepo.load(this)
                runOnUiThread { adapter.setItems(apps) }
            }.start()
        }
    }
}
