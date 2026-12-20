package com.ian.geezlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Kotak pratinjau jejak: memutar contoh goresan otomatis, dan bisa dicoba dengan menggambar langsung. */
class TrailPreviewView(ctx: Context) : View(ctx) {

    private val d = ctx.resources.displayMetrics.density
    private var trail: Trail = NeonTrail(d)
    private var type = TrailType.NEON
    private var cfg = TrailConfig.DEFAULT

    var interactive = true

    /** Animasi Ken Burns berulang pada gambar latar (zoom pelan + geser melingkar); dipakai banner carousel. */
    var kenBurns = false
    private val kbMatrix = Matrix()
    private val KB_PERIOD = 16000L
    private val KB_ZOOM = 0.16f

    private val CYCLE = 3600L
    private val DRAW = 1500L
    private var demoStart = SystemClock.uptimeMillis()
    private var cycleIdx = -1L
    private var lastP = -1f
    private var ended = true
    private var touching = false

    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(Ui.onSurfaceVariant(ctx), 0.75f); textSize = 12f * d
    }

    // Latar bergambar untuk jejak banner (Astral Express, Sunbringer, Paimon, Rasengan, Jellyda, Gomu), diredupkan 5%.
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimPaint = Paint().apply { color = Color.argb(13, 0, 0, 0) }   // 13/255 ≈ 5%
    // Latar kisi (wireframe) untuk jejak biasa: garis tipis tiap 20dp, garis utama tiap 4 kotak, titik di persimpangan utama.
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val gridDot = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gridLines = FloatArray(0)
    private var gridMajor = FloatArray(0)
    private var gridDots = FloatArray(0)
    private val srcRect = Rect()
    private val dstRect = RectF()

    private companion object {
        var astralBg: Bitmap? = null
        var sunbringerBg: Bitmap? = null
        var paimonBg: Bitmap? = null
        var rasenganBg: Bitmap? = null
        var jellydaBg: Bitmap? = null
        var gomuBg: Bitmap? = null
        var yugiohBg: Bitmap? = null
    }

    private fun hasImageBg() = type == TrailType.ASTEROID || type == TrailType.FLAG || type == TrailType.PAIMON || type == TrailType.RASENGAN || type == TrailType.JELLYFISH || type == TrailType.GOMU || type == TrailType.YUGIOH

    /** Tiap banner memakai gambarnya sendiri: Astral Express, Sunbringer, dan Paimon. */
    private fun bgImage(): Bitmap? {
        return when (type) {
            TrailType.ASTEROID -> {
                if (astralBg == null) astralBg = load(R.drawable.astral_express_bg)
                astralBg
            }
            TrailType.FLAG -> {
                if (sunbringerBg == null) sunbringerBg = load(R.drawable.sunbringer_bg)
                sunbringerBg
            }
            TrailType.PAIMON -> {
                if (paimonBg == null) paimonBg = load(R.drawable.paimon_bg)
                paimonBg
            }
            TrailType.RASENGAN -> {
                if (rasenganBg == null) rasenganBg = load(R.drawable.rasengan_bg)
                rasenganBg
            }
            TrailType.JELLYFISH -> {
                if (jellydaBg == null) jellydaBg = load(R.drawable.jellyda_bg)
                jellydaBg
            }
            TrailType.GOMU -> {
                if (gomuBg == null) gomuBg = load(R.drawable.gomu_bg)
                gomuBg
            }
            TrailType.YUGIOH -> {
                if (yugiohBg == null) yugiohBg = load(R.drawable.yugioh_bg)
                yugiohBg
            }
            else -> null
        }
    }

    private fun load(id: Int): Bitmap? = try { BitmapFactory.decodeResource(resources, id) } catch (_: Throwable) { null }

    init {
        background = Ui.shape(Ui.containerHighest(ctx), 24f * d)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        applyInk()
    }

    private fun applyInk() {
        val onImage = hasImageBg()          // latar gambar selalu gelap
        trail.ink = if (onImage) Color.WHITE else Ui.onSurface(context)
        hint.color = if (onImage) withAlpha(Color.WHITE, 0.85f) else withAlpha(Ui.onSurfaceVariant(context), 0.75f)
    }

    fun setTrailType(t: TrailType, c: TrailConfig = TrailConfig.DEFAULT) {
        type = t
        cfg = c
        rebuild()
    }

    /** Ganti kustomisasi (ukuran, panjang, pudar, warna) tanpa mengganti jenis jejak. */
    fun setConfig(c: TrailConfig) {
        cfg = c
        rebuild()
    }

    private fun rebuild() {
        trail = type.create(d, cfg)
        applyInk()
        cycleIdx = -1L
        demoStart = SystemClock.uptimeMillis()
        ended = true
        lastP = -1f
        invalidate()
    }

    // ───── siklus hidup animasi ─────
    // Pratinjau hanya meminta frame berikutnya selama benar-benar terlihat: view terpasang, jendela tampil
    // (bukan di latar), view dan induknya visible, dan sebagian areanya ada di layar (tidak tergulir keluar).
    // Tanpa ini, 40+ pratinjau menganimasi terus-menerus walau tidak terlihat dan menguras CPU/baterai.
    private var running = false
    private var winVisible = true
    private val visRect = Rect()
    private val scrollListener = ViewTreeObserver.OnScrollChangedListener { updateRunning() }

    private fun computeRunning(): Boolean =
        isAttachedToWindow && winVisible && isShown && width > 0 && height > 0 && getLocalVisibleRect(visRect)

    private fun updateRunning() {
        val r = computeRunning()
        if (r == running) return
        running = r
        if (r) {
            // lanjut dari awal siklus; jejak lama sudah kedaluwarsa selama dijeda
            if (!touching) rebuild()
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        winVisible = windowVisibility == VISIBLE
        viewTreeObserver.addOnScrollChangedListener(scrollListener)
        updateRunning()
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnScrollChangedListener(scrollListener)
        running = false
        touching = false
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        winVisible = visibility == VISIBLE
        updateRunning()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        updateRunning()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        buildGrid(w.toFloat(), h.toFloat())
    }

    private fun buildGrid(w: Float, h: Float) {
        val step = 20f * d
        val minor = ArrayList<Float>()
        val major = ArrayList<Float>()
        val dots = ArrayList<Float>()
        val cx = w / 2f
        val cy = h / 2f
        // kisi berpusat di tengah supaya simetris; garis utama tiap 4 kotak
        val nx = (cx / step).toInt() + 1
        val ny = (cy / step).toInt() + 1
        for (i in -nx..nx) {
            val x = cx + i * step
            if (x < 0f || x > w) continue
            (if (i % 4 == 0) major else minor).addAll(listOf(x, 0f, x, h))
        }
        for (j in -ny..ny) {
            val y = cy + j * step
            if (y < 0f || y > h) continue
            (if (j % 4 == 0) major else minor).addAll(listOf(0f, y, w, y))
        }
        for (i in -nx..nx) for (j in -ny..ny) {
            if (i % 4 != 0 || j % 4 != 0) continue
            val x = cx + i * step
            val y = cy + j * step
            if (x in 0f..w && y in 0f..h) { dots.add(x); dots.add(y) }
        }
        gridLines = minor.toFloatArray()
        gridMajor = major.toFloatArray()
        gridDots = dots.toFloatArray()
    }

    private fun drawGrid(canvas: Canvas) {
        val c = Ui.onSurfaceVariant(context)
        gridPaint.strokeWidth = 0.6f * d
        gridPaint.color = withAlpha(c, 0.10f)
        canvas.drawLines(gridLines, gridPaint)
        gridPaint.strokeWidth = 1f * d
        gridPaint.color = withAlpha(c, 0.20f)
        canvas.drawLines(gridMajor, gridPaint)
        gridDot.color = withAlpha(c, 0.45f)
        var i = 0
        while (i < gridDots.size) { canvas.drawCircle(gridDots[i], gridDots[i + 1], 1.8f * d, gridDot); i += 2 }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        updateRunning()
    }

    private fun curve(q: Float): FloatArray {
        val pad = (if (interactive) 36f else 22f) * d
        val w = width - pad * 2f
        val h = height.toFloat()
        val x = pad + q * w
        val y = h * 0.5f + sin(q * 2f * PI.toFloat() * 1.25f) * h * 0.26f * (0.55f + 0.45f * sin(q * PI.toFloat()))
        return floatArrayOf(x, y)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!interactive) return false
        parent?.requestDisallowInterceptTouchEvent(true)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touching = true
                trail.begin(e.x, e.y, e.eventTime)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.historySize) trail.add(e.getHistoricalX(i), e.getHistoricalY(i), e.getHistoricalEventTime(i))
                trail.add(e.x, e.y, e.eventTime)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                trail.add(e.x, e.y, e.eventTime)
                trail.end()
                if (e.actionMasked == MotionEvent.ACTION_UP) trail.lift()
                trail.release(SystemClock.uptimeMillis() + 700L)
                touching = false
                // contoh otomatis jeda sebentar setelah pengguna mencoba
                demoStart = SystemClock.uptimeMillis() + 2200L
                cycleIdx = -1L
                ended = true
                lastP = -1f
            }
        }
        invalidate()
        return true
    }

    private fun stepDemo(now: Long) {
        if (touching || width == 0) return
        val el = now - demoStart
        if (el < 0L) return
        val idx = el / CYCLE
        val t = el % CYCLE
        if (idx != cycleIdx) { cycleIdx = idx; lastP = -1f; ended = false }
        if (t < DRAW) {
            val p = t / DRAW.toFloat()
            if (lastP < 0f) {
                val s = curve(0f)
                trail.begin(s[0], s[1], now)
                lastP = 0f
            }
            var q = lastP + 0.01f
            while (q <= p) {
                val s = curve(q)
                trail.add(s[0], s[1], demoStart + idx * CYCLE + (q * DRAW).toLong())
                lastP = q
                q += 0.01f
            }
        } else if (!ended && lastP >= 0f) {
            trail.end()
            trail.release(now)
            ended = true
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        stepDemo(now)
        val bg = bgImage()
        if (bg != null && width > 0 && height > 0) {
            val bw = bg.width.toFloat()
            val bh = bg.height.toFloat()
            val vw = width.toFloat()
            val vh = height.toFloat()
            // center-crop: gambar memenuhi kotak tanpa gepeng; Ken Burns menambah zoom dan geseran di atasnya
            var zoom = 1f
            var panX = 0f
            var panY = 0f
            if (kenBurns) {
                // fase awal berbeda per banner supaya ketiganya tidak bergerak serempak; siklus mulus (loop)
                val ph = type.ordinal * 0.37f
                val u = (now % KB_PERIOD) / KB_PERIOD.toFloat() * (2f * PI.toFloat()) + ph * 2f * PI.toFloat()
                zoom = 1f + KB_ZOOM * (0.5f - 0.5f * cos(u))
                panX = 0.8f * sin(u)
                panY = 0.8f * cos(u + 1.2f)
            }
            val s = max(vw / bw, vh / bh) * zoom
            val ex = bw * s - vw
            val ey = bh * s - vh
            kbMatrix.reset()
            kbMatrix.postScale(s, s)
            kbMatrix.postTranslate(-ex / 2f + panX * ex / 2f, -ey / 2f + panY * ey / 2f)
            dstRect.set(0f, 0f, vw, vh)
            canvas.drawBitmap(bg, kbMatrix, imagePaint)
            canvas.drawRect(dstRect, dimPaint)
        }
        else if (width > 0 && height > 0) drawGrid(canvas)
        if (interactive) canvas.drawText(I18n.t("trail.try"), 16f * d, height - 14f * d, hint)
        trail.draw(canvas, now)
        if (running) postInvalidateOnAnimation()
    }
}
