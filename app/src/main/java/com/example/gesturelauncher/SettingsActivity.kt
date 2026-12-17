package com.example.gesturelauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class SettingsActivity : Activity() {

    private lateinit var store: GestureStore
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16.dp(context), 16.dp(context), 16.dp(context), 16.dp(context)) }

        col.addView(Button(this).apply {
            text = "Daftarkan aplikasi"
            setOnClickListener { startActivity(Intent(this@SettingsActivity, RegisterGestureActivity::class.java)) }
        })
        col.addView(Button(this).apply {
            text = "Jadikan launcher default"
            setOnClickListener { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
        })

        col.addView(TextView(this).apply {
            text = "Toleransi pengenalan gestur (kanan = lebih longgar)"
            setPadding(0, 16.dp(context), 0, 0)
        })
        col.addView(SeekBar(this).apply {
            max = 100
            progress = store.sensitivity
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) store.sensitivity = p }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        col.addView(TextView(this).apply {
            text = "Gestur terdaftar"
            textSize = 18f
            setPadding(0, 24.dp(context), 0, 8.dp(context))
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        val items = store.all()
        if (items.isEmpty()) {
            list.addView(TextView(this).apply { text = "Belum ada gestur terdaftar." })
            return
        }
        for (e in items) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6.dp(context), 0, 6.dp(context))
            }
            val img = ImageView(this)
            val f = store.imageFile(e.id)
            if (f.exists()) img.setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            row.addView(img, LinearLayout.LayoutParams(72.dp(this), 72.dp(this)))
            row.addView(TextView(this).apply {
                text = e.label; textSize = 16f
                setPadding(16.dp(context), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(Button(this).apply {
                text = "Hapus"
                setOnClickListener {
                    AlertDialog.Builder(this@SettingsActivity)
                        .setMessage("Hapus gestur untuk ${e.label}?")
                        .setPositiveButton("Hapus") { _, _ -> store.remove(e.id); refresh() }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            })
            list.addView(row)
        }
    }
}
