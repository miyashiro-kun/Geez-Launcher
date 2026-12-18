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

/** Dua puluh lima jenis jejak gestur. */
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
    SAKURA("sakura", "Sakura", "Bunga dan kelopak sakura berbagai bentuk berguguran pelan mengikuti goresan."),
    FIREFLY("firefly", "Kunang-kunang", "Titik cahaya kuning kehijauan yang berdenyut dan melayang acak."),
    HEART("heart", "Hati", "Hati warna-warni yang melayang naik, membesar, lalu menghilang."),
    PIXEL("pixel", "Piksel", "Kotak piksel retro berwarna yang menempel di kisi dan padam bertahap."),
    MATRIX("matrix", "Hujan Digital", "Huruf hijau ala Matrix yang jatuh dari titik goresan."),
    SMOKE("smoke", "Asap", "Kepulan asap lembut yang membesar, naik, dan menipis."),
    SNOW("snow", "Salju", "Kepingan salju enam sisi yang berguguran pelan sambil berputar."),
    FIREWORK("firework", "Kembang Api", "Ledakan percikan warna-warni di sepanjang goresan, lalu jatuh tertarik gravitasi."),
    CONFETTI("confetti", "Konfeti", "Kertas warna-warni yang berhamburan, berputar, dan jatuh."),
    GLITCH("glitch", "Glitch", "Garis merah-hijau-biru yang bergeser dan berkedip seperti layar rusak."),
    HELIX("helix", "DNA Heliks", "Dua untai berpilin dengan anak tangga di sepanjang goresan."),
    CONSTELLATION("constellation", "Rasi Bintang", "Bintang kecil yang saling terhubung garis tipis seperti peta langit."),
    PAW("paw", "Jejak Kaki", "Tapak kaki kucing bergantian kiri-kanan mengikuti arah gerakan."),
    SPLATTER("splatter", "Cipratan Cat", "Bercak cat berwarna cerah lengkap dengan tetesan di sekitarnya."),
    CIRCUIT("circuit", "Sirkuit", "Jalur papan sirkuit bersudut siku dengan titik sambungan bercahaya."),
    RAIN("rain", "Hujan", "Tetesan hujan jatuh dari titik goresan lalu pecah jadi riak kecil.");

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
        FIREFLY -> FireflyTrail(density)
        HEART -> HeartTrail(density)
        PIXEL -> PixelTrail(density)
        MATRIX -> MatrixTrail(density)
        SMOKE -> SmokeTrail(density)
        SNOW -> SnowTrail(density)
        FIREWORK -> FireworkTrail(density)
        CONFETTI -> ConfettiTrail(density)
        GLITCH -> GlitchTrail(density)
        HELIX -> HelixTrail(density)
        CONSTELLATION -> ConstellationTrail(density)
        PAW -> PawTrail(density)
        SPLATTER -> SplatterTrail(density)
        CIRCUIT -> CircuitTrail(density)
        RAIN -> RainTrail(density)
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

/** Enam bentuk bunga/kelopak sakura (radius satuan ≈ 1, titik pusat di 0,0). */
private object SakuraShapes {
    val all: List<Path> by lazy { listOf(starFlower(), splitFlower(), petalHeart(), petalCurve(), puffyFlower(), scallopFlower()) }

    private fun polar(f: (Float) -> Float): Path {
        val p = Path()
        val n = 90
        for (i in 0 until n) {
            val t = (i * 2.0 * Math.PI / n).toFloat()
            val r = f(t)
            val x = sin(t) * r
            val y = -kotlin.math.cos(t) * r          // t = 0 menghadap atas
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return p
    }

    /** 5 kelopak ramping, ujung membulat. */
    private fun starFlower() = polar { t ->
        0.34f + 0.66f * Math.pow(kotlin.math.abs(kotlin.math.cos(2.5f * t)).toDouble(), 0.6).toFloat()
    }

    /** 5 kelopak terpisah yang bertemu di tengah. */
    private fun splitFlower(): Path {
        val p = Path()
        val petal = Path().apply { addOval(android.graphics.RectF(-0.3f, -1f, 0.3f, 0.05f), Path.Direction.CW) }
        val m = android.graphics.Matrix()
        for (i in 0 until 5) {
            m.reset(); m.setRotate(i * 72f)
            val q = Path(petal); q.transform(m); p.addPath(q)
        }
        return p
    }

    /** Satu kelopak berlekuk di ujung (mirip hati). */
    private fun petalHeart() = Path().apply {
        moveTo(0f, -0.62f)
        cubicTo(0.25f, -1f, 0.9f, -0.9f, 0.82f, -0.15f)
        cubicTo(0.75f, 0.45f, 0.35f, 0.85f, 0f, 1f)
        cubicTo(-0.35f, 0.85f, -0.75f, 0.45f, -0.82f, -0.15f)
        cubicTo(-0.9f, -0.9f, -0.25f, -1f, 0f, -0.62f)
        close()
    }

    /** Satu kelopak melengkung, tidak simetris. */
    private fun petalCurve() = Path().apply {
        moveTo(-0.65f, 0.95f)
        cubicTo(-0.95f, 0.25f, -0.5f, -0.7f, 0.3f, -1f)
        cubicTo(0.85f, -0.7f, 0.95f, -0.15f, 0.55f, 0.35f)
        cubicTo(0.25f, 0.75f, -0.25f, 0.98f, -0.65f, 0.95f)
        close()
    }

    /** Bunga tebal dengan 5 kelopak bulat. */
    private fun puffyFlower() = Path().apply {
        for (i in 0 until 5) {
            val a = Math.toRadians((i * 72 - 90).toDouble())
            addCircle((kotlin.math.cos(a) * 0.52).toFloat(), (sin(a) * 0.52).toFloat(), 0.44f, Path.Direction.CW)
        }
        addCircle(0f, 0f, 0.55f, Path.Direction.CW)
    }

    /** Bunga bulat bergerigi lembut. */
    private fun scallopFlower() = polar { t -> 0.8f + 0.2f * kotlin.math.cos(5f * t) }
}

class SakuraTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Petal(var x: Float, var y: Float, val size: Float, val vy: Float, val sway: Float, val phase: Float,
                         var rot: Float, val rotV: Float, val life: Float, val shape: Int, val color: Int) { var age = 0f }
    private val petals = ArrayList<Petal>()
    private var lastX = 0f
    private var lastY = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val pinks = intArrayOf(0xFFFF8FB3.toInt(), 0xFFFF9DBB.toInt(), 0xFFF8BBD0.toInt(), 0xFFFF7BA7.toInt())

