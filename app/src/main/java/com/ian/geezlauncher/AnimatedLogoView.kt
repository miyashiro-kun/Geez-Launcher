package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Logo Geez Launcher yang beranimasi seperti pratinjau jejak gestur:
 * goresan tergambar, ujung jari mengikuti, lalu jejak terhapus dari ekor dan diulang.
 * Geometrinya sama persis dengan ic_launcher_foreground.xml (viewport 108, area terlihat 72 di tengah).
 * Bila animasi sistem dimatikan (skala 0), logo tampil statis. Ketuk untuk memutar ulang.
 */
class AnimatedLogoView(ctx: Context) : View(ctx) {

    private companion object {
        const val CYCLE = 3600L     // satu putaran penuh
        const val DRAW = 1500L      // menggambar goresan
        const val HOLD_END = 2600L  // jeda goresan penuh
        const val ERASE = 700L      // jejak terhapus dari ekor
        const val VIEWPORT = 108f
        const val AREA = 72f
    }

    private val bg = ContextCompat.getColor(ctx, R.color.ic_launcher_background)
    private val strokePath = Path().apply {
        moveTo(33f, 68f)
        cubicTo(37f, 42f, 54f, 40f, 56f, 55f)
        cubicTo(58f, 69f, 71f, 66f, 77f, 42f)
    }
    private val measure = PathMeasure(strokePath, false)
    private val total = measure.length
    private val seg = Path()
    private val clip = Path()
    private val pos = FloatArray(2)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        strokeWidth = 14f; color = 0xFFFFFFFF.toInt()
    }
    private val main = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        strokeWidth = 6.5f; color = 0xFFEADDFF.toInt()
    }
    private val tip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD8E4.toInt() }
    private val spark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val sparkPath = Path().apply {
        moveTo(36f, 29f); lineTo(37.9f, 34.1f); lineTo(43f, 36f); lineTo(37.9f, 37.9f)
        lineTo(36f, 43f); lineTo(34.1f, 37.9f); lineTo(29f, 36f); lineTo(34.1f, 34.1f); close()
    }

    private var start = SystemClock.uptimeMillis()
    private var running = false

    init {
        contentDescription = "Geez Launcher"
        setOnClickListener { start = SystemClock.uptimeMillis(); invalidate() }
    }

    private fun animationsOn(): Boolean = try {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    } catch (_: Throwable) { true }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); running = true; invalidate() }
    override fun onDetachedFromWindow() { running = false; super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(v: Int) {
        super.onWindowVisibilityChanged(v)
        running = v == View.VISIBLE
        if (running) invalidate()
    }

    private fun easeInOut(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return if (t < 0.5f) 4f * t * t * t else 1f - Math.pow((-2.0 * t + 2.0), 3.0).toFloat() / 2f
    }

    override fun onDraw(canvas: Canvas) {
        val s = min(width, height).toFloat()
        if (s <= 0f) return
        val animated = animationsOn()
        val t = if (animated) (SystemClock.uptimeMillis() - start) % CYCLE else DRAW

        // bentuk ikon: kotak membulat ala adaptive icon
        clip.reset()
        clip.addRoundRect(0f, 0f, s, s, s * 0.3f, s * 0.3f, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawRect(0f, 0f, s, s, bgPaint)

        // pindah ke koordinat viewport 108 dengan area terlihat 72 di tengah
        val k = s / AREA
        canvas.scale(k, k)
        canvas.translate(-(VIEWPORT - AREA) / 2f, -(VIEWPORT - AREA) / 2f)

        // progres goresan: tergambar -> tahan -> terhapus dari ekor
        val head: Float
        val tail: Float
        var fade = 1f
        when {
            !animated -> { head = total; tail = 0f }
            t < DRAW -> { head = total * easeInOut(t / DRAW.toFloat()); tail = 0f }
            t < HOLD_END -> { head = total; tail = 0f }
            t < HOLD_END + ERASE -> {
                val u = (t - HOLD_END) / ERASE.toFloat()
                head = total; tail = total * u * u; fade = 1f - u
            }
            else -> { head = total; tail = total; fade = 0f }
        }

        if (head - tail > 0.5f) {
            seg.reset()
            measure.getSegment(tail, head, seg, true)
            glow.alpha = 0x33
            canvas.drawPath(seg, glow)
            canvas.drawPath(seg, main)
            measure.getPosTan(head, pos, null)
            tip.alpha = (255 * fade).toInt()
            canvas.drawCircle(pos[0], pos[1], 6.5f, tip)
        }

        // kilau berdenyut pelan
        val tw = if (animated) 1f + 0.18f * sin(2.0 * PI * (t / 1800.0)).toFloat() else 1f
        canvas.save()
        canvas.scale(tw, tw, 36f, 36f)
        canvas.drawPath(sparkPath, spark)
        canvas.restore()

        canvas.restore()
        if (animated && running) postInvalidateOnAnimation()
    }
}
