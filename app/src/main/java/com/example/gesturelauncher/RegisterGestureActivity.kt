package com.example.gesturelauncher

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged

class RegisterGestureActivity : Activity() {

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LABEL = "label"
    }

    private lateinit var store: GestureStore
    private lateinit var canvas: GestureCanvasView
    private lateinit var saveBtn: TextView
    private lateinit var status: TextView
    private var presetPkg: String? = null
    private var presetLabel: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        presetPkg = intent.getStringExtra(EXTRA_PKG)
        presetLabel = intent.getStringExtra(EXTRA_LABEL)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(context), 16.dp(context), 20.dp(context), 20.dp(context))
        }
        col.addView(Ui.tv(this, "Daftarkan gestur", 30f, Ui.TEXT, true))
        val sub = if (presetLabel != null) "Untuk $presetLabel · boleh beberapa goresan"
        else "Boleh beberapa goresan (mis. G lalu T), lalu pilih aplikasinya"
        col.addView(Ui.tv(this, sub, 14f, Ui.MUTED).apply { setPadding(0, 4.dp(context), 0, 16.dp(context)) })

        canvas = GestureCanvasView(this)
        col.addView(canvas, Ui.lp(-1, 0, 1f, b = 16.dp(this)))

        status = Ui.tv(this, "", 13f, Ui.MUTED).apply { setPadding(0, 0, 0, 10.dp(context)) }
        col.addView(status)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Ui.pill(this, "Ulangi", false) { canvas.clear() },
            Ui.lp(0, -2, 1f, r = 6.dp(this)))
        row.addView(Ui.pill(this, "Urungkan", false) { canvas.undo() },
            Ui.lp(0, -2, 1f, l = 6.dp(this), r = 6.dp(this)))
        saveBtn = Ui.pill(this, if (presetPkg != null) "Simpan" else "Pilih aplikasi", true) { onSave() }
        row.addView(saveBtn, Ui.lp(0, -2, 1.3f, l = 6.dp(this)))
        col.addView(row)

        canvas.onChanged = { refreshState() }
        refreshState()
        setContentView(Ui.page(this, col))
    }

    private fun refreshState() {
        val n = canvas.strokes().size
        val ok = n > 0 && GestureRecognizer.totalLength(canvas.strokes()) > 120f
        setSaveEnabled(ok)
        status.text = when {
            n == 0 -> "Belum ada goresan"
            !ok -> "$n goresan · terlalu pendek, gambar lebih besar"
            else -> "$n goresan · jumlah & urutan goresan harus sama saat dipakai"
        }
    }

    private fun setSaveEnabled(on: Boolean) {
        saveBtn.isEnabled = on
        saveBtn.alpha = if (on) 1f else 0.4f
    }

    private fun onSave() {
        val stroke = ArrayList(canvas.strokes())
        val norm = GestureRecognizer.normalizeStrokes(stroke)
        for (e in store.all()) {
            if (GestureRecognizer.distanceTolerant(norm, e.strokes) < 0.12f) {
                Toast.makeText(this, "Terlalu mirip dengan gestur untuk ${e.label}. Gambar yang berbeda.", Toast.LENGTH_LONG).show()
                return
            }
        }
        val pkg = presetPkg
        if (pkg != null) {
            store.add(stroke, pkg, presetLabel ?: pkg)
            Toast.makeText(this, "Tersimpan: ${presetLabel ?: pkg}", Toast.LENGTH_SHORT).show()
            finish()
        } else {
            pickApp(stroke)
        }
    }

    private fun pickApp(stroke: List<List<android.graphics.PointF>>) {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.tv(this, "Pilih aplikasi", 20f, Ui.TEXT, true))
            val search = Ui.searchField(this)
            col.addView(search, Ui.lp(-1, -2, t = 14.dp(this), b = 12.dp(this)))
            val adapter = AppAdapter(this, null) { item ->
                store.add(stroke, item.pkg, item.label)
                Toast.makeText(this, "Tersimpan: ${item.label}", Toast.LENGTH_SHORT).show()
                dismiss()
                finish()
            }
            val lv = ListView(this).apply {
                divider = ColorDrawable(Color.TRANSPARENT)
                dividerHeight = 8.dp(context)
                isVerticalScrollBarEnabled = false
                selector = ColorDrawable(Color.TRANSPARENT)
                this.adapter = adapter
            }
            col.addView(lv, Ui.lp(-1, (resources.displayMetrics.heightPixels * 0.5).toInt()))
            search.doAfterTextChanged { adapter.filter(it?.toString() ?: "") }
            Thread {
                val apps = AppRepo.load(this)
                runOnUiThread { adapter.setItems(apps) }
            }.start()
        }
    }
}