    private fun spawn(x: Float, y: Float) {
        if (petals.size >= 140) return
        val sh = SakuraShapes.all.size
        petals.add(Petal(x + (rnd() - 0.5f) * 12f * d, y + (rnd() - 0.5f) * 12f * d, (5f + rnd() * 6f) * d,
            (30f + rnd() * 60f) * d, (15f + rnd() * 30f) * d, rnd() * 6.28f, rnd() * 360f, (rnd() - 0.5f) * 240f,
            1300f + rnd() * 1100f, (rnd() * sh).toInt().coerceAtMost(sh - 1), pinks[(rnd() * pinks.size).toInt().coerceAtMost(pinks.size - 1)]))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 14f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = petals.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        eachRecent(now, 350L) { p, q, k ->
            line.strokeWidth = (0.8f + 2f * k) * d
            line.color = withAlpha(0xFFF48FB1.toInt(), 0.5f * k)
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
            val flip = 0.55f + 0.45f * kotlin.math.abs(sin(s.age * 0.004f + s.phase))   // berputar 3D
            c.save()
            c.translate(s.x, s.y); c.rotate(s.rot); c.scale(s.size * flip, s.size)
            fill.color = withAlpha(s.color, al)
            c.drawPath(SakuraShapes.all[s.shape], fill)
            c.restore()
            i--
        }
    }
}

// ───────────────────────── 11. Kunang-kunang ─────────────────────────

class FireflyTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Fly(var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val size: Float, val phase: Float) { var age = 0f }
    private val flies = ArrayList<Fly>()
    private var lastX = 0f
    private var lastY = 0f
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun spawn(x: Float, y: Float) {
        if (flies.size >= 90) return
        flies.add(Fly(x + (rnd() - 0.5f) * 16f * d, y + (rnd() - 0.5f) * 16f * d, (rnd() - 0.5f) * 30f * d, (rnd() - 0.5f) * 30f * d,
            1200f + rnd() * 1300f, (1.8f + rnd() * 2.2f) * d, rnd() * 6.28f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 16f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = flies.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        var i = flies.size - 1
        while (i >= 0) {
            val f = flies[i]
            f.age += dt
            if (f.age >= f.life) { flies.removeAt(i); i--; continue }
            f.vx += (rnd() - 0.5f) * 220f * d * sec; f.vy += (rnd() - 0.5f) * 220f * d * sec
            f.vx *= 0.98f; f.vy *= 0.98f
            f.x += f.vx * sec; f.y += f.vy * sec
            val p = f.age / f.life
            val env = sin(3.14159f * p).coerceAtLeast(0f)
            val pulse = 0.55f + 0.45f * sin(f.age * 0.008f + f.phase)
            val a = env * pulse
            dot.color = withAlpha(0xFFC6FF00.toInt(), 0.10f * a); c.drawCircle(f.x, f.y, f.size * 5f, dot)
            dot.color = withAlpha(0xFFEEFF41.toInt(), 0.25f * a); c.drawCircle(f.x, f.y, f.size * 2.4f, dot)
            dot.color = withAlpha(0xFFFFFF8D.toInt(), a); c.drawCircle(f.x, f.y, f.size, dot)
            i--
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(0xFFEEFF41.toInt(), 0.5f); c.drawCircle(h.x, h.y, 5f * d, dot) }
    }
}

// ───────────────────────── 12. Hati ─────────────────────────

class HeartTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Heart(var x: Float, var y: Float, val size: Float, val vy: Float, val sway: Float, val phase: Float,
                         val tilt: Float, val life: Float, val color: Int) { var age = 0f }
    private val hearts = ArrayList<Heart>()
    private var lastX = 0f
    private var lastY = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val palette = intArrayOf(0xFFFF5252.toInt(), 0xFFFF4081.toInt(), 0xFFF06292.toInt(), 0xFFE040FB.toInt(), 0xFFFF80AB.toInt())
    private val shape = Path().apply {
        moveTo(0f, 0.95f)
        cubicTo(-1.35f, 0.05f, -0.95f, -0.95f, 0f, -0.4f)
        cubicTo(0.95f, -0.95f, 1.35f, 0.05f, 0f, 0.95f)
        close()
    }

    private fun spawn(x: Float, y: Float) {
        if (hearts.size >= 90) return
        hearts.add(Heart(x + (rnd() - 0.5f) * 10f * d, y, (5f + rnd() * 7f) * d, -(30f + rnd() * 50f) * d,
            (8f + rnd() * 14f) * d, rnd() * 6.28f, (rnd() - 0.5f) * 40f, 1100f + rnd() * 900f,
            palette[(rnd() * palette.size).toInt().coerceAtMost(palette.size - 1)]))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 18f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = hearts.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        var i = hearts.size - 1
        while (i >= 0) {
            val h = hearts[i]
            h.age += dt
            if (h.age >= h.life) { hearts.removeAt(i); i--; continue }
            h.y += h.vy * sec
            val p = h.age / h.life
            val x = h.x + sin(h.age * 0.004f + h.phase) * h.sway
            val grow = (p / 0.2f).coerceIn(0f, 1f)
            val al = if (p > 0.65f) (1f - p) / 0.35f else 1f
            c.save()
            c.translate(x, h.y); c.rotate(h.tilt); c.scale(h.size * grow, h.size * grow)
            fill.color = withAlpha(h.color, al); c.drawPath(shape, fill)
            c.restore()
            i--
        }
        val hd = head()
        if (hd != null) { fill.color = withAlpha(0xFFFF4081.toInt(), 0.6f); c.drawCircle(hd.x, hd.y, 4.5f * d, fill) }
    }
}

// ───────────────────────── 13. Piksel ─────────────────────────

class PixelTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Px(val cx: Int, val cy: Int, val born: Long, val color: Int)
    private val pixels = ArrayList<Px>()
    private val cell = 9f * d
    private val hsv = floatArrayOf(0f, 0.75f, 1f)
    private val fill = Paint()
    private var lastCx = Int.MIN_VALUE
    private var lastCy = Int.MIN_VALUE
    private var hue = 0f

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        val cx = (x / cell).toInt()
        val cy = (y / cell).toInt()
        if (cx == lastCx && cy == lastCy) return
        lastCx = cx; lastCy = cy
        hue = (hue + 9f) % 360f
        hsv[0] = hue
        pixels.add(Px(cx, cy, t, Color.HSVToColor(hsv)))
        if (pixels.size > 220) pixels.removeAt(0)
    }

    override fun hasLive() = pixels.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val life = 900f
        var i = pixels.size - 1
        while (i >= 0) {
            val p = pixels[i]
            val age = max(0L, now - p.born) / life
            if (age >= 1f) { pixels.removeAt(i); i--; continue }
            // pudar bertahap ala retro (4 tingkat), mengecil di akhir
            val step = (1f - age) * 4f
            val al = ceil(step) / 4f
            val inset = if (age > 0.75f) cell * 0.22f else cell * 0.08f
            fill.color = withAlpha(p.color, al)
            c.drawRect(p.cx * cell + inset, p.cy * cell + inset, (p.cx + 1) * cell - inset, (p.cy + 1) * cell - inset, fill)
            i--
        }
        val h = head()
        if (h != null) {
            val cx = (h.x / cell).toInt(); val cy = (h.y / cell).toInt()
            fill.color = withAlpha(Color.WHITE, 0.9f)
            c.drawRect(cx * cell, cy * cell, (cx + 1) * cell, (cy + 1) * cell, fill)
        }
    }
}

// ───────────────────────── 14. Hujan Digital ─────────────────────────

class MatrixTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Drop(val x: Float, var y: Float, val vy: Float, val life: Float) {
        var age = 0f
        var lastSwap = 0f
        val chars = CharArray(7) { GLYPHS[(Math.random() * GLYPHS.length).toInt()] }
    }
    private companion object { const val GLYPHS = "0123456789ABCDEFXZ<>=+*" }

    private val drops = ArrayList<Drop>()
    private var lastX = 0f
    private var lastY = 0f
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.MONOSPACE; textAlign = Paint.Align.CENTER; textSize = 14f * d
    }

    private fun spawn(x: Float, y: Float) {
        if (drops.size >= 60) return
        drops.add(Drop(x, y, (140f + rnd() * 160f) * d, 800f + rnd() * 700f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 13f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = drops.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        val step = txt.textSize * 1.05f
        var i = drops.size - 1
        while (i >= 0) {
            val dr = drops[i]
            dr.age += dt
            if (dr.age >= dr.life) { drops.removeAt(i); i--; continue }
            dr.y += dr.vy * sec
            if (dr.age - dr.lastSwap > 90f) {
                dr.lastSwap = dr.age
                dr.chars[(rnd() * dr.chars.size).toInt().coerceAtMost(dr.chars.size - 1)] = GLYPHS[(rnd() * GLYPHS.length).toInt().coerceAtMost(GLYPHS.length - 1)]
            }
            val env = (1f - dr.age / dr.life).coerceIn(0f, 1f)
            for (k in dr.chars.indices) {
                val a = (1f - k / dr.chars.size.toFloat()) * env
                txt.color = if (k == 0) withAlpha(0xFFE8FFE8.toInt(), a) else withAlpha(0xFF00E676.toInt(), a * 0.9f)
                c.drawText(dr.chars, k, 1, dr.x, dr.y - k * step, txt)
            }
            i--
        }
        val h = head()
        if (h != null) { txt.color = withAlpha(0xFF00E676.toInt(), 0.9f); c.drawText("█", h.x, h.y + 5f * d, txt) }
    }
}

// ───────────────────────── 15. Asap ─────────────────────────

class SmokeTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Puff(var x: Float, var y: Float, val vx: Float, val vy: Float, val r0: Float, val life: Float) { var age = 0f }
    private val puffs = ArrayList<Puff>()
    private var lastX = 0f
    private var lastY = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun spawn(x: Float, y: Float) {
        if (puffs.size >= 150) return
        puffs.add(Puff(x + (rnd() - 0.5f) * 8f * d, y + (rnd() - 0.5f) * 8f * d, (rnd() - 0.5f) * 30f * d,
            -(14f + rnd() * 30f) * d, (6f + rnd() * 6f) * d, 1100f + rnd() * 900f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 7f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = puffs.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        val tone = mix(ink, 0xFF9E9E9E.toInt(), 0.55f)
        var i = puffs.size - 1
        while (i >= 0) {
            val p = puffs[i]
            p.age += dt
            if (p.age >= p.life) { puffs.removeAt(i); i--; continue }
            p.x += p.vx * sec; p.y += p.vy * sec
            val t = p.age / p.life
            val r = p.r0 * (1f + 2.6f * t)
            val a = (1f - t) * (1f - t)
            fill.color = withAlpha(tone, 0.20f * a); c.drawCircle(p.x, p.y, r, fill)
            fill.color = withAlpha(tone, 0.20f * a); c.drawCircle(p.x - r * 0.15f, p.y - r * 0.15f, r * 0.6f, fill)
            i--
        }
    }
}

// ───────────────────────── 16. Salju ─────────────────────────

class SnowTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Flake(var x: Float, var y: Float, val size: Float, val vy: Float, val sway: Float, val phase: Float,
                         var rot: Float, val rotV: Float, val life: Float) { var age = 0f }
    private val flakes = ArrayList<Flake>()
    private var lastX = 0f
    private var lastY = 0f
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Pola 6 lengan + 2 cabang tiap lengan, radius satuan. */
    private val arms = FloatArray(6 * 3 * 4).also { a ->
        var i = 0
        for (k in 0 until 6) {
            val ang = Math.toRadians(k * 60.0)
            val cx = Math.cos(ang).toFloat(); val cy = Math.sin(ang).toFloat()
            a[i++] = 0f; a[i++] = 0f; a[i++] = cx; a[i++] = cy
            val bx = cx * 0.55f; val by = cy * 0.55f
            for (sgn in intArrayOf(-1, 1)) {
                val b = ang + Math.toRadians(50.0 * sgn)
                a[i++] = bx; a[i++] = by
                a[i++] = bx + Math.cos(b).toFloat() * 0.32f; a[i++] = by + Math.sin(b).toFloat() * 0.32f
            }
        }
    }

    private fun spawn(x: Float, y: Float) {
        if (flakes.size >= 80) return
        flakes.add(Flake(x + (rnd() - 0.5f) * 14f * d, y + (rnd() - 0.5f) * 14f * d, (3f + rnd() * 6f) * d,
            (22f + rnd() * 40f) * d, (10f + rnd() * 22f) * d, rnd() * 6.28f, rnd() * 60f, (rnd() - 0.5f) * 90f, 1500f + rnd() * 1300f))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 11f * d) { spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = flakes.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val tone = mix(ink, 0xFF81D4FA.toInt(), 0.45f)
        val sec = dt / 1000f
        var i = flakes.size - 1
        while (i >= 0) {
            val f = flakes[i]
            f.age += dt
            if (f.age >= f.life) { flakes.removeAt(i); i--; continue }
            f.y += f.vy * sec
            f.x += sin(f.age * 0.002f + f.phase) * f.sway * sec
            f.rot += f.rotV * sec
            val p = f.age / f.life
            val al = if (p > 0.7f) (1f - p) / 0.3f else 1f
            if (f.size < 5.5f * d) {
                dot.color = withAlpha(tone, al * 0.9f); c.drawCircle(f.x, f.y, f.size * 0.5f, dot)
            } else {
                c.save(); c.translate(f.x, f.y); c.rotate(f.rot); c.scale(f.size, f.size)
                line.strokeWidth = 1.3f * d / f.size; line.color = withAlpha(tone, al)
                c.drawLines(arms, line)
                c.restore()
            }
            i--
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(tone, 0.6f); c.drawCircle(h.x, h.y, 3.5f * d, dot) }
    }
}

// ───────────────────────── 17. Kembang Api ─────────────────────────

class FireworkTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Spark(var x: Float, var y: Float, var vx: Float, var vy: Float, val life: Float, val color: Int) {
        var age = 0f; var px = x; var py = y
    }
    private class Flash(val x: Float, val y: Float, val color: Int) { var age = 0f }
    private val sparks = ArrayList<Spark>()
    private val flashes = ArrayList<Flash>()
    private val palette = intArrayOf(0xFFFF5252.toInt(), 0xFFFFD740.toInt(), 0xFF69F0AE.toInt(), 0xFF40C4FF.toInt(), 0xFFE040FB.toInt(), 0xFFFFAB40.toInt())
    private var lastX = 0f
    private var lastY = 0f
    private var dist = 0f
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun burst(x: Float, y: Float) {
        if (sparks.size > 360) return
        val col = palette[(rnd() * palette.size).toInt().coerceAtMost(palette.size - 1)]
        val n = 16
        for (i in 0 until n) {
            val a = (i * 6.2832f / n) + rnd() * 0.3f
            val sp = (70f + rnd() * 100f) * d
            sparks.add(Spark(x, y, kotlin.math.cos(a) * sp, sin(a) * sp, 650f + rnd() * 450f, col))
        }
        flashes.add(Flash(x, y, col))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first) { lastX = x; lastY = y; dist = 0f; burst(x, y); return }
        dist += hypot(x - lastX, y - lastY); lastX = x; lastY = y
        if (dist >= 75f * d) { dist = 0f; burst(x, y) }
    }

    override fun hasLive() = sparks.isNotEmpty() || flashes.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        var j = flashes.size - 1
        while (j >= 0) {
            val f = flashes[j]
            f.age += dt
            if (f.age >= 220f) { flashes.removeAt(j); j--; continue }
            val p = f.age / 220f
            dot.color = withAlpha(f.color, (1f - p) * 0.45f); c.drawCircle(f.x, f.y, (6f + 20f * p) * d, dot)
            j--
        }
        var i = sparks.size - 1
        while (i >= 0) {
            val s = sparks[i]
            s.age += dt
            if (s.age >= s.life) { sparks.removeAt(i); i--; continue }
            s.px = s.x; s.py = s.y
            s.vy += 150f * d * sec
            s.vx *= 0.985f; s.vy *= 0.985f
            s.x += s.vx * sec; s.y += s.vy * sec
            val p = s.age / s.life
            line.strokeWidth = 2f * d * (1f - 0.5f * p); line.color = withAlpha(s.color, (1f - p) * 0.9f)
            c.drawLine(s.px, s.py, s.x, s.y, line)
            dot.color = withAlpha(Color.WHITE, (1f - p) * 0.9f); c.drawCircle(s.x, s.y, 1.2f * d, dot)
            i--
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(Color.WHITE, 0.85f); c.drawCircle(h.x, h.y, 3.5f * d, dot) }
    }
}

