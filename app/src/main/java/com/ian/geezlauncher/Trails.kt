package com.ian.geezlauncher

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Sepuluh jenis jejak gestur. */
enum class TrailType(val id: String, val title: String, val desc: String) {
    SUMI("sumi", "Tinta Sumi", "Kuas tinta hitam ala kaligrafi Jepang: tebal saat digores pelan, tipis dan kering saat cepat."),
    RIPPLE("ripple", "Riak Air", "Riak melebar di sepanjang goresan, seperti menulis di permukaan air."),
    NEON("neon", "Cahaya Neon", "Garis bercahaya lembut dengan titik terang di ujung jari."),
    EMBER("ember", "Bara Api", "Percikan bara menyala yang naik, berubah warna, lalu padam."),
    SPARKLE("sparkle", "Kilau Bintang", "Taburan bintang kecil yang berkelip dan berputar pelan."),
    AURORA("aurora", "Aurora", "Pita warna pelangi yang mengalir dan memudar di belakang jari."),
    COMET("comet", "Komet", "Kepala terang dengan ekor biru yang meruncing dan debu bintang."),
    BUBBLE("bubble", "Gelembung", "Gelembung sabun melayang naik sambil bergoyang, lalu pecah."),
    LIGHTNING("lightning", "Petir", "Sambaran listrik ungu yang berkedip, kadang bercabang."),
    SAKURA("sakura", "Sakura", "Kelopak bunga sakura berguguran pelan mengikuti goresan.");

    fun create(density: Float): Trail = when (this) {
        SUMI -> SumiTrail(density)
        RIPPLE -> RippleTrail(density)
        NEON -> NeonTrail(density)
        EMBER -> EmberTrail(density)
        SPARKLE -> SparkleTrail(density)
        AURORA -> AuroraTrail(density)
        COMET -> CometTrail(density)
        BUBBLE -> BubbleTrail(density)
        LIGHTNING -> LightningTrail(density)
        SAKURA -> SakuraTrail(density)
    }

    companion object {
        fun fromId(id: String?): TrailType = values().firstOrNull { it.id == id } ?: NEON
    }
}

/**
 * Dasar semua jejak. Pemakai memanggil [begin]/[add]/[end] saat jari menggambar,
 * [release] ketika gestur selesai (jejak memudar), dan [draw] tiap frame.
 * Selama [isActive] true, pemakai harus terus meminta frame berikutnya.
 */
abstract class Trail(protected val d: Float) {

    protected class Pt(@JvmField val x: Float, @JvmField val y: Float, @JvmField val t: Long)
    protected class Stroke {
        @JvmField val pts = ArrayList<Pt>()
        @JvmField var done = false
    }

    protected val strokes = ArrayList<Stroke>()
    protected var releasedAt = -1L
    protected open val fadeMs: Long = 500L

    /** Warna kontras terhadap latar (putih di wallpaper gelap, gelap di wallpaper terang). */
    var ink: Int = Color.WHITE

    private var lastNow = 0L

    fun begin(x: Float, y: Float, t: Long) {
        if (releasedAt >= 0L) { strokes.clear(); releasedAt = -1L }
        val s = Stroke()
        s.pts.add(Pt(x, y, t))
        strokes.add(s)
        onAdd(x, y, t, true)
    }

    fun add(x: Float, y: Float, t: Long) {
        val s = strokes.lastOrNull() ?: return
        if (s.done) return
        s.pts.add(Pt(x, y, t))
        onAdd(x, y, t, false)
    }

    fun end() {
        val s = strokes.lastOrNull()
        if (s != null) s.done = true
    }

    fun release(now: Long) { if (strokes.isNotEmpty()) releasedAt = now }

    /** Hapus garis; partikel yang sudah terlanjur muncul dibiarkan padam sendiri. */
    fun clear() { strokes.clear(); releasedAt = -1L }

    fun isActive(now: Long): Boolean = strokes.isNotEmpty() || hasLive()

