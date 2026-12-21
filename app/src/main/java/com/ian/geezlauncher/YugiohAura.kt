package com.ian.geezlauncher

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Aura kartu [YugiohTrail] menurut `attribute` kartu (Spell dan Trap menurut `frameType`).
 * Semua gerak dihitung dari umur kartu, jadi tidak ada partikel yang disimpan atau dialokasikan per frame.
 */
class YugiohAura(private val d: Float) {
    companion object {
        const val NONE = 0
        private const val DARK = 1
        private const val LIGHT = 2
        private const val EARTH = 3
        private const val WATER = 4
        private const val FIRE = 5
        private const val WIND = 6
        private const val DIVINE = 7
        private const val SPELL = 8
        private const val TRAP = 9

        private val NAMES = arrayOf("", "DARK", "LIGHT", "EARTH", "WATER", "FIRE", "WIND", "DIVINE", "SPELL", "TRAP")
        private const val TAU = 6.2831855f

        fun elementOf(name: String): Int = max(NONE, NAMES.indexOf(name.trim().uppercase()))

        private val GLOW = intArrayOf(0, 0x8E3DFF, 0xFFF3A0, 0xC98A3D, 0x2E9BFF, 0xFF5A1F, 0x4DFF9E, 0xFFC928, 0x18C9A8, 0xE83E9C)
        private val MAIN = intArrayOf(0, 0xB060FF, 0xFFFBE0, 0xB9854A, 0x7FD0FF, 0xFF7A1A, 0xA8FFD0, 0xFFD84A, 0x5CFFD8, 0xFF6FC0)
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val oval = RectF()
    private val path = Path()

    /** Cahaya dasar radius 1; digambar dengan skala kanvas. */
    private val glows = Array(NAMES.size) { e ->
        val rgb = GLOW[e]
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(0f, 0f, 1f,
                intArrayOf(argb(0.9f, rgb), argb(0.55f, rgb), argb(0f, rgb)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        }
    }

    private fun argb(a: Float, rgb: Int): Int = ((a.coerceIn(0f, 1f) * 255f).toInt() shl 24) or (rgb and 0xFFFFFF)
    private fun frac(v: Float): Float = v - kotlin.math.floor(v)
    /** Angka acak tetap 0..1 untuk partikel ke-[i]. */
    private fun h(seed: Float, i: Int): Float = frac(sin(seed * 91.7f + i * 12.9898f) * 43758.547f)

    /**
     * Gambar aura di belakang kartu berpusat ([x], [y]) berukuran [w] x [hh].
     * [rot] = putaran kartu (derajat), [squeeze] = lebar tampak saat flip (0..1), [a] = kepekatan.
     */
    fun draw(c: Canvas, elem: Int, x: Float, y: Float, w: Float, hh: Float, rot: Float, squeeze: Float,
             age: Float, seed: Float, a: Float) {
        if (elem <= NONE || elem >= NAMES.size || a <= 0.01f) return
        val rx = w * 0.72f
        val ry = hh * 0.64f
        val pulse = 1f + 0.07f * sin(age * 5f + seed * TAU)

        c.save()
        c.translate(x, y)

        // cahaya dasar mengikuti putaran dan flip kartu
        c.save()
        c.rotate(rot)
        c.scale(w * 0.98f * (0.55f + 0.45f * squeeze) * pulse, hh * 0.84f * pulse)
        val glow = glows[elem]
        glow.alpha = (255f * a).toInt().coerceIn(0, 255)
        c.drawCircle(0f, 0f, 1f, glow)
        c.restore()

        val col = MAIN[elem]
        when (elem) {
            WIND -> wind(c, rx, ry, age, seed, a, col)
            FIRE -> fire(c, rx, ry, age, seed, a)
            WATER -> water(c, rx, ry, age, seed, a, col)
            EARTH -> earth(c, rx, ry, age, seed, a, col)
            LIGHT -> light(c, rx, ry, age, seed, a, col, 10)
            DARK -> dark(c, rx, ry, age, seed, a, col)
            DIVINE -> {
                light(c, rx * 1.15f, ry * 1.15f, age, seed, a, col, 14)
                stroke(col, 0.85f * a, 2f * d)
                oval.set(-rx * 0.8f, -ry - 9f * d, rx * 0.8f, -ry + 5f * d)
                c.drawOval(oval, line)
            }
            SPELL -> spell(c, rx, ry, age, a, col)
            TRAP -> trap(c, rx, ry, age, seed, a, col)
        }
        c.restore()
    }

    private fun stroke(rgb: Int, a: Float, width: Float) { line.color = argb(a, rgb); line.strokeWidth = width }

    /** Pusaran angin: busur yang berputar mengelilingi kartu dan daun kecil yang ikut terbawa. */
    private fun wind(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int) {
        for (i in 0 until 6) {
            val k = 0.85f + i * 0.09f
            val start = (seed * 360f + i * 67f + age * (190f + i * 25f)) % 360f
            val yy = (i - 2.5f) * ry * 0.22f
            oval.set(-rx * k, yy - ry * 0.34f, rx * k, yy + ry * 0.34f)
            stroke(col, 0.35f * a, 3.2f * d)
            c.drawArc(oval, start, 105f, false, line)
            stroke(0xFFFFFF, 0.85f * a, 1.1f * d)
            c.drawArc(oval, start + 45f, 60f, false, line)
        }
        fill.color = argb(0.9f * a, 0x7CE87C)
        for (i in 0 until 5) {
            val t = age * (2.6f + h(seed, i)) + h(seed, i + 9) * TAU
            c.save()
            c.translate(cos(t) * rx * 1.1f, sin(t) * ry * 0.35f + (h(seed, i + 20) - 0.5f) * ry * 1.6f)
            c.rotate(t * 130f)
            oval.set(-3.4f * d, -1.5f * d, 3.4f * d, 1.5f * d)
            c.drawOval(oval, fill)
            c.restore()
        }
    }

    /** Lidah api naik dari sisi dan bawah kartu. */
    private fun fire(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float) {
        for (i in 0 until 18) {
            val p = frac(age * (0.9f + h(seed, i) * 0.7f) + h(seed, i + 30))
            val bx = (h(seed, i + 60) * 2f - 1f) * rx
            val x = bx * (1f - 0.35f * p) + sin(age * 7f + i) * 2.5f * d
            val y = ry * (0.85f - 0.7f * h(seed, i + 90)) - p * ry * 1.1f
            val r = (3f + 4f * h(seed, i + 120)) * d * (1f - p)
            val rgb = if (p < 0.3f) 0xFFE45C else if (p < 0.65f) 0xFF7A1A else 0xD9251D
            fill.color = argb(0.85f * a * (1f - p), rgb)
            path.reset()
            path.moveTo(x, y - r * 2.4f)
            path.quadTo(x + r * 1.4f, y - r * 0.2f, x, y + r)
            path.quadTo(x - r * 1.4f, y - r * 0.2f, x, y - r * 2.4f)
            c.drawPath(path, fill)
        }
    }

    /** Gelembung naik dan riak air melebar. */
    private fun water(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int) {
        for (i in 0 until 3) {
            val p = frac(age * 0.8f + i / 3f)
            val k = 0.75f + 0.55f * p
            oval.set(-rx * k, ry * 0.75f - ry * 0.2f * k, rx * k, ry * 0.75f + ry * 0.2f * k)
            stroke(col, 0.8f * a * (1f - p), 1.6f * d)
            c.drawOval(oval, line)
        }
        for (i in 0 until 12) {
            val p = frac(age * (0.45f + h(seed, i) * 0.4f) + h(seed, i + 30))
            val side = if (i % 2 == 0) 1f else -1f
            val x = side * rx * (0.7f + 0.45f * h(seed, i + 60)) + sin(age * 4f + i) * 3f * d
            val y = ry - p * ry * 2.1f
            val r = (1.8f + 3f * h(seed, i + 90)) * d
            val fade = a * sin(p * 3.14159f)
            stroke(col, 0.95f * fade, 1.1f * d)
            c.drawCircle(x, y, r, line)
            fill.color = argb(0.9f * fade, 0xFFFFFF)
            c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.25f, fill)
        }
    }

    /** Bongkah batu mengorbit dengan debu. */
    private fun earth(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int) {
        for (i in 0 until 8) {
            val t = h(seed, i) * TAU + age * (0.7f + 0.5f * h(seed, i + 10))
            val r = (2.8f + 3.2f * h(seed, i + 20)) * d
            c.save()
            c.translate(cos(t) * rx * 1.08f, sin(t) * ry * 0.95f)
            c.rotate(t * 90f + i * 40f)
            path.reset()
            path.moveTo(-r, -r * 0.3f); path.lineTo(-r * 0.2f, -r); path.lineTo(r, -r * 0.45f)
            path.lineTo(r * 0.7f, r * 0.7f); path.lineTo(-r * 0.5f, r * 0.85f); path.close()
            fill.color = argb(a, if (i % 2 == 0) col else 0x7A5230)
            c.drawPath(path, fill)
            c.restore()
        }
        for (i in 0 until 10) {
            val p = frac(age * 0.7f + h(seed, i + 40))
            fill.color = argb(0.7f * a * (1f - p), 0xE0C08A)
            c.drawCircle((h(seed, i + 50) * 2f - 1f) * rx * (1f + 0.3f * p), ry * (0.95f - 0.35f * p), (1f + 2f * p) * d, fill)
        }
    }

    /** Sinar berputar dan kerlip bintang. */
    private fun light(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int, rays: Int) {
        for (i in 0 until rays) {
            val t = i * TAU / rays + age * 0.6f + seed * TAU
            val k = 1.15f + 0.2f * sin(age * 4f + i * 2.3f)
            stroke(col, 0.55f * a, (if (i % 2 == 0) 2.6f else 1.3f) * d)
            c.drawLine(cos(t) * rx * 0.75f, sin(t) * ry * 0.75f, cos(t) * rx * k, sin(t) * ry * k, line)
        }
        for (i in 0 until 6) {
            val tw = max(0f, sin(age * 5f + h(seed, i) * TAU))
            val x = (h(seed, i + 10) * 2f - 1f) * rx * 1.2f
            val y = (h(seed, i + 20) * 2f - 1f) * ry * 1.1f
            val r = 5f * d * tw
            stroke(0xFFFFFF, a * tw, 1.2f * d)
            c.drawLine(x - r, y, x + r, y, line)
            c.drawLine(x, y - r, x, y + r, line)
        }
    }

    /** Asap kegelapan yang tersedot berpilin dan bara ungu. */
    private fun dark(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int) {
        for (i in 0 until 12) {
            val p = frac(age * 0.55f + h(seed, i))
            val t = h(seed, i + 10) * TAU + p * 3f
            val k = 1.3f - 0.55f * p
            fill.color = argb(0.6f * a * sin(p * 3.14159f), if (i % 2 == 0) 0x14001F else 0x4B127A)
            c.drawCircle(cos(t) * rx * k, sin(t) * ry * k, (4f + 5f * h(seed, i + 20)) * d, fill)
        }
        for (i in 0 until 4) {
            oval.set(-rx * 1.08f, -ry * 1.04f, rx * 1.08f, ry * 1.04f)
            stroke(col, 0.75f * a, 1.6f * d)
            c.drawArc(oval, -age * 150f + i * 90f + seed * 360f, 42f, false, line)
        }
    }

    /** Lingkaran sihir hijau yang berputar. */
    private fun spell(c: Canvas, rx: Float, ry: Float, age: Float, a: Float, col: Int) {
        val r = max(rx, ry) * 1.02f
        stroke(col, 0.8f * a, 1.4f * d)
        c.drawCircle(0f, 0f, r, line)
        c.drawCircle(0f, 0f, r * 0.88f, line)
        for (tri in 0..1) {
            path.reset()
            for (v in 0..2) {
                val t = age * 0.9f + v * TAU / 3f + tri * TAU / 6f
                val x = cos(t) * r * 0.88f
                val y = sin(t) * r * 0.88f
                if (v == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.drawPath(path, line)
        }
    }

    /** Kilatan listrik magenta mengelilingi kartu. */
    private fun trap(c: Canvas, rx: Float, ry: Float, age: Float, seed: Float, a: Float, col: Int) {
        val step = (age * 14f).toInt()                      // bentuk kilat berganti 14 kali per detik
        for (i in 0 until 4) {
            val t0 = h(seed, step + i * 17) * TAU
            path.reset()
            for (v in 0..5) {
                val t = t0 + v * 0.2f
                val k = 0.95f + 0.35f * h(seed, step * 7 + i * 11 + v)
                if (v == 0) path.moveTo(cos(t) * rx * k, sin(t) * ry * k) else path.lineTo(cos(t) * rx * k, sin(t) * ry * k)
            }
            stroke(col, 0.6f * a, 3f * d)
            c.drawPath(path, line)
            stroke(0xFFFFFF, 0.9f * a, 1f * d)
            c.drawPath(path, line)
        }
    }
}