// ───────────────────────── 18. Konfeti ─────────────────────────

class ConfettiTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Piece(var x: Float, var y: Float, var vx: Float, var vy: Float, val w: Float, val h: Float,
                         var rot: Float, val rotV: Float, val flip: Float, val life: Float, val color: Int) { var age = 0f }
    private val pieces = ArrayList<Piece>()
    private val palette = intArrayOf(0xFFFF5252.toInt(), 0xFFFFD740.toInt(), 0xFF69F0AE.toInt(), 0xFF40C4FF.toInt(), 0xFFE040FB.toInt(), 0xFFFF80AB.toInt())
    private var lastX = 0f
    private var lastY = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun spawn(x: Float, y: Float) {
        if (pieces.size >= 130) return
        pieces.add(Piece(x, y, (rnd() - 0.5f) * 140f * d, -(60f + rnd() * 120f) * d, (3f + rnd() * 3f) * d, (5f + rnd() * 5f) * d,
            rnd() * 360f, (rnd() - 0.5f) * 540f, rnd() * 6.28f, 1400f + rnd() * 900f,
            palette[(rnd() * palette.size).toInt().coerceAtMost(palette.size - 1)]))
    }

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first || hypot(x - lastX, y - lastY) >= 9f * d) { spawn(x, y); spawn(x, y); lastX = x; lastY = y }
    }

    override fun hasLive() = pieces.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val sec = dt / 1000f
        var i = pieces.size - 1
        while (i >= 0) {
            val p = pieces[i]
            p.age += dt
            if (p.age >= p.life) { pieces.removeAt(i); i--; continue }
            p.vy += 260f * d * sec; p.vx *= 0.99f; p.vy *= 0.992f
            p.x += p.vx * sec; p.y += p.vy * sec; p.rot += p.rotV * sec
            val q = p.age / p.life
            val al = if (q > 0.7f) (1f - q) / 0.3f else 1f
            val sy = kotlin.math.abs(kotlin.math.cos(p.age * 0.008f + p.flip))
            c.save(); c.translate(p.x, p.y); c.rotate(p.rot); c.scale(1f, 0.25f + 0.75f * sy)
            fill.color = withAlpha(p.color, al)
            c.drawRect(-p.w / 2f, -p.h / 2f, p.w / 2f, p.h / 2f, fill)
            c.restore()
            i--
        }
    }
}

