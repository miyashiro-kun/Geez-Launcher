package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.view.View

/**
 * Cahaya di sisi kiri dan kanan layar (seperti layar melengkung): terang di bagian tengah,
 * memudar ke arah atas dan bawah. Satu kedip singkat, tidak menangkap sentuhan.
 */
class EdgeFlashView(ctx: Context) : View(ctx) {
    private val density = ctx.resources.displayMetrics.density
    private var color = 0xFFFF1744.toInt()
    private val left = Paint()
    private val right = Paint()
    private val mask = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val depth get() = minOf(80f * density, width * 0.22f)

    init {
        alpha = 0f
        isClickable = false
        isFocusable = false
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { rebuild() }

    private fun rebuild() {
        if (width == 0 || height == 0) return
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        val cols = intArrayOf(Color.argb(235, r, g, b), Color.argb(120, r, g, b), Color.argb(34, r, g, b), Color.argb(0, r, g, b))
        val pos = floatArrayOf(0f, 0.35f, 0.7f, 1f)
        val dp = depth
        left.shader = LinearGradient(0f, 0f, dp, 0f, cols, pos, Shader.TileMode.CLAMP)
        right.shader = LinearGradient(width.toFloat(), 0f, width - dp, 0f, cols, pos, Shader.TileMode.CLAMP)
        // topeng vertikal: terang di tengah (agak ke bawah), padam di ujung atas/bawah
        val h = height.toFloat()
        mask.shader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(Color.argb(0, 0, 0, 0), Color.argb(120, 0, 0, 0), Color.argb(255, 0, 0, 0), Color.argb(170, 0, 0, 0), Color.argb(0, 0, 0, 0)),
            floatArrayOf(0f, 0.28f, 0.55f, 0.8f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sc = c.saveLayer(0f, 0f, w, h, null)
        c.drawRect(0f, 0f, depth, h, left)
        c.drawRect(w - depth, 0f, w, h, right)
        c.drawRect(0f, 0f, w, h, mask)
        c.restoreToCount(sc)
    }

    /** Satu kedip dengan warna [c]: menyala cepat lalu padam. */
    fun flash(c: Int) {
        color = c
        rebuild()
        invalidate()
        animate().cancel()
        alpha = 0f
        animate().alpha(1f).setDuration(100).withEndAction {
            animate().alpha(0f).setDuration(330).start()
        }.start()
    }
}