    fun draw(c: Canvas, now: Long) {
        val dt = if (lastNow == 0L) 16L else (now - lastNow).coerceIn(0L, 50L)
        lastNow = now
        render(c, now, dt)
        if (releasedAt >= 0L && fade(now) <= 0f) { strokes.clear(); releasedAt = -1L }
    }

    protected open fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {}
    protected open fun hasLive(): Boolean = false
    protected abstract fun render(c: Canvas, now: Long, dt: Long)

    /** 1 = penuh, 0 = hilang. */
    protected fun fade(now: Long): Float =
        if (releasedAt < 0L) 1f else (1f - (now - releasedAt) / fadeMs.toFloat()).coerceIn(0f, 1f)

    /** Telusuri ruas garis yang lebih muda dari [windowMs]; k = 1 (baru) .. 0 (tua). */
    protected fun eachRecent(now: Long, windowMs: Long, block: (Pt, Pt, Float) -> Unit) {
        for (s in strokes) {
            val p = s.pts
            for (i in 1 until p.size) {
                val age = max(0L, now - p[i].t)
                if (age < windowMs) block(p[i - 1], p[i], 1f - age / windowMs.toFloat())
            }
        }
    }

    protected fun head(): Pt? {
        val s = strokes.lastOrNull() ?: return null
        if (s.done || releasedAt >= 0L) return null
        return s.pts.lastOrNull()
    }

    protected fun mix(a: Int, b: Int, t: Float): Int = ColorUtils.blendARGB(a, b, t.coerceIn(0f, 1f))
    protected fun rnd(): Float = Random.nextFloat()
}

// ───────────────────────── 1. Cahaya Neon ─────────────────────────

class NeonTrail(d: Float) : Trail(d) {
    private val path = Path()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a <= 0f) return
        path.reset()
        for (s in strokes) {
            val p = s.pts
            if (p.size < 2) continue
            path.moveTo(p[0].x, p[0].y)
            for (i in 1 until p.size) {
                val l = p[i - 1]
                val q = p[i]
                path.quadTo(l.x, l.y, (l.x + q.x) / 2f, (l.y + q.y) / 2f)
            }
            path.lineTo(p.last().x, p.last().y)
        }
        line.strokeWidth = 20f * d; line.color = withAlpha(ink, 0.10f * a); c.drawPath(path, line)
        line.strokeWidth = 11f * d; line.color = withAlpha(ink, 0.22f * a); c.drawPath(path, line)
        line.strokeWidth = 3.6f * d; line.color = withAlpha(ink, a); c.drawPath(path, line)
        val h = head()
        if (h != null) {
            dot.color = withAlpha(ink, 0.25f); c.drawCircle(h.x, h.y, 13f * d, dot)
            dot.color = withAlpha(ink, 0.9f); c.drawCircle(h.x, h.y, 5f * d, dot)
        }
    }
}

// ───────────────────────── 2. Tinta Sumi ─────────────────────────