// ───────────────────────── 19. Glitch ─────────────────────────

class GlitchTrail(d: Float) : Trail(d) {
    override val fadeMs = 200L
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.SQUARE; strokeWidth = 2.6f * d }
    private val bar = Paint()
    private val cols = intArrayOf(0xFFFF1744.toInt(), 0xFF00E676.toInt(), 0xFF00B0FF.toInt())

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a <= 0f) return
        val jit = (now / 50L) % 7L
        eachRecent(now, 450L) { p, q, k ->
            val shift = if (rnd() < 0.10f) (if (rnd() < 0.5f) -1f else 1f) * (10f + rnd() * 16f) * d else 0f
            for (ch in 0 until 3) {
                val off = (ch - 1) * (2.5f + (jit % 3)) * d
                line.color = withAlpha(cols[ch], 0.8f * k * a)
                c.drawLine(p.x + off + shift, p.y, q.x + off + shift, q.y, line)
            }
        }
        val h = head()
        if (h != null) {
            for (ch in 0 until 3) { bar.color = withAlpha(cols[ch], 0.9f); c.drawRect(h.x - 5f * d + (ch - 1) * 3f * d, h.y - 5f * d, h.x + 5f * d + (ch - 1) * 3f * d, h.y + 5f * d, bar) }
            // balok sobekan acak
            if (rnd() < 0.45f) {
                bar.color = withAlpha(cols[(rnd() * 3).toInt().coerceAtMost(2)], 0.85f)
                val w = (20f + rnd() * 50f) * d
                val y = h.y + (rnd() - 0.5f) * 40f * d
                c.drawRect(h.x - w * rnd(), y, h.x + w * rnd(), y + 2f * d, bar)
            }
        }
    }
}

// ───────────────────────── 20. DNA Heliks ─────────────────────────

class HelixTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val c1 = 0xFF40C4FF.toInt()
    private val c2 = 0xFFFF4081.toInt()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val a = fade(now)
        if (a <= 0f) return
        eachRecent(now, 900L) { p, q, k ->
            val dx = q.x - p.x
            val dy = q.y - p.y
            val len = hypot(dx, dy)
            if (len < 0.5f) return@eachRecent
            val nx = -dy / len
            val ny = dx / len
            val amp = (5f + 8f * k) * d
            val ap = amp * sin((p.t % 100000L) * 0.014f)
            val aq = amp * sin((q.t % 100000L) * 0.014f)
            line.strokeWidth = 2.2f * d
            line.color = withAlpha(c1, 0.95f * k * a)
            c.drawLine(p.x + nx * ap, p.y + ny * ap, q.x + nx * aq, q.y + ny * aq, line)
            line.color = withAlpha(c2, 0.95f * k * a)
            c.drawLine(p.x - nx * ap, p.y - ny * ap, q.x - nx * aq, q.y - ny * aq, line)
            line.strokeWidth = 1.2f * d; line.color = withAlpha(Color.WHITE, 0.35f * k * a)
            c.drawLine(q.x + nx * aq, q.y + ny * aq, q.x - nx * aq, q.y - ny * aq, line)
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(Color.WHITE, 0.9f); c.drawCircle(h.x, h.y, 3.5f * d, dot) }
    }
}

// ───────────────────────── 21. Rasi Bintang ─────────────────────────

