package com.ian.geezlauncher

import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.R as MR

class LauncherActivity : AppCompatActivity() {

    private companion object {
        const val HOST_ID = 1024
        const val HANDLE = 30
        const val REQ_CONFIG = 2
        const val REQ_BIND = 3
    }

    private lateinit var store: GestureStore
    private lateinit var host: AppWidgetHost
    private lateinit var awm: AppWidgetManager
    private lateinit var layer: GestureLayer
    private lateinit var grid: WidgetGrid
    private lateinit var trash: TrashView
    private lateinit var handle: View
    private lateinit var edgeFlash: EdgeFlashView
    private lateinit var scrim: ScrimView
    private lateinit var ghost: View
    /** Sheet yang sedang tampil (menu / widget); ditutup saat tombol Home ditekan lagi. */
    private var sheet: android.app.Dialog? = null
    /** Landscape: widget disembunyikan, tempat sampah (arc) pindah ke kanan. */
    private var land = false
    private var selId = -1
    private var selView: WidgetHostView? = null
    private var pendingId = -1
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _, _ -> applyWallpaperTheme() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        land = isLandscape()
        store = GestureStore(this)
        LogRecorder.init(this)
        suggestWallpaperSize()
        awm = AppWidgetManager.getInstance(this)
        host = GridHost(this, HOST_ID)
        pendingId = savedInstanceState?.getInt("pending", -1) ?: -1

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        grid = WidgetGrid(this)
        trash = TrashView(this).apply { side = land }
        val d = resources.displayMetrics.density
        handle = View(this).apply {
            visibility = View.GONE
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Ui.primary(context)); setStroke((3 * d).toInt(), Color.WHITE)
            }
            elevation = 6 * d
        }
        ghost = View(this).apply {
            visibility = View.GONE
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 20 * d
                setColor(withAlpha(Ui.primary(context), 0.25f)); setStroke((2 * d).toInt(), Ui.primary(context))
            }
        }
        layer = GestureLayer(this)
        layer.addView(grid, FrameLayout.LayoutParams(-1, -1))
        scrim = ScrimView(this)
        layer.addView(scrim, FrameLayout.LayoutParams(-1, -1))
        layer.addView(ghost, FrameLayout.LayoutParams(0, 0))
        layer.addView(handle, FrameLayout.LayoutParams(HANDLE.dp(this), HANDLE.dp(this)))
        layer.addView(trash,
            if (land) FrameLayout.LayoutParams(200.dp(this), -1, Gravity.END)
            else FrameLayout.LayoutParams(-1, 200.dp(this), Gravity.BOTTOM))
        setupResizeHandle()
        edgeFlash = EdgeFlashView(this)
        layer.addView(edgeFlash, FrameLayout.LayoutParams(-1, -1))
        setContentView(layer)

        ViewCompat.setOnApplyWindowInsetsListener(layer) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            grid.setPadding(b.left + 12.dp(this), b.top + 8.dp(this), b.right + 12.dp(this), b.bottom + 8.dp(this))
            if (land) trash.setPadding(0, 0, b.right, 0) else trash.setPadding(0, 0, 0, b.bottom)
            insets
        }

        layer.onLongPress = { deselect(); showMenu() }
        layer.onTap = { deselect() }
        layer.onDoubleTap = {
            deselect()
            startActivity(Intent(this, AppsActivity::class.java))
        }
        layer.onGesture = { strokes ->
            val hit = GestureRecognizer.match(strokes, store.all(), store.tolerance)
            if (hit == null) {
                edgeFlash.flash(EdgeLightPrefs.errorColor(this))
            } else {
                val i = packageManager.getLaunchIntentForPackage(hit.pkg)
                if (i == null) {
                    edgeFlash.flash(EdgeLightPrefs.errorColor(this))
                    Toast.makeText(this, I18n.t("launcher.not_found", hit.label), Toast.LENGTH_SHORT).show()
                } else {
                    if (store.hapticOnLaunch) vibrateRecognized()
                    startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }

    /** Getar tegas saat gestur dikenali; langsung ke Vibrator agar tidak bergantung pada setelan "getar sentuh" sistem. */
    private fun vibrateRecognized() {
        try {
            val vib = if (android.os.Build.VERSION.SDK_INT >= 31)
                (getSystemService(android.os.VibratorManager::class.java)).defaultVibrator
            else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator)
            if (vib.hasVibrator()) {
                vib.vibrate(android.os.VibrationEffect.createOneShot(35L, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                return
            }
        } catch (_: Exception) {}
        layer.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS,
            android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
    }

    override fun onStart() {
        super.onStart()
        try { host.startListening() } catch (_: Exception) {}
        WallpaperManager.getInstance(this).addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        loadWidgets()
        layer.strokeGapMs = store.strokeGapMs.toLong()
        layer.doubleTapEnabled = store.doubleTapApps
        layer.instantStrokes = if (store.instantLaunch) (store.all().maxOfOrNull { it.strokes.size } ?: 0) else 0
        layer.dimEnabled = ScrimPrefs.dim(this)
        layer.dimStrength = ScrimPrefs.dimStrength(this) / 100f
        layer.dimMs = ScrimPrefs.dimMs(this).toLong()
        if (layer.tag != store.trailType) {
            layer.tag = store.trailType
            layer.trail = store.trailType.create(resources.displayMetrics.density)
        }
        applyWallpaperTheme()
        // cek rilis baru di GitHub (maks. tiap 6 jam); muncul otomatis tanpa cek manual
        Updater.autoCheck(this) { r ->
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                Updater.markNotified(this, r)
                UpdateUi.showDialog(this)
            }
        }
    }

    /** Tombol Home ditekan saat launcher sudah di depan: tutup sheet dan lepas pilihan widget. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deselect()
        sheet?.dismiss()
        sheet = null
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) centerWallpaper()
    }

    /**
     * Launcher yang tidak mengatur offset membuat engine wallpaper memakai posisi bawaannya
     * (pada banyak perangkat: tepi kanan untuk wallpaper lebar). Satu halaman = tengah (0,5).
     */
    private fun centerWallpaper() {
        try {
            val wm = WallpaperManager.getInstance(this)
            val token = window.decorView.windowToken ?: return
            wm.setWallpaperOffsetSteps(1f, 1f)
            wm.setWallpaperOffsets(token, 0.5f, 0.5f)
            LogRecorder.d("Wallpaper", "offset diset 0.5/0.5, desired=${wm.desiredMinimumWidth}x${wm.desiredMinimumHeight}")
        } catch (e: Exception) { LogRecorder.d("Wallpaper", "gagal set offset", e) }
    }

    /** Minta pemilih wallpaper memotong sebesar satu layar (tanpa area geser ekstra). */
    private fun suggestWallpaperSize() {
        try {
            val dm = android.util.DisplayMetrics()
            @Suppress("DEPRECATION") windowManager.defaultDisplay.getRealMetrics(dm)
            // selalu ukuran portrait, supaya memutar layar tidak mengubah potongan wallpaper
            WallpaperManager.getInstance(this).suggestDesiredDimensions(
                minOf(dm.widthPixels, dm.heightPixels), maxOf(dm.widthPixels, dm.heightPixels))
        } catch (e: Exception) { LogRecorder.d("Wallpaper", "gagal suggestDesiredDimensions", e) }
    }

    override fun onStop() {
        super.onStop()
        deselect()
        try { host.stopListening() } catch (_: Exception) {}
        WallpaperManager.getInstance(this).removeOnColorsChangedListener(wallpaperListener)
    }

    @Deprecated("Launcher: tombol back tidak melakukan apa-apa")
    override fun onBackPressed() {}

    // ---------- tema adaptif terhadap wallpaper ----------

    private fun applyWallpaperTheme() {
        val colors = WallpaperManager.getInstance(this).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        val light = colors?.let { ColorUtils.calculateLuminance(it.primaryColor.toArgb()) > 0.5 } ?: false
        val c = WindowInsetsControllerCompat(window, window.decorView)
        scrim.reload()
        c.isAppearanceLightStatusBars = light && !scrim.forcesLightIcons(true)
        c.isAppearanceLightNavigationBars = light && !scrim.forcesLightIcons(false)
        layer.inkColor = if (light) 0xFF1B1B1F.toInt() else Color.WHITE
    }

    // ---------- menu tekan-tahan (bottom sheet) ----------

    private fun showMenu() {
        sheet = Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, I18n.t("menu.title")), Ui.lp(-1, -2, b = 20.dp(this)))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val tiles = listOfNotNull<View>(
                Ui.tile(this, R.drawable.ic_wallpaper, I18n.t("menu.wallpaper")) { dismiss(); openWallpaper() },
                // widget tidak tampil di landscape, jadi menu widget juga disembunyikan
                if (land) null else Ui.tile(this, R.drawable.ic_widgets, I18n.t("menu.widget")) { dismiss(); showWidgetSheet() },
                Ui.tile(this, R.drawable.ic_settings, I18n.t("menu.settings")) { dismiss(); startActivity(Intent(this, SettingsActivity::class.java)) }
            )
            for (t in tiles) row.addView(t, Ui.lp(0, -2, 1f))
            col.addView(row)
            Ui.popIn(tiles)
        }
    }

    private fun openWallpaper() {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), I18n.t("menu.wallpaper")))
        } catch (_: Exception) {
            Toast.makeText(this, I18n.t("wallpaper.unavailable"), Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- widget ----------

    private fun widgetIds(): MutableList<Int> =
        getSharedPreferences("widgets", MODE_PRIVATE).getString("ids", "")!!
            .split(",").filter { it.isNotBlank() }.map { it.toInt() }.toMutableList()

    private fun saveIds(ids: List<Int>) =
        getSharedPreferences("widgets", MODE_PRIVATE).edit().putString("ids", ids.joinToString(",")).apply()

    private fun loadWidgets() {
        deselect()
        grid.removeAllViews()
        if (land) {
            // Landscape: widget disembunyikan (data & posisinya tetap tersimpan untuk portrait).
            // Jangan panggil placeWidgets(): ia menunggu grid berukuran > 0 dan grid ini GONE.
            grid.visibility = View.GONE
            return
        }
        grid.visibility = View.VISIBLE
        grid.cols = GridPrefs.cols(this)
        grid.rows = GridPrefs.rows(this)
        grid.removeAllViews()
        grid.post { placeWidgets() }
    }

    private fun spanW(i: AppWidgetProviderInfo) =
        (if (Build.VERSION.SDK_INT >= 31 && i.targetCellWidth > 0) i.targetCellWidth else span(i.minWidth, grid.cellW)).coerceIn(1, grid.cols)

    private fun spanH(i: AppWidgetProviderInfo) =
        (if (Build.VERSION.SDK_INT >= 31 && i.targetCellHeight > 0) i.targetCellHeight else span(i.minHeight, grid.cellH)).coerceIn(1, grid.rows)

    private fun placeWidgets() {
        if (grid.width == 0) { grid.post { placeWidgets() }; return }
        deselect()
        grid.removeAllViews()
        val ids = widgetIds()
        val valid = ArrayList<Int>()
        val alpha = GridPrefs.bg(this) / 100f
        for (id in ids.sortedBy { if (GridPrefs.cell(this, it) == null) 1 else 0 }) {
            val info = awm.getAppWidgetInfo(id)
            if (info == null) {
                LogRecorder.d("Place", "id=$id: getAppWidgetInfo null -> widget dihapus dari daftar")
                host.deleteAppWidgetId(id); GridPrefs.remove(this, id); continue
            }
            valid.add(id)
            val saved = GridPrefs.cell(this, id)
            val w = (saved?.w ?: spanW(info)).coerceIn(1, grid.cols)
            val h = (saved?.h ?: spanH(info)).coerceIn(1, grid.rows)
            val used = grid.cells()
            val wanted = saved?.let { Cell(it.c.coerceIn(0, grid.cols - w), it.r.coerceIn(0, grid.rows - h), w, h) }
            val cell = wanted?.takeIf { x -> used.none { it.overlaps(x) } }
                ?: grid.freeSlot(w, h, used) ?: grid.freeSlot(1, 1, used)
            LogRecorder.d("Place", "id=$id ${info.provider.flattenToShortString()} tersimpan=$saved span=${w}x$h -> sel=$cell grid=${grid.cols}x${grid.rows}")
            if (cell == null) {
                Toast.makeText(this, I18n.t("widget.grid_full_hidden"), Toast.LENGTH_SHORT).show()
                continue
            }
            if (saved == null) GridPrefs.save(this, id, cell)
            val hv = try { host.createView(PlainContext(this), id, info) as WidgetHostView } catch (e: Exception) {
                LogRecorder.d("Place", "createView GAGAL id=$id", e)
                Toast.makeText(this, I18n.t("widget.load_failed", e.javaClass.simpleName), Toast.LENGTH_SHORT).show()
                continue
            }
            hv.updateAppWidgetOptions(hostOptions())
            if (alpha > 0f) hv.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 20.dp(this@LauncherActivity).toFloat()
                setColor(withAlpha(Color.BLACK, alpha))
            }
            hv.tag = cell
            bindDrag(hv, id)
            grid.addView(hv)
            notifySize(hv)
            if (LogRecorder.enabled()) hv.postDelayed({
                LogRecorder.d("Widget", "isi view id=$id (setelah 2 dtk), anak=${hv.childCount}\n" + LogRecorder.describe(hv))
            }, 2000)
        }
        if (valid.size != ids.size) saveIds(ids.filter { it in valid })
    }

    private fun hostOptions() = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
    }

    private fun notifySize(hv: WidgetHostView) = hv.post {
        val d = resources.displayMetrics.density
        val wd = (hv.width / d).toInt()
        val hd = (hv.height / d).toInt()
        hv.updateAppWidgetSize(null, wd, hd, wd, hd)
    }

    private fun span(minPx: Int, cellPx: Int) = (minPx + cellPx - 1) / maxOf(cellPx, 1)

    private fun bindDrag(hv: WidgetHostView, id: Int) {
        hv.onDragStart = {
            deselect()
            hv.bringToFront()
            hv.animate().scaleX(1.04f).scaleY(1.04f).alpha(0.9f).setDuration(120).start()
            trash.show()
        }
        hv.onDragMove = { x, y -> trash.update(x, y) }
        hv.onDragEnd = { x, y, dx, dy, cancelled ->
            trash.update(x, y)
            val delete = !cancelled && trash.over
            trash.hide()
            hv.animate().cancel()
            if (delete) {
                // widget "tersedot" ke tempat sampah
                hv.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(200)
                    .withEndAction { removeWidget(id) }.start()
            } else {
                val target = if (cancelled) null else grid.target(hv, dx, dy)
                hv.scaleX = 1f; hv.scaleY = 1f; hv.alpha = 1f
                hv.translationX = 0f; hv.translationY = 0f
                if (!cancelled && hypot(dx, dy) < 10.dp(this)) select(hv, id)   // tahan lalu lepas = pilih (bisa di-resize)
                else if (target != null) {
                    hv.tag = target
                    GridPrefs.save(this, id, target)
                    grid.requestLayout()
                    notifySize(hv)
                }
            }
        }
    }

    // ---------- resize ----------

    private fun select(hv: WidgetHostView, id: Int) {
        deselect()
        val info = awm.getAppWidgetInfo(id) ?: return
        selView = hv; selId = id
        hv.foreground = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 20.dp(this@LauncherActivity).toFloat()
            setColor(Color.TRANSPARENT); setStroke(2.dp(this@LauncherActivity), Ui.primary(this@LauncherActivity))
        }
        hv.bringToFront()
        if (info.resizeMode == AppWidgetProviderInfo.RESIZE_NONE) {
            Toast.makeText(this, I18n.t("widget.no_resize"), Toast.LENGTH_SHORT).show()
            return
        }
        handle.visibility = View.VISIBLE
        positionHandle()
    }

    private fun deselect() {
        selView?.foreground = null
        selView = null; selId = -1
        handle.visibility = View.GONE
        ghost.visibility = View.GONE
    }

    private fun positionHandle() {
        val v = selView ?: return
        val half = HANDLE.dp(this) / 2f
        handle.translationX = v.right - half
        handle.translationY = v.bottom - half
    }

    private fun showGhost(c: Cell) {
        val r = grid.rectOf(c)
        val lp = ghost.layoutParams as FrameLayout.LayoutParams
        lp.width = r.width(); lp.height = r.height()
        ghost.layoutParams = lp
        ghost.translationX = r.left.toFloat(); ghost.translationY = r.top.toFloat()
        ghost.visibility = View.VISIBLE
    }

    private fun setupResizeHandle() {
        var rx = 0f
        var ry = 0f
        var start: Cell? = null
        var targetCell: Cell? = null
        handle.setOnTouchListener { v, e ->
            val hv = selView ?: return@setOnTouchListener false
            val info = awm.getAppWidgetInfo(selId) ?: return@setOnTouchListener false
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    rx = e.rawX; ry = e.rawY
                    start = (hv.tag as Cell).copy(); targetCell = start
                    showGhost(start!!)
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val s = start ?: return@setOnTouchListener true
                    var w = ((s.w * grid.cellW + e.rawX - rx) / grid.cellW).roundToInt().coerceIn(1, grid.cols - s.c)
                    var h = ((s.h * grid.cellH + e.rawY - ry) / grid.cellH).roundToInt().coerceIn(1, grid.rows - s.r)
                    if (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL == 0) w = s.w
                    if (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL == 0) h = s.h
                    val minW = if (info.minResizeWidth > 0) span(info.minResizeWidth, grid.cellW) else 1
                    val minH = if (info.minResizeHeight > 0) span(info.minResizeHeight, grid.cellH) else 1
                    w = maxOf(w, minOf(minW, s.w)); h = maxOf(h, minOf(minH, s.h))
                    val cand = Cell(s.c, s.r, w, h)
                    if (grid.cells(hv).none { it.overlaps(cand) }) { targetCell = cand; showGhost(cand) }
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    val t = targetCell
                    ghost.visibility = View.GONE
                    if (t != null && e.actionMasked == android.view.MotionEvent.ACTION_UP) {
                        hv.tag = t
                        GridPrefs.save(this, selId, t)
                        grid.requestLayout()
                        notifySize(hv)
                        grid.post { positionHandle() }
                    }
                }
            }
            true
        }
    }

    private fun removeWidget(id: Int) {
        host.deleteAppWidgetId(id)
        GridPrefs.remove(this, id)
        saveIds(widgetIds().filter { it != id })
        loadWidgets()
    }

    private fun widgetName(id: Int): String =
        awm.getAppWidgetInfo(id)?.loadLabel(packageManager)?.toString() ?: I18n.t("widget.fallback_name", id)

    private fun showWidgetSheet() {
        sheet = Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, I18n.t("menu.widget")))
            val ids = widgetIds()
            col.addView(Ui.muted(this,
                if (ids.isEmpty()) I18n.t("widget.none") else I18n.t("widget.count", ids.size))
                .apply { setPadding(0, 4.dp(context), 0, 16.dp(context)) })
            val rows = ArrayList<View>()
            for (id in ids) {
                val row = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = Ui.shape(Ui.containerHigh(context), 20.dp(context).toFloat())
                    setPadding(20.dp(context), 6.dp(context), 8.dp(context), 6.dp(context))
                }
                row.addView(Ui.body(this, widgetName(id)).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
                row.addView(Ui.iconButton(this, R.drawable.ic_delete, I18n.t("common.delete")) { dismiss(); confirmRemove(id) })
                col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
                rows.add(row)
            }
            col.addView(Ui.button(this, I18n.t("widget.add"), Ui.Btn.FILLED, R.drawable.ic_add) { dismiss(); pickWidget() },
                Ui.lp(-1, -2, t = 8.dp(this)))
            Ui.stagger(rows, 40L)
        }
    }

    private fun pickWidget() {
        WidgetPicker.show(this) { info ->
            if (grid.freeSlot(spanW(info), spanH(info), grid.cells()) == null && grid.freeSlot(1, 1, grid.cells()) == null) {
                Toast.makeText(this, I18n.t("widget.grid_full"), Toast.LENGTH_LONG).show()
                return@show
            }
            val id = host.allocateAppWidgetId()
            pendingId = id
            LogRecorder.d("Pick", "dipilih ${info.provider.flattenToShortString()} label=${info.loadLabel(packageManager)} id=$id " +
                "min=${info.minWidth}x${info.minHeight} minResize=${info.minResizeWidth}x${info.minResizeHeight} " +
                "resizeMode=${info.resizeMode} category=${info.widgetCategory} features=${if (Build.VERSION.SDK_INT >= 28) info.widgetFeatures else -1} " +
                "configure=${info.configure?.flattenToShortString()} initialLayout=${info.initialLayout} " +
                "span=${spanW(info)}x${spanH(info)} grid=${grid.cols}x${grid.rows} cell=${grid.cellW}x${grid.cellH}")
            try {
                val bound = awm.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, hostOptions())
                LogRecorder.d("Pick", "bindAppWidgetIdIfAllowed=$bound")
                if (bound) configureOrAdd(id)
                else startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, hostOptions())
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile), REQ_BIND)
            } catch (e: Exception) {
                LogRecorder.d("Pick", "GAGAL memasang id=$id", e)
                host.deleteAppWidgetId(id); pendingId = -1
                Toast.makeText(this, I18n.t("widget.cant_install", e.javaClass.simpleName), Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pending", pendingId)
    }

    private fun addWidgetId(id: Int) {
        LogRecorder.d("Add", "addWidgetId id=$id")
        pendingId = -1
        val ids = widgetIds()
        if (id !in ids) ids.add(id)
        saveIds(ids)
        loadWidgets()
    }

    private fun confirmRemove(id: Int) {
        Ui.confirm(this, I18n.t("widget.confirm_delete", widgetName(id)), I18n.t("common.delete")) {
            removeWidget(id)
        }
    }

    @Deprecated("pakai API lama agar sederhana")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        LogRecorder.d("Result", "requestCode=$requestCode resultCode=$resultCode extras=${data?.extras?.keySet()} pendingId=$pendingId")
        val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId) ?: pendingId
        if (id == -1) return
        when (requestCode) {
            REQ_BIND -> if (resultCode == RESULT_OK) configureOrAdd(id) else cancelPending(id)
            REQ_CONFIG -> {
                val optional = Build.VERSION.SDK_INT >= 28 && (awm.getAppWidgetInfo(id)?.widgetFeatures ?: 0) and
                    AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
                if (resultCode == RESULT_OK || optional) addWidgetId(id) else cancelPending(id)
            }
        }
    }

    private fun cancelPending(id: Int) { host.deleteAppWidgetId(id); pendingId = -1 }

    private fun configureOrAdd(id: Int) {
        val info = awm.getAppWidgetInfo(id)
        LogRecorder.d("Config", "configureOrAdd id=$id info=${info?.provider?.flattenToShortString()} configure=${info?.configure?.flattenToShortString()}")
        if (info == null) {
            cancelPending(id)
            Toast.makeText(this, I18n.t("widget.unavailable"), Toast.LENGTH_SHORT).show()
            return
        }
        if (info.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIG, null)
            } catch (e: Exception) {
                LogRecorder.d("Config", "layar konfigurasi gagal dibuka id=$id", e)
                // layar konfigurasi tidak bisa dibuka: pasang dengan pengaturan bawaan
                addWidgetId(id)
            }
        } else addWidgetId(id)
    }
}
