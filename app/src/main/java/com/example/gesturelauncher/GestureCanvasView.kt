package com.example.gesturelauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View

/** Kanvas untuk menggambar gestur saat registrasi. */
class GestureCanvasView(ctx: Context) : View(ctx) {

    var onStroke: ((List<PointF>) -> Unit)? = null
    private val pts = ArrayList<PointF>()
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = 0xFF1565C0.toInt()
    }

    init { setBackgroundColor(0xFFF2F2F2.toInt()) }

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
                for (i in 0 until e.historySize) { path.lineTo(e.getHistoricalX(i), e.getHistoricalY(i)); pts.add(PointF(e.getHistoricalX(i), e.getHistoricalY(i))) }
                path.lineTo(e.x, e.y); pts.add(PointF(e.x, e.y))
                invalidate()
            }
            MotionEvent.ACTION_UP -> onStroke?.invoke(pts)
        }
        return true
    }

    override fun onDraw(canvas: Canvas) { canvas.drawPath(path, paint) }
}
