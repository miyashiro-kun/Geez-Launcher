package com.ian.geezlauncher

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.carousel.CarouselLayoutManager
import com.google.android.material.carousel.CarouselSnapHelper
import com.google.android.material.carousel.MaskableFrameLayout
import com.google.android.material.shape.ShapeAppearanceModel

/** Pilih gaya jejak: grid 2 kolom, tiap gaya punya pratinjau animasinya sendiri. */
class TrailSettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private class Entry(val view: View, val check: ImageView?)
    private val cards = HashMap<TrailType, Entry>()
    private var carousel: RecyclerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(context), 4.dp(context), 12.dp(context), 32.dp(context))
        }
        val rows = ArrayList<LinearLayout>()
        val perRow = if (isLandscape()) 4 else 2   // landscape: lebih banyak kolom

        // Banner di paling atas (Astral Express + Sunbringer Flags): carousel Material Design 3 (multi-browse).
        // Satu banner besar, banner lain mengintip di tepi dan mengecil mengikuti geseran, lalu menempel (snap).
        val banners = listOf(TrailType.ASTEROID, TrailType.FLAG)
        val bannerRow = LinearLayout(this)
        val screenW = resources.displayMetrics.widthPixels
        val bannerW = ((screenW - 24.dp(this)) * (if (perRow > 2) 0.45f else 0.8f)).toInt()
        val rv = RecyclerView(this).apply {
            layoutManager = CarouselLayoutManager()   // default: MultiBrowseCarouselStrategy
            CarouselSnapHelper().attachToRecyclerView(this)
            overScrollMode = View.OVER_SCROLL_NEVER
            isHorizontalScrollBarEnabled = false
            adapter = BannerAdapter(banners, bannerW)
        }
        carousel = rv
        bannerRow.addView(rv, Ui.lp(-1, 200.dp(this)))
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

    private fun trailCard(t: TrailType, previewHeightDp: Int = 120): View {
        val ctx = this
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
        cards[t] = Entry(card, check)
        return card
    }

    /** Adapter carousel banner (Astral Express, Sunbringer Flags): gambar penuh, pill nama di bawah, menyala saat aktif. */
    private inner class BannerAdapter(private val items: List<TrailType>, private val itemW: Int) :
        RecyclerView.Adapter<BannerAdapter.VH>() {

        inner class VH(val frame: MaskableFrameLayout, val preview: TrailPreviewView,
                       val pill: LinearLayout, val label: TextView) : RecyclerView.ViewHolder(frame) {
            var type: TrailType? = null
        }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = this@TrailSettingsActivity
            val frame = MaskableFrameLayout(ctx).apply {
                // sudut sama dengan card lain; MaskableFrameLayout memotong isi sesuai ukuran item carousel
                shapeAppearanceModel = ShapeAppearanceModel().withCornerSize(28.dp(ctx).toFloat())
                layoutParams = RecyclerView.LayoutParams(itemW, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    leftMargin = 4.dp(ctx); rightMargin = 4.dp(ctx)
                }
            }
            val preview = TrailPreviewView(ctx).apply { interactive = false }
            frame.addView(preview, FrameLayout.LayoutParams(-1, -1))

            val label = Ui.title(ctx, "").apply { maxLines = 1; gravity = Gravity.CENTER }
            val pill = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER
                setPadding(20.dp(ctx), 7.dp(ctx), 20.dp(ctx), 7.dp(ctx))
                addView(label, LinearLayout.LayoutParams(-2, -2))
            }
            frame.addView(pill, FrameLayout.LayoutParams(-2, -2).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                bottomMargin = 14.dp(ctx)
            })

            // Saat item mengecil di tepi carousel, pill ikut ke tengah bagian yang terlihat dan memudar.
            frame.setOnMaskChangedListener { mask ->
                val w = frame.width.toFloat()
                if (w > 0f) {
                    pill.translationX = mask.centerX() - w / 2f
                    pill.alpha = ((mask.width() / w - 0.6f) / 0.3f).coerceIn(0f, 1f)
                }
            }
            frame.isClickable = true
            frame.pressable()
            return VH(frame, preview, pill, label)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val t = items[position]
            h.type = t
            h.preview.setTrailType(t)
            h.label.text = t.title
            h.frame.contentDescription = t.title
            h.frame.setOnClickListener { store.trailType = t; refreshSelection() }
            styleAstralPill(h.pill, h.label, t == store.trailType)
        }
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
            val card = e.view as MaterialCardView
            card.strokeWidth = if (on) 2.dp(this) else 0
            card.strokeColor = Ui.primary(this)
            e.check?.visibility = if (on) View.VISIBLE else View.INVISIBLE
        }
        // banner carousel: perbarui pill item yang sedang terlihat (yang lain di-style saat di-bind)
        val rv = carousel ?: return
        for (i in 0 until rv.childCount) {
            val h = rv.getChildViewHolder(rv.getChildAt(i)) as? BannerAdapter.VH ?: continue
            styleAstralPill(h.pill, h.label, h.type == cur)
        }
    }
}
