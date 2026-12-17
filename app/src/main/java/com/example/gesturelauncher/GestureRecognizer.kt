package com.example.gesturelauncher

import android.graphics.PointF
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Pengenal gestur MULTI-goresan ("$1" yang diperluas).
 * Satu gestur = beberapa goresan berurutan (mis. "GT" = G 1 goresan + T 2 goresan = 3 goresan).
 * - tiap goresan di-resample ke PER_STROKE titik
 * - seluruh goresan diskalakan seragam & dipusatkan bersama (posisi relatif antar goresan terjaga)
 * - jumlah goresan HARUS sama, urutan goresan sama
 * - toleransi miring +-20 derajat
 * - skor = rata-rata jarak antar titik (makin kecil makin mirip)
 */
object GestureRecognizer {
    const val PER_STROKE = 48
    const val MAX_STROKES = 6

    fun pathLength(p: List<PointF>): Float {
        var d = 0f
        for (i in 1 until p.size) d += hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y)
        return d
    }

    fun totalLength(strokes: List<List<PointF>>): Float = strokes.sumOf { pathLength(it).toDouble() }.toFloat()

    private fun resample(p: List<PointF>, n: Int): List<PointF> {
        val total = pathLength(p)
        if (p.size < 2 || total == 0f) return List(n) { PointF(p[0].x, p[0].y) }
        val step = total / (n - 1)
        val src = ArrayList<PointF>(p)
        val out = ArrayList<PointF>()
        out.add(PointF(src[0].x, src[0].y))
        var d = 0f
        var i = 1
        while (i < src.size) {
            val a = src[i - 1]
            val b = src[i]
            val seg = hypot(b.x - a.x, b.y - a.y)
            if (seg > 0f && d + seg >= step) {
                val t = (step - d) / seg
                val q = PointF(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y))
                out.add(q)
                src.add(i, q)
                d = 0f
            } else {
                d += seg
            }
            i++
        }
        while (out.size < n) out.add(PointF(src.last().x, src.last().y))
        return out.take(n)
    }

    /** Hasil: tiap goresan PER_STROKE titik; gabungan berpusat di (0,0), sisi terpanjang = 1. */
    fun normalizeStrokes(raw: List<List<PointF>>): List<List<PointF>> {
        val r = raw.filter { it.isNotEmpty() }.take(MAX_STROKES).map { resample(it, PER_STROKE) }
        if (r.isEmpty()) return r
        val all = r.flatten()
        val minX = all.minOf { it.x }
        val maxX = all.maxOf { it.x }
        val minY = all.minOf { it.y }
        val maxY = all.maxOf { it.y }
        val size = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        return r.map { s -> s.map { PointF((it.x - cx) / size, (it.y - cy) / size) } }
    }

    private fun rotate(strokes: List<List<PointF>>, deg: Float): List<List<PointF>> {
        val rad = Math.toRadians(deg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return strokes.map { st -> st.map { PointF(it.x * c - it.y * s, it.x * s + it.y * c) } }
    }

    private fun distance(a: List<List<PointF>>, b: List<List<PointF>>): Float {
        var sum = 0f
        var n = 0
        for (k in a.indices) {
            val sa = a[k]
            val sb = b[k]
            for (i in sa.indices) { sum += hypot(sa[i].x - sb[i].x, sa[i].y - sb[i].y); n++ }
        }
        return if (n == 0) Float.MAX_VALUE else sum / n
    }

    /** Jarak terkecil dengan toleransi kemiringan. Jumlah goresan berbeda = tidak cocok. */
    fun distanceTolerant(candidate: List<List<PointF>>, template: List<List<PointF>>): Float {
        if (candidate.size != template.size || candidate.isEmpty()) return Float.MAX_VALUE
        var best = Float.MAX_VALUE
        var deg = -20
        while (deg <= 20) {
            val d = distance(rotate(candidate, deg.toFloat()), template)
            if (d < best) best = d
            deg += 4
        }
        return best
    }

    /** Cari entri paling mirip; null jika tidak ada yang lolos [tolerance]. */
    fun match(raw: List<List<PointF>>, entries: List<GestureStore.Entry>, tolerance: Float): GestureStore.Entry? {
        if (entries.isEmpty() || raw.isEmpty()) return null
        val cand = normalizeStrokes(raw)
        var best: GestureStore.Entry? = null
        var bestD = Float.MAX_VALUE
        for (e in entries) {
            val d = distanceTolerant(cand, e.strokes)
            if (d < bestD) { bestD = d; best = e }
        }
        return if (bestD <= tolerance) best else null
    }
}
