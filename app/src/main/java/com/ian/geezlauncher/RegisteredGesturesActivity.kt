package com.ian.geezlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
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
 * Tiap kartu memutar ulang goresan gestur itu (urut per goresan) memakai gaya jejak yang sedang dipilih.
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
        setContentView(Ui.screen(this, "Gestur terdaftar", "Coretan untuk membuka aplikasi",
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
            val empty = Ui.muted(this, "Belum ada gestur. Daftarkan satu untuk membuka aplikasi dengan coretan, boleh beberapa goresan.")
                .apply { setPadding(12.dp(context), 8.dp(context), 12.dp(context), 16.dp(context)) }
            col.addView(empty)
            rows.add(empty)
        }

        for (pair in items.chunked(2)) {
            val row = LinearLayout(this)
            for (e in pair) row.addView(gestureCard(e), Ui.lp(0, -2, 1f, l = 4.dp(this), r = 4.dp(this)))
            if (pair.size == 1) row.addView(View(this), Ui.lp(0, 1, 1f, l = 4.dp(this), r = 4.dp(this)))
            col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
            rows.add(row)
        }

        val add = Ui.button(this, "Daftarkan gestur", Ui.Btn.FILLED, R.drawable.ic_add) {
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
        val preview = GesturePreviewView(this, e.strokes).apply { setTrailType(store.trailType) }
        body.addView(preview, Ui.lp(-1, 120.dp(this)))

        val head = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        t.addView(Ui.title(this, e.label).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        t.addView(Ui.muted(this, "${e.strokes.size} goresan"))
        head.addView(t, Ui.lp(0, -2, 1f))
        head.addView(Ui.iconButton(this, R.drawable.ic_delete, "Hapus gestur ${e.label}") {
            Ui.confirm(this, "Hapus gestur untuk ${e.label}?", "Hapus") { store.remove(e.id); refresh() }
        })
        body.addView(head, Ui.lp(-1, -2, l = 8.dp(this), t = 6.dp(this)))
        return card
    }
}

/**
 * Pratinjau gestur tersimpan: menggambar ulang tiap goresan berurutan dengan gaya jejak terpilih,
 * lalu jeda sebentar dan mengulang.
 */
class GesturePreviewView(ctx: Context, private val strokes: List<List<PointF>>) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density
    private var trail: Trail = TrailType.NEON.create(d)

    private val DRAW = 850L      // durasi satu goresan
    private val GAP = 220L       // jeda antar goresan
    private val HOLD = 1500L     // tahan setelah selesai (jejak memudar)
    private val n = strokes.size
    private val cycle = n * DRAW + max(0, n - 1) * GAP + HOLD

    private var start = SystemClock.uptimeMillis()
    private var cycleIdx = -1L
    private val added = IntArray(n)
    private val ended = BooleanArray(n)
    private var released = false

    init {
        background = Ui.shape(Ui.containerHighest(ctx), 24f * d)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        trail.ink = Ui.onSurface(ctx)
    }

    fun setTrailType(t: TrailType) {
        trail = t.create(d)
        trail.ink = Ui.onSurface(context)
        start = SystemClock.uptimeMillis()
        cycleIdx = -1L
        invalidate()
    }

    private fun map(p: PointF): FloatArray {
        val s = min(width, height) * 0.62f
        return floatArrayOf(width / 2f + p.x * s, height / 2f + p.y * s)
    }

    private fun step(now: Long) {
        if (n == 0 || width == 0) return
        val el = now - start
        val idx = el / cycle
        val t = el % cycle
        if (idx != cycleIdx) {
            cycleIdx = idx
            added.fill(0); ended.fill(false); released = false
        }
        for (k in 0 until n) {
            val s0 = k * (DRAW + GAP)
            if (t < s0) break
            val pts = strokes[k]
            if (pts.size < 2) continue
            val p = ((t - s0) / DRAW.toFloat()).coerceAtMost(1f)
            val target = (p * (pts.size - 1)).toInt() + 1
            while (added[k] < target) {
                val xy = map(pts[added[k]])
                val ts = start + idx * cycle + s0 + added[k] * DRAW / (pts.size - 1)
                if (added[k] == 0) trail.begin(xy[0], xy[1], ts) else trail.add(xy[0], xy[1], ts)
                added[k]++
            }
            if (p >= 1f && !ended[k]) { trail.end(); ended[k] = true }
        }
        if (!released && t >= (n - 1) * (DRAW + GAP) + DRAW) {
            trail.release(now); released = true
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        step(now)
        trail.draw(canvas, now)
        postInvalidateOnAnimation()
    }
}