class SumiTrail(d: Float) : Trail(d) {
    override val fadeMs = 1100L
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B0B0D.toInt() }
    private var buf = FloatArray(3 * 1024)
    private var cnt = 0

    private fun push(x: Float, y: Float, r: Float) {
        if ((cnt + 1) * 3 > buf.size) buf = buf.copyOf(buf.size * 2)
        val o = cnt * 3
        buf[o] = x; buf[o + 1] = y; buf[o + 2] = r
        cnt++
    }

    private fun build(s: Stroke) {
        val p = s.pts
        val n = p.size
        if (n < 2) return
        // haluskan sedikit supaya goresan tidak bergerigi
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        for (i in 0 until n) {
            val a = p[max(i - 1, 0)]
            val b = p[i]
            val c = p[min(i + 1, n - 1)]
            xs[i] = a.x * 0.25f + b.x * 0.5f + c.x * 0.25f
            ys[i] = a.y * 0.25f + b.y * 0.5f + c.y * 0.25f
        }
        // lebar kuas: pelan = tebal, cepat = tipis
        val maxW = 15f * d
        val minW = 3.2f * d
        val ws = FloatArray(n)
        var w = maxW * 0.55f
        for (i in 0 until n) {
            var v = 0f
            if (i > 0) {
                val dtMs = max(1L, p[i].t - p[i - 1].t).toFloat()
                v = hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]) / dtMs / d   // dp per ms
            }
            val k = (v / 2f).coerceIn(0f, 1f)
            val target = maxW - (maxW - minW) * k
            w += (target - w) * 0.12f
            ws[i] = w
        }
        // awal goresan: kuas menyentuh kertas
        val head = min(n, 7)
        for (i in 0 until head) ws[i] = ws[i] * (0.4f + 0.6f * (i / head.toFloat()))
        // akhir goresan: kuas diangkat (tome/hane)
        if (s.done) {
            val m = min(n, 14)
            for (j in 0 until m) ws[n - 1 - j] = ws[n - 1 - j] * (0.15f + 0.85f * (j / m.toFloat()))
        }
        for (i in 1 until n) {
            val dx = xs[i] - xs[i - 1]
            val dy = ys[i] - ys[i - 1]
            val seg = hypot(dx, dy)
            val r0 = ws[i - 1] / 2f
            val r1 = ws[i] / 2f
            val step = max(0.9f * d, min(r0, r1) * 0.55f)
            val k = max(1, ceil(seg / step).toInt())
            for (j in 0 until k) {
                val t = j / k.toFloat()
                push(xs[i - 1] + dx * t, ys[i - 1] + dy * t, r0 + (r1 - r0) * t)
            }
        }
        push(xs[n - 1], ys[n - 1], ws[n - 1] / 2f)
    }

    override fun render(c: Canvas, now: Long, dt: Long) {
        val fa = fade(now)
        if (fa <= 0f) return
        cnt = 0
        for (s in strokes) build(s)
        // tepi tinta meresap (kontras di wallpaper gelap maupun terang)
        halo.color = withAlpha(ink, 0.20f * fa)
        for (i in 0 until cnt) c.drawCircle(buf[i * 3], buf[i * 3 + 1], buf[i * 3 + 2] * 1.3f, halo)
        body.alpha = (255 * fa).toInt()
        for (i in 0 until cnt) c.drawCircle(buf[i * 3], buf[i * 3 + 1], buf[i * 3 + 2], body)
    }
}

// ───────────────────────── 3. Riak Air ─────────────────────────

class RippleTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Ripple(val x: Float, val y: Float, val born: Long, val maxR: Float)

    private val ripples = ArrayList<Ripple>()
    private var lastX = 0f
    private var lastY = 0f
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 15f * d) {
            ripples.add(Ripple(x, y, t, (30f + rnd() * 14f) * d))
            if (ripples.size > 70) ripples.removeAt(0)
            lastX = x; lastY = y
        }
    }

    override fun hasLive(): Boolean = ripples.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val water = if (ColorUtils.calculateLuminance(ink) > 0.5) 0xFFA5E8FF.toInt() else 0xFF1976D2.toInt()
        val life = 1300f
        var i = ripples.size - 1
        while (i >= 0) {
            val r = ripples[i]
            val age = max(0L, now - r.born) / life
            if (age >= 1f) { ripples.removeAt(i); i--; continue }
            for (k in 0..2) {
                val p = ((age - k * 0.13f) / 0.61f).coerceIn(0f, 1f)
                if (p <= 0f) continue
                val eased = 1f - (1f - p).pow(3)
                val rad = r.maxR * eased * (1f - k * 0.22f)
                val al = (1f - p).pow(1.5f) * (0.85f - k * 0.22f)
                if (k == 0) {
                    fill.color = withAlpha(water, 0.10f * (1f - p))
                    c.drawCircle(r.x, r.y, rad, fill)
                }
                ring.strokeWidth = ((2.6f - k * 0.5f) * (1f - p * 0.6f) + 0.6f) * d
                ring.color = withAlpha(water, al)
                c.drawCircle(r.x, r.y, rad, ring)
            }
            i--
        }
        val h = head()
        if (h != null) {
            fill.color = withAlpha(water, 0.35f); c.drawCircle(h.x, h.y, 9f * d, fill)
            fill.color = withAlpha(water, 0.9f); c.drawCircle(h.x, h.y, 4f * d, fill)
        }
    }
}

