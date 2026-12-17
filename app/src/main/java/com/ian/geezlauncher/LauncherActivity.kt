package com.ian.geezlauncher

import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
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
        const val REQ_CONFIG = 2
        const val REQ_BIND = 3
    }

    private lateinit var store: GestureStore
    private lateinit var host: AppWidgetHost
    private lateinit var awm: AppWidgetManager
    private lateinit var layer: GestureLayer
    private lateinit var grid: WidgetGrid
    private lateinit var trash: LinearLayout
    private var pendingId = -1
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _, _ -> applyWallpaperTheme() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        awm = AppWidgetManager.getInstance(this)
        host = GridHost(this, HOST_ID)
        pendingId = savedInstanceState?.getInt("pending", -1) ?: -1

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        grid = WidgetGrid(this)
        trash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(android.widget.ImageView(context).apply {
                setImageResource(R.drawable.ic_delete)
                imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            }, LinearLayout.LayoutParams(32.dp(context), 32.dp(context)))
            addView(android.widget.TextView(context).apply {
                text = "Hapus"; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            })
        }
        layer = GestureLayer(this)
        layer.addView(grid, FrameLayout.LayoutParams(-1, -1))
        layer.addView(trash, FrameLayout.LayoutParams(-1, 112.dp(this), Gravity.BOTTOM))
        setContentView(layer)

        ViewCompat.setOnApplyWindowInsetsListener(layer) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            grid.setPadding(12.dp(this), b.top + 8.dp(this), 12.dp(this), b.bottom + 8.dp(this))
            trash.setPadding(0, 0, 0, b.bottom)
            insets
        }

        layer.onLongPress = { showMenu() }
        layer.onGesture = { strokes ->
            val hit = GestureRecognizer.match(strokes, store.all(), store.tolerance)
            if (hit == null) {
                Toast.makeText(this, "Gestur tidak dikenali", Toast.LENGTH_SHORT).show()
            } else {
                val i = packageManager.getLaunchIntentForPackage(hit.pkg)
                if (i == null) Toast.makeText(this, "${hit.label} tidak ditemukan", Toast.LENGTH_SHORT).show()
                else startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        try { host.startListening() } catch (_: Exception) {}
        WallpaperManager.getInstance(this).addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        loadWidgets()
        layer.strokeGapMs = store.strokeGapMs.toLong()
        if (layer.tag != store.trailType) {
            layer.tag = store.trailType
            layer.trail = store.trailType.create(resources.displayMetrics.density)
        }
        applyWallpaperTheme()
    }

    override fun onStop() {
        super.onStop()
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
        c.isAppearanceLightStatusBars = light
        c.isAppearanceLightNavigationBars = light
        layer.inkColor = if (light) 0xFF1B1B1F.toInt() else Color.WHITE
    }

    // ---------- menu tekan-tahan (bottom sheet) ----------

    private fun showMenu() {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, "Menu"), Ui.lp(-1, -2, b = 20.dp(this)))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val tiles = listOf<View>(
                Ui.tile(this, R.drawable.ic_wallpaper, "Wallpaper") { dismiss(); openWallpaper() },
                Ui.tile(this, R.drawable.ic_widgets, "Widget") { dismiss(); showWidgetSheet() },
                Ui.tile(this, R.drawable.ic_settings, "Pengaturan") { dismiss(); startActivity(Intent(this, SettingsActivity::class.java)) }
            )
            for (t in tiles) row.addView(t, Ui.lp(0, -2, 1f))
            col.addView(row)
            Ui.popIn(tiles)
        }
    }

    private fun openWallpaper() {
        try {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"))
        } catch (_: Exception) {
            Toast.makeText(this, "Pemilih wallpaper tidak tersedia", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- widget ----------

    private fun widgetIds(): MutableList<Int> =
        getSharedPreferences("widgets", MODE_PRIVATE).getString("ids", "")!!
            .split(",").filter { it.isNotBlank() }.map { it.toInt() }.toMutableList()

    private fun saveIds(ids: List<Int>) =
        getSharedPreferences("widgets", MODE_PRIVATE).edit().putString("ids", ids.joinToString(",")).apply()

    private fun loadWidgets() {
        grid.cols = GridPrefs.cols(this)
        grid.rows = GridPrefs.rows(this)
        grid.removeAllViews()
        grid.post { placeWidgets() }
    }

    private fun placeWidgets() {
        if (grid.width == 0) { grid.post { placeWidgets() }; return }
        grid.removeAllViews()
        val ids = widgetIds()
        val valid = ArrayList<Int>()
        // yang sudah punya posisi ditempatkan lebih dulu
        for (id in ids.sortedBy { if (GridPrefs.cell(this, it) == null) 1 else 0 }) {
            val info = awm.getAppWidgetInfo(id)
            if (info == null) { host.deleteAppWidgetId(id); GridPrefs.remove(this, id); continue }
            valid.add(id)
            val saved = GridPrefs.cell(this, id)
            val w = (saved?.w ?: span(info.minWidth, grid.cellW)).coerceIn(1, grid.cols)
            val h = (saved?.h ?: span(info.minHeight, grid.cellH)).coerceIn(1, grid.rows)
            val used = grid.cells()
            val wanted = saved?.let { Cell(it.c.coerceIn(0, grid.cols - w), it.r.coerceIn(0, grid.rows - h), w, h) }
            val cell = wanted?.takeIf { x -> used.none { it.overlaps(x) } }
                ?: grid.freeSlot(w, h, used) ?: grid.freeSlot(1, 1, used)
            if (cell == null) {
                Toast.makeText(this, "Grid penuh, sebagian widget disembunyikan", Toast.LENGTH_SHORT).show()
                continue
            }
            if (saved == null) GridPrefs.save(this, id, cell)
            val hv = host.createView(this, id, info) as WidgetHostView
            hv.setAppWidget(id, info)
            hv.tag = cell
            bindDrag(hv, id)
            grid.addView(hv)
            hv.post {
                val d = resources.displayMetrics.density
                val wd = (hv.width / d).toInt()
                val hd = (hv.height / d).toInt()
                hv.updateAppWidgetSize(null, wd, hd, wd, hd)
            }
        }
        if (valid.size != ids.size) saveIds(ids.filter { it in valid })
    }

    private fun span(minPx: Int, cellPx: Int) = (minPx + cellPx - 1) / maxOf(cellPx, 1)

    private fun overTrash(rawY: Float): Boolean {
        val p = IntArray(2)
        trash.getLocationOnScreen(p)
        return rawY >= p[1]
    }

    private fun trashColor(active: Boolean) {
        trash.setBackgroundColor(if (active) 0xEEB3261E.toInt() else 0xAA000000.toInt())
    }

    private fun bindDrag(hv: WidgetHostView, id: Int) {
        hv.onDragStart = {
            hv.bringToFront()
            hv.animate().scaleX(1.04f).scaleY(1.04f).alpha(0.9f).setDuration(120).start()
            trashColor(false)
            trash.visibility = View.VISIBLE
        }
        hv.onDragMove = { _, y -> trashColor(overTrash(y)) }
        hv.onDragEnd = { _, y, dx, dy, cancelled ->
            val delete = !cancelled && overTrash(y)
            trash.visibility = View.GONE
            val target = if (cancelled || delete) null else grid.target(hv, dx, dy)
            hv.animate().cancel()
            hv.scaleX = 1f; hv.scaleY = 1f; hv.alpha = 1f
            hv.translationX = 0f; hv.translationY = 0f
            if (delete) hv.post { removeWidget(id) }
            else if (target != null) {
                hv.tag = target
                GridPrefs.save(this, id, target)
                grid.requestLayout()
            }
        }
    }

    private fun removeWidget(id: Int) {
        host.deleteAppWidgetId(id)
        GridPrefs.remove(this, id)
        saveIds(widgetIds().filter { it != id })
        loadWidgets()
    }

    private fun widgetName(id: Int): String =
        awm.getAppWidgetInfo(id)?.loadLabel(packageManager)?.toString() ?: "Widget $id"

    private fun showWidgetSheet() {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, "Widget"))
            val ids = widgetIds()
            col.addView(Ui.muted(this,
                if (ids.isEmpty()) "Belum ada widget di layar." else "${ids.size} widget di layar. Tekan-tahan lalu geser widget untuk memindahkan atau membuangnya.")
                .apply { setPadding(0, 4.dp(context), 0, 16.dp(context)) })
            val rows = ArrayList<View>()
            for (id in ids) {
                val row = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = Ui.shape(Ui.containerHigh(context), 20.dp(context).toFloat())
                    setPadding(20.dp(context), 6.dp(context), 8.dp(context), 6.dp(context))
                }
                row.addView(Ui.body(this, widgetName(id)).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
                row.addView(Ui.iconButton(this, R.drawable.ic_delete, "Hapus") { dismiss(); confirmRemove(id) })
                col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
                rows.add(row)
            }
            col.addView(Ui.button(this, "Tambah widget", Ui.Btn.FILLED, R.drawable.ic_add) { dismiss(); pickWidget() },
                Ui.lp(-1, -2, t = 8.dp(this)))
            Ui.stagger(rows, 40L)
        }
    }

    private fun pickWidget() {
        WidgetPicker.show(this) { info ->
            val w = span(info.minWidth, grid.cellW).coerceIn(1, grid.cols)
            val h = span(info.minHeight, grid.cellH).coerceIn(1, grid.rows)
            if (grid.freeSlot(w, h, grid.cells()) == null && grid.freeSlot(1, 1, grid.cells()) == null) {
                Toast.makeText(this, "Grid penuh. Hapus widget atau perbesar grid.", Toast.LENGTH_SHORT).show()
                return@show
            }
            val id = host.allocateAppWidgetId()
            pendingId = id
            if (awm.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) configureOrAdd(id)
            else startActivityForResult(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile), REQ_BIND)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("pending", pendingId)
    }

    private fun addWidgetId(id: Int) {
        val ids = widgetIds()
        if (id !in ids) ids.add(id)
        saveIds(ids)
        loadWidgets()
    }

    private fun confirmRemove(id: Int) {
        Ui.confirm(this, "Hapus widget ${widgetName(id)}?", "Hapus") {
            removeWidget(id)
        }
    }

    @Deprecated("pakai API lama agar sederhana")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId) ?: pendingId
        if (id == -1) return
        when (requestCode) {
            REQ_BIND -> if (resultCode == RESULT_OK) configureOrAdd(id) else host.deleteAppWidgetId(id)
            REQ_CONFIG -> if (resultCode == RESULT_OK) addWidgetId(id) else host.deleteAppWidgetId(id)
        }
    }

    private fun configureOrAdd(id: Int) {
        val info = awm.getAppWidgetInfo(id) ?: return
        if (info.configure != null) {
            host.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_CONFIG, null)
        } else {
            addWidgetId(id)
        }
    }
}
