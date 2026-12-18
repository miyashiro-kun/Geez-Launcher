package com.ian.geezlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import kotlin.math.max
import kotlin.math.min

/**
 * Gestur terdaftar: grid 2 kolom seperti layar Jejak gestur.
 * Tiap kartu memutar ulang goresan gestur itu satu per satu dengan cahaya neon putih.
 */
class RegisteredGesturesActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private lateinit var col: LinearLayout
    private var firstLoad = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(context), 4.dp(context), 12.dp(context), 32.dp(context))
        }
        setContentView(Ui.screen(this, I18n.t("rg.title"), I18n.t("rg.sub"),
            ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) }))
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        col.removeAllViews()
        val items = store.all()
        val rows = ArrayList<View>()

        if (items.isEmpty()) {
            val empty = Ui.muted(this, I18n.t("rg.empty"))
                .apply { setPadding(12.dp(context), 8.dp(context), 12.dp(context), 16.dp(context)) }
            col.addView(empty)
            rows.add(empty)
        }

        val perRow = if (isLandscape()) 4 else 2   // landscape: lebih banyak kolom
        for (pair in items.chunked(perRow)) {
            val row = LinearLayout(this)
            for (e in pair) row.addView(gestureCard(e), Ui.lp(0, -2, 1f, l = 4.dp(this), r = 4.dp(this)))
            repeat(perRow - pair.size) { row.addView(View(this), Ui.lp(0, 1, 1f, l = 4.dp(this), r = 4.dp(this))) }
            col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
            rows.add(row)
        }

        val add = Ui.button(this, I18n.t("reg.title"), Ui.Btn.FILLED, R.drawable.ic_add) {
            startActivity(Intent(this, RegisterGestureActivity::class.java))
        }
        col.addView(add, Ui.lp(-1, -2, l = 4.dp(this), t = 8.dp(this), r = 4.dp(this)))
        rows.add(add)

        if (firstLoad) { firstLoad = false; Ui.stagger(rows, 80L) }
    }

    private fun gestureCard(e: GestureStore.Entry): MaterialCardView {
        val card = Ui.card(this)
        val body = card.getChildAt(0) as LinearLayout
        body.setPadding(8.dp(this), 8.dp(this), 8.dp(this), 8.dp(this))
        val preview = GesturePreviewView(this, e.strokes)
        body.addView(preview, Ui.lp(-1, 120.dp(this)))

        // 1) pill jumlah goresan, tepat di bawah preview
        val info = I18n.t("rg.strokes", e.strokes.size) +
            (if (e.extra.isNotEmpty()) " · " + I18n.t("rg.samples", e.extra.size + 1) else "")
        body.addView(Ui.badge(this, info),
            LinearLayout.LayoutParams(-2, -2).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL; topMargin = 10.dp(this@RegisteredGesturesActivity) })

        // 2) nama aplikasi
        body.addView(Ui.title(this, e.label).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = android.view.Gravity.CENTER_HORIZONTAL
        }, Ui.lp(-1, -2, l = 4.dp(this), t = 8.dp(this), r = 4.dp(this)))
        // aplikasi sudah dihapus: gestur ini tidak akan bisa membuka apa pun
        if (packageManager.getLaunchIntentForPackage(e.pkg) == null)
            body.addView(Ui.muted(this, I18n.t("rg.missing")).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL },
                Ui.lp(-1, -2, l = 4.dp(this), r = 4.dp(this)))

        // 3) tombol + dan sampah, di baris sendiri di bawahnya
        val actions = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER }
        if (e.extra.size < GestureStore.MAX_SAMPLES - 1)
            actions.addView(Ui.iconButton(this, R.drawable.ic_add, I18n.t("rg.add_sample", e.label), tonal = true) {
                startActivity(Intent(this, RegisterGestureActivity::class.java)
                    .putExtra(RegisterGestureActivity.EXTRA_SAMPLE_ID, e.id)
                    .putExtra(RegisterGestureActivity.EXTRA_LABEL, e.label))
            }, Ui.lp(-2, -2, r = 8.dp(this)))
        actions.addView(Ui.iconButton(this, R.drawable.ic_delete, I18n.t("rg.delete_desc", e.label), tonal = true) {
            Ui.confirm(this, I18n.t("rg.confirm", e.label), I18n.t("common.delete")) { store.remove(e.id); refresh() }
        })
        body.addView(actions, Ui.lp(-1, -2, t = 8.dp(this)))
        return card
    }
}

