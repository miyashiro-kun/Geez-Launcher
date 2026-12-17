package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.PI
import kotlin.math.sin

/** Kotak pratinjau jejak: memutar contoh goresan otomatis, dan bisa dicoba dengan menggambar langsung. */
class TrailPreviewView(ctx: Context) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density
    private var trail: Trail = NeonTrail(d)
    private var type = TrailType.NEON

    var interactive = true

    private val CYCLE = 3600L
    private val DRAW = 1500L
    private var demoStart = SystemClock.uptimeMillis()
    private var cycleIdx = -1L
    private var lastP = -1f
    private var ended = true
    private var touching = false

    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(Ui.onSurfaceVariant(ctx), 0.75f); textSize = 12f * d
    }

    init {
        background = Ui.shape(Ui.containerHighest(ctx), 24f * d)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        applyInk()
    }

    private fun applyInk() { trail.ink = Ui.onSurface(context) }

    fun setTrailType(t: TrailType) {
        type = t
        trail = t.create(d)
        applyInk()
        cycleIdx = -1L
        demoStart = SystemClock.uptimeMillis()
        ended = true
        lastP = -1f
        invalidate()
    }

    private fun curve(q: Float): FloatArray {
        val pad = (if (interactive) 36f else 22f) * d
        val w = width - pad * 2f
        val h = height.toFloat()
        val x = pad + q * w
        val y = h * 0.5f + sin(q * 2f * PI.toFloat() * 1.25f) * h * 0.26f * (0.55f + 0.45f * sin(q * PI.toFloat()))
        return floatArrayOf(x, y)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        parent?.requestDisallowInterceptTouchEvent(true)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                trail.begin(e.x, e.y, e.eventTime)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.historySize) trail.add(e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalEventTime(i))
                trail.add(e.x, e.y, e.eventTime)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                trail.add(e.x, e.y, e.eventTime)
                trail.end()
                trail.release(SystemClock.uptimeMillis() + 700L)
                touching = false
                // contoh otomatis jeda sebentar setelah pengguna mencoba
                demoStart = SystemClock.uptimeMillis() + 2200L
                cycleIdx = -1L
                ended = true
                lastP = -1f
            }
        }
        invalidate()
        return true
    }

    private fun stepDemo(now: Long) {
        if (touching || width == 0) return
        val el = now - demoStart
        if (el < 0L) return
        val idx = el / CYCLE
        val t = el % CYCLE
        if (idx != cycleIdx) { cycleIdx = idx; lastP = -1f; ended = false }
        if (t < DRAW) {
            val p = t / DRAW.toFloat()
            if (lastP < 0f) {
                val s = curve(0f)
                trail.begin(s[0], s[1], now)
                lastP = 0f
            }
            var q = lastP + 0.01f
            while (q <= p) {
                val s = curve(q)
                trail.add(s[0], s[1], demoStart + idx * CYCLE + (q * DRAW).toLong())
                lastP = q
                q += 0.01f
            }
        } else if (!ended && lastP >= 0f) {
            trail.end()
            trail.release(now)
            ended = true
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        stepDemo(now)
        if (interactive) canvas.drawText("Coba gambar di sini", 16f * d, height - 14f * d, hint)
        trail.draw(canvas, now)
        postInvalidateOnAnimation()
    }
}
