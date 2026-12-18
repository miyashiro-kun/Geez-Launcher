package com.ian.geezlauncher

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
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
        if (perRow > 2) soloRow.addView(View(this), Ui.lp(0, 1, (perRow - 2) / 2f, l = 4.dp(this), r = 4.dp(this)))
        soloRow.addView(trailCard(solo, 160), Ui.lp(0, -1, if (perRow > 2) 2f else 1f, l = 4.dp(this), r = 4.dp(this)))
        if (perRow > 2) soloRow.addView(View(this), Ui.lp(0, 1, (perRow - 2) / 2f, l = 4.dp(this), r = 4.dp(this)))
        col.addView(soloRow, Ui.lp(-1, -2, b = 8.dp(this)))
        rows.add(soloRow)

        for (pair in TrailType.values().filter { it != solo }.chunked(perRow)) {
            val row = LinearLayout(this)
            for (t in pair) row.addView(trailCard(t), Ui.lp(0, -1, 1f, l = 4.dp(this), r = 4.dp(this)))
            repeat(perRow - pair.size) { row.addView(View(this), Ui.lp(0, 1, 1f, l = 4.dp(this), r = 4.dp(this))) }
            col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
            rows.add(row)
        }
        setContentView(Ui.screen(this, I18n.t("trail.title"), I18n.t("trail.pick"),
            ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) }))
        Ui.stagger(rows, 80L)
        refreshSelection()
    }

    private fun trailCard(t: TrailType, previewHeightDp: Int = 120): MaterialCardView {
        val ctx = this
        val isAstral = t == TrailType.ASTEROID
        val card = Ui.card(ctx)
        val body = card.getChildAt(0) as LinearLayout
        body.setPadding(8.dp(ctx), 8.dp(ctx), 8.dp(ctx), 12.dp(ctx))

        if (isAstral) {
            card.strokeWidth = 2.dp(ctx)
            card.strokeColor = Color.parseColor("#F5C85C")
            card.setCardBackgroundColor(Color.TRANSPARENT)
            body.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#4A340C"),
                    Color.parseColor("#181410"),
                    Color.parseColor("#09090B")
                )
            ).apply {
                cornerRadius = 16.dp(ctx).toFloat()
            }
        }

        val preview = TrailPreviewView(ctx).apply { interactive = false; setTrailType(t) }
        val check = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_check)
            imageTintList = ColorStateList.valueOf(
                if (isAstral) Color.parseColor("#FFE082") else Ui.primary(context)
            )
        }

        if (isAstral) {
            val previewWrap = FrameLayout(ctx).apply {
                addView(preview, FrameLayout.LayoutParams(-1, -1))
                addView(
                    check,
                    FrameLayout.LayoutParams(24.dp(ctx), 24.dp(ctx)).apply {
                        gravity = Gravity.TOP or Gravity.END
                        val m = 6.dp(ctx)
                        setMargins(m, m, m, m)
                    }
                )
            }
            body.addView(previewWrap, Ui.lp(-1, previewHeightDp.dp(ctx)))

            val pill = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f
                    setColor(Color.parseColor("#231A0A"))
                    setStroke(1.dp(ctx), Color.parseColor("#E5B54B"))
                }
                setPadding(18.dp(ctx), 6.dp(ctx), 18.dp(ctx), 6.dp(ctx))
                addView(
                    Ui.title(ctx, t.title).apply {
                        maxLines = 1
                        gravity = Gravity.CENTER
                        setTextColor(Color.parseColor("#FFE59E"))
                    },
                    LinearLayout.LayoutParams(-2, -2)
                )
            }
            body.addView(pill, Ui.lp(-2, -2, l = 8.dp(ctx), t = 10.dp(ctx), r = 8.dp(ctx)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
        } else {
            body.addView(preview, Ui.lp(-1, previewHeightDp.dp(ctx)))
            val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
            head.addView(Ui.title(ctx, t.title).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
            head.addView(check, LinearLayout.LayoutParams(22.dp(ctx), 22.dp(ctx)))
            body.addView(head, Ui.lp(-1, -2, l = 8.dp(ctx), t = 10.dp(ctx), r = 4.dp(ctx)))
        }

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
            if (t == TrailType.ASTEROID) {
                v.first.strokeWidth = if (on) 3.dp(this) else 2.dp(this)
                v.first.strokeColor = if (on) Color.parseColor("#FFE082") else Color.parseColor("#B8892A")
            } else {
                v.first.strokeWidth = if (on) 2.dp(this) else 0
                v.first.strokeColor = Ui.primary(this)
            }
            v.second.visibility = if (on) View.VISIBLE else View.INVISIBLE
        }
    }
}
