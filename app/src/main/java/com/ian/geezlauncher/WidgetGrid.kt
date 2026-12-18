package com.ian.geezlauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import kotlin.math.hypot
import kotlin.math.roundToInt

data class Cell(var c: Int, var r: Int, var w: Int, var h: Int) {
    fun overlaps(o: Cell) = c < o.c + o.w && o.c < c + w && r < o.r + o.h && o.r < r + h
}

object GridPrefs {
    val COLS = 3..5
    val ROWS = 3..6
    fun prefs(ctx: Context) = ctx.getSharedPreferences("widgets", Context.MODE_PRIVATE)
    fun cols(ctx: Context) = prefs(ctx).getInt("cols", 4).coerceIn(COLS)
    fun rows(ctx: Context) = prefs(ctx).getInt("rows", 5).coerceIn(ROWS)
    fun bg(ctx: Context) = prefs(ctx).getInt("bg", 25).coerceIn(0, 80)
    fun cell(ctx: Context, id: Int): Cell? {
        val p = prefs(ctx).getString("pos_$id", null)?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return null
        return if (p.size == 4) Cell(p[0], p[1], p[2], p[3]) else null
    }
    fun save(ctx: Context, id: Int, x: Cell) =
        prefs(ctx).edit().putString("pos_$id", "${x.c},${x.r},${x.w},${x.h}").apply()
    fun remove(ctx: Context, id: Int) = prefs(ctx).edit().remove("pos_$id").apply()
}

/** Grid layar utama. Area kosong tidak menangkap sentuhan, jadi gestur tetap jalan. */
class WidgetGrid(ctx: Context) : ViewGroup(ctx) {
    var cols = 4
    var rows = 5
    val cellW get() = (width - paddingLeft - paddingRight) / cols
    val cellH get() = (height - paddingTop - paddingBottom) / rows
    private val gap = 4.dp(ctx)

    /** Posisi kosong pertama untuk ukuran w x h, atau null. */
    fun freeSlot(w: Int, h: Int, used: List<Cell>): Cell? {
        for (r in 0..rows - h) for (c in 0..cols - w) {
            val x = Cell(c, r, w, h)
            if (used.none { it.overlaps(x) }) return x
        }
        return null
    }

    fun cells(except: View? = null): List<Cell> =
        (0 until childCount).map { getChildAt(it) }.filter { it !== except }.map { it.tag as Cell }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        val h = MeasureSpec.getSize(hSpec)
        setMeasuredDimension(w, h)
        val cw = (w - paddingLeft - paddingRight) / cols
        val ch = (h - paddingTop - paddingBottom) / rows
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            val x = v.tag as Cell
            v.measure(
                MeasureSpec.makeMeasureSpec(maxOf(0, x.w * cw - gap * 2), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(maxOf(0, x.h * ch - gap * 2), MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            val x = v.tag as Cell
            val rc = rectOf(x)
            v.layout(rc.left, rc.top, rc.left + v.measuredWidth, rc.top + v.measuredHeight)
        }
    }

    fun rectOf(x: Cell): android.graphics.Rect {
        val l = paddingLeft + x.c * cellW + gap
        val t = paddingTop + x.r * cellH + gap
        return android.graphics.Rect(l, t, l + x.w * cellW - gap * 2, t + x.h * cellH - gap * 2)
    }

    /** Sel tujuan setelah view digeser; null jika menabrak widget lain. */
    fun target(v: View, dx: Float, dy: Float): Cell? {
        val old = v.tag as Cell
        val c = ((v.left + dx - paddingLeft) / cellW).roundToInt().coerceIn(0, cols - old.w)
        val r = ((v.top + dy - paddingTop) / cellH).roundToInt().coerceIn(0, rows - old.h)
        val x = Cell(c, r, old.w, old.h)
        return if (cells(v).none { it.overlaps(x) }) x else null
    }
}

/** Tekan-tahan lalu geser. Ditangani di dispatch agar tetap jalan walau isi widget bisa diklik. */
class WidgetHostView(ctx: Context) : AppWidgetHostView(ctx) {
    var onDragStart: (() -> Unit)? = null
    var onDragMove: ((Float, Float) -> Unit)? = null
    /** rawX, rawY, geser x, geser y, dibatalkan */
    var onDragEnd: ((Float, Float, Float, Float, Boolean) -> Unit)? = null

    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val timer = Handler(Looper.getMainLooper())
    private val startDrag = Runnable {
        dragging = true
        parent?.requestDisallowInterceptTouchEvent(true)
        val cancel = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        downX = lastX; downY = lastY
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onDragStart?.invoke()
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        lastX = e.rawX; lastY = e.rawY
        val end = e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL
        if (dragging) {
            val dx = e.rawX - downX
            val dy = e.rawY - downY
            if (end) {
                dragging = false
                onDragEnd?.invoke(e.rawX, e.rawY, dx, dy, e.actionMasked == MotionEvent.ACTION_CANCEL)
            } else if (e.actionMasked == MotionEvent.ACTION_MOVE) {
                translationX = dx; translationY = dy
                onDragMove?.invoke(e.rawX, e.rawY)
            }
            return true
        }
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = e.rawX; downY = e.rawY
            timer.postDelayed(startDrag, ViewConfiguration.getLongPressTimeout().toLong())
        } else if (end || hypot(e.rawX - downX, e.rawY - downY) > slop) {
            timer.removeCallbacks(startDrag)
        }
        super.dispatchTouchEvent(e)
        return true
    }

    override fun updateAppWidget(remoteViews: android.widget.RemoteViews?) {
        LogRecorder.d("Widget", "updateAppWidget id=$appWidgetId provider=${appWidgetInfo?.provider?.flattenToShortString()} " +
            "rv=${if (remoteViews == null) "null" else "pkg=${remoteViews.`package`} layout=${remoteViews.layoutId}"}")
        try { super.updateAppWidget(remoteViews) } catch (e: Exception) {
            LogRecorder.d("Widget", "updateAppWidget GAGAL id=$appWidgetId", e); throw e
        }
    }

    override fun getErrorView(): View {
        LogRecorder.d("Widget", "getErrorView (widget gagal dimuat) id=$appWidgetId provider=${appWidgetInfo?.provider?.flattenToShortString()}")
        return super.getErrorView()
    }

    override fun onDetachedFromWindow() {
        timer.removeCallbacks(startDrag)
        dragging = false
        super.onDetachedFromWindow()
    }
}

/**
 * Context khusus untuk host widget. AppCompatActivity memasang "factory" pada LayoutInflater-nya yang
 * mengganti ImageView/TextView menjadi AppCompatImageView/MaterialTextView. Factory itu ikut terbawa
 * saat sistem meng-inflate RemoteViews milik aplikasi lain (yang tidak memakai tema AppCompat),
 * sehingga widget gagal dimuat ("Tidak dapat menambahkan widget"). Context ini memberi inflater bersih.
 */
class PlainContext(base: Context) : android.content.ContextWrapper(base) {
    private var inflater: android.view.LayoutInflater? = null

    override fun getSystemService(name: String): Any? {
        if (name == Context.LAYOUT_INFLATER_SERVICE) {
            return inflater ?: android.view.LayoutInflater.from(baseContext.applicationContext)
                .cloneInContext(this).also { inflater = it }
        }
        return super.getSystemService(name)
    }
}

class GridHost(ctx: Context, hostId: Int) : AppWidgetHost(ctx, hostId) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        WidgetHostView(context).also {
            LogRecorder.d("Widget", "onCreateView id=$appWidgetId provider=${appWidget?.provider?.flattenToShortString()}")
        }
}
