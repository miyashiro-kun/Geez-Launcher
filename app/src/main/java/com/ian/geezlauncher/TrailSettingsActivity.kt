package com.ian.geezlauncher

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView

/** Pilih gaya jejak: grid 2 kolom, tiap gaya punya pratinjau animasinya sendiri. */
class TrailSettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private class Entry(val view: View, val check: ImageView?, val pill: LinearLayout?, val label: TextView?)
    private val cards = HashMap<TrailType, Entry>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(context), 4.dp(context), 12.dp(context), 32.dp(context))
        }
        val rows = ArrayList<LinearLayout>()
        val perRow = if (isLandscape()) 4 else 2   // landscape: lebih banyak kolom

        // Banner di paling atas (Astral Express + Sunbringer Flags): bisa digeser horizontal dan menempel (snap) per banner.
        val banners = listOf(TrailType.ASTEROID, TrailType.FLAG)
        val bannerRow = LinearLayout(this)
        val screenW = resources.displayMetrics.widthPixels
        val bannerW = ((screenW - 24.dp(this)) * (if (perRow > 2) 0.5f else 0.88f)).toInt()
        val strip = LinearLayout(this)
        for (t in banners) strip.addView(trailCard(t, 200), LinearLayout.LayoutParams(bannerW, -2).apply {
            leftMargin = 4.dp(this@TrailSettingsActivity); rightMargin = 4.dp(this@TrailSettingsActivity)
        })
        val hsv = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(strip)
        }
        enableSnap(hsv, bannerW + 8.dp(this))
        bannerRow.addView(hsv, Ui.lp(-1, -2))
        col.addView(bannerRow, Ui.lp(-1, -2, b = 8.dp(this)))
        rows.add(bannerRow)

        for (pair in TrailType.values().filter { it !in banners }.chunked(perRow)) {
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

    /** Setelah geseran berhenti, tempelkan ke banner terdekat. */
    private fun enableSnap(h: HorizontalScrollView, step: Int) {
        var touching = false
        val snap = Runnable {
            if (!touching && step > 0) {
                val target = Math.round(h.scrollX / step.toFloat()) * step
                if (target != h.scrollX) h.smoothScrollTo(target, 0)
            }
        }
        h.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { touching = true; h.removeCallbacks(snap) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { touching = false; h.postDelayed(snap, 140L) }
            }
            false
        }
        h.setOnScrollChangeListener { _, _, _, _, _ ->
            h.removeCallbacks(snap)
            if (!touching) h.postDelayed(snap, 140L)
        }
    }

    private fun trailCard(t: TrailType, previewHeightDp: Int = 120): View {
        val ctx = this
        if (t == TrailType.ASTEROID || t == TrailType.FLAG) return astralBanner(t, previewHeightDp)

        val card = Ui.card(ctx)
        val body = card.getChildAt(0) as LinearLayout
        body.setPadding(8.dp(ctx), 8.dp(ctx), 8.dp(ctx), 12.dp(ctx))

        val preview = TrailPreviewView(ctx).apply { interactive = false; setTrailType(t) }
        val check = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_check)
            imageTintList = ColorStateList.valueOf(Ui.primary(context))
        }
        body.addView(preview, Ui.lp(-1, previewHeightDp.dp(ctx)))
        val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(ctx, t.title).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
        head.addView(check, LinearLayout.LayoutParams(22.dp(ctx), 22.dp(ctx)))
        body.addView(head, Ui.lp(-1, -2, l = 8.dp(ctx), t = 10.dp(ctx), r = 4.dp(ctx)))

        card.isClickable = true
        card.setOnClickListener { store.trailType = t; refreshSelection() }
        card.pressable()
        cards[t] = Entry(card, check, null, null)
        return card
    }

    /** Banner (Astral Express, Sunbringer Flags): tanpa card/border, gambar penuh; pill nama di bawah gambar, menyala saat aktif. */
    private fun astralBanner(t: TrailType, heightDp: Int): View {
        val ctx = this
        val radius = 28.dp(ctx).toFloat()   // sama dengan sudut card lain
        val frame = FrameLayout(ctx).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) { outline.setRoundRect(0, 0, v.width, v.height, radius) }
            }
            clipToOutline = true
        }
        val preview = TrailPreviewView(ctx).apply { interactive = false; setTrailType(t) }
        frame.addView(preview, FrameLayout.LayoutParams(-1, -1))

        val label = Ui.title(ctx, t.title).apply { maxLines = 1; gravity = Gravity.CENTER }
        val pill = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER
            setPadding(20.dp(ctx), 7.dp(ctx), 20.dp(ctx), 7.dp(ctx))
            addView(label, LinearLayout.LayoutParams(-2, -2))
        }
        frame.addView(pill, FrameLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = 14.dp(ctx)
        })

        frame.isClickable = true
        frame.setOnClickListener { store.trailType = t; refreshSelection() }
        frame.pressable()

        val wrap = FrameLayout(ctx)
        wrap.addView(frame, FrameLayout.LayoutParams(-1, heightDp.dp(ctx)))
        cards[t] = Entry(wrap, null, pill, label)
        return wrap
    }

    private fun styleAstralPill(pill: LinearLayout, label: TextView, on: Boolean) {
        val ctx = this
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f
            if (on) {
                setColor(Color.parseColor("#FFD54F"))
            } else {
                setColor(Color.parseColor("#99000000"))
                setStroke(1.dp(ctx), Color.parseColor("#E5B54B"))
            }
        }
        label.setTextColor(if (on) Color.BLACK else Color.parseColor("#FFE59E"))
    }

    private fun refreshSelection() {
        val cur = store.trailType
        for ((t, e) in cards) {
            val on = t == cur
            if (e.pill != null && e.label != null) {
                styleAstralPill(e.pill, e.label, on)
            } else {
                val card = e.view as MaterialCardView
                card.strokeWidth = if (on) 2.dp(this) else 0
                card.strokeColor = Ui.primary(this)
                e.check?.visibility = if (on) View.VISIBLE else View.INVISIBLE
            }
        }
    }
}
