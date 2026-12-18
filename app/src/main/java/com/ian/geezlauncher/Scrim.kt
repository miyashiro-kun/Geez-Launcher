package com.ian.geezlauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

object ScrimPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("scrim", Context.MODE_PRIVATE)
    fun top(ctx: Context) = p(ctx).getBoolean("top", false)
    fun bottom(ctx: Context) = p(ctx).getBoolean("bottom", false)
    /** Tinggi gradasi dari tepi layar, dp. */
    fun size(ctx: Context) = p(ctx).getInt("size", 90).coerceIn(20, 200)
    /** Kekuatan 10..100 (%). */
    fun strength(ctx: Context) = p(ctx).getInt("strength", 50).coerceIn(10, 100)
    /** Redupkan layar saat menggambar gestur. */
    fun dim(ctx: Context) = p(ctx).getBoolean("dim", false)
    fun dimStrength(ctx: Context) = p(ctx).getInt("dimStrength", 40).coerceIn(10, 90)
    fun dimMs(ctx: Context) = p(ctx).getInt("dimMs", 200).coerceIn(100, 600)
    fun setDim(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("dim", v).apply()
    fun setDimStrength(ctx: Context, v: Int) = p(ctx).edit().putInt("dimStrength", v).apply()
    fun setDimMs(ctx: Context, v: Int) = p(ctx).edit().putInt("dimMs", v).apply()
    fun setTop(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("top", v).apply()
    fun setBottom(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("bottom", v).apply()
    fun setSize(ctx: Context, v: Int) = p(ctx).edit().putInt("size", v).apply()
    fun setStrength(ctx: Context, v: Int) = p(ctx).edit().putInt("strength", v).apply()
}

/** Warna cahaya tepi (edge light). */
object EdgeLightPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("edgelight", Context.MODE_PRIVATE)
    /** Gestur tidak dikenali. */
    fun errorColor(ctx: Context) = p(ctx).getInt("error", 0xFFFF1744.toInt())
    /** Gestur berhasil ditambahkan. */
    fun addColor(ctx: Context) = p(ctx).getInt("add", 0xFF00E676.toInt())
    fun setErrorColor(ctx: Context, v: Int) = p(ctx).edit().putInt("error", v).apply()
    fun setAddColor(ctx: Context, v: Int) = p(ctx).edit().putInt("add", v).apply()
}

/** Gradasi gelap di tepi atas/bawah agar ikon status bar & navigasi tetap terbaca di wallpaper cerah. */
class ScrimView(ctx: Context) : View(ctx) {
    private var topOn = false
    private var botOn = false
    private var sizePx = 0f
    private var strength = 0.5f
    private val topPaint = Paint()
    private val botPaint = Paint()

    init { isClickable = false; isFocusable = false }

    fun reload() {
        topOn = ScrimPrefs.top(context)
        botOn = ScrimPrefs.bottom(context)
        sizePx = ScrimPrefs.size(context) * resources.displayMetrics.density
        strength = ScrimPrefs.strength(context) / 100f
        rebuild()
        invalidate()
    }

    /** Apakah ikon sistem sebaiknya terang (latar gradasi gelap cukup kuat). */
    fun forcesLightIcons(top: Boolean) = (if (top) topOn else botOn) && strength >= 0.35f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { rebuild() }

    private fun rebuild() {
        if (height == 0) return
        val a = (255 * strength).toInt()
        val colors = intArrayOf(Color.argb(a, 0, 0, 0), Color.argb((a * 0.55f).toInt(), 0, 0, 0), Color.argb((a * 0.15f).toInt(), 0, 0, 0), Color.TRANSPARENT)
        val pos = floatArrayOf(0f, 0.35f, 0.7f, 1f)
        topPaint.shader = LinearGradient(0f, 0f, 0f, sizePx, colors, pos, Shader.TileMode.CLAMP)
        val h = height.toFloat()
        botPaint.shader = LinearGradient(0f, h, 0f, h - sizePx, colors, pos, Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        if (topOn) c.drawRect(0f, 0f, width.toFloat(), sizePx, topPaint)
        if (botOn) c.drawRect(0f, height - sizePx, width.toFloat(), height.toFloat(), botPaint)
    }
}
