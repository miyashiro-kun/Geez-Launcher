package com.ian.geezlauncher

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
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
        /** Bila diisi: layar ini menambah sampel ke gestur yang sudah ada, bukan membuat gestur baru. */
        const val EXTRA_SAMPLE_ID = "sample_id"
    }

    private lateinit var store: GestureStore
    private lateinit var canvas: GestureCanvasView
    private lateinit var saveBtn: MaterialButton
    private lateinit var status: TextView
    private var presetPkg: String? = null
    private var presetLabel: String? = null
    private var sampleId: String? = null
    private lateinit var flash: EdgeFlashView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        presetPkg = intent.getStringExtra(EXTRA_PKG)
        presetLabel = intent.getStringExtra(EXTRA_LABEL)
        sampleId = intent.getStringExtra(EXTRA_SAMPLE_ID)

        val land = isLandscape()
        val col = LinearLayout(this).apply {
            orientation = if (land) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(16.dp(context), 4.dp(context), 16.dp(context), 16.dp(context))
        }
        canvas = GestureCanvasView(this)
        if (land) col.addView(canvas, Ui.lp(0, -1, 1f, r = 16.dp(this)))
        else col.addView(canvas, Ui.lp(-1, 0, 1f, b = 12.dp(this)))

        status = Ui.muted(this, "").apply { setPadding(8.dp(context), 0, 8.dp(context), 12.dp(context)) }
        // landscape: status + tombol ditaruh di kolom kanan
        val side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        if (land) col.addView(side, Ui.lp(280.dp(this), -1)) else col.addView(status)
        if (land) side.addView(status)

        val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        row.addView(Ui.iconButton(this, R.drawable.ic_refresh, I18n.t("reg.reset"), tonal = true) { canvas.clear() },
            Ui.lp(-2, -2, r = 8.dp(this)))
        row.addView(Ui.iconButton(this, R.drawable.ic_undo, I18n.t("reg.undo"), tonal = true) { canvas.undo() },
            Ui.lp(-2, -2, r = 12.dp(this)))
        saveBtn = Ui.button(this, if (presetPkg != null || sampleId != null) I18n.t("reg.save") else I18n.t("reg.pick"),
            Ui.Btn.FILLED, R.drawable.ic_add) { onSave() }
        row.addView(saveBtn, Ui.lp(0, -2, 1f))
        if (land) side.addView(row) else col.addView(row)

        canvas.onChanged = { refreshState() }
        refreshState()

        val sub = when {
            sampleId != null -> I18n.t("reg.sub_sample", presetLabel ?: "")
            presetLabel != null -> I18n.t("reg.sub_for", presetLabel)
            else -> I18n.t("reg.sub")
        }
        flash = EdgeFlashView(this)
        setContentView(android.widget.FrameLayout(this).apply {
            addView(Ui.screen(this@RegisterGestureActivity, I18n.t("reg.title"), sub, col), android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(flash, android.widget.FrameLayout.LayoutParams(-1, -1))
        })
        Ui.stagger(listOf(canvas, status, row), 80L)
    }

    private fun refreshState() {
        val n = canvas.strokes().size
        val ok = n > 0 && GestureRecognizer.totalLength(canvas.strokes()) > GestureRecognizer.minLength(resources.displayMetrics.density)
        saveBtn.isEnabled = ok
        status.text = when {
            n == 0 -> I18n.t("reg.none")
            !ok -> I18n.t("reg.short", n)
            else -> I18n.t("reg.ok", n)
        }
    }

    private fun onSave() {
        val stroke = ArrayList(canvas.strokes())
        val norm = GestureRecognizer.normalizeStrokes(stroke)
        // ambang "terlalu mirip" ikut pengaturan Ketepatan: makin longgar, makin ketat menolak gestur kembar
        val dup = (store.tolerance * 0.6f).coerceAtLeast(0.10f)
        for (e in store.all()) {
            if (e.id == sampleId) continue
            if (GestureRecognizer.distanceToEntry(norm, e) < dup) {
                flash.flash(EdgeLightPrefs.errorColor(this))
                Toast.makeText(this, I18n.t("reg.similar", e.label), Toast.LENGTH_LONG).show()
                return
            }
        }
        val sid = sampleId
        if (sid != null) {
            if (store.addSample(sid, stroke)) savedAndClose()
            else {
                flash.flash(EdgeLightPrefs.errorColor(this))
                Toast.makeText(this, I18n.t("reg.sample_fail"), Toast.LENGTH_LONG).show()
            }
            return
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
            col.addView(Ui.headline(this, I18n.t("reg.pick")))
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
