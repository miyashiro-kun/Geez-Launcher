package com.example.gesturelauncher

import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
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
        const val REQ_PICK = 1
        const val REQ_CONFIG = 2
        const val REQ_BIND = 3
    }

    private lateinit var store: GestureStore
    private lateinit var host: AppWidgetHost
    private lateinit var awm: AppWidgetManager
    private lateinit var layer: GestureLayer
    private lateinit var widgetBox: LinearLayout
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _, _ -> applyWallpaperTheme() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)
        awm = AppWidgetManager.getInstance(this)
        host = AppWidgetHost(this, HOST_ID)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false

        widgetBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        layer = GestureLayer(this)
        layer.addView(widgetBox, FrameLayout.LayoutParams(-1, -2))
        setContentView(layer)

        ViewCompat.setOnApplyWindowInsetsListener(layer) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            widgetBox.setPadding(16.dp(this), b.top + 16.dp(this), 16.dp(this), b.bottom)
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
        widgetBox.removeAllViews()
        val ids = widgetIds()
        val valid = ArrayList<Int>()
        for (id in ids) {
            val info = awm.getAppWidgetInfo(id)
            if (info == null) { host.deleteAppWidgetId(id); continue }
            valid.add(id)
            val hv = host.createView(this, id, info)
            hv.setAppWidget(id, info)
            hv.setOnLongClickListener { confirmRemove(id); true }
            val lp = LinearLayout.LayoutParams(-1, maxOf(info.minHeight, 80.dp(this)))
            lp.bottomMargin = 12.dp(this)
            widgetBox.addView(hv, lp)
            hv.post {
                val d = resources.displayMetrics.density
                val w = (hv.width / d).toInt()
                val h = (hv.height / d).toInt()
                hv.updateAppWidgetSize(null, w, h, w, h)
            }
        }
        if (valid.size != ids.size) saveIds(valid)
    }

    private fun widgetName(id: Int): String =
        awm.getAppWidgetInfo(id)?.loadLabel(packageManager)?.toString() ?: "Widget $id"

    private fun showWidgetSheet() {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, "Widget"))
            val ids = widgetIds()
            col.addView(Ui.muted(this,
                if (ids.isEmpty()) "Belum ada widget di layar." else "${ids.size} widget di layar. Tekan-tahan widget juga bisa menghapusnya.")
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
        val id = host.allocateAppWidgetId()
        val i = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        startActivityForResult(i, REQ_PICK)
    }

    private fun addWidgetId(id: Int) {
        val ids = widgetIds()
        if (id !in ids) ids.add(id)
        saveIds(ids)
        loadWidgets()
    }

    private fun confirmRemove(id: Int) {
        Ui.confirm(this, "Hapus widget ${widgetName(id)}?", "Hapus") {
            host.deleteAppWidgetId(id)
            saveIds(widgetIds().filter { it != id })
            loadWidgets()
        }
    }

    @Deprecated("pakai API lama agar sederhana")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val id = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        when (requestCode) {
            REQ_PICK -> {
                if (resultCode != RESULT_OK || id == -1) { if (id != -1) host.deleteAppWidgetId(id); return }
                val info = awm.getAppWidgetInfo(id)
                if (info == null) {
                    val provider = data?.getParcelableExtra<ComponentName>(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER)
                    if (provider != null) {
                        val b = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
                        startActivityForResult(b, REQ_BIND)
                    }
                    return
                }
                configureOrAdd(id)
            }
            REQ_BIND -> {
                if (resultCode == RESULT_OK && id != -1) configureOrAdd(id)
                else if (id != -1) host.deleteAppWidgetId(id)
            }
            REQ_CONFIG -> {
                if (resultCode == RESULT_OK && id != -1) addWidgetId(id)
                else if (id != -1) host.deleteAppWidgetId(id)
            }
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
