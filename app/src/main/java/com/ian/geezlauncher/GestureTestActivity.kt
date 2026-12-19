package com.ian.geezlauncher

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/**
 * Uji gestur: gambar di kanvas tanpa membuka aplikasi apa pun. Menampilkan gestur terdekat,
 * jaraknya, dan batas toleransi saat ini, berguna untuk menyetel Ketepatan.
 */
class GestureTestActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(context), 4.dp(context), 16.dp(context), 16.dp(context))
        }
        val canvas = GestureCanvasView(this)
        col.addView(canvas, Ui.lp(-1, 0, 1f, b = 12.dp(this)))

        val result = Ui.body(this, I18n.t("test.hint"))
            .apply { setPadding(8.dp(context), 0, 8.dp(context), 12.dp(context)) }
        col.addView(result)

        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(Ui.iconButton(this, R.drawable.ic_refresh, I18n.t("reg.reset"), tonal = true) { canvas.clear() },
            Ui.lp(-2, -2, r = 8.dp(this)))
        row.addView(Ui.iconButton(this, R.drawable.ic_undo, I18n.t("reg.undo"), tonal = true) { canvas.undo() },
            Ui.lp(-2, -2, r = 8.dp(this)))
        // ekspor hanya bentuk gestur yang sedang digambar (tanpa data aplikasi/label)
        row.addView(Ui.button(this, I18n.t("test.export"), Ui.Btn.TONAL) {
            val strokes = canvas.strokes()
            when {
                strokes.isEmpty() -> Toast.makeText(this, I18n.t("test.export_empty"), Toast.LENGTH_SHORT).show()
                GestureRecognizer.totalLength(strokes) <= GestureRecognizer.minLength(resources.displayMetrics.density) ->
                    Toast.makeText(this, I18n.t("test.short"), Toast.LENGTH_SHORT).show()
                else -> startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Geez Launcher gesture shape")
                    .putExtra(Intent.EXTRA_TEXT, store.shapeJson(strokes)), I18n.t("test.export")))
            }
        }, Ui.lp(-2, -2))
        col.addView(row)

        fun fmt(v: Float) = String.format(Locale.US, "%.3f", v)

        canvas.onChanged = {
            val strokes = canvas.strokes()
            val tol = store.tolerance
            result.text = when {
                strokes.isEmpty() -> I18n.t("test.hint")
                GestureRecognizer.totalLength(strokes) <= GestureRecognizer.minLength(resources.displayMetrics.density) ->
                    I18n.t("test.short")
                else -> {
                    val entries = store.all()
                    val best = GestureRecognizer.rank(strokes, entries).firstOrNull()
                    val hit = GestureRecognizer.match(strokes, entries, tol)
                    when {
                        best == null -> I18n.t("test.none", strokes.size)
                        hit != null -> I18n.t("test.match", hit.label, fmt(best.second), fmt(tol))
                        best.second <= tol -> I18n.t("test.ambiguous", best.first.label, fmt(best.second), fmt(tol))
                        else -> I18n.t("test.nomatch", best.first.label, fmt(best.second), fmt(tol))
                    }
                }
            }
        }

        setContentView(Ui.screen(this, I18n.t("test.title"), I18n.t("test.sub"), col))
    }
}
