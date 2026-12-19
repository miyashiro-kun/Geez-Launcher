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
    var onDoubleTap: (() -> Unit)? = null

    /** Ketuk dua kali dikenali hanya bila diaktifkan. */
    var doubleTapEnabled = false
    private var lastTapAt = 0L

    /**
     * > 0: gestur langsung dibaca begitu jumlah goresan mencapai angka ini (tanpa menunggu jeda),
     * yaitu jumlah goresan terbanyak di antara gestur terdaftar. 0 = selalu menunggu jeda.
     */
    var instantStrokes = 0

    /** Panjang minimum total goresan (px); gestur lebih pendek diabaikan. */
    var minLengthPx = GestureRecognizer.minLength(ctx.resources.displayMetrics.density)

    /** Redupkan layar (fade) selama gestur digambar. */
    var dimEnabled = false
    var dimStrength = 0.4f
    var dimMs = 200L
    private var dim = 0f
    private var dimmed = false
    private var dimAnim: android.animation.ValueAnimator? = null

    private fun animateDim(to: Float, ms: Long) {
        dimAnim?.cancel()
        dimAnim = android.animation.ValueAnimator.ofFloat(dim, to).apply {
            duration = ms
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { dim = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun dimIn() {
        if (!dimEnabled || dimmed) return
        dimmed = true
        animateDim(1f, dimMs)
    }

    private fun dimOut() {
        if (!dimmed) return
        dimmed = false
        animateDim(0f, (dimMs * 1.5f).toLong())
    }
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
        dimOut()
        if (strokes.isEmpty()) return
        val all = ArrayList(strokes)
        strokes.clear()
        trail.release(SystemClock.uptimeMillis())
        invalidate()
        if (GestureRecognizer.totalLength(all) > minLengthPx) onGesture?.invoke(all)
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
                if (hypot(e.x - startX, e.y - startY) > slop) { handler.removeCallbacks(longRunnable); dimIn() }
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
                    if (GestureRecognizer.pathLength(stroke) >= slop * 2f) { strokes.add(stroke); trail.lift() }
                    else if (strokes.isEmpty()) handleTap()
                    if (strokes.size >= GestureRecognizer.MAX_STROKES ||
                        (instantStrokes > 0 && strokes.size >= instantStrokes)) commit()
                    else if (strokes.isNotEmpty()) handler.postDelayed(commitRunnable, strokeGapMs)
                    else { trail.clear(); pts.clear(); dimOut() }
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longRunnable)
                handler.removeCallbacks(commitRunnable)
                dimOut()
                clearInk()
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    private fun handleTap() {
        val now = SystemClock.uptimeMillis()
        if (doubleTapEnabled && lastTapAt != 0L && now - lastTapAt <= ViewConfiguration.getDoubleTapTimeout()) {
            lastTapAt = 0L
            onDoubleTap?.invoke()
        } else {
            lastTapAt = now
            onTap?.invoke()
        }
    }

    private fun addPoint(x: Float, y: Float, t: Long) {
        pts.add(PointF(x, y))
        trail.add(x, y, t)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(longRunnable)
        handler.removeCallbacks(commitRunnable)
        dimAnim?.cancel(); dim = 0f; dimmed = false
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (dim > 0f) canvas.drawColor(Color.argb((255 * dimStrength * dim).toInt(), 0, 0, 0))
        val now = SystemClock.uptimeMillis()
        trail.draw(canvas, now)
        if (trail.isActive(now)) postInvalidateOnAnimation()
    }
}
