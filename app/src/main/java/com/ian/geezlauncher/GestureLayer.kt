package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.hypot

/**
 * Layar utama: menangkap goresan di area kosong (boleh beberapa goresan per gestur), menggambar
 * jejak lewat [Trail], dan mendeteksi tekan-tahan. Sentuhan di atas widget ditangani widget itu sendiri.
 */
class GestureLayer(ctx: Context) : FrameLayout(ctx) {

    /** Dipanggil setelah semua goresan selesai (jeda [strokeGapMs] tanpa goresan baru). */
    var onGesture: ((List<List<PointF>>) -> Unit)? = null
    var onLongPress: (() -> Unit)? = null
    var onTap: (() -> Unit)? = null
    var strokeGapMs: Long = 600L

    var inkColor: Int = Color.WHITE
        set(v) { field = v; trail.ink = v; invalidate() }

    var trail: Trail = NeonTrail(ctx.resources.displayMetrics.density)
        set(v) { field.clear(); field = v; v.ink = inkColor; invalidate() }

    private val pts = ArrayList<PointF>()
    private val strokes = ArrayList<List<PointF>>()
    private var longFired = false
    private var startX = 0f
    private var startY = 0f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())

    private val longRunnable = Runnable {
        longFired = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        clearInk()
        onLongPress?.invoke()
    }
    private val commitRunnable = Runnable { commit() }

    private fun clearInk() {
        trail.clear()
        pts.clear(); strokes.clear(); invalidate()
    }

    /** Jeda habis: semua goresan terkumpul dianggap satu gestur. */
    private fun commit() {
        if (strokes.isEmpty()) return
        val all = ArrayList(strokes)
        strokes.clear()
        trail.release(SystemClock.uptimeMillis())
        invalidate()
        if (GestureRecognizer.totalLength(all) > 120f) onGesture?.invoke(all)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(commitRunnable)
                pts.clear()
                longFired = false
                startX = e.x; startY = e.y
                pts.add(PointF(e.x, e.y))
                trail.begin(e.x, e.y, e.eventTime)
                // tekan-tahan = menu, hanya jika belum ada goresan yang menunggu
                if (strokes.isEmpty())
                    handler.postDelayed(longRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (longFired) return true
                if (hypot(e.x - startX, e.y - startY) > slop) handler.removeCallbacks(longRunnable)
                for (i in 0 until e.historySize)
                    addPoint(e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalEventTime(i))
                addPoint(e.x, e.y, e.eventTime)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longRunnable)
                if (!longFired) {
                    addPoint(e.x, e.y, e.eventTime)
                    trail.end()
                    val stroke = ArrayList(pts)
                    // ketukan / goresan terlalu pendek diabaikan
                    if (GestureRecognizer.pathLength(stroke) >= slop * 2f) strokes.add(stroke)
                    else if (strokes.isEmpty()) onTap?.invoke()
                    if (strokes.size >= GestureRecognizer.MAX_STROKES) commit()
                    else if (strokes.isNotEmpty()) handler.postDelayed(commitRunnable, strokeGapMs)
                    else { trail.clear(); pts.clear() }
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longRunnable)
                handler.removeCallbacks(commitRunnable)
                clearInk()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun addPoint(x: Float, y: Float, t: Long) {
        pts.add(PointF(x, y))
        trail.add(x, y, t)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(longRunnable)
        handler.removeCallbacks(commitRunnable)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        val now = SystemClock.uptimeMillis()
        trail.draw(canvas, now)
        if (trail.isActive(now)) postInvalidateOnAnimation()
    }
}
