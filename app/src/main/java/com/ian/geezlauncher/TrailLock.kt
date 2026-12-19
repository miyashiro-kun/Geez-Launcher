package com.ian.geezlauncher

import android.graphics.PointF
import org.json.JSONObject

/**
 * Kunci menu jejak: semua Special Trails dan Geez Trails setelah [FREE_GEEZ] teratas tertutup overlay gembok
 * sampai pengguna menggambar gestur rahasia. Ini kunci "lunak" (gestur ada di dalam aplikasi), bukan keamanan sungguhan.
 */
object TrailLock {
    /** Jumlah Geez Trails dari urutan paling atas yang tetap terbuka. */
    const val FREE_GEEZ = 15

    /** Batas jarak gestur rahasia (setara Ketepatan bawaan 50%). Naikkan bila terlalu sulit, turunkan bila terlalu mudah. */
    const val TOLERANCE = 0.18f

    /** Banner carousel di bagian Special Trails. */
    val SPECIAL = listOf(TrailType.ASTEROID, TrailType.FLAG, TrailType.PAIMON, TrailType.RASENGAN, TrailType.JELLYFISH)

    private val SECRET_JSON = """{"strokes":[[-0.4556,-0.3356,-0.458,-0.3206,-0.4609,-0.3056,-0.4637,-0.2906,-0.4664,-0.2756,-0.4691,-0.2605,-0.4712,-0.2454,-0.473,-0.2302,-0.4749,-0.2151,-0.4767,-0.1999,-0.4785,-0.1847,-0.4802,-0.1695,-0.4804,-0.1543,-0.4804,-0.139,-0.4804,-0.1237,-0.4804,-0.1084,-0.4804,-0.0932,-0.4804,-0.0779,-0.4804,-0.0626,-0.4804,-0.0473,-0.4804,-0.032,-0.4804,-0.0168,-0.4804,-0.0015,-0.4804,0.0138,-0.48,0.0291,-0.4796,0.0444,-0.4791,0.0596,-0.4791,0.0749,-0.4791,0.0902,-0.4791,0.1055,-0.4791,0.1207,-0.4791,0.136,-0.4791,0.1513,-0.4794,0.1666,-0.4799,0.1819,-0.4803,0.1971,-0.4808,0.2124,-0.4812,0.2277,-0.4817,0.2429,-0.4826,0.2582,-0.4836,0.2734,-0.4847,0.2887,-0.4862,0.3039,-0.4878,0.3191,-0.4895,0.3343,-0.4913,0.3494,-0.4937,0.3645,-0.5,0.3781],[-0.2882,0.348,-0.2816,0.3192,-0.2755,0.2903,-0.2698,0.2612,-0.2639,0.2323,-0.258,0.2033,-0.2525,0.1742,-0.2475,0.1451,-0.2433,0.1158,-0.2389,0.0865,-0.2342,0.0573,-0.2297,0.0281,-0.2252,-0.0012,-0.2204,-0.0304,-0.2153,-0.0595,-0.21,-0.0886,-0.2047,-0.1177,-0.1994,-0.1468,-0.194,-0.1759,-0.189,-0.205,-0.1844,-0.2343,-0.1793,-0.2634,-0.174,-0.2925,-0.1684,-0.3215,-0.161,-0.3502,-0.1515,-0.3781,-0.1347,-0.3726,-0.1224,-0.3457,-0.1129,-0.3178,-0.1044,-0.2894,-0.0967,-0.2609,-0.0891,-0.2323,-0.0818,-0.2036,-0.0747,-0.1749,-0.0678,-0.1461,-0.0601,-0.1176,-0.0516,-0.0893,-0.0426,-0.0611,-0.0335,-0.0329,-0.0242,-0.0049,-0.015,0.0232,-0.0061,0.0515,0.0019,0.0799,0.0096,0.1085,0.0158,0.1374,0.0201,0.1667,0.0216,0.1962,0.0163,0.2225],[-0.1954,0.0147,-0.1911,0.0132,-0.1867,0.0118,-0.1823,0.0104,-0.1779,0.0093,-0.1734,0.0082,-0.169,0.0071,-0.1645,0.006,-0.1601,0.0049,-0.1557,0.0036,-0.1513,0.0022,-0.1469,8.0E-4,-0.1426,-6.0E-4,-0.1382,-0.002,-0.1338,-0.0034,-0.1294,-0.0048,-0.1251,-0.0062,-0.1207,-0.0075,-0.1163,-0.0089,-0.1119,-0.0102,-0.1076,-0.0116,-0.1032,-0.013,-0.0988,-0.0143,-0.0944,-0.0157,-0.09,-0.017,-0.0856,-0.0184,-0.0812,-0.0197,-0.0768,-0.0209,-0.0724,-0.0222,-0.068,-0.0235,-0.0636,-0.0248,-0.0592,-0.0261,-0.0548,-0.0273,-0.0504,-0.0286,-0.046,-0.0299,-0.0416,-0.0312,-0.0372,-0.0325,-0.0328,-0.0338,-0.0284,-0.0352,-0.024,-0.0365,-0.0196,-0.0378,-0.0152,-0.0392,-0.0109,-0.0405,-0.0065,-0.0419,-0.0021,-0.0433,0.0023,-0.0447,0.0066,-0.0461,0.0111,-0.0468],[0.2137,0.3689,0.215,0.3311,0.2149,0.2931,0.2138,0.2552,0.212,0.2173,0.2089,0.1795,0.2048,0.1417,0.2008,0.104,0.1968,0.0662,0.1934,0.0284,0.1899,-0.0094,0.186,-0.0471,0.1839,-0.085,0.1816,-0.1229,0.1801,-0.1608,0.1807,-0.1987,0.1828,-0.2366,0.1901,-0.2737,0.2113,-0.263,0.23,-0.2299,0.2468,-0.1959,0.2634,-0.1618,0.2771,-0.1264,0.2913,-0.0912,0.3058,-0.0561,0.3195,-0.0208,0.3328,0.0148,0.3467,0.0501,0.3587,0.086,0.3693,0.1225,0.3793,0.159,0.3879,0.196,0.3985,0.2324,0.4132,0.2674,0.4356,0.2648,0.4457,0.2284,0.4517,0.1909,0.4555,0.1531,0.4583,0.1153,0.4603,0.0774,0.4634,0.0396,0.4677,0.0019,0.4714,-0.0359,0.4763,-0.0735,0.482,-0.111,0.4895,-0.1482,0.4951,-0.1857,0.5,-0.2232]]}"""

