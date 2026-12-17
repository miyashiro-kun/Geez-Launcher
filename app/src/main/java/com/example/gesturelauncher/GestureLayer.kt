package com.example.gesturelauncher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.hypot

/**
 * Layar utama: menangkap goresan di area kosong, menggambar jejak "tinta" bercahaya,
 * dan mendeteksi tekan-tahan. Sentuhan di atas widget ditangani widget itu sendiri.
 */
class GestureLayer(ctx: Context) : FrameLayout(ctx) {

    /** Dipanggil setelah semua goresan selesai (jeda [strokeGapMs] tanpa goresan baru). */
    var onGesture: ((List<List<PointF>>) -> Unit)? = null
    var strokeGapMs: Long = 600L
    var onLongPress: (() -> Unit)? = null
    var inkColor: Int = Color.WHITE
        set(v) { field = v; invalidate() }

    private val pts = ArrayList<PointF>()
    private val strokes = ArrayList<List<PointF>>()
    private val path = Path()
    private var inkAlpha = 1f
    private var fade: ValueAnimator? = null
    private var longFired = false
    private var startX = 0f
    private var startY = 0f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val handler = Handler(Looper.getMainLooper())

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 26f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private val longRunnable = Runnable {
        longFired = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        clearInk()
        onLongPress?.invoke()
    }

    private val commitRunnable = Runnable { commit() }

    private fun clearInk() {
        fade?.cancel()
        path.reset(); pts.clear(); strokes.clear(); invalidate()
    }

    /** Jeda habis: semua goresan terkumpul dianggap satu gestur. */
    private fun commit() {
        if (strokes.isEmpty()) return
        val all = ArrayList(strokes)
        strokes.clear()
        startFade()
        if (GestureRecognizer.totalLength(all) > 120f) onGesture?.invoke(all)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                handler.removeCallbacks(commitRunnable)
                fade?.cancel()
                // goresan lanjutan: jejak sebelumnya tetap tampil; goresan pertama: mulai bersih
                if (strokes.isEmpty()) path.reset()
                pts.clear()
                inkAlpha = 1f
                longFired = false
                startX = e.x; startY = e.y
                path.moveTo(e.x, e.y)
                pts.add(PointF(e.x, e.y))
                // tekan-tahan = menu, hanya jika belum ada goresan yang menunggu
                if (strokes.isEmpty())
                    handler.postDelayed(longRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (longFired) return true
                if (hypot(e.x - startX, e.y - startY) > slop) handler.removeCallbacks(longRunnable)
                for (i in 0 until e.historySize) addPoint(e.getHistoricalX(i), e.getHistoricalY(i))
                addPoint(e.x, e.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longRunnable)
                if (!longFired) {
                    addPoint(e.x, e.y)
                    val stroke = ArrayList(pts)
                    // ketukan / goresan terlalu pendek diabaikan
                    if (GestureRecognizer.pathLength(stroke) >= slop * 2f) strokes.add(stroke)
                    if (strokes.size >= GestureRecognizer.MAX_STROKES) commit()
                    else if (strokes.isNotEmpty()) handler.postDelayed(commitRunnable, strokeGapMs)
                    else { path.reset(); pts.clear(); invalidate() }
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

    private fun addPoint(x: Float, y: Float) {
        val last = pts.last()
        path.quadTo(last.x, last.y, (x + last.x) / 2f, (y + last.y) / 2f)
        pts.add(PointF(x, y))
    }

    private fun startFade() {
        fade?.cancel()
        fade = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 500
            addUpdateListener { inkAlpha = it.animatedValue as Float; invalidate() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) {
                    if (inkAlpha <= 0.01f) { path.reset(); pts.clear(); invalidate() }
                }
            })
            start()
        }
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (path.isEmpty) return
        val a = (inkAlpha * 255).toInt()
        glow.color = (inkColor and 0x00FFFFFF) or ((a * 0.25f).toInt() shl 24)
        core.color = (inkColor and 0x00FFFFFF) or (a shl 24)
        canvas.drawPath(path, glow)
        canvas.drawPath(path, core)
    }
}
