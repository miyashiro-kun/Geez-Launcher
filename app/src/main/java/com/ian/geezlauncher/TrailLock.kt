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
    val SPECIAL = listOf(TrailType.ASTEROID, TrailType.FLAG, TrailType.PAIMON, TrailType.RASENGAN, TrailType.JELLYFISH, TrailType.GOMU, TrailType.YUGIOH)

    private val SECRET_JSON = """{"strokes":[[-0.185,-0.3908,-0.1897,-0.3802,-0.1942,-0.3695,-0.1984,-0.3586,-0.2033,-0.3481,-0.2083,-0.3376,-0.2132,-0.3271,-0.2182,-0.3166,-0.2238,-0.3064,-0.2294,-0.2962,-0.2352,-0.2861,-0.2413,-0.2762,-0.2474,-0.2663,-0.2542,-0.2569,-0.261,-0.2474,-0.2675,-0.2378,-0.2739,-0.2281,-0.2802,-0.2183,-0.2871,-0.209,-0.2941,-0.1997,-0.3011,-0.1904,-0.308,-0.1811,-0.315,-0.1718,-0.322,-0.1625,-0.3294,-0.1535,-0.3367,-0.1444,-0.344,-0.1354,-0.3511,-0.1262,-0.3582,-0.117,-0.3653,-0.1078,-0.3726,-0.0987,-0.3799,-0.0897,-0.3872,-0.0806,-0.3946,-0.0716,-0.4019,-0.0626,-0.4092,-0.0535,-0.4165,-0.0445,-0.4237,-0.0354,-0.431,-0.0263,-0.4384,-0.0173,-0.4458,-0.0083,-0.4532,6.0E-4,-0.4608,0.0094,-0.4685,0.0182,-0.4763,0.0268,-0.484,0.0354,-0.4917,0.0442,-0.5,0.0521],[-0.2549,-0.1153,-0.2549,-0.1045,-0.2556,-0.0936,-0.2564,-0.0828,-0.257,-0.072,-0.2576,-0.0611,-0.2581,-0.0503,-0.2585,-0.0394,-0.259,-0.0286,-0.2596,-0.0177,-0.2601,-0.0069,-0.261,0.0039,-0.262,0.0148,-0.263,0.0256,-0.2638,0.0364,-0.2647,0.0472,-0.2656,0.0581,-0.2664,0.0689,-0.2672,0.0797,-0.268,0.0905,-0.2684,0.1014,-0.2688,0.1122,-0.2691,0.1231,-0.2692,0.134,-0.2689,0.1448,-0.2685,0.1557,-0.2681,0.1665,-0.2678,0.1774,-0.2674,0.1882,-0.267,0.1991,-0.2666,0.2099,-0.2659,0.2208,-0.2652,0.2316,-0.2645,0.2424,-0.2637,0.2533,-0.263,0.2641,-0.2623,0.2749,-0.2615,0.2858,-0.2614,0.2966,-0.2614,0.3075,-0.2614,0.3184,-0.2609,0.3292,-0.2603,0.34,-0.2607,0.3509,-0.2615,0.3617,-0.2626,0.3725,-0.2651,0.3831,-0.268,0.3908],[0.0087,-0.2985,0.0256,-0.2972,0.0426,-0.2972,0.0596,-0.298,0.0766,-0.2986,0.0936,-0.2992,0.1106,-0.2999,0.1276,-0.3004,0.1446,-0.301,0.1615,-0.3023,0.1785,-0.3039,0.1954,-0.3056,0.2123,-0.3072,0.2292,-0.3086,0.2462,-0.3101,0.2631,-0.3116,0.2801,-0.3124,0.2971,-0.3132,0.3141,-0.3139,0.3311,-0.3143,0.3481,-0.3143,0.365,-0.3152,0.382,-0.3157,0.399,-0.3157,0.416,-0.316,0.4329,-0.317,0.4498,-0.3189,0.4666,-0.3217,0.4833,-0.3236,0.5,-0.3249,0.4926,-0.3116,0.4818,-0.2985,0.4714,-0.2851,0.4601,-0.2724,0.4482,-0.2603,0.4369,-0.2477,0.4255,-0.235,0.4139,-0.2226,0.4019,-0.2106,0.3899,-0.1986,0.3778,-0.1866,0.3654,-0.175,0.3529,-0.1634,0.3404,-0.1519,0.3277,-0.1406,0.3147,-0.1297,0.3008,-0.1205,0.2875,-0.1107],[0.1392,-0.1549,0.1428,-0.1418,0.1465,-0.1288,0.1502,-0.1158,0.1525,-0.1025,0.1545,-0.0891,0.1565,-0.0757,0.1582,-0.0623,0.1596,-0.0489,0.1603,-0.0354,0.1603,-0.0219,0.1598,-0.0084,0.159,0.0051,0.1582,0.0186,0.1571,0.0321,0.155,0.0455,0.1527,0.0588,0.1502,0.0721,0.1472,0.0853,0.1433,0.0982,0.1393,0.1112,0.1352,0.124,0.1311,0.1369,0.1263,0.1496,0.1215,0.1622,0.1163,0.1747,0.1111,0.1872,0.1051,0.1993,0.0991,0.2114,0.0919,0.2229,0.0845,0.2342,0.0762,0.2449,0.0677,0.2554,0.0581,0.2649,0.0484,0.2743,0.0376,0.2825,0.0266,0.2902,0.0143,0.296,0.0019,0.3013,-0.0108,0.3058,-0.0238,0.3095,-0.037,0.3126,-0.0504,0.3144,-0.0638,0.3159,-0.0773,0.3169,-0.0908,0.317,-0.1044,0.317,-0.1178,0.3157]]}"""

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
        if (t == TrailType.JELLYFISH) return false      // Namida Jelly selalu terbuka; Special trail lain tetap terkunci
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
