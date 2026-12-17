package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Area hapus berbentuk kubah (arc) di bawah layar. Tempat sampah bergerak:
 * tutup terbuka makin lebar saat widget mendekat, membesar dan bergoyang saat tepat di atasnya.
 */
class TrashView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val hitR = 96f * d
    private val farR = 190f * d

    var over = false
        private set
    private var prox = 0f
    private var curP = 0f
    private var curO = 0f

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = 0xFFFFFFFF.toInt()
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = 13f * d; textAlign = Paint.Align.CENTER
    }
    private val dome = Path()
    private val body = Path()

    private val cx get() = width / 2f
    private val cy get() = (height - paddingBottom) * 0.56f

    init { visibility = GONE }

    fun show() {
        visibility = VISIBLE
        over = false; prox = 0f; curP = 0f; curO = 0f
        animate().cancel()
        translationY = 140f * d
        animate().translationY(0f).setDuration(320).setInterpolator(Ui.EMPHASIZED).start()
        postInvalidateOnAnimation()
    }

    fun hide() {
        animate().cancel()
        animate().translationY(140f * d).setDuration(220).withEndAction { visibility = GONE }.start()
    }

    /** Beri posisi jari (koordinat layar). */
    fun update(rawX: Float, rawY: Float) {
        val p = IntArray(2)
        getLocationOnScreen(p)
        val dist = hypot(rawX - p[0] - cx, rawY - p[1] - cy)
        val was = over
        over = dist <= hitR
        prox = (1f - (dist - hitR) / (farR - hitR)).coerceIn(0f, 1f)
        if (over && !was) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        postInvalidateOnAnimation()
    }

    override fun onDraw(c: Canvas) {
        val tp = if (over) 1f else prox
        val to = if (over) 1f else 0f
        curP += (tp - curP) * 0.25f
        curO += (to - curO) * 0.25f

        // kubah
        val w = width.toFloat()
        val h = height.toFloat()
        dome.reset()
        dome.moveTo(0f, h)
        dome.quadTo(w / 2f, h - 2f * h, w, h)
        dome.close()
        bg.color = mixColor(0xB3101012.toInt(), 0xEEB3261E.toInt(), curO)
        c.drawPath(dome, bg)

        // ikon sampah
        val now = SystemClock.uptimeMillis()
        val s = d * (1f + 0.28f * curP + 0.12f * curO)
        c.save()
        c.translate(cx, cy)
        c.rotate(sin(now / 70f) * 5f * curO)
        c.scale(s, s)
        // badan
        body.reset()
        body.moveTo(-10f, -4f); body.lineTo(10f, -4f); body.lineTo(8.5f, 16f)
        body.quadTo(8.3f, 18f, 6.5f, 18f); body.lineTo(-6.5f, 18f)
        body.quadTo(-8.3f, 18f, -8.5f, 16f); body.close()
        c.drawPath(body, fill)
        stroke.strokeWidth = 2f
        stroke.color = withAlpha(0xFF000000.toInt(), 0.35f)
        for (x in floatArrayOf(-3.5f, 0f, 3.5f)) c.drawLine(x, 1f, x, 13f, stroke)
        // tutup: berputar pada engsel kiri
        c.save()
        c.rotate(-(40f * curP + 8f * curO), -12f, -8f)
        stroke.color = 0xFFFFFFFF.toInt(); stroke.strokeWidth = 3f
        c.drawLine(-13f, -8f, 13f, -8f, stroke)
        stroke.strokeWidth = 2.6f
        c.drawLine(-4f, -12f, 4f, -12f, stroke)
        c.restore()
        c.restore()

        label.alpha = (255 * curO).toInt()
        if (curO > 0.02f) c.drawText("Lepas untuk menghapus", cx, cy + 46f * d, label)

        val settled = kotlin.math.abs(tp - curP) < 0.01f && kotlin.math.abs(to - curO) < 0.01f
        if (visibility == VISIBLE && (!settled || over)) postInvalidateOnAnimation()
    }

    private fun mixColor(a: Int, b: Int, t: Float) = androidx.core.graphics.ColorUtils.blendARGB(a, b, t.coerceIn(0f, 1f))
}
