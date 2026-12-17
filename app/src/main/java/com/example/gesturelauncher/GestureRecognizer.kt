package com.example.gesturelauncher

import android.graphics.PointF
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Pengenal gestur satu-goresan ala "$1 recognizer".
 * - di-resample ke 64 titik, diskalakan seragam, dipusatkan
 * - toleransi miring +-20 derajat
 * - skor = rata-rata jarak antar titik (makin kecil makin mirip)
 */
object GestureRecognizer {
    const val N = 64

    fun pathLength(p: List<PointF>): Float {
        var d = 0f
        for (i in 1 until p.size) d += hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y)
        return d
    }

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

    /** Hasil: N titik, pusat (0,0), sisi terpanjang = 1. */
    fun normalize(raw: List<PointF>): List<PointF> {
        val r = resample(raw, N)
        val minX = r.minOf { it.x }
        val maxX = r.maxOf { it.x }
        val minY = r.minOf { it.y }
        val maxY = r.maxOf { it.y }
        val size = max(maxX - minX, maxY - minY).coerceAtLeast(1f)
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        return r.map { PointF((it.x - cx) / size, (it.y - cy) / size) }
    }

    private fun rotate(p: List<PointF>, deg: Float): List<PointF> {
        val rad = Math.toRadians(deg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return p.map { PointF(it.x * c - it.y * s, it.x * s + it.y * c) }
    }

    private fun distance(a: List<PointF>, b: List<PointF>): Float {
        var sum = 0f
        for (i in a.indices) sum += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        return sum / a.size
    }

    /** Jarak terkecil dengan toleransi kemiringan. */
    fun distanceTolerant(candidate: List<PointF>, template: List<PointF>): Float {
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
    fun match(raw: List<PointF>, entries: List<GestureStore.Entry>, tolerance: Float): GestureStore.Entry? {
        if (entries.isEmpty() || raw.size < 2) return null
        val cand = normalize(raw)
        var best: GestureStore.Entry? = null
        var bestD = Float.MAX_VALUE
        for (e in entries) {
            val d = distanceTolerant(cand, e.points)
            if (d < bestD) { bestD = d; best = e }
        }
        return if (bestD <= tolerance) best else null
    }
}
