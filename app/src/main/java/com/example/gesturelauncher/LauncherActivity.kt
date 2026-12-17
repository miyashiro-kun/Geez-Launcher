package com.example.gesturelauncher

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class LauncherActivity : Activity() {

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
        layer.addView(widgetBox, android.widget.FrameLayout.LayoutParams(-1, -2))
        setContentView(layer)

        ViewCompat.setOnApplyWindowInsetsListener(layer) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            widgetBox.setPadding(16.dp(this), b.top + 16.dp(this), 16.dp(this), b.bottom)
            insets
        }

        layer.onLongPress = { showMenu() }
        layer.onGesture = { stroke ->
            val hit = GestureRecognizer.match(stroke, store.all(), store.tolerance)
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
        c.isAppearanceLightStatusBars = light       // wallpaper terang -> ikon gelap
        c.isAppearanceLightNavigationBars = light
        layer.inkColor = if (light) 0xFF1B1B1F.toInt() else Color.WHITE
    }

    // ---------- menu tekan-tahan ----------

    private fun showMenu() {
        AlertDialog.Builder(this)
            .setItems(arrayOf("Wallpaper", "Widget", "Hapus widget", "Pengaturan launcher")) { _, i ->
                when (i) {
                    0 -> try {
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Wallpaper"))
                    } catch (_: Exception) {
                        Toast.makeText(this, "Pemilih wallpaper tidak tersedia", Toast.LENGTH_SHORT).show()
                    }
                    1 -> pickWidget()
                    2 -> removeWidgetDialog()
                    3 -> startActivity(Intent(this, SettingsActivity::class.java))
                }
            }
            .show()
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
        AlertDialog.Builder(this)
            .setMessage("Hapus widget ini?")
            .setPositiveButton("Hapus") { _, _ ->
                host.deleteAppWidgetId(id)
                saveIds(widgetIds().filter { it != id })
                loadWidgets()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun removeWidgetDialog() {
        val ids = widgetIds()
        if (ids.isEmpty()) { Toast.makeText(this, "Tidak ada widget", Toast.LENGTH_SHORT).show(); return }
        val names = ids.map { awm.getAppWidgetInfo(it)?.loadLabel(packageManager)?.toString() ?: "Widget $it" }
        AlertDialog.Builder(this)
            .setTitle("Hapus widget")
            .setItems(names.toTypedArray()) { _, i -> confirmRemove(ids[i]) }
            .show()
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
                    // belum ter-bind: minta izin bind
                    val provider = data?.getParcelableExtra<android.content.ComponentName>(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER)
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
