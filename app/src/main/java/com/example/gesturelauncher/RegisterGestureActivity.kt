package com.example.gesturelauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class RegisterGestureActivity : Activity() {

    private lateinit var store: GestureStore
    private lateinit var canvas: GestureCanvasView
    private lateinit var saveBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16.dp(context), 16.dp(context), 16.dp(context), 16.dp(context)) }
        root.addView(TextView(this).apply {
            text = "Gambar gestur dengan satu goresan (misal huruf L), lalu tekan Simpan dan pilih aplikasinya."
            textSize = 15f
        })

        canvas = GestureCanvasView(this)
        root.addView(canvas, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 12.dp(this@RegisterGestureActivity); bottomMargin = 12.dp(this@RegisterGestureActivity) })

        val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val clear = Button(this).apply { text = "Hapus gambar"; setOnClickListener { canvas.clear(); saveBtn.isEnabled = false } }
        saveBtn = Button(this).apply { text = "Simpan & pilih aplikasi"; isEnabled = false; setOnClickListener { chooseApp() } }
        row.addView(clear); row.addView(saveBtn)
        root.addView(row)
        setContentView(root)

        canvas.onStroke = { stroke ->
            saveBtn.isEnabled = GestureRecognizer.pathLength(stroke) > 120f
            if (!saveBtn.isEnabled) Toast.makeText(this, "Goresan terlalu pendek", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseApp() {
        val stroke = ArrayList(canvas.points())
        // cegah gestur kembar
        val norm = GestureRecognizer.normalize(stroke)
        for (e in store.all()) {
            if (GestureRecognizer.distanceTolerant(norm, e.points) < 0.12f) {
                Toast.makeText(this, "Terlalu mirip dengan gestur untuk ${e.label}. Gambar yang berbeda.", Toast.LENGTH_LONG).show()
                return
            }
        }
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        AlertDialog.Builder(this)
            .setTitle("Pilih aplikasi")
            .setItems(apps.map { it.second }.toTypedArray()) { _, i ->
                store.add(stroke, apps[i].first, apps[i].second)
                Toast.makeText(this, "Tersimpan: ${apps[i].second}", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
