package com.ian.geezlauncher

import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView

/** Pilih gaya jejak: grid 2 kolom, tiap gaya punya pratinjau animasinya sendiri. */
class TrailSettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private val cards = HashMap<TrailType, Pair<MaterialCardView, ImageView>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(context), 4.dp(context), 12.dp(context), 32.dp(context))
        }
        val rows = ArrayList<LinearLayout>()
        val perRow = if (isLandscape()) 4 else 2   // landscape: lebih banyak kolom

        // Astral Express tampil solo di paling atas: portrait selebar layar, landscape selebar 2 kolom di tengah.
        val solo = TrailType.ASTEROID
        val soloRow = LinearLayout(this)
        if (perRow > 2) soloRow.addView(android.view.View(this), Ui.lp(0, 1, (perRow - 2) / 2f, l = 4.dp(this), r = 4.dp(this)))
        soloRow.addView(trailCard(solo, 160), Ui.lp(0, -1, if (perRow > 2) 2f else 1f, l = 4.dp(this), r = 4.dp(this)))
        if (perRow > 2) soloRow.addView(android.view.View(this), Ui.lp(0, 1, (perRow - 2) / 2f, l = 4.dp(this), r = 4.dp(this)))
        col.addView(soloRow, Ui.lp(-1, -2, b = 8.dp(this)))
        rows.add(soloRow)

        for (pair in TrailType.values().filter { it != solo }.chunked(perRow)) {
            val row = LinearLayout(this)
            for (t in pair) row.addView(trailCard(t), Ui.lp(0, -1, 1f, l = 4.dp(this), r = 4.dp(this)))
            repeat(perRow - pair.size) { row.addView(android.view.View(this), Ui.lp(0, 1, 1f, l = 4.dp(this), r = 4.dp(this))) }
            col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
            rows.add(row)
        }
        setContentView(Ui.screen(this, I18n.t("trail.title"), I18n.t("trail.pick"),
            ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) }))
        Ui.stagger(rows, 80L)
        refreshSelection()
    }

    private fun trailCard(t: TrailType, previewHeightDp: Int = 120): MaterialCardView {
        val card = Ui.card(this)
        val body = card.getChildAt(0) as LinearLayout
        body.setPadding(8.dp(this), 8.dp(this), 8.dp(this), 12.dp(this))
        val preview = TrailPreviewView(this).apply { interactive = false; setTrailType(t) }
        body.addView(preview, Ui.lp(-1, previewHeightDp.dp(this)))
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, t.title).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
        val check = ImageView(this).apply {
            setImageResource(R.drawable.ic_check)
            imageTintList = android.content.res.ColorStateList.valueOf(Ui.primary(context))
        }
        head.addView(check, LinearLayout.LayoutParams(22.dp(this), 22.dp(this)))
        body.addView(head, Ui.lp(-1, -2, l = 8.dp(this), t = 10.dp(this), r = 4.dp(this)))
        card.isClickable = true
        card.setOnClickListener { store.trailType = t; refreshSelection() }
        card.pressable()
        cards[t] = card to check
        return card
    }

    private fun refreshSelection() {
        val cur = store.trailType
        for ((t, v) in cards) {
            val on = t == cur
            v.first.strokeWidth = if (on) 2.dp(this) else 0
            v.first.strokeColor = Ui.primary(this)
            v.second.visibility = if (on) android.view.View.VISIBLE else android.view.View.INVISIBLE
        }
    }
}