// ───────────────────────── 4. Bara Api ─────────────────────────

class EmberTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Ember(var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float) {
        var age = 0f
    }

    private val embers = ArrayList<Ember>()
    private var lastX = 0f
    private var lastY = 0f
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun spawn(x: Float, y: Float) {
        if (embers.size >= 450) return
        embers.add(Ember(
            x + (rnd() - 0.5f) * 6f * d, y + (rnd() - 0.5f) * 6f * d,
            (rnd() - 0.5f) * 60f * d, -(25f + rnd() * 110f) * d,
            450f + rnd() * 800f, (1.4f + rnd() * 3.6f) * d
        ))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first) {
            lastX = x; lastY = y
            for (i in 0 until 4) spawn(x, y)
            return
        }
        val dist = hypot(x - lastX, y - lastY)
        val steps = (dist / (5f * d)).toInt()
        if (steps > 0) {
            for (i in 1..steps) {
                val f = i / (steps + 1f)
                spawn(lastX + (x - lastX) * f, lastY + (y - lastY) * f)
            }
            lastX = x; lastY = y
        }
    }

    override fun hasLive(): Boolean = embers.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        // inti api: garis panas yang cepat mendingin
        eachRecent(now, 380L) { a, b, k ->
            line.strokeWidth = (1.5f + 4.5f * k) * d
            line.color = withAlpha(mix(0xFFE8341C.toInt(), 0xFFFFF3B0.toInt(), k), k)
            c.drawLine(a.x, a.y, b.x, b.y, line)
        }
        val h = head()
        if (h != null) {
            spawn(h.x, h.y)
            dot.color = withAlpha(0xFFFFB74D.toInt(), 0.35f); c.drawCircle(h.x, h.y, 11f * d, dot)
            dot.color = withAlpha(0xFFFFF8E1.toInt(), 0.95f); c.drawCircle(h.x, h.y, 4f * d, dot)
        }
        val sec = dt / 1000f
        var i = embers.size - 1
        while (i >= 0) {
            val e = embers[i]
            e.age += dt
            if (e.age >= e.life) { embers.removeAt(i); i--; continue }
            e.x += e.vx * sec
            e.y += e.vy * sec
            e.vx += (rnd() - 0.5f) * 400f * d * sec
            e.vy *= (1f - 0.6f * sec)
            val p = e.age / e.life
            val col = if (p < 0.5f) mix(0xFFFFF176.toInt(), 0xFFFF9100.toInt(), p * 2f)
            else mix(0xFFFF9100.toInt(), 0xFFD32F2F.toInt(), (p - 0.5f) * 2f)
            val al = (1f - p).pow(0.8f)
            val r = e.size * (1f - 0.65f * p)
            dot.color = withAlpha(col, al * 0.22f); c.drawCircle(e.x, e.y, r * 2.6f, dot)
            dot.color = withAlpha(col, al); c.drawCircle(e.x, e.y, r, dot)
            i--
        }
    }
}

// ───────────────────────── 5. Kilau Bintang ─────────────────────────

class SparkleTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Spark(
        var x: Float, var y: Float, val size: Float, val life: Float,
        var rot: Float, val rotV: Float, val vx: Float, val vy: Float, val color: Int, val phase: Float
    ) { var age = 0f }

    private val sparks = ArrayList<Spark>()
    private var lastX = 0f
    private var lastY = 0f
    private val palette = intArrayOf(
        0xFFFFD54F.toInt(), 0xFFFF80AB.toInt(), 0xFF80D8FF.toInt(),
        0xFFFFFFFF.toInt(), 0xFFB388FF.toInt(), 0xFF69F0AE.toInt()
    )
    private val star = Path().apply {
        for (i in 0 until 8) {
            val ang = Math.toRadians((i * 45 - 90).toDouble())
            val r = if (i % 2 == 0) 1f else 0.26f
            val px = (kotlin.math.cos(ang) * r).toFloat()
            val py = (kotlin.math.sin(ang) * r).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    private fun spawn(x: Float, y: Float) {
        if (sparks.size >= 260) return
        sparks.add(Spark(
            x + (rnd() - 0.5f) * 18f * d, y + (rnd() - 0.5f) * 18f * d,
            (5f + rnd() * 8f) * d, 600f + rnd() * 600f,
            rnd() * 90f, (rnd() - 0.5f) * 180f,
            (rnd() - 0.5f) * 20f * d, (8f + rnd() * 30f) * d,
            palette[(rnd() * palette.size).toInt().coerceAtMost(palette.size - 1)], rnd() * 6.28f
        ))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first) {
            lastX = x; lastY = y
            for (i in 0 until 3) spawn(x, y)
            return
        }
        val dist = hypot(x - lastX, y - lastY)
        val steps = (dist / (10f * d)).toInt()
        if (steps > 0) {
            for (i in 1..steps) {
                val f = i / (steps + 1f)
                spawn(lastX + (x - lastX) * f, lastY + (y - lastY) * f)
            }
            lastX = x; lastY = y
        }
    }

    override fun hasLive(): Boolean = sparks.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        // benang cahaya tipis penghubung
        eachRecent(now, 450L) { a, b, k ->
            line.strokeWidth = (0.8f + 2f * k) * d
            line.color = withAlpha(0xFFFFC107.toInt(), 0.55f * k)
            c.drawLine(a.x, a.y, b.x, b.y, line)
        }
        val h = head()
        if (h != null && rnd() < 0.5f) spawn(h.x, h.y)
        val sec = dt / 1000f
        val pi = 3.14159265f
        var i = sparks.size - 1
        while (i >= 0) {
            val s = sparks[i]
            s.age += dt
            if (s.age >= s.life) { sparks.removeAt(i); i--; continue }
            s.x += s.vx * sec
            s.y += s.vy * sec
            s.rot += s.rotV * sec
            val p = s.age / s.life
            val sc = sin(pi * p).coerceAtLeast(0f).pow(0.6f)
            val tw = (0.72f + 0.28f * sin(s.age * 0.02f + s.phase)).coerceIn(0f, 1f)
            val r = s.size * sc
            fill.color = withAlpha(s.color, 0.18f * tw)
            c.drawCircle(s.x, s.y, r * 1.15f, fill)
            fill.color = withAlpha(s.color, tw)
            c.save()
            c.translate(s.x, s.y)
            c.rotate(s.rot)
            c.scale(r, r)
            c.drawPath(star, fill)
            c.restore()
            i--
        }
    }
}

// ───────────────────────── 6. Aurora ─────────────────────────

class AuroraTrail(d: Float) : Trail(d) {
    override val fadeMs = 350L
    private val hsv = floatArrayOf(0f, 0.6f, 1f)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a <= 0f) return
        eachRecent(now, 1000L) { p, q, k ->
            hsv[0] = (k * 300f + 20f) % 360f
            val col = Color.HSVToColor(hsv)
            line.strokeWidth = (8f + 24f * k) * d; line.color = withAlpha(col, 0.16f * k * a)
            c.drawLine(p.x, p.y, q.x, q.y, line)
            line.strokeWidth = (2f + 6f * k) * d; line.color = withAlpha(col, 0.95f * k * a)
            c.drawLine(p.x, p.y, q.x, q.y, line)
        }
        val h = head()
        if (h != null) {
            dot.color = withAlpha(Color.WHITE, 0.3f); c.drawCircle(h.x, h.y, 12f * d, dot)
            dot.color = withAlpha(Color.WHITE, 0.95f); c.drawCircle(h.x, h.y, 4.5f * d, dot)
        }
    }
}

// ───────────────────────── 7. Komet ─────────────────────────

