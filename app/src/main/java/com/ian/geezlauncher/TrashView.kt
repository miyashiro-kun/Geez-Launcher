package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Area hapus: kubah hitam lebar dan landai di dasar layar dengan ikon tempat sampah putih.
 * Tutup tempat sampah terbuka makin lebar saat widget mendekat; di atasnya ikon membesar dan bergoyang.
 * Mode [side] (landscape): kubah berdiri di tepi kanan layar, melengkung ke kiri.
 */
class TrashView(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val hitR = 100f * d
    private val farR = 220f * d

    /** true = menempel di tepi kanan (landscape), false = di dasar layar (portrait). */
    var side = false
    var over = false
        private set
    private var prox = 0f
    private var curP = 0f
    private var curO = 0f

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val slot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 2.4f }
    private val dome = Path()
    private val body = Path()
    private val rect = RectF()
    private val flip = Matrix().apply { setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) }

    private val cx get() = if (side) width * 0.52f else width / 2f
    private val cy get() = if (side) height / 2f else height * 0.52f

    /** Jarak geser agar view sepenuhnya di luar layar. */
    private fun offscreen() = (if (side) width else height).toFloat().coerceAtLeast(160f * d)

    init { visibility = GONE }

    fun show() {
        visibility = VISIBLE
        over = false; prox = 0f; curP = 0f; curO = 0f
        animate().cancel()
        translationX = 0f; translationY = 0f
        if (side) {
            translationX = offscreen()
            animate().translationX(0f).setDuration(320).setInterpolator(Ui.EMPHASIZED).start()
        } else {
            translationY = offscreen()
            animate().translationY(0f).setDuration(320).setInterpolator(Ui.EMPHASIZED).start()
        }
        postInvalidateOnAnimation()
    }

    fun hide() {
        animate().cancel()
        val a = if (side) animate().translationX(offscreen()) else animate().translationY(offscreen())
        a.setDuration(220).withEndAction { visibility = GONE }.start()
    }

    /** Beri posisi jari (koordinat layar). */
    fun update(rawX: Float, rawY: Float) {
        val p = IntArray(2)
        getLocationOnScreen(p)
        val lx = rawX - p[0]
        val ly = rawY - p[1]
        val dist = hypot(lx - cx, ly - cy)
        val was = over
        val inside = if (side) lx >= cx && abs(ly - cy) <= hitR * 1.5f else ly >= cy && abs(lx - cx) <= hitR * 1.5f
        over = dist <= hitR || inside   // juga saat jari di dalam kubah
        prox = (1f - (dist - hitR) / (farR - hitR)).coerceIn(0f, 1f)
        if (over && !was) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        postInvalidateOnAnimation()
    }

    override fun onDraw(c: Canvas) {
        val tp = if (over) 1f else prox
        val to = if (over) 1f else 0f
        curP += (tp - curP) * 0.25f
        curO += (to - curO) * 0.25f

        // Dalam mode samping, kubah digambar seperti biasa lalu dicerminkan (x<->y) ke tepi kanan.
        val w = (if (side) height else width).toFloat()
        val h = (if (side) width else height).toFloat()
        val edge = h * 0.16f
        val peak = 1f
        val back = ColorUtils.blendARGB(0xFF000000.toInt(), 0xFF8E1B14.toInt(), curO.coerceIn(0f, 1f))

        dome.reset()
        dome.moveTo(0f, edge)
        dome.quadTo(w / 2f, 2f * peak - edge, w, edge)
        dome.lineTo(w, h); dome.lineTo(0f, h); dome.close()
        bg.color = ColorUtils.setAlphaComponent(back, 0x99)   // semi transparan; lubang ikon tetap pakai `back` solid
        if (side) { c.save(); c.concat(flip) }
        c.drawPath(dome, bg)
        if (side) c.restore()

        // ikon tempat sampah
        val s = d * 1.75f * (1f + 0.18f * curP + 0.08f * curO)
        c.save()
        c.translate(cx, cy)
        c.rotate(sin(SystemClock.uptimeMillis() / 70f) * 4f * curO)
        c.scale(s, s)
        body.reset()
        body.moveTo(-11.2f, -4.6f); body.lineTo(11.2f, -4.6f); body.lineTo(9.6f, 15.2f)
        body.quadTo(9.4f, 17.5f, 7.2f, 17.5f); body.lineTo(-7.2f, 17.5f)
        body.quadTo(-9.4f, 17.5f, -9.6f, 15.2f); body.close()
        c.drawPath(body, fill)
        slot.color = back
        for (x in floatArrayOf(-4.6f, 0f, 4.6f)) c.drawLine(x, 0.5f, x, 12.5f, slot)
        // tutup + pegangan, berputar pada engsel kiri
        c.save()
        c.rotate(-(35f * curP + 10f * curO), -12.5f, -7.4f)
        rect.set(-13.5f, -9.2f, 13.5f, -5.6f); c.drawRoundRect(rect, 1.8f, 1.8f, fill)
        rect.set(-4.8f, -12.8f, 4.8f, -8.6f); c.drawRoundRect(rect, 2f, 2f, fill)
        slot.color = back; rect.set(-2.6f, -10.9f, 2.6f, -8.2f); c.drawRoundRect(rect, 1f, 1f, slot.apply { style = Paint.Style.FILL })
        slot.style = Paint.Style.STROKE
        c.restore()
        c.restore()

        val settled = abs(tp - curP) < 0.01f && abs(to - curO) < 0.01f
        if (visibility == VISIBLE && (!settled || over)) postInvalidateOnAnimation()
    }
}
