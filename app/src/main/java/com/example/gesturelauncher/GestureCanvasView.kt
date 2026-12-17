package com.example.gesturelauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider

/** Kanvas gestur: kartu gelap membulat, grid titik, tinta bercahaya. */
class GestureCanvasView(ctx: Context) : View(ctx) {

    var onStroke: ((List<PointF>) -> Unit)? = null
    private val d = ctx.resources.displayMetrics.density
    private val pts = ArrayList<PointF>()
    private val path = Path()

    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 30f; color = 0x33B8FF5A
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 10f; color = Ui.ACCENT
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66FFFFFF; textSize = 16 * d; textAlign = Paint.Align.CENTER
    }

    init {
        background = Ui.shape(0xFF0F1530.toInt(), 28 * d, Ui.STROKE, 1.dp(ctx))
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }

    fun points(): List<PointF> = pts

    fun clear() { pts.clear(); path.reset(); invalidate() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                clear()
                path.moveTo(e.x, e.y); pts.add(PointF(e.x, e.y))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.historySize) {
                    path.lineTo(e.getHistoricalX(i), e.getHistoricalY(i))
                    pts.add(PointF(e.getHistoricalX(i), e.getHistoricalY(i)))
                }
                path.lineTo(e.x, e.y); pts.add(PointF(e.x, e.y))
                invalidate()
            }
            MotionEvent.ACTION_UP -> onStroke?.invoke(pts)
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val step = 28 * d
        var y = step
        while (y < height) {
            var x = step
            while (x < width) { canvas.drawCircle(x, y, 1.5f * d, dot); x += step }
            y += step
        }
        if (pts.isEmpty()) canvas.drawText("Gambar gestur di sini", width / 2f, height / 2f, hint)
        canvas.drawPath(path, glow)
        canvas.drawPath(path, core)
    }
}
