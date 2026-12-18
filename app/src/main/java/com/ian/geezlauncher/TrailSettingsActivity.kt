package com.ian.geezlauncher

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView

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

        // Carousel Material 3: kartu aktif lebih lebar, kartu berikutnya mengintip di sisi kanan.
        val banners = listOf(TrailType.ASTEROID, TrailType.FLAG)
        val screenW = resources.displayMetrics.widthPixels
        val carousel = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@TrailSettingsActivity, RecyclerView.HORIZONTAL, false)
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(8.dp(this@TrailSettingsActivity), 0, 28.dp(this@TrailSettingsActivity), 0)
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemCount() = banners.size

                override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val position = viewType
                    val item = astralBanner(banners[position], 200)
                    item.layoutParams = RecyclerView.LayoutParams(
                        (screenW * if (position == 0) 0.66f else 0.56f).toInt(),
                        200.dp(this@TrailSettingsActivity)
                    ).apply {
                        marginStart = 4.dp(this@TrailSettingsActivity)
                        marginEnd = 8.dp(this@TrailSettingsActivity)
                    }
                    return object : RecyclerView.ViewHolder(item) {}
                }

                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
                override fun getItemViewType(position: Int) = position
            }
        }
        PagerSnapHelper().attachToRecyclerView(carousel)
        col.addView(carousel, Ui.lp(-1, 208.dp(this), b = 8.dp(this)))
        rows.add(LinearLayout(this))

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
