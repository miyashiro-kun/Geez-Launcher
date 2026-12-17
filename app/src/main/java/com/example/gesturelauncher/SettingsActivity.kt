package com.example.gesturelauncher

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var store: GestureStore
    private lateinit var gestureCard: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(context), 16.dp(context), 20.dp(context), 32.dp(context))
        }
        col.addView(Ui.tv(this, "Pengaturan", 30f, Ui.TEXT, true))
        col.addView(Ui.tv(this, "Atur gestur dan perilaku launcher", 14f, Ui.MUTED)
            .apply { setPadding(0, 4.dp(context), 0, 20.dp(context)) })

        gestureCard = Ui.card(this)
        col.addView(gestureCard, Ui.lp(-1, -2, b = 14.dp(this)))
        col.addView(sensitivityCard(), Ui.lp(-1, -2, b = 14.dp(this)))
        col.addView(systemCard(), Ui.lp(-1, -2))

        setContentView(Ui.page(this, ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(col)
        }))
    }

    override fun onResume() {
        super.onResume()
        refreshGestures()
    }

    private fun refreshGestures() {
        gestureCard.removeAllViews()
        val items = store.all()

        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.tv(this, "Gestur terdaftar", 18f, Ui.TEXT, true), Ui.lp(0, -2, 1f))
        head.addView(Ui.chip(this, "${items.size}", true) {})
        gestureCard.addView(head, Ui.lp(-1, -2, b = 12.dp(this)))

        if (items.isEmpty()) {
            gestureCard.addView(Ui.tv(this, "✍️", 36f).apply { gravity = Gravity.CENTER }, Ui.lp(-1, -2, t = 8.dp(this)))
            gestureCard.addView(Ui.tv(this, "Belum ada gestur.\nDaftarkan satu untuk membuka aplikasi dengan coretan.", 14f, Ui.MUTED)
                .apply { gravity = Gravity.CENTER }, Ui.lp(-1, -2, t = 6.dp(this), b = 14.dp(this)))
        }

        for (e in items) {
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6.dp(context), 0, 6.dp(context))
            }
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = Ui.shape(0xFF0F1530.toInt(), 16.dp(context).toFloat(), Ui.STROKE, 1.dp(context))
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                val f = store.imageFile(e.id)
                if (f.exists()) setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            }
            row.addView(img, LinearLayout.LayoutParams(60.dp(this), 60.dp(this)))
            row.addView(Ui.tv(this, e.label, 16f).apply { setPadding(16.dp(context), 0, 8.dp(context), 0); maxLines = 1 },
                Ui.lp(0, -2, 1f))
            row.addView(Ui.chip(this, "Hapus") {
                Ui.confirm(this, "Hapus gestur untuk ${e.label}?", "Hapus") { store.remove(e.id); refreshGestures() }
            })
            gestureCard.addView(row)
        }

        gestureCard.addView(Ui.pill(this, "＋  Daftarkan aplikasi", true) {
            startActivity(Intent(this, RegisterGestureActivity::class.java))
        }, Ui.lp(-1, -2, t = 12.dp(this)))
    }

    private fun levelText(p: Int) = when {
        p < 34 -> "Ketat"
        p < 67 -> "Seimbang"
        else -> "Longgar"
    }

    private fun sensitivityCard(): LinearLayout {
        val c = Ui.card(this)
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.tv(this, "Ketepatan gestur", 18f, Ui.TEXT, true), Ui.lp(0, -2, 1f))
        val level = Ui.chip(this, levelText(store.sensitivity), true) {}
        head.addView(level)
        c.addView(head)
        c.addView(Ui.tv(this, "Makin longgar, coretan yang kurang rapi tetap dikenali (risiko salah buka naik).", 13f, Ui.MUTED)
            .apply { setPadding(0, 6.dp(context), 0, 8.dp(context)) })
        c.addView(SeekBar(this).apply {
            max = 100
            progress = store.sensitivity
            progressTintList = ColorStateList.valueOf(Ui.ACCENT)
            thumbTintList = ColorStateList.valueOf(Ui.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(0x40FFFFFF)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) { store.sensitivity = p; level.text = levelText(p) }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        return c
    }

    private fun linkRow(emoji: String, title: String, sub: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 10.dp(context), 0, 10.dp(context))
            addView(Ui.tv(context, emoji, 22f), Ui.lp(36.dp(context), -2))
            val t = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(Ui.tv(context, title, 16f))
                addView(Ui.tv(context, sub, 12f, Ui.MUTED))
            }
            addView(t, Ui.lp(0, -2, 1f))
            addView(Ui.tv(context, "›", 24f, Ui.MUTED))
            setOnClickListener { onClick() }
            pressable()
        }

    private fun systemCard(): LinearLayout {
        val c = Ui.card(this)
        c.addView(Ui.tv(this, "Sistem", 18f, Ui.TEXT, true), Ui.lp(-1, -2, b = 4.dp(this)))
        c.addView(linkRow("📱", "Lihat semua aplikasi", "Cari dan buka aplikasi terpasang") {
            startActivity(Intent(this, AppsActivity::class.java))
        })
        c.addView(linkRow("🏠", "Jadikan launcher default", "Buka pengaturan aplikasi layar utama") {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        })
        return c
    }
}
