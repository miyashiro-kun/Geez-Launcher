package com.ian.geezlauncher

import android.app.Activity
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.progressindicator.LinearProgressIndicator

/** Tampilan pembaruan: panel yang memperbarui diri mengikuti [Updater.state], dipakai di dialog dan di layar Tentang. */
object UpdateUi {

    private var dialog: BottomSheetDialog? = null

    /** Dialog (bisa ditutup dengan mengetuk di luar; unduhan tetap jalan dan terlihat di Tentang). */
    fun showDialog(act: Activity) {
        if (dialog?.isShowing == true || act.isFinishing || act.isDestroyed) return
        val d = Ui.sheet(act) { col, dismiss ->
            col.addView(Ui.headline(act, I18n.t("upd.title")), Ui.lp(-1, -2, b = 12.dp(act)))
            col.addView(panel(act, dismiss))
        }
        dialog = d
        d.setCancelable(true)
        d.setCanceledOnTouchOutside(true)   // ketuk di luar menutup popup; unduhan tetap jalan
        d.setOnDismissListener { if (dialog === d) dialog = null }
    }

    /** [dismiss] != null berarti panel ada di dalam dialog (tombol "Nanti" dan menutup saat "Abaikan"). */
    fun panel(act: Activity, dismiss: (() -> Unit)?): View {
        val box = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val l: () -> Unit = { render(act, box, dismiss) }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { Updater.listen(l); l() }
            override fun onViewDetachedFromWindow(v: View) { Updater.unlisten(l) }
        })
        render(act, box, dismiss)
        return box
    }

    private fun mb(b: Long) = String.format(java.util.Locale.US, "%.1f MB", b / 1048576f)

    private fun buttons(act: Activity, box: LinearLayout, vararg b: View) {
        val row = LinearLayout(act).apply { gravity = Gravity.END }
        b.forEachIndexed { i, v -> row.addView(v, Ui.lp(0, -2, 1f, l = if (i > 0) 8.dp(act) else 0)) }
        box.addView(row, Ui.lp(-1, -2, t = 14.dp(act)))
    }

    private fun bar(act: Activity, box: LinearLayout, pct: Int?): LinearProgressIndicator {
        val p = LinearProgressIndicator(act)
        if (pct == null) p.isIndeterminate = true else { p.isIndeterminate = false; p.max = 100; p.setProgressCompat(pct, false) }
        box.addView(p, Ui.lp(-1, -2, t = 10.dp(act), b = 6.dp(act)))
        return p
    }

    private fun render(act: Activity, box: LinearLayout, dismiss: (() -> Unit)?) {
        box.removeAllViews()
        val installed = Updater.installedVersion(act)
        when (val s = Updater.state) {
            is Updater.State.Idle, is Updater.State.UpToDate -> {
                box.addView(Ui.body(act, if (s is Updater.State.UpToDate) I18n.t("upd.uptodate", installed) else I18n.t("upd.current", installed)))
                buttons(act, box, Ui.button(act, I18n.t("upd.check"), Ui.Btn.TONAL) { Updater.check(act, true) })
            }
            is Updater.State.Checking -> {
                box.addView(Ui.body(act, I18n.t("upd.checking")))
                bar(act, box, null)
            }
            is Updater.State.Available -> {
                box.addView(Ui.title(act, I18n.t("upd.available", s.r.tag)))
                if (s.r.notes.isNotEmpty()) box.addView(Ui.muted(act, s.r.notes).apply {
                    maxLines = 8; ellipsize = TextUtils.TruncateAt.END
                }, Ui.lp(-1, -2, t = 6.dp(act)))
                buttons(act, box,
                    Ui.button(act, I18n.t("upd.ignore"), Ui.Btn.TEXT) { Updater.ignore(act, s.r); dismiss?.invoke() },
                    Ui.button(act, I18n.t("upd.download"), Ui.Btn.FILLED) { Updater.download(act, s.r) })
            }
            is Updater.State.Downloading -> {
                val pct = if (s.total > 0) (s.done * 100 / s.total).toInt().coerceIn(0, 100) else null
                box.addView(Ui.title(act, I18n.t("upd.downloading", s.r.tag)))
                bar(act, box, pct)
                box.addView(Ui.muted(act, if (pct != null) "$pct% · ${mb(s.done)} / ${mb(s.total)}" else mb(s.done)))
                buttons(act, box, Ui.button(act, I18n.t("common.cancel"), Ui.Btn.TONAL) { Updater.cancelDownload() })
            }
            is Updater.State.Downloaded -> {
                box.addView(Ui.title(act, I18n.t("upd.downloaded", s.r.tag)))
                box.addView(Ui.muted(act, I18n.t("upd.ready")), Ui.lp(-1, -2, t = 4.dp(act)))
                val install = Ui.button(act, I18n.t("upd.install"), Ui.Btn.FILLED) {
                    if (!Updater.install(act, s.file)) Toast.makeText(act, I18n.t("upd.allow_install"), Toast.LENGTH_LONG).show()
                }
                if (dismiss != null) buttons(act, box, Ui.button(act, I18n.t("upd.later"), Ui.Btn.TEXT) { dismiss() }, install)
                else buttons(act, box, install)
            }
            is Updater.State.Error -> {
                box.addView(Ui.body(act, I18n.t("upd.error", s.msg)))
                buttons(act, box, Ui.button(act, I18n.t("upd.retry"), Ui.Btn.TONAL) {
                    val r = s.r
                    if (r != null) Updater.download(act, r) else Updater.check(act, true)
                })
            }
        }
    }
}