class ConstellationTrail(d: Float) : Trail(d) {
    override val fadeMs = 300L
    private class Star(val x: Float, val y: Float, val born: Long, val size: Float, val phase: Float)
    private val stars = ArrayList<Star>()
    private var lastX = 0f
    private var lastY = 0f
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 1.1f * d }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val life = 1500L
    private val reach = 90f * d

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (!first && hypot(x - lastX, y - lastY) < 17f * d) return
        lastX = x; lastY = y
        stars.add(Star(x + (rnd() - 0.5f) * 10f * d, y + (rnd() - 0.5f) * 10f * d, t, (1.4f + rnd() * 1.8f) * d, rnd() * 6.28f))
        if (stars.size > 80) stars.removeAt(0)
    }

    override fun hasLive() = stars.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        stars.removeAll { now - it.born >= life }
        val tone = mix(ink, 0xFFB3E5FC.toInt(), 0.5f)
        val n = stars.size
        for (i in 0 until n) {
            val a = stars[i]
            val ai = 1f - (now - a.born) / life.toFloat()
            for (j in i + 1 until n) {
                val b = stars[j]
                val dist = hypot(a.x - b.x, a.y - b.y)
                if (dist > reach) continue
                val aj = 1f - (now - b.born) / life.toFloat()
                line.color = withAlpha(tone, (1f - dist / reach) * min(ai, aj) * 0.8f)
                c.drawLine(a.x, a.y, b.x, b.y, line)
            }
        }
        for (s in stars) {
            val al = 1f - (now - s.born) / life.toFloat()
            val tw = 0.7f + 0.3f * sin(now * 0.008f + s.phase)
            dot.color = withAlpha(tone, 0.18f * al * tw); c.drawCircle(s.x, s.y, s.size * 3.2f, dot)
            dot.color = withAlpha(Color.WHITE, al * tw); c.drawCircle(s.x, s.y, s.size, dot)
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(Color.WHITE, 0.9f); c.drawCircle(h.x, h.y, 3.2f * d, dot) }
    }
}

// ───────────────────────── 22. Jejak Kaki ─────────────────────────

class PawTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Print(val x: Float, val y: Float, val rot: Float, val born: Long)
    private val prints = ArrayList<Print>()
    private var prevX = 0f
    private var prevY = 0f
    private var dist = 0f
    private var side = 1f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = android.graphics.RectF(-5.5f, -2.5f, 5.5f, 6.5f)
    private val life = 1700L

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (first) { prevX = x; prevY = y; dist = 0f; return }
        dist += hypot(x - prevX, y - prevY)
        val dx = x - prevX
        val dy = y - prevY
        prevX = x; prevY = y
        if (dist >= 36f * d) {
            dist = 0f
            val h = kotlin.math.atan2(dy, dx)
            val ox = -sin(h) * 7f * d * side
            val oy = kotlin.math.cos(h) * 7f * d * side
            side = -side
            prints.add(Print(x + ox, y + oy, Math.toDegrees(h.toDouble()).toFloat() + 90f, born = t))
            if (prints.size > 40) prints.removeAt(0)
        }
    }

    override fun hasLive() = prints.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        prints.removeAll { now - it.born >= life }
        val tone = mix(ink, 0xFFBCAAA4.toInt(), 0.4f)
        for (p in prints) {
            val age = (now - p.born).toFloat()
            val pop = (age / 160f).coerceIn(0f, 1f)
            val al = if (age > life * 0.5f) (1f - (age - life * 0.5f) / (life * 0.5f)) else 1f
            c.save(); c.translate(p.x, p.y); c.rotate(p.rot); c.scale(d * pop, d * pop)
            fill.color = withAlpha(tone, al * 0.95f)
            c.drawOval(rect, fill)
            c.drawCircle(-6.5f, -5.5f, 2.6f, fill); c.drawCircle(-2.4f, -9.5f, 2.8f, fill)
            c.drawCircle(2.4f, -9.5f, 2.8f, fill); c.drawCircle(6.5f, -5.5f, 2.6f, fill)
            c.restore()
        }
    }
}

// ───────────────────────── 23. Cipratan Cat ─────────────────────────

class SplatterTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Blob(val x: Float, val y: Float, val r: Float, val color: Int, val born: Long, val drops: FloatArray)
    private val blobs = ArrayList<Blob>()
    private val palette = intArrayOf(0xFFFF1744.toInt(), 0xFFFFC400.toInt(), 0xFF00E676.toInt(), 0xFF00B0FF.toInt(), 0xFFD500F9.toInt(), 0xFFFF9100.toInt())
    private var lastX = 0f
    private var lastY = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val life = 1800L

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (!first && hypot(x - lastX, y - lastY) < 24f * d) return
        lastX = x; lastY = y
        val r = (5f + rnd() * 6f) * d
        val n = 5 + (rnd() * 4).toInt()
        val dr = FloatArray(n * 3)
        for (i in 0 until n) {
            val a = rnd() * 6.2832f
            val dd = r * (1.4f + rnd() * 1.6f)
            dr[i * 3] = kotlin.math.cos(a) * dd; dr[i * 3 + 1] = sin(a) * dd; dr[i * 3 + 2] = r * (0.12f + rnd() * 0.22f)
        }
        blobs.add(Blob(x, y, r, palette[(rnd() * palette.size).toInt().coerceAtMost(palette.size - 1)], t, dr))
        if (blobs.size > 45) blobs.removeAt(0)
    }

    override fun hasLive() = blobs.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        blobs.removeAll { now - it.born >= life }
        for (b in blobs) {
            val age = (now - b.born).toFloat()
            val pop = (age / 130f).coerceIn(0f, 1f)
            val s = pop * (1f + 0.18f * (1f - pop))
            val al = if (age > life - 500f) (life - age) / 500f else 1f
            fill.color = withAlpha(b.color, al)
            c.drawCircle(b.x, b.y, b.r * s, fill)
            c.drawCircle(b.x + b.r * 0.35f, b.y + b.r * 0.2f, b.r * 0.7f * s, fill)
            var i = 0
            while (i < b.drops.size) {
                c.drawCircle(b.x + b.drops[i] * pop, b.y + b.drops[i + 1] * pop, b.drops[i + 2] * pop, fill)
                i += 3
            }
        }
    }
}