    private val secret: GestureStore.Entry by lazy {
        val arr = JSONObject(SECRET_JSON).getJSONArray("strokes")
        val strokes = ArrayList<List<PointF>>()
        for (i in 0 until arr.length()) {
            val pa = arr.getJSONArray(i)
            val pts = ArrayList<PointF>()
            var k = 0
            while (k + 1 < pa.length()) { pts.add(PointF(pa.getDouble(k).toFloat(), pa.getDouble(k + 1).toFloat())); k += 2 }
            strokes.add(pts)
        }
        GestureStore.Entry("trail-unlock", "", "", strokes)
    }

    /** Jumlah goresan gestur rahasia; dicek setelah goresan sebanyak ini selesai digambar. */
    val strokeCount: Int get() = secret.strokes.size

    fun isLocked(t: TrailType, unlocked: Boolean): Boolean {
        if (unlocked) return false
        val grid = TrailType.values().filter { it !in SPECIAL }
        val i = grid.indexOf(t)
        return i < 0 || i >= FREE_GEEZ
    }

    /** true bila [raw] (goresan mentah dari kanvas) cocok dengan gestur rahasia. */
    fun check(raw: List<List<PointF>>): Boolean {
        if (raw.size != strokeCount) return false
        val d = GestureRecognizer.rank(raw, listOf(secret)).firstOrNull()?.second ?: return false
        return d <= TOLERANCE
    }
}
