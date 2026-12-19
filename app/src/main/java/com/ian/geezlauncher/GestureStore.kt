package com.ian.geezlauncher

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
    data class Entry(
        val id: String,
        val pkg: String,
        val label: String,
        val strokes: List<List<PointF>>,
        /** Sampel tambahan (jumlah goresan sama) supaya gestur lebih toleran pada titik awal/arah yang berbeda. */
        val extra: List<List<List<PointF>>> = emptyList()
    )

    companion object {
        const val MAX_SAMPLES = 4
        /** Cache di memori: JSON tidak perlu diurai ulang tiap gestur dicocokkan. */
        @Volatile private var cache: List<Entry>? = null
    }

    private val sp = ctx.getSharedPreferences("gestures", Context.MODE_PRIVATE)

    /** progress SeekBar 0..100 -> toleransi 0.08..0.28 */
    var sensitivity: Int
        get() = sp.getInt("sens", 50)
        set(v) { sp.edit().putInt("sens", v).apply() }

    /** Jejak yang muncul saat menggambar gestur. */
    var trailType: TrailType
        get() = TrailType.fromId(sp.getString("trail", null))
        set(v) { sp.edit().putString("trail", v.id).apply() }

    /** Kustomisasi (ukuran, panjang, pudar, warna) per jenis jejak. Bawaan bila belum pernah diubah. */
    fun trailConfig(t: TrailType): TrailConfig = TrailConfig.decode(sp.getString("trailcfg." + t.id, null))

    fun setTrailConfig(t: TrailType, c: TrailConfig) {
        val e = sp.edit()
        if (c.isDefault) e.remove("trailcfg." + t.id) else e.putString("trailcfg." + t.id, c.encode())
        e.apply()
    }

    /** Kunci jejak aktif + kustomisasinya; berubah bila salah satunya berubah (untuk membuat ulang jejak). */
    fun trailKey(): String = trailType.id + "|" + trailConfig(trailType).encode()

    /** Jeda (ms) menunggu goresan berikutnya sebelum gestur dibaca. */
    var strokeGapMs: Int
        get() = sp.getInt("gap", 600)
        set(v) { sp.edit().putInt("gap", v).apply() }

    /** Buka aplikasi langsung setelah goresan terakhir yang mungkin (tanpa menunggu jeda). */
    var instantLaunch: Boolean
        get() = sp.getBoolean("instant", true)
        set(v) { sp.edit().putBoolean("instant", v).apply() }

    /** Ketuk dua kali di layar kosong = daftar semua aplikasi. */
    var doubleTapApps: Boolean
        get() = sp.getBoolean("dtap", true)
        set(v) { sp.edit().putBoolean("dtap", v).apply() }

    /** Getar singkat saat gestur dikenali. */
    var hapticOnLaunch: Boolean
        get() = sp.getBoolean("haptic", true)
        set(v) { sp.edit().putBoolean("haptic", v).apply() }

    /** Jejak terkunci sudah dibuka dengan gestur rahasia (lihat TrailLock). */
    var trailsUnlocked: Boolean
        get() = sp.getBoolean("trails_unlocked", false)
        set(v) { sp.edit().putBoolean("trails_unlocked", v).apply() }

    val tolerance: Float get() = 0.08f + (sensitivity / 100f) * 0.20f

    fun all(): List<Entry> {
        cache?.let { return it }
        val out = try { parse(JSONArray(sp.getString("list", "[]"))) } catch (_: Exception) { emptyList() }
        cache = out
        return out
    }

    /** Mengurai daftar gestur; entri rusak atau tidak valid dilewati (tidak membuat aplikasi crash). */
    private fun parse(arr: JSONArray): List<Entry> {
        val out = ArrayList<Entry>()
        for (i in 0 until arr.length()) {
            try {
                val o = arr.getJSONObject(i)
                val strokes: List<List<PointF>> = if (o.has("strokes")) {
                    readStrokes(o.getJSONArray("strokes"))
                } else {
                    // format lama: satu goresan
                    GestureRecognizer.normalizeStrokes(listOf(readPoints(o.getJSONArray("pts"))))
                }
                if (!validStrokes(strokes)) continue
                val extra = ArrayList<List<List<PointF>>>()
                val ea = o.optJSONArray("extra")
                if (ea != null) for (j in 0 until ea.length()) {
                    val smp = readStrokes(ea.getJSONArray(j))
                    if (validStrokes(smp) && smp.size == strokes.size) extra.add(smp)
                }
                out.add(Entry(o.getString("id"), o.getString("pkg"), o.getString("label"), strokes, extra))
            } catch (_: Exception) { }
        }
        return out
    }

    /** Template harus 1..MAX_STROKES goresan, masing-masing tepat PER_STROKE titik (syarat pencocokan). */
    private fun validStrokes(st: List<List<PointF>>): Boolean =
        st.isNotEmpty() && st.size <= GestureRecognizer.MAX_STROKES &&
            st.all { it.size == GestureRecognizer.PER_STROKE }

    private fun readStrokes(sa: JSONArray): List<List<PointF>> {
        val strokes = ArrayList<List<PointF>>()
        for (j in 0 until sa.length()) strokes.add(readPoints(sa.getJSONArray(j)))
        return strokes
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

    private fun round4(v: Float): Double = Math.round(v * 10000.0) / 10000.0

    private fun writeStrokes(strokes: List<List<PointF>>): JSONArray {
        val sa = JSONArray()
        for (st in strokes) {
            val pa = JSONArray()
            for (p in st) { pa.put(round4(p.x)); pa.put(round4(p.y)) }
            sa.put(pa)
        }
        return sa
    }

    private fun toJson(list: List<Entry>): JSONArray {
        val arr = JSONArray()
        for (e in list) {
            val o = JSONObject().put("id", e.id).put("pkg", e.pkg).put("label", e.label)
                .put("strokes", writeStrokes(e.strokes))
            if (e.extra.isNotEmpty()) {
                val ea = JSONArray()
                for (smp in e.extra) ea.put(writeStrokes(smp))
                o.put("extra", ea)
            }
            arr.put(o)
        }
        return arr
    }

    private fun save(list: List<Entry>) {
        cache = list
        sp.edit().putString("list", toJson(list).toString()).apply()
    }

    /** Seluruh gestur sebagai teks JSON (untuk dibagikan / dicadangkan). */
    fun exportJson(): String = toJson(all()).toString()

    /**
     * Hanya bentuk gestur (tanpa id, aplikasi, atau label): goresan hasil gambar dinormalisasi lalu ditulis
     * sebagai {"strokes":[[x,y,x,y,...],...]}, format titiknya sama dengan gestur tersimpan.
     */
    fun shapeJson(rawStrokes: List<List<PointF>>): String =
        JSONObject().put("strokes", writeStrokes(GestureRecognizer.normalizeStrokes(rawStrokes))).toString()

    /**
     * Gabungkan gestur dari teks JSON hasil [exportJson]. Mengembalikan jumlah gestur baru,
     * atau -1 bila teksnya bukan data gestur yang valid. Gestur dengan id yang sama dilewati.
     */
    fun importJson(text: String): Int {
        val incoming = try { parse(JSONArray(text.trim())) } catch (_: Exception) { return -1 }
        if (incoming.isEmpty()) return -1
        val have = all()
        val ids = have.map { it.id }.toHashSet()
        val fresh = incoming.filter { ids.add(it.id) }
        if (fresh.isNotEmpty()) save(have + fresh)
        return fresh.size
    }

    fun add(rawStrokes: List<List<PointF>>, pkg: String, label: String) {
        val norm = GestureRecognizer.normalizeStrokes(rawStrokes)
        val id = System.currentTimeMillis().toString()
        save(all() + Entry(id, pkg, label, norm))
    }

    /** Tambah sampel gambar untuk gestur [id]. false bila jumlah goresan beda atau sampel sudah penuh. */
    fun addSample(id: String, rawStrokes: List<List<PointF>>): Boolean {
        val norm = GestureRecognizer.normalizeStrokes(rawStrokes)
        val list = all()
        val e = list.firstOrNull { it.id == id } ?: return false
        if (norm.isEmpty() || norm.size != e.strokes.size || e.extra.size >= MAX_SAMPLES - 1) return false
        save(list.map {
            if (it.id == id) it.copy(extra = it.extra.toMutableList().apply { add(norm) }) else it
        })
        return true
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
