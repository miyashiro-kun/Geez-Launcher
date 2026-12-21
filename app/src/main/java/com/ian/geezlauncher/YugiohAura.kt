package com.ian.geezlauncher

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Glow lembut dan sedikit partikel di belakang kartu [YugiohTrail], warnanya mengikuti `attribute` kartu
 * (Spell dan Trap mengikuti `frameType`).
 */
class YugiohAura(private val d: Float) {
    companion object {
        const val NONE = 0
        private val NAMES = arrayOf("", "DARK", "LIGHT", "EARTH", "WATER", "FIRE", "WIND", "DIVINE", "SPELL", "TRAP")
        private val GLOW = intArrayOf(0, 0x8E3DFF, 0xFFF3A0, 0xC98A3D, 0x2E9BFF, 0xFF5A1F, 0x4DFF9E, 0xFFC928, 0x18C9A8, 0xE83E9C)
        private val DOT = intArrayOf(0, 0xB060FF, 0xFFFBE0, 0xD2A064, 0x8FD6FF, 0xFF9A2E, 0xB8FFD8, 0xFFE066, 0x6CFFDC, 0xFF80C8)
        private const val COUNT = 5              // jumlah partikel per kartu
        private const val STRENGTH = 0.75f       // kepekatan glow: kecilkan bila masih terlalu terang

        fun elementOf(name: String): Int = max(NONE, NAMES.indexOf(name.trim().uppercase()))
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val oval = RectF()
    private val path = Path()

    /** Glow radius 1 per elemen; digambar dengan skala kanvas. */
    private val glows = Array(NAMES.size) { e ->
        val rgb = GLOW[e]
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, 1f,
                intArrayOf((0xB0 shl 24) or rgb, (0x70 shl 24) or rgb, rgb),     // warna terakhir: alpha 0
                floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP)
        }
    }

    /**
     * Gambar glow di belakang kartu berpusat ([x], [y]) berukuran [w] x [h].
     * [rot] = putaran kartu (derajat), [squeeze] = lebar tampak saat flip (0..1), [a] = kepekatan.
     */
    fun draw(c: Canvas, elem: Int, x: Float, y: Float, w: Float, h: Float, rot: Float, squeeze: Float,
             age: Float, seed: Float, a: Float) {
        if (elem <= NONE || elem >= NAMES.size || a <= 0.01f) return
        val pulse = 1f + 0.04f * sin(age * 3f + seed * 6.2831855f)     // denyut halus
        c.save()
        c.translate(x, y)
        c.rotate(rot)
        c.scale(w * 0.86f * (0.55f + 0.45f * squeeze) * pulse, h * 0.73f * pulse)
        val glow = glows[elem]
        glow.alpha = (255f * a * STRENGTH).toInt().coerceIn(0, 255)
        c.drawCircle(0f, 0f, 1f, glow)
        c.restore()

        // partikel tegak terhadap layar, supaya api dan gelembung tetap naik walau kartu berputar
        c.save()
        c.translate(x, y)
        particles(c, elem, w * 0.68f, h * 0.6f, age, seed, a)
        c.restore()
    }

    private fun frac(v: Float): Float = v - floor(v)
    /** Angka acak tetap 0..1 untuk partikel ke-[i]. */
    private fun rand(seed: Float, i: Int): Float = frac(sin(seed * 91.7f + i * 12.9898f) * 43758.547f)

    /** Beberapa partikel kecil. Posisinya dihitung dari umur kartu, tidak ada yang disimpan per frame. */
    private fun particles(c: Canvas, elem: Int, rx: Float, ry: Float, age: Float, seed: Float, a: Float) {
        val rgb = DOT[elem]
        for (i in 0 until COUNT) {
            val r1 = rand(seed, i)
            val r2 = rand(seed, i + 20)
            val p = frac(age * (0.5f + 0.3f * r1) + r2)              // siklus hidup 0..1
            val fade = a * sin(p * 3.14159f)
            val t = r1 * 6.2831855f + age * 1.6f                     // sudut orbit
            val side = if (i % 2 == 0) 1f else -1f
            val sideX = side * rx * (0.8f + 0.3f * r2)
            val size = (1.6f + 1.6f * r2) * d
            val color = ((230f * fade).toInt().coerceIn(0, 255) shl 24) or rgb
            fill.color = color
            line.color = color
            line.strokeWidth = 1.2f * d
            when (elem) {
                6 -> {                                               // WIND: goresan angin mengorbit
                    oval.set(-rx * 1.05f, -ry * (0.3f + 0.6f * r2), rx * 1.05f, ry * (0.3f + 0.6f * r2))
                    c.drawArc(oval, (t * 90f) % 360f, 28f, false, line)
                }
                5 -> {                                               // FIRE: bara naik
                    c.drawCircle(sideX + sin(age * 6f + i) * 2f * d, ry * (0.8f - 1.6f * p), size * (1f - 0.6f * p), fill)
                }
                4 -> {                                               // WATER: gelembung naik
                    c.drawCircle(sideX + sin(age * 3f + i) * 3f * d, ry * (0.9f - 1.8f * p), size * 1.2f, line)
                }
                3 -> {                                               // EARTH: kerikil mengorbit
                    c.save()
                    c.translate(cos(t * 0.6f) * rx * 1.05f, sin(t * 0.6f) * ry * 0.95f)
                    c.rotate(t * 70f)
                    c.drawRect(-size, -size * 0.8f, size, size * 0.8f, fill)
                    c.restore()
                }
                1 -> {                                               // DARK: asap kecil tersedot ke kartu
                    val k = 1.3f - 0.5f * p
                    c.drawCircle(cos(t + p * 2f) * rx * k, sin(t + p * 2f) * ry * k, size * 1.5f, fill)
                }
                8 -> {                                               // SPELL: titik sihir mengorbit
                    c.drawCircle(cos(t) * rx * 1.05f, sin(t) * ry * 0.95f, size, fill)
                }
                9 -> {                                               // TRAP: percikan listrik pendek
                    val px = sideX
                    val py = (r2 * 2f - 1f) * ry * 0.9f
                    path.reset()
                    path.moveTo(px, py - 4f * d); path.lineTo(px + 2.5f * d, py)
                    path.lineTo(px - 2f * d, py + 1f * d); path.lineTo(px, py + 5f * d)
                    c.drawPath(path, line)
                }
                else -> {                                            // LIGHT dan DIVINE: kerlip bintang
                    val px = sideX
                    val py = (r1 * 2f - 1f) * ry
                    val s2 = size * 2f
                    c.drawLine(px - s2, py, px + s2, py, line)
                    c.drawLine(px, py - s2, px, py + s2, line)
                }
            }
        }
    }
}