// ───────────────────────── 24. Sirkuit ─────────────────────────

class CircuitTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Node(val x: Float, val y: Float, val px: Float, val py: Float, val link: Boolean, val born: Long, val tint: Int)
    private val nodes = ArrayList<Node>()
    private var lastX = 0f
    private var lastY = 0f
    private var n = 0
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val life = 1500L
    private val tints = intArrayOf(0xFF00E5FF.toInt(), 0xFF69F0AE.toInt())

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (!first && hypot(x - lastX, y - lastY) < 24f * d) return
        nodes.add(Node(x, y, lastX, lastY, !first, t, tints[n++ % 2]))
        lastX = x; lastY = y
        if (nodes.size > 70) nodes.removeAt(0)
    }

    override fun hasLive() = nodes.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        nodes.removeAll { now - it.born >= life }
        for (nd in nodes) {
            val al = 1f - (now - nd.born) / life.toFloat()
            if (nd.link) {
                path.reset(); path.moveTo(nd.px, nd.py)
                if (kotlin.math.abs(nd.x - nd.px) >= kotlin.math.abs(nd.y - nd.py)) path.lineTo(nd.x, nd.py) else path.lineTo(nd.px, nd.y)
                path.lineTo(nd.x, nd.y)
                line.strokeWidth = 6f * d; line.color = withAlpha(nd.tint, 0.15f * al); c.drawPath(path, line)
                line.strokeWidth = 1.8f * d; line.color = withAlpha(nd.tint, 0.95f * al); c.drawPath(path, line)
            }
            line.strokeWidth = 1.6f * d; line.color = withAlpha(nd.tint, al); c.drawCircle(nd.x, nd.y, 3.8f * d, line)
            dot.color = withAlpha(Color.WHITE, al); c.drawCircle(nd.x, nd.y, 1.4f * d, dot)
        }
        val h = head()
        if (h != null) { dot.color = withAlpha(0xFF00E5FF.toInt(), 0.5f); c.drawCircle(h.x, h.y, 6f * d, dot) }
    }
}

// ───────────────────────── 25. Hujan ─────────────────────────

class RainTrail(d: Float) : Trail(d) {
    override val fadeMs = 250L
    private class Drop(val x: Float, var y: Float, val endY: Float, val vy: Float, val len: Float)
    private class Splash(val x: Float, val y: Float) { var age = 0f }
    private val drops = ArrayList<Drop>()
    private val splashes = ArrayList<Splash>()
    private var lastX = 0f
    private var lastY = 0f
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val rect = android.graphics.RectF()

    override fun onAdd(x: Float, y: Float, t: Long, first: Boolean) {
        if (!first && hypot(x - lastX, y - lastY) < 11f * d) return
        lastX = x; lastY = y
        if (drops.size < 90)
            drops.add(Drop(x + (rnd() - 0.5f) * 10f * d, y, y + (70f + rnd() * 110f) * d, (520f + rnd() * 280f) * d, (12f + rnd() * 12f) * d))
    }

    override fun hasLive() = drops.isNotEmpty() || splashes.isNotEmpty()

    override fun render(c: Canvas, now: Long, dt: Long) {
        val tone = mix(ink, 0xFF4FC3F7.toInt(), 0.6f)
        val sec = dt / 1000f
        var i = drops.size - 1
        while (i >= 0) {
            val dr = drops[i]
            dr.y += dr.vy * sec
            if (dr.y >= dr.endY) {
                splashes.add(Splash(dr.x, dr.endY)); drops.removeAt(i); i--; continue
            }
            line.strokeWidth = 1.6f * d; line.color = withAlpha(tone, 0.85f)
            c.drawLine(dr.x, dr.y - dr.len, dr.x, dr.y, line)
            i--
        }
        var j = splashes.size - 1
        while (j >= 0) {
            val s = splashes[j]
            s.age += dt
            if (s.age >= 450f) { splashes.removeAt(j); j--; continue }
            val p = s.age / 450f
            val r = (3f + 13f * p) * d
            rect.set(s.x - r, s.y - r * 0.38f, s.x + r, s.y + r * 0.38f)
            line.strokeWidth = 1.3f * d; line.color = withAlpha(tone, (1f - p) * 0.85f); c.drawOval(rect, line)
            if (p > 0.25f) {
                val r2 = r * 0.55f
                rect.set(s.x - r2, s.y - r2 * 0.38f, s.x + r2, s.y + r2 * 0.38f)
                line.color = withAlpha(tone, (1f - p) * 0.6f); c.drawOval(rect, line)
            }
            j--
        }
    }
}