class CometTrail(d: Float) : Trail(d) {
    override val fadeMs = 350L
    private class Dust(var x: Float, var y: Float, val vx: Float, val vy: Float, val life: Float, val size: Float) { var age = 0f }
    private val dust = ArrayList<Dust>()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (dust.size < 200 && rnd() < 0.7f)
            dust.add(Dust(x, y, (rnd() - 0.5f) * 40f * d, (rnd() - 0.5f) * 40f * d, 500f + rnd() * 500f, (1f + rnd() * 1.8f) * d))
    }

    override fun hasLive() = dust.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a > 0f) {
            eachRecent(now, 700L) { p, q, k ->
                val col = mix(0xFF4FC3F7.toInt(), Color.WHITE, k)
                line.strokeWidth = (3f + 16f * k) * d; line.color = withAlpha(col, 0.18f * k * a)
                c.drawLine(p.x, p.y, q.x, q.y, line)
                line.strokeWidth = (0.8f + 7f * k) * d; line.color = withAlpha(col, k * a)
                c.drawLine(p.x, p.y, q.x, q.y, line)
            }
            val h = head()
            if (h != null) {
                dot.color = withAlpha(0xFF81D4FA.toInt(), 0.3f); c.drawCircle(h.x, h.y, 17f * d, dot)
                dot.color = Color.WHITE; c.drawCircle(h.x, h.y, 6f * d, dot)
            }
        }
        val sec = dt / 1000f
        var i = dust.size - 1
        while (i >= 0) {
            val s = dust[i]
            s.age += dt
            if (s.age >= s.life) { dust.removeAt(i); i--; continue }
            s.x += s.vx * sec; s.y += s.vy * sec
            val p = s.age / s.life
            dot.color = withAlpha(mix(Color.WHITE, 0xFF4FC3F7.toInt(), p), (1f - p) * 0.9f)
            c.drawCircle(s.x, s.y, s.size * (1f - 0.5f * p), dot)
            i--
        }
    }
}

// ───────────────────────── 8. Gelembung ─────────────────────────

class BubbleTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Bub(val x: Float, var y: Float, val r: Float, val vy: Float, val phase: Float, val life: Float) { var age = 0f }
    private val bubbles = ArrayList<Bub>()
    private var lastX = 0f
    private var lastY = 0f
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun spawn(x: Float, y: Float) {
        if (bubbles.size >= 120) return
        bubbles.add(Bub(x + (rnd() - 0.5f) * 10f * d, y, (4f + rnd() * 8f) * d, -(25f + rnd() * 50f) * d, rnd() * 6.28f, 1100f + rnd() * 900f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 14f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = bubbles.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val tint = mix(ink, 0xFF4FC3F7.toInt(), 0.6f)
        val sec = dt / 1000f
        var i = bubbles.size - 1
        while (i >= 0) {
            val b = bubbles[i]
            b.age += dt
            if (b.age >= b.life) { bubbles.removeAt(i); i--; continue }
            b.y += b.vy * sec
            val p = b.age / b.life
            val cx = b.x + sin(b.age * 0.004f + b.phase) * 7f * d
            val pop = ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)   // pecah di akhir
            val r = b.r * (1f + 0.6f * pop)
            val al = 1f - pop
            fill.color = withAlpha(tint, 0.12f * al); c.drawCircle(cx, b.y, r, fill)
            ring.strokeWidth = (1.6f - pop) * d; ring.color = withAlpha(tint, 0.85f * al)
            c.drawCircle(cx, b.y, r, ring)
            if (pop == 0f) { fill.color = withAlpha(Color.WHITE, 0.8f); c.drawCircle(cx - r * 0.35f, b.y - r * 0.35f, r * 0.22f, fill) }
            i--
        }
        val h = head()
        if (h != null) { fill.color = withAlpha(tint, 0.5f); c.drawCircle(h.x, h.y, 5f * d, fill) }
    }
}

// ───────────────────────── 9. Petir ─────────────────────────

class LightningTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private val path = Path()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun bolt(ax: Float, ay: Float, bx: Float, by: Float, jitter: Float) {
        val dx = bx - ax
        val dy = by - ay
        val len = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / len
        val ny = dx / len
        path.moveTo(ax, ay)
        for (m in 1..2) {
            val t = m / 3f
            val o = (rnd() - 0.5f) * jitter
            path.lineTo(ax + dx * t + nx * o, ay + dy * t + ny * o)
        }
        path.lineTo(bx, by)
    }

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a <= 0f) return
        path.reset()
        eachRecent(now, 320L) { p, q, _ -> bolt(p.x, p.y, q.x, q.y, 16f * d) }
        val h = head()
        if (h != null && rnd() < 0.35f) {
            val ang = rnd() * 6.28f
            val len = (18f + rnd() * 28f) * d
            bolt(h.x, h.y, h.x + kotlin.math.cos(ang) * len, h.y + sin(ang) * len, 10f * d)
        }
        line.strokeWidth = 14f * d; line.color = withAlpha(0xFF7C4DFF.toInt(), 0.18f * a); c.drawPath(path, line)
        line.strokeWidth = 6f * d; line.color = withAlpha(0xFFB388FF.toInt(), 0.45f * a); c.drawPath(path, line)
        line.strokeWidth = 2.2f * d; line.color = withAlpha(Color.WHITE, a); c.drawPath(path, line)
        if (h != null) {
            dot.color = withAlpha(0xFFB388FF.toInt(), 0.4f); c.drawCircle(h.x, h.y, 13f * d, dot)
            dot.color = Color.WHITE; c.drawCircle(h.x, h.y, 4f * d, dot)
        }
    }
}

// ───────────────────────── 10. Sakura ─────────────────────────

class SakuraTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Petal(var x: Float, var y: Float, val size: Float, val vy: Float, val sway: Float, val phase: Float,
                         var rot: Float, val rotV: Float, val life: Float) { var age = 0f }
    private val petals = ArrayList<Petal>()
    private var lastX = 0f
    private var lastY = 0f
    private val rect = android.graphics.RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

    private fun spawn(x: Float, y: Float) {
        if (petals.size >= 140) return
        petals.add(Petal(x + (rnd() - 0.5f) * 12f * d, y + (rnd() - 0.5f) * 12f * d, (4f + rnd() * 5f) * d,
            (30f + rnd() * 60f) * d, (15f + rnd() * 30f) * d, rnd() * 6.28f, rnd() * 360f, (rnd() - 0.5f) * 240f, 1200f + rnd() * 1000f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 12f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = petals.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        eachRecent(now, 350L) { p, q, k ->
            line.strokeWidth = (0.8f + 2f * k) * d
            line.color = withAlpha(0xFFF48FB1.toInt(), 0.6f * k)
            c.drawLine(p.x, p.y, q.x, q.y, line)
        }
        val sec = dt / 1000f
        var i = petals.size - 1
        while (i >= 0) {
            val s = petals[i]
            s.age += dt
            if (s.age >= s.life) { petals.removeAt(i); i--; continue }
            s.y += s.vy * sec
            s.x += sin(s.age * 0.003f + s.phase) * s.sway * sec
            s.rot += s.rotV * sec
            val p = s.age / s.life
            val al = if (p > 0.7f) (1f - p) / 0.3f else 1f
            val squash = 0.5f + 0.5f * kotlin.math.abs(sin(s.age * 0.004f + s.phase))
            c.save()
            c.translate(s.x, s.y); c.rotate(s.rot)
            rect.set(-s.size, -s.size * 0.55f * squash, s.size, s.size * 0.55f * squash)
            fill.color = withAlpha(0xFFF8BBD0.toInt(), al); c.drawOval(rect, fill)
            fill.color = withAlpha(0xFFF06292.toInt(), al * 0.7f)
            c.drawCircle(-s.size * 0.6f, 0f, s.size * 0.18f, fill)
            c.restore()
            i--
        }
    }
}