/**
 * Pratinjau gestur tersimpan, ala diagram urutan goresan: tiap goresan digambar berurutan dengan
 * garis neon putih dan tetap terlihat sampai gestur selesai, lalu memudar dan mengulang. Tanpa angka.
 * Latarnya selalu gelap agar cahaya putihnya terbaca di tema terang maupun gelap.
 */
class GesturePreviewView(ctx: Context, private val strokes: List<List<PointF>>) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density

    private val DRAW = 900L      // durasi satu goresan
    private val GAP = 260L       // jeda antar goresan
    private val HOLD = 1500L     // tahan setelah selesai
    private val FADE = 400L      // memudar di akhir tahan
    private val n = strokes.size
    private val cycle = n * DRAW + max(0, n - 1) * GAP + HOLD
    private val start = SystemClock.uptimeMillis()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    private var mapped: List<FloatArray> = emptyList()   // x0,y0,x1,y1,... dalam piksel

    init {
        background = Ui.shape(0xFF111116.toInt(), 24f * d)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val s = min(w, h) * 0.6f
        mapped = strokes.map { st ->
            FloatArray(st.size * 2).also { a ->
                st.forEachIndexed { i, p -> a[i * 2] = w / 2f + p.x * s; a[i * 2 + 1] = h / 2f + p.y * s }
            }
        }
    }

    /** Tambahkan satu goresan ke [path] sampai progres [p] (0..1), dihaluskan seperti NeonTrail. */
    private fun addStroke(a: FloatArray, p: Float): FloatArray? {
        val cnt = a.size / 2
        if (cnt < 2) return null
        val f = p.coerceIn(0f, 1f) * (cnt - 1)
        val i = f.toInt().coerceAtMost(cnt - 1)
        val frac = f - i
        val pts = ArrayList<Float>((i + 2) * 2)
        for (k in 0..i) { pts.add(a[k * 2]); pts.add(a[k * 2 + 1]) }
        if (i < cnt - 1 && frac > 0f) {
            pts.add(a[i * 2] + (a[(i + 1) * 2] - a[i * 2]) * frac)
            pts.add(a[i * 2 + 1] + (a[(i + 1) * 2 + 1] - a[i * 2 + 1]) * frac)
        }
        val m = pts.size / 2
        if (m < 2) return null
        path.moveTo(pts[0], pts[1])
        for (k in 1 until m) {
            val lx = pts[(k - 1) * 2]; val ly = pts[(k - 1) * 2 + 1]
            val qx = pts[k * 2]; val qy = pts[k * 2 + 1]
            path.quadTo(lx, ly, (lx + qx) / 2f, (ly + qy) / 2f)
        }
        path.lineTo(pts[(m - 1) * 2], pts[(m - 1) * 2 + 1])
        return floatArrayOf(pts[(m - 1) * 2], pts[(m - 1) * 2 + 1])
    }

    override fun onDraw(canvas: Canvas) {
        if (n > 0 && mapped.size == n) {
            val t = (SystemClock.uptimeMillis() - start) % cycle
            val drawEnd = n * DRAW + (n - 1) * GAP
            val alpha = if (t < drawEnd + HOLD - FADE) 1f
                        else (1f - (t - (drawEnd + HOLD - FADE)) / FADE.toFloat()).coerceIn(0f, 1f)

            path.reset()
            var head: FloatArray? = null
            for (k in 0 until n) {
                val s0 = k * (DRAW + GAP)
                if (t < s0) break
                val p = ((t - s0) / DRAW.toFloat()).coerceAtMost(1f)
                val tip = addStroke(mapped[k], p)
                if (p < 1f) head = tip
            }

            line.strokeWidth = 14f * d; line.color = withAlpha(Color.WHITE, 0.10f * alpha); canvas.drawPath(path, line)
            line.strokeWidth = 8f * d;  line.color = withAlpha(Color.WHITE, 0.22f * alpha); canvas.drawPath(path, line)
            line.strokeWidth = 3f * d;  line.color = withAlpha(Color.WHITE, alpha);         canvas.drawPath(path, line)
            head?.let {
                dot.color = withAlpha(Color.WHITE, 0.25f * alpha); canvas.drawCircle(it[0], it[1], 10f * d, dot)
                dot.color = withAlpha(Color.WHITE, 0.9f * alpha);  canvas.drawCircle(it[0], it[1], 4f * d, dot)
            }
        }
        postInvalidateOnAnimation()
    }
}
