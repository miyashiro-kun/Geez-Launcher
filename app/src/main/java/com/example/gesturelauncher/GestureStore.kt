package com.example.gesturelauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class GestureStore(private val ctx: Context) {

    /** [strokes]: gestur multi-goresan yang sudah dinormalisasi (urutan goresan dipertahankan). */
    data class Entry(val id: String, val pkg: String, val label: String, val strokes: List<List<PointF>>)

    private val sp = ctx.getSharedPreferences("gestures", Context.MODE_PRIVATE)

    /** progress SeekBar 0..100 -> toleransi 0.08..0.28 */
    var sensitivity: Int
        get() = sp.getInt("sens", 50)
        set(v) { sp.edit().putInt("sens", v).apply() }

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
        // simpan gambar tinta gestur
        FileOutputStream(imageFile(id)).use { thumbnail(norm).compress(Bitmap.CompressFormat.PNG, 100, it) }
        save(all() + Entry(id, pkg, label, norm))
    }

    fun remove(id: String) {
        save(all().filter { it.id != id })
        imageFile(id).delete()
    }

    fun imageFile(id: String): File = File(ctx.filesDir, "gesture_$id.png")

    private fun thumbnail(norm: List<List<PointF>>): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF0F1530.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 12f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = 0xFFB8FF5A.toInt()
        }
        val path = Path()
        for (st in norm) st.forEachIndexed { i, p ->
            val x = (p.x * 0.8f + 0.5f) * s
            val y = (p.y * 0.8f + 0.5f) * s
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        c.drawPath(path, paint)
        return bmp
    }
}
