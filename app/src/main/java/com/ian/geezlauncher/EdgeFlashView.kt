package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

/** Kedipan cahaya merah di tepi layar (sekali, singkat). Tidak menangkap sentuhan. */
class EdgeFlashView(ctx: Context) : View(ctx) {
    private val depth = 44f * ctx.resources.displayMetrics.density
    private val red = 0xFFFF1744.toInt()
    private val paints = Array(4) { Paint() }

    init {
        alpha = 0f
        isClickable = false
        isFocusable = false
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val a = withAlpha(red, 0.9f)
        val z = withAlpha(red, 0f)
        paints[0].shader = LinearGradient(0f, 0f, 0f, depth, a, z, Shader.TileMode.CLAMP)                    // atas
        paints[1].shader = LinearGradient(0f, h.toFloat(), 0f, h - depth, a, z, Shader.TileMode.CLAMP)       // bawah
        paints[2].shader = LinearGradient(0f, 0f, depth, 0f, a, z, Shader.TileMode.CLAMP)                    // kiri
        paints[3].shader = LinearGradient(w.toFloat(), 0f, w - depth, 0f, a, z, Shader.TileMode.CLAMP)       // kanan
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawRect(0f, 0f, w, depth, paints[0])
        c.drawRect(0f, h - depth, w, h, paints[1])
        c.drawRect(0f, 0f, depth, h, paints[2])
        c.drawRect(w - depth, 0f, w, h, paints[3])
    }

    /** Satu kedip: menyala cepat lalu padam. */
    fun flash() {
        animate().cancel()
        alpha = 0f
        animate().alpha(1f).setDuration(90).withEndAction {
            animate().alpha(0f).setDuration(260).start()
        }.start()
    }
}
