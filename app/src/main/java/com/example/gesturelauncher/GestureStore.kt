package com.example.gesturelauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import org.json.JSONArray
import org.json.JSONObject

class GestureStore(private val ctx: Context) {

    /** [strokes]: gestur multi-goresan yang sudah dinormalisasi (urutan goresan dipertahankan). */
    data class Entry(val id: String, val pkg: String, val label: String, val strokes: List<List<PointF>>)

    private val sp = ctx.getSharedPreferences("gestures", Context.MODE_PRIVATE)

    /** progress SeekBar 0..100 -> toleransi 0.08..0.28 */
    var sensitivity: Int
        get() = sp.getInt("sens", 50)
        set(v) { sp.edit().putInt("sens", v).apply() }

    /** Jejak yang muncul saat menggambar gestur. */
    var trailType: TrailType
        get() = TrailType.fromId(sp.getString("trail", null))
        set(v) { sp.edit().putString("trail", v.id).apply() }

    /** Jeda (ms) menunggu goresan berikutnya sebelum gestur dibaca. */
    var strokeGapMs: Int
        get() = sp.getInt("gap", 600)
        set(v) { sp.edit().putInt("gap", v).apply() }

    val tolerance: Float get() = 0.08f + (sensitivity / 100f) * 0.20f

    fun all(): List<Entry> {
        val out = ArrayList<Entry>()
        val arr = JSONArray(sp.getString("list", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val strokes = ArrayList<List<PointF>>()
            if (o.has("strokes")) {
                val sa = o.getJSONArray("strokes")
                for (j in 0 until sa.length()) strokes.add(readPoints(sa.getJSONArray(j)))
            } else {
                // format lama: satu goresan
                strokes.addAll(GestureRecognizer.normalizeStrokes(listOf(readPoints(o.getJSONArray("pts")))))
            }
            out.add(Entry(o.getString("id"), o.getString("pkg"), o.getString("label"), strokes))
        }
        return out
    }

    private fun readPoints(pa: JSONArray): List<PointF> {
        val pts = ArrayList<PointF>()
        var k = 0
        while (k + 1 < pa.length()) {
            pts.add(PointF(pa.getDouble(k).toFloat(), pa.getDouble(k + 1).toFloat()))
            k += 2
        }
        return pts
    }

    private fun save(list: List<Entry>) {
        val arr = JSONArray()
        for (e in list) {
            val sa = JSONArray()
            for (st in e.strokes) {
                val pa = JSONArray()
                for (p in st) { pa.put(p.x.toDouble()); pa.put(p.y.toDouble()) }
                sa.put(pa)
            }
            arr.put(JSONObject().put("id", e.id).put("pkg", e.pkg).put("label", e.label).put("strokes", sa))
        }
        sp.edit().putString("list", arr.toString()).apply()
    }

    fun add(rawStrokes: List<List<PointF>>, pkg: String, label: String) {
        val norm = GestureRecognizer.normalizeStrokes(rawStrokes)
        val id = System.currentTimeMillis().toString()
        save(all() + Entry(id, pkg, label, norm))
    }

    fun remove(id: String) {
        save(all().filter { it.id != id })
    }

    /** Gambar gestur (transparan) untuk daftar; digambar ulang dari data sehingga ikut warna tema. */
    fun render(e: Entry, size: Int, ink: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.06f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = ink
        }
        val path = Path()
        for (st in e.strokes) st.forEachIndexed { i, p ->
            val x = (p.x * 0.76f + 0.5f) * size
            val y = (p.y * 0.76f + 0.5f) * size
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        c.drawPath(path, paint)
        return bmp
    }
}
