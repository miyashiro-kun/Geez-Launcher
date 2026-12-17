package com.example.gesturelauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import android.view.ViewOutlineProvider

/** Kanvas gestur: kartu gelap membulat, grid titik, tinta bercahaya. */
class GestureCanvasView(ctx: Context) : View(ctx) {

    /** Dipanggil tiap goresan selesai / berubah (tambah, urungkan, hapus). */
    var onChanged: (() -> Unit)? = null
    private val d = ctx.resources.displayMetrics.density
    private val strokes = ArrayList<List<PointF>>()
    private val cur = ArrayList<PointF>()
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

    fun strokes(): List<List<PointF>> = strokes

    fun clear() { strokes.clear(); cur.clear(); path.reset(); invalidate(); onChanged?.invoke() }

    /** Hapus goresan terakhir. */
    fun undo() {
        if (strokes.isEmpty()) return
        strokes.removeAt(strokes.size - 1)
        rebuild(); invalidate(); onChanged?.invoke()
    }

    private fun rebuild() {
        path.reset()
        for (st in strokes) {
            st.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (strokes.size >= GestureRecognizer.MAX_STROKES) {
                    Toast.makeText(context, "Maksimal ${GestureRecognizer.MAX_STROKES} goresan", Toast.LENGTH_SHORT).show()
                    return false
                }
                cur.clear()
                path.moveTo(e.x, e.y); cur.add(PointF(e.x, e.y))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.historySize) {
                    path.lineTo(e.getHistoricalX(i), e.getHistoricalY(i))
                    cur.add(PointF(e.getHistoricalX(i), e.getHistoricalY(i)))
                }
                path.lineTo(e.x, e.y); cur.add(PointF(e.x, e.y))
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                // abaikan ketukan/coretan sangat pendek
                if (GestureRecognizer.pathLength(cur) >= 12 * d) strokes.add(ArrayList(cur))
                cur.clear()
                rebuild(); invalidate()
                onChanged?.invoke()
            }
            MotionEvent.ACTION_CANCEL -> { cur.clear(); rebuild(); invalidate() }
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
        if (strokes.isEmpty() && cur.isEmpty()) canvas.drawText("Gambar gestur di sini", width / 2f, height / 2f, hint)
        canvas.drawPath(path, glow)
        canvas.drawPath(path, core)
    }
}
