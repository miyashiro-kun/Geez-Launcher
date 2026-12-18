package com.ian.geezlauncher

import android.content.Intent
import android.widget.Toast
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.graphics.Color
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.R as MR
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.slider.Slider

class SettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private lateinit var gestureCard: MaterialCardView
    private lateinit var trailCard: MaterialCardView
    private lateinit var flash: EdgeFlashView

    private val MaterialCardView.body: LinearLayout get() = getChildAt(0) as LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogRecorder.init(this)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(context), 4.dp(context), 16.dp(context), 32.dp(context))
        }
        val cards = ArrayList<View>()
        fun addCard(v: View) { col.addView(v, Ui.lp(-1, -2, b = 12.dp(this))); cards.add(v) }

        trailCard = Ui.card(this)
        addCard(trailCard)
        gestureCard = Ui.card(this)
        addCard(gestureCard)
        addCard(sensitivityCard())
        addCard(gapCard())
        addCard(gridCard())
        addCard(scrimCard())
        addCard(edgeCard())
        addCard(dimCard())
        addCard(logCard())
        addCard(systemCard())

        flash = EdgeFlashView(this)
        setContentView(android.widget.FrameLayout(this).apply {
            addView(Ui.screen(this@SettingsActivity, "Pengaturan", "Jejak, gestur, dan perilaku launcher",
                ScrollView(this@SettingsActivity).apply { isVerticalScrollBarEnabled = false; addView(col) }),
                android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(flash, android.widget.FrameLayout.LayoutParams(-1, -1))
        })
        Ui.stagger(cards, 90L)
    }

    override fun onResume() {
        super.onResume()
        refreshGestures()
        refreshTrail()
    }

    // ───────── jejak gestur (menu) ─────────

    private fun refreshTrail() {
        val b = trailCard.body
        b.removeAllViews()
        b.addView(linkRow(R.drawable.ic_brush, "Jejak gestur",
            "${store.trailType.title} · efek saat kamu menggambar di layar utama") {
            startActivity(Intent(this, TrailSettingsActivity::class.java))
        })
    }

    // ───────── gestur terdaftar ─────────

    private fun refreshGestures() {
        val b = gestureCard.body
        b.removeAllViews()
        val items = store.all()

        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, "Gestur terdaftar"), Ui.lp(0, -2, 1f))
        head.addView(Ui.badge(this, "${items.size}"))
        b.addView(head, Ui.lp(-1, -2, b = 8.dp(this)))

        if (items.isEmpty()) {
            b.addView(Ui.muted(this, "Belum ada gestur. Daftarkan satu untuk membuka aplikasi dengan coretan, boleh beberapa goresan.")
                .apply { setPadding(0, 4.dp(context), 0, 14.dp(context)) })
        }

        val ink = Ui.onSurface(this)
        for (e in items) {
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6.dp(context), 0, 6.dp(context))
            }
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = Ui.shape(Ui.containerHighest(context), 18.dp(context).toFloat())
                setImageBitmap(store.render(e, 160, ink))
            }
            row.addView(img, LinearLayout.LayoutParams(60.dp(this), 60.dp(this)))
            val tcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            tcol.addView(Ui.body(this, e.label).apply { maxLines = 1 })
            tcol.addView(Ui.muted(this, "${e.strokes.size} goresan"))
            row.addView(tcol, Ui.lp(0, -2, 1f, l = 16.dp(this), r = 8.dp(this)))
            row.addView(Ui.iconButton(this, R.drawable.ic_delete, "Hapus gestur ${e.label}") {
                Ui.confirm(this, "Hapus gestur untuk ${e.label}?", "Hapus") { store.remove(e.id); refreshGestures() }
            })
            b.addView(row)
        }

        b.addView(Ui.button(this, "Daftarkan gestur", Ui.Btn.FILLED, R.drawable.ic_add) {
            startActivity(Intent(this, RegisterGestureActivity::class.java))
        }, Ui.lp(-1, -2, t = 12.dp(this)))
    }

    // ───────── slider ─────────

    private fun levelText(p: Int) = when {
        p < 34 -> "Ketat"
        p < 67 -> "Seimbang"
        else -> "Longgar"
    }

    private fun slider(from: Float, to: Float, step: Float, value: Float, onChange: (Float) -> Unit): Slider =
        Slider(this).apply {
            valueFrom = from; valueTo = to; stepSize = step
            // Material Slider melempar IllegalStateException bila nilai awal tidak
            // tepat kelipatan stepSize (mis. hue 348,36 dengan step 1). Selaraskan dulu.
            val snapped = from + Math.round((value - from) / step) * step
            this.value = snapped.coerceIn(from, to)
            addOnChangeListener { _, v, fromUser -> if (fromUser) onChange(v) }
        }

    private fun sensitivityCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, "Ketepatan gestur"), Ui.lp(0, -2, 1f))
        val level = Ui.badge(this, levelText(store.sensitivity))
        head.addView(level)
        b.addView(head)
        b.addView(Ui.muted(this, "Makin longgar, coretan yang kurang rapi tetap dikenali (risiko salah buka naik).")
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        b.addView(slider(0f, 100f, 1f, store.sensitivity.toFloat()) { v ->
            val p = v.toInt()
            store.sensitivity = p
            level.text = levelText(p)
        })
        return c
    }

    private fun gapText(ms: Int) = String.format(java.util.Locale.US, "%.1f dtk", ms / 1000f)

    private fun gapCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, "Jeda antar goresan"), Ui.lp(0, -2, 1f))
        val value = Ui.badge(this, gapText(store.strokeGapMs))
        head.addView(value)
        b.addView(head)
        b.addView(Ui.muted(this, "Waktu menunggu goresan berikutnya sebelum gestur dibaca. Perpanjang jika gestur banyak goresan sering terpotong.")
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        b.addView(slider(300f, 1500f, 50f, store.strokeGapMs.toFloat()) { v ->
            store.strokeGapMs = v.toInt()
            value.text = gapText(v.toInt())
        })
        return c
    }

    // ───────── grid widget ─────────

    private fun gridCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, "Tata letak widget"), Ui.lp(0, -2, 1f))
        fun size() = "${GridPrefs.cols(this)} × ${GridPrefs.rows(this)}"
        val badge = Ui.badge(this, size())
        head.addView(badge)
        b.addView(head)
        for ((key, label, range, value) in listOf(
            Axis("cols", "Kolom", GridPrefs.COLS, GridPrefs.cols(this)),
            Axis("rows", "Baris", GridPrefs.ROWS, GridPrefs.rows(this)))) {
            b.addView(Ui.muted(this, label), Ui.lp(-1, -2, t = 8.dp(this)))
            b.addView(slider(range.first.toFloat(), range.last.toFloat(), 1f, value.toFloat()) { v ->
                GridPrefs.prefs(this).edit().putInt(key, v.toInt()).apply()
                badge.text = size()
            })
        }
        b.addView(Ui.muted(this, "Latar semi-transparan di belakang widget (0 = mati)"), Ui.lp(-1, -2, t = 8.dp(this)))
        b.addView(slider(0f, 80f, 5f, GridPrefs.bg(this).toFloat()) { v ->
            GridPrefs.prefs(this).edit().putInt("bg", v.toInt()).apply()
        })
        return c
    }

    // ───────── gradasi bilah sistem ─────────

    private fun switchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(Ui.body(context, title), Ui.lp(0, -2, 1f))
            addView(com.google.android.material.materialswitch.MaterialSwitch(context).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, v -> onChange(v) }
            })
        }

    private fun scrimCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, "Gradasi bilah sistem"))
        b.addView(Ui.muted(this, "Tambahkan bayangan gelap di bawah ikon status bar / navigasi supaya tetap terlihat di wallpaper cerah.")
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        b.addView(switchRow("Status bar (atas)", ScrimPrefs.top(this)) { ScrimPrefs.setTop(this, it) })
        b.addView(switchRow("Navigasi (bawah)", ScrimPrefs.bottom(this)) { ScrimPrefs.setBottom(this, it) })

        val sizeHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sizeHead.addView(Ui.muted(this, "Ukuran"), Ui.lp(0, -2, 1f))
        val sizeBadge = Ui.badge(this, "${ScrimPrefs.size(this)} dp")
        sizeHead.addView(sizeBadge)
        b.addView(sizeHead, Ui.lp(-1, -2, t = 10.dp(this)))
        b.addView(slider(20f, 200f, 5f, ScrimPrefs.size(this).toFloat()) { v ->
            ScrimPrefs.setSize(this, v.toInt()); sizeBadge.text = "${v.toInt()} dp"
        })

        val strHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        strHead.addView(Ui.muted(this, "Kekuatan"), Ui.lp(0, -2, 1f))
        val strBadge = Ui.badge(this, "${ScrimPrefs.strength(this)}%")
        strHead.addView(strBadge)
        b.addView(strHead, Ui.lp(-1, -2, t = 4.dp(this)))
        b.addView(slider(10f, 100f, 5f, ScrimPrefs.strength(this).toFloat()) { v ->
            ScrimPrefs.setStrength(this, v.toInt()); strBadge.text = "${v.toInt()}%"
        })
        return c
    }

    private fun labeledSlider(b: LinearLayout, label: String, badgeText: String, topMargin: Int,
                              from: Float, to: Float, step: Float, value: Float,
                              fmt: (Int) -> String, onChange: (Int) -> Unit) {
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.muted(this, label), Ui.lp(0, -2, 1f))
        val badge = Ui.badge(this, badgeText)
        head.addView(badge)
        b.addView(head, Ui.lp(-1, -2, t = topMargin))
        b.addView(slider(from, to, step, value) { v -> onChange(v.toInt()); badge.text = fmt(v.toInt()) })
    }

    private fun dimCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, "Redupkan layar saat gestur"))
        b.addView(Ui.muted(this, "Layar memudar gelap perlahan begitu kamu mulai menggambar, lalu terang lagi setelah gestur selesai.")
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        b.addView(switchRow("Aktifkan", ScrimPrefs.dim(this)) { ScrimPrefs.setDim(this, it) })
        labeledSlider(b, "Kekuatan", "${ScrimPrefs.dimStrength(this)}%", 10.dp(this), 10f, 90f, 5f,
            ScrimPrefs.dimStrength(this).toFloat(), { "$it%" }) { ScrimPrefs.setDimStrength(this, it) }
        labeledSlider(b, "Durasi fade", "${ScrimPrefs.dimMs(this)} ms", 4.dp(this), 100f, 600f, 50f,
            ScrimPrefs.dimMs(this).toFloat(), { "$it ms" }) { ScrimPrefs.setDimMs(this, it) }
        return c
    }

    // ───────── warna edge light ─────────

    private fun edgeCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, "Edge light"))
        b.addView(Ui.muted(this, "Cahaya di sisi layar sebagai pengganti notifikasi. Pilih warna untuk tiap kejadian.")
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        colorPicker(b, "Gestur tidak dikenali", 10.dp(this), EdgeLightPrefs.errorColor(this), { EdgeLightPrefs.setErrorColor(this, it) })
        colorPicker(b, "Gestur berhasil ditambahkan", 14.dp(this), EdgeLightPrefs.addColor(this), { EdgeLightPrefs.setAddColor(this, it) })
        return c
    }

    private val swatches = intArrayOf(
        0xFFFF1744.toInt(), 0xFFFF9100.toInt(), 0xFFFFC400.toInt(), 0xFF00E676.toInt(), 0xFF1DE9B6.toInt(),
        0xFF00E5FF.toInt(), 0xFF2979FF.toInt(), 0xFFD500F9.toInt(), 0xFFFF4081.toInt(), 0xFFFFFFFF.toInt())

    private fun colorPicker(b: LinearLayout, label: String, topMargin: Int, initial: Int, save: (Int) -> Unit) {
        var current = initial
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.body(this, label), Ui.lp(0, -2, 1f))
        head.addView(Ui.button(this, "Coba", Ui.Btn.TONAL) { flash.flash(current) })
        b.addView(head, Ui.lp(-1, -2, t = topMargin))

        val dots = ArrayList<View>()
        fun refresh() {
            swatches.forEachIndexed { i, col ->
                val on = col == current
                dots[i].background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(col)
                    setStroke(if (on) 3.dp(this@SettingsActivity) else 1.dp(this@SettingsActivity),
                        if (on) Ui.primary(this@SettingsActivity) else 0x55888888)
                }
            }
        }
        val row = LinearLayout(this).apply { setPadding(0, 8.dp(context), 0, 4.dp(context)) }
        swatches.forEach { col ->
            val v = View(this).apply {
                setOnClickListener { current = col; save(col); refresh(); flash.flash(col) }
                pressable()
            }
            dots.add(v)
            row.addView(v, Ui.lp(36.dp(this), 36.dp(this), r = 10.dp(this)))
        }
        b.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; addView(row)
        })
        refresh()

        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)
        b.addView(Ui.muted(this, "Warna kustom (geser untuk memilih corak)"), Ui.lp(-1, -2, t = 4.dp(this)))
        b.addView(slider(0f, 360f, 1f, hsv[0]) { h ->
            current = Color.HSVToColor(floatArrayOf(h, 1f, 1f)); save(current); refresh()
        })
    }

    // ───────── rekam log ─────────

    private fun logCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, "Rekam log"))
        b.addView(Ui.muted(this, "Untuk menelusuri masalah (mis. widget tidak muncul). Nyalakan, ulangi langkah yang bermasalah, lalu bagikan log-nya.")
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        val status = Ui.muted(this, "")
        fun refresh() { status.text = "Log tersimpan: ${LogRecorder.size(this) / 1024} KB" }
        b.addView(switchRow("Rekam log", LogRecorder.enabled()) { LogRecorder.setEnabled(this, it); refresh() })
        b.addView(status, Ui.lp(-1, -2, t = 4.dp(this)))
        refresh()
        val row = LinearLayout(this)
        row.addView(Ui.button(this, "Bagikan", Ui.Btn.FILLED) {
            Toast.makeText(this, "Menyiapkan log…", Toast.LENGTH_SHORT).show()
            Thread {
                val text = LogRecorder.export(this)
                runOnUiThread {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Geez Launcher log")
                        .putExtra(Intent.EXTRA_TEXT, text.takeLast(200_000)), "Bagikan log"))
                }
            }.start()
        }, Ui.lp(0, -2, 1f, r = 6.dp(this)))
        row.addView(Ui.button(this, "Salin", Ui.Btn.TONAL) {
            Thread {
                val text = LogRecorder.export(this)
                runOnUiThread {
                    val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Geez log", text.takeLast(200_000)))
                    Toast.makeText(this, "Log disalin", Toast.LENGTH_SHORT).show()
                }
            }.start()
        }, Ui.lp(0, -2, 1f, l = 3.dp(this), r = 3.dp(this)))
        row.addView(Ui.button(this, "Hapus", Ui.Btn.TONAL) {
            LogRecorder.clear(this); refresh()
        }, Ui.lp(0, -2, 1f, l = 6.dp(this)))
        b.addView(row, Ui.lp(-1, -2, t = 12.dp(this)))
        return c
    }

    private data class Axis(val key: String, val label: String, val range: IntRange, val value: Int)

    // ───────── sistem ─────────

    private fun linkRow(icon: Int, title: String, sub: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rippleBg(context, 0x00000000, 16)
            setPadding(0, 12.dp(context), 0, 12.dp(context))
            addView(ImageView(context).apply {
                setImageResource(icon)
                imageTintList = android.content.res.ColorStateList.valueOf(Ui.onSecondaryContainer(context))
                background = Ui.shape(Ui.secondaryContainer(context), 100.dp(context).toFloat())
                setPadding(10.dp(context), 10.dp(context), 10.dp(context), 10.dp(context))
            }, Ui.lp(44.dp(context), 44.dp(context), r = 16.dp(context)))
            val t = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(Ui.body(context, title))
                addView(Ui.muted(context, sub))
            }
            addView(t, Ui.lp(0, -2, 1f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = android.content.res.ColorStateList.valueOf(Ui.onSurfaceVariant(context))
            })
            setOnClickListener { onClick() }
        }

    private fun systemCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, "Sistem"), Ui.lp(-1, -2, b = 4.dp(this)))
        b.addView(linkRow(R.drawable.ic_apps, "Lihat semua aplikasi", "Cari dan buka aplikasi terpasang") {
            startActivity(Intent(this, AppsActivity::class.java))
        })
        b.addView(linkRow(R.drawable.ic_home, "Jadikan launcher default", "Buka pengaturan aplikasi layar utama") {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        })
        return c
    }
}
