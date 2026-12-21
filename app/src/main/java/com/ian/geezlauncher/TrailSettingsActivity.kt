package com.ian.geezlauncher

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.carousel.CarouselLayoutManager
import com.google.android.material.carousel.CarouselSnapHelper
import com.google.android.material.carousel.MaskableFrameLayout
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.slider.Slider

/** Pilih gaya jejak: grid 2 kolom, tiap gaya punya pratinjau animasinya sendiri. Tiap gaya bisa disesuaikan. */
class TrailSettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private class Entry(val view: View, val check: ImageView?, val preview: TrailPreviewView?)
    private val cards = HashMap<TrailType, Entry>()
    private var carousel: RecyclerView? = null

    /** Banner di paling atas, tampil sebagai carousel. */
    private val banners = TrailLock.SPECIAL

    /** Overlay gembok pada kartu grid yang masih terkunci. */
    private val lockViews = ArrayList<View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = GestureStore(this)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(context), 4.dp(context), 12.dp(context), 32.dp(context))
        }
        val rows = ArrayList<View>()
        val rowOf = HashMap<TrailType, View>()
        val perRow = if (isLandscape()) 4 else 2   // landscape: lebih banyak kolom

        // Banner (Astral Express, Sunbringer Flags, Paimon, Rasengan, Jellyda): carousel Material Design 3 (multi-browse).
        // Satu banner besar, banner lain mengintip di tepi dan mengecil mengikuti geseran, lalu menempel (snap).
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
        val specialHeader = sectionHeader(I18n.t("trail.special"))
        col.addView(specialHeader, Ui.lp(-1, -2))
        rows.add(specialHeader)
        col.addView(bannerRow, Ui.lp(-1, -2, b = 8.dp(this)))
        rows.add(bannerRow)

        val geezHeader = sectionHeader(I18n.t("trail.geez"))
        col.addView(geezHeader, Ui.lp(-1, -2))
        rows.add(geezHeader)

        for (pair in TrailType.values().filter { it !in banners }.chunked(perRow)) {
            val row = LinearLayout(this)
            for (t in pair) {
                row.addView(trailCard(t), Ui.lp(0, -1, 1f, l = 4.dp(this), r = 4.dp(this)))
                rowOf[t] = row
            }
            repeat(perRow - pair.size) { row.addView(View(this), Ui.lp(0, 1, 1f, l = 4.dp(this), r = 4.dp(this))) }
            col.addView(row, Ui.lp(-1, -2, b = 8.dp(this)))
            rows.add(row)
        }
        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) }
        setContentView(Ui.screen(this, I18n.t("trail.title"), I18n.t("trail.pick"), scroll))
        Ui.stagger(rows, 80L)
        refreshSelection()
        scrollToSelected(rv, scroll, rowOf)
    }

    /** Judul bagian (sekat): teks tebal berwarna primer dengan garis tipis memanjang di sebelah kanannya. */
    private fun sectionHeader(text: String): View {
        val ctx = this
        val row = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8.dp(ctx), 14.dp(ctx), 8.dp(ctx), 10.dp(ctx))
        }
        val tv = Ui.title(ctx, text).apply {
            setTextColor(Ui.primary(ctx))
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        row.addView(tv, LinearLayout.LayoutParams(-2, -2))
        val divider = View(ctx).apply { setBackgroundColor(withAlpha(Ui.onSurfaceVariant(ctx), 0.25f)) }
        row.addView(divider, Ui.lp(0, 1.dp(ctx), 1f, l = 12.dp(ctx)))
        return row
    }

    /**
     * Saat layar dibuka, bawa tampilan ke gaya yang sedang dipakai: carousel digeser ke banner terpilih,
     * atau (bila terpilih ada di grid) halaman digulir sampai kartunya terlihat.
     */
    private fun scrollToSelected(rv: RecyclerView, scroll: ScrollView, rowOf: Map<TrailType, View>) {
        val sel = store.trailType
        val bi = banners.indexOf(sel)
        if (bi >= 0) {
            // tunggu layout pertama supaya CarouselLayoutManager sudah tahu ukuran item
            rv.post { rv.scrollToPosition(bi) }
            return
        }
        val row = rowOf[sel] ?: return
        scroll.post {
            val r = Rect(0, 0, row.width, row.height)
            scroll.offsetDescendantRectToMyCoords(row, r)
            if (r.bottom > scroll.height) scroll.smoothScrollTo(0, (r.top - 24.dp(this)).coerceAtLeast(0))
        }
    }

    private fun trailCard(t: TrailType, previewHeightDp: Int = 120): View {
        val ctx = this
        val card = Ui.card(ctx)
        val body = card.getChildAt(0) as LinearLayout
        body.setPadding(8.dp(ctx), 8.dp(ctx), 8.dp(ctx), 12.dp(ctx))

        val preview = TrailPreviewView(ctx).apply { interactive = false; setTrailType(t, store.trailConfig(t)) }
        val check = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_check)
            imageTintList = ColorStateList.valueOf(Ui.primary(context))
        }
        body.addView(preview, Ui.lp(-1, previewHeightDp.dp(ctx)))
        val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(ctx, t.title).apply { maxLines = 1 }, Ui.lp(0, -2, 1f))
        head.addView(check, LinearLayout.LayoutParams(22.dp(ctx), 22.dp(ctx)))
        body.addView(head, Ui.lp(-1, -2, l = 8.dp(ctx), t = 10.dp(ctx), r = 4.dp(ctx)))

        // tombol sesuaikan di pojok kanan atas pratinjau
        card.addView(tuneButton(t), FrameLayout.LayoutParams(34.dp(ctx), 34.dp(ctx), Gravity.TOP or Gravity.END).apply {
            topMargin = 16.dp(ctx); rightMargin = 16.dp(ctx)
        })

        card.isClickable = true
        card.setOnClickListener {
            if (TrailLock.isLocked(t, store.trailsUnlocked)) showUnlockDialog()
            else { store.trailType = t; refreshSelection() }
        }
        card.pressable()
        cards[t] = Entry(card, check, preview)
        if (TrailLock.isLocked(t, store.trailsUnlocked)) {
            val ov = lockOverlay(card.radius, 40)
            ov.setOnClickListener { showUnlockDialog() }
            card.addView(ov, FrameLayout.LayoutParams(-1, -1))
            lockViews.add(ov)
        }
        return card
    }

    /** Tombol bulat semi-transparan berikon penggeser; membuka panel kustomisasi untuk [t]. */
    private fun tuneButton(t: TrailType): ImageView {
        val ctx = this
        return ImageView(ctx).apply {
            setImageResource(R.drawable.ic_tune)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            setPadding(7.dp(ctx), 7.dp(ctx), 7.dp(ctx), 7.dp(ctx))
            background = Ui.rippleBg(ctx, Color.parseColor("#80000000"), 17, oval = true)
            contentDescription = I18n.t("trail.custom")
            isClickable = true
            setOnClickListener { openCustomizer(t) }
        }
    }

    /** Adapter carousel banner: gambar penuh, pill nama di bawah (menyala saat aktif), dan tombol sesuaikan. */
    private inner class BannerAdapter(private val items: List<TrailType>, private val itemW: Int) :
        RecyclerView.Adapter<BannerAdapter.VH>() {

        inner class VH(val frame: MaskableFrameLayout, val preview: TrailPreviewView,
                       val pill: LinearLayout, val label: TextView, val tune: ImageView,
                       val lock: FrameLayout) : RecyclerView.ViewHolder(frame) {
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
            val preview = TrailPreviewView(ctx).apply { interactive = false; kenBurns = true }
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

            val tune = tuneButton(TrailType.ASTEROID)   // jenis sebenarnya diisi di onBindViewHolder
            frame.addView(tune, FrameLayout.LayoutParams(34.dp(ctx), 34.dp(ctx), Gravity.TOP or Gravity.END).apply {
                topMargin = 14.dp(ctx); rightMargin = 14.dp(ctx)
            })

            // overlay gembok di atas semuanya (dipotong mengikuti mask carousel, sudut ikut membulat)
            val lock = lockOverlay(0f, 44)
            frame.addView(lock, FrameLayout.LayoutParams(-1, -1))
            val lockIcon = lock.getChildAt(0)

            // Saat item mengecil di tepi carousel, pill dan tombol ikut ke bagian yang terlihat dan memudar.
            frame.setOnMaskChangedListener { mask ->
                val w = frame.width.toFloat()
                if (w > 0f) {
                    val a = ((mask.width() / w - 0.6f) / 0.3f).coerceIn(0f, 1f)
                    pill.translationX = mask.centerX() - w / 2f
                    pill.alpha = a
                    tune.translationX = mask.right - w
                    tune.alpha = a
                    lockIcon.translationX = mask.centerX() - w / 2f
                    lockIcon.alpha = a
                }
            }
            frame.isClickable = true
            frame.pressable()
            return VH(frame, preview, pill, label, tune, lock)
        }

        override fun onBindViewHolder(h: VH, position: Int) {
            val t = items[position]
            h.type = t
            h.preview.setTrailType(t, store.trailConfig(t))
            h.label.text = t.title
            h.frame.contentDescription = t.title
            h.tune.setOnClickListener { openCustomizer(t) }
            val locked = TrailLock.isLocked(t, store.trailsUnlocked)
            h.lock.alpha = 1f
            h.lock.visibility = if (locked) View.VISIBLE else View.GONE
            h.lock.setOnClickListener { showUnlockDialog() }
            h.frame.setOnClickListener {
                store.trailType = t
                refreshSelection()
                // ketuk banner yang mengintip di tepi: bawa ke tengah
                carousel?.smoothScrollToPosition(h.layoutPosition.coerceAtLeast(0))
            }
            styleAstralPill(h.pill, h.label, t == store.trailType, t.title)
        }
    }

    /**
     * Pill nama banner. Aktif: gradasi emas → merah muda → ungu dengan tepi terang dan bintang ✦ di depan nama
     * (terasa "spesial", bukan sekadar kuning). Tidak aktif: kaca gelap berbingkai emas.
     */
    private fun styleAstralPill(pill: LinearLayout, label: TextView, on: Boolean, name: String) {
        val ctx = this
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f
            if (on) {
                orientation = GradientDrawable.Orientation.LEFT_RIGHT
                colors = intArrayOf(Color.parseColor("#FFB300"), Color.parseColor("#FF4F8B"), Color.parseColor("#7C4DFF"))
                setStroke(2.dp(ctx), Color.parseColor("#FFF3C4"))
            } else {
                setColor(Color.parseColor("#99000000"))
                setStroke(1.dp(ctx), Color.parseColor("#E5B54B"))
            }
        }
        pill.elevation = if (on) 6.dp(ctx).toFloat() else 0f
        label.text = if (on) "\u2726  $name  \u2726" else name
        label.setTextColor(if (on) Color.WHITE else Color.parseColor("#FFE59E"))
        label.setShadowLayer(if (on) 6f else 0f, 0f, 0f, Color.parseColor("#80000000"))
        label.typeface = if (on) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
    }

    // ───── kunci jejak ─────

    /** Overlay hitam semi-transparan dengan ikon gembok di tengah; menelan ketukan supaya kartu tidak bisa dipakai. */
    private fun lockOverlay(radiusPx: Float, iconDp: Int): FrameLayout {
        val ctx = this
        return FrameLayout(ctx).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#99000000")); cornerRadius = radiusPx }
            isClickable = true
            isFocusable = true
            contentDescription = I18n.t("lock.title")
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_lock)
                imageTintList = ColorStateList.valueOf(Color.WHITE)
                val p = (iconDp * 0.28f).toInt().dp(ctx)
                setPadding(p, p, p, p)
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#55000000")) }
            }, FrameLayout.LayoutParams(iconDp.dp(ctx) + (iconDp * 0.56f).toInt().dp(ctx), iconDp.dp(ctx) + (iconDp * 0.56f).toInt().dp(ctx), Gravity.CENTER))
        }
    }

    /** Dialog kanvas: gambar gestur rahasia; bila cocok semua kunci dibuka. */
    private fun showUnlockDialog() {
        val ctx = this
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.dp(ctx), 8.dp(ctx), 24.dp(ctx), 0)
        }
        col.addView(Ui.muted(ctx, I18n.t("lock.hint")))
        val canvas = GestureCanvasView(ctx)
        col.addView(canvas, Ui.lp(-1, 280.dp(ctx), t = 12.dp(ctx)))
        val msg = Ui.muted(ctx, " ").apply { gravity = Gravity.CENTER; setTextColor(Color.parseColor("#E5484D")) }
        col.addView(msg, Ui.lp(-1, -2, t = 8.dp(ctx)))
        val dialog: AlertDialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(I18n.t("lock.title"))
            .setView(col)
            .setNegativeButton(I18n.t("common.cancel"), null)
            .setNeutralButton(I18n.t("lock.reset"), null)
            .create()
        canvas.onChanged = {
            val st = canvas.strokes()
            if (st.size >= TrailLock.strokeCount) {
                if (TrailLock.check(st)) {
                    dialog.dismiss()
                    unlockAll()
                } else {
                    msg.text = I18n.t("lock.wrong")
                    canvas.postDelayed({ canvas.clear() }, 600L)
                }
            } else if (st.isNotEmpty()) msg.text = " "
        }
        dialog.show()
        // tombol Ulangi tidak menutup dialog
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { canvas.clear(); msg.text = " " }
    }

    /** Simpan status terbuka, lalu pudarkan semua overlay (grid dan carousel). */
    private fun unlockAll() {
        store.trailsUnlocked = true
        for (v in lockViews) v.animate().alpha(0f).setDuration(350L).withEndAction { v.visibility = View.GONE }.start()
        lockViews.clear()
        val rv = carousel
        if (rv != null) {
            for (i in 0 until rv.childCount) {
                val h = rv.getChildViewHolder(rv.getChildAt(i)) as? BannerAdapter.VH ?: continue
                h.lock.animate().alpha(0f).setDuration(350L).start()
            }
            // item yang tidak terlihat ikut diperbarui setelah animasi selesai
            rv.postDelayed({ rv.adapter?.notifyDataSetChanged() }, 380L)
        }
        Toast.makeText(this, I18n.t("lock.done"), Toast.LENGTH_SHORT).show()
    }

    // ───── kustomisasi per trail ─────

    /** Panel bawah: pratinjau langsung + hue (Yu-Gi-Oh!: sakelar aura), ukuran, panjang jejak, dan kecepatan pudar. Disimpan per jenis trail. */
    private fun openCustomizer(t: TrailType) {
        var cfg = store.trailConfig(t)
        val dialog = Ui.sheet(this) { col, dismiss ->
            val ctx = this
            // isi panel bisa digulir supaya tidak terpotong di layar pendek / landscape
            val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            col.addView(NestedScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(body) }, Ui.lp(-1, -2))
            body.addView(Ui.headline(ctx, t.title).apply { maxLines = 1 }, Ui.lp(-1, -2))

            val preview = TrailPreviewView(ctx).apply { interactive = true; setTrailType(t, cfg) }
            body.addView(preview, Ui.lp(-1, 180.dp(ctx), t = 12.dp(ctx)))

            // pembaruan terpusat: simpan, perbarui pratinjau, dan sinkronkan kontrol
            val sliders = ArrayList<Slider>()
            fun update(n: TrailConfig) {
                cfg = n
                store.setTrailConfig(t, n)
                preview.setConfig(n)
            }

            // Yu-Gi-Oh!: sakelar aura menggantikan pilihan warna
            val hasColor = t != TrailType.YUGIOH
            var auraSwitch: MaterialSwitch? = null
            if (!hasColor) {
                val row = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
                row.addView(Ui.title(ctx, I18n.t("tc.aura")), Ui.lp(0, -2, 1f))
                val sw = MaterialSwitch(ctx).apply {
                    isChecked = cfg.aura
                    contentDescription = I18n.t("tc.aura")
                    setOnCheckedChangeListener { _, on -> if (on != cfg.aura) update(cfg.copy(aura = on)) }
                }
                auraSwitch = sw
                row.addView(sw)
                body.addView(row, Ui.lp(-1, -2, t = 16.dp(ctx)))
            }

            // hue: 0 = warna asli, selain itu seluruh warna trail diputar sejauh nilai ini
            var hueSlider: Slider? = null
            if (hasColor) {
                fun hueText(deg: Int) = if (deg == 0) I18n.t("tc.default") else "$deg\u00B0"
                val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
                head.addView(Ui.muted(ctx, "Hue"), Ui.lp(0, -2, 1f))
                val badge = Ui.badge(ctx, hueText(cfg.hue))
                head.addView(badge)
                body.addView(head, Ui.lp(-1, -2, t = 16.dp(ctx)))
                val hs = Slider(ctx).apply {
                    valueFrom = 0f; valueTo = 355f; stepSize = 5f
                    value = (Math.round(cfg.hue / 5f) * 5f).coerceIn(0f, 355f)
                    setLabelFormatter { "${it.toInt()}\u00B0" }
                    addOnChangeListener { _, v, fromUser ->
                        badge.text = hueText(v.toInt())
                        if (fromUser) update(cfg.copy(hue = v.toInt()))
                    }
                }
                hueSlider = hs
                body.addView(hs)
            }

            // tiga slider persen (50%..200%)
            fun percent(label: String, read: () -> Float, write: (Float) -> TrailConfig) {
                val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
                head.addView(Ui.muted(ctx, label), Ui.lp(0, -2, 1f))
                val badge = Ui.badge(ctx, "${Math.round(read() * 100f)}%")
                head.addView(badge)
                body.addView(head, Ui.lp(-1, -2, t = 12.dp(ctx)))
                val s = Slider(ctx).apply {
                    valueFrom = 50f; valueTo = 200f; stepSize = 5f
                    // Slider melempar IllegalStateException bila nilai awal bukan kelipatan stepSize
                    value = (50f + Math.round((read() * 100f - 50f) / 5f) * 5f).coerceIn(50f, 200f)
                    addOnChangeListener { _, v, fromUser ->
                        badge.text = "${v.toInt()}%"
                        if (fromUser) update(write(v / 100f))
                    }
                }
                sliders.add(s)
                body.addView(s)
            }
            percent(I18n.t("common.size"), { cfg.size }) { cfg.copy(size = it) }
            percent(I18n.t("tc.length"), { cfg.length }) { cfg.copy(length = it) }
            percent(I18n.t("tc.fade"), { cfg.fade }) { cfg.copy(fade = it) }

            // tombol
            val buttons = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
            buttons.addView(Ui.button(ctx, I18n.t("tc.reset"), Ui.Btn.TEXT) {
                update(TrailConfig.DEFAULT)
                // setValue dari kode tidak memicu update lagi (fromUser = false)
                sliders.forEach { it.value = 100f }
                auraSwitch?.isChecked = true
                hueSlider?.value = 0f
            }, Ui.lp(0, -2, 1f, r = 8.dp(ctx)))
            val useIt = store.trailType != t
            buttons.addView(Ui.button(ctx, I18n.t(if (useIt) "tc.use" else "tc.done")) {
                if (useIt) { store.trailType = t; refreshSelection() }
                dismiss()
            }, Ui.lp(0, -2, 1f))
            body.addView(buttons, Ui.lp(-1, -2, t = 16.dp(ctx)))
        }
        // kartu di belakang memakai kustomisasi terbaru begitu panel ditutup
        dialog.setOnDismissListener { reloadPreviews(t) }
    }

    private fun reloadPreviews(t: TrailType) {
        val c = store.trailConfig(t)
        cards[t]?.preview?.setConfig(c)
        val rv = carousel ?: return
        for (i in 0 until rv.childCount) {
            val h = rv.getChildViewHolder(rv.getChildAt(i)) as? BannerAdapter.VH ?: continue
            if (h.type == t) h.preview.setConfig(c)
        }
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
            h.type?.let { styleAstralPill(h.pill, h.label, it == cur, it.title) }
        }
    }
}
