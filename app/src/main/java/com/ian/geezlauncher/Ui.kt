package com.ian.geezlauncher

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.R as MR
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipDrawable
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/** Pembantu Material Design 3: warna dari tema (dinamis), tipografi, tombol, kartu, sheet, animasi. */
object Ui {

    val EMPHASIZED = PathInterpolator(0.05f, 0.7f, 0.1f, 1f)

    // ───── warna tema ─────
    private fun c(ctx: Context, attr: Int): Int = MaterialColors.getColor(ctx, attr, Color.MAGENTA)
    fun surface(ctx: Context) = c(ctx, MR.attr.colorSurface)
    fun onSurface(ctx: Context) = c(ctx, MR.attr.colorOnSurface)
    fun onSurfaceVariant(ctx: Context) = c(ctx, MR.attr.colorOnSurfaceVariant)
    fun primary(ctx: Context) = c(ctx, MR.attr.colorPrimary)
    fun onPrimary(ctx: Context) = c(ctx, MR.attr.colorOnPrimary)
    fun primaryContainer(ctx: Context) = c(ctx, MR.attr.colorPrimaryContainer)
    fun onPrimaryContainer(ctx: Context) = c(ctx, MR.attr.colorOnPrimaryContainer)
    fun secondaryContainer(ctx: Context) = c(ctx, MR.attr.colorSecondaryContainer)
    fun onSecondaryContainer(ctx: Context) = c(ctx, MR.attr.colorOnSecondaryContainer)
    fun containerHigh(ctx: Context) = c(ctx, MR.attr.colorSurfaceContainerHigh)
    fun containerHighest(ctx: Context) = c(ctx, MR.attr.colorSurfaceContainerHighest)

    // ───── bentuk ─────
    fun shape(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    /** Latar baris/tombol kustom dengan ripple yang mengikuti sudut. */
    fun rippleBg(ctx: Context, fill: Int, radiusDp: Int, oval: Boolean = false): RippleDrawable {
        val r = radiusDp.dp(ctx).toFloat()
        val content = GradientDrawable().apply {
            setColor(fill)
            if (oval) shape = GradientDrawable.OVAL else cornerRadius = r
        }
        val mask = GradientDrawable().apply {
            setColor(Color.BLACK)
            if (oval) shape = GradientDrawable.OVAL else cornerRadius = r
        }
        return RippleDrawable(ColorStateList.valueOf(withAlpha(onSurface(ctx), 0.12f)), content, mask)
    }

    fun lp(w: Int, h: Int, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(l, t, r, b) }

    // ───── teks ─────
    fun text(ctx: Context, s: CharSequence, style: Int, color: Int = onSurface(ctx)): TextView =
        TextView(ctx).apply { text = s; setTextAppearance(style); setTextColor(color) }

    fun headline(ctx: Context, s: CharSequence) = text(ctx, s, MR.style.TextAppearance_Material3_HeadlineSmall)
    fun title(ctx: Context, s: CharSequence) = text(ctx, s, MR.style.TextAppearance_Material3_TitleMedium)
    fun body(ctx: Context, s: CharSequence) = text(ctx, s, MR.style.TextAppearance_Material3_BodyLarge)
    fun muted(ctx: Context, s: CharSequence) =
        text(ctx, s, MR.style.TextAppearance_Material3_BodyMedium, onSurfaceVariant(ctx))
    fun label(ctx: Context, s: CharSequence, color: Int = onSurface(ctx)) =
        text(ctx, s, MR.style.TextAppearance_Material3_LabelMedium, color)

    /** Lencana kecil (jumlah / nilai). */
    fun badge(ctx: Context, s: CharSequence): TextView =
        text(ctx, s, MR.style.TextAppearance_Material3_LabelLarge, onSecondaryContainer(ctx)).apply {
            background = shape(secondaryContainer(ctx), 100.dp(ctx).toFloat())
            setPadding(14.dp(ctx), 6.dp(ctx), 14.dp(ctx), 6.dp(ctx))
        }

    // ───── tombol ─────
    enum class Btn { FILLED, TONAL, OUTLINED, TEXT }

    fun button(ctx: Context, label: String, kind: Btn = Btn.FILLED, icon: Int = 0, onClick: () -> Unit): MaterialButton {
        val b = if (kind == Btn.OUTLINED) MaterialButton(ctx, null, MR.attr.materialButtonOutlinedStyle) else MaterialButton(ctx)
        b.text = label
        b.setAllCaps(false)
        b.minHeight = 52.dp(ctx)
        if (icon != 0) {
            b.setIconResource(icon)
            b.iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            b.iconPadding = 8.dp(ctx)
        }
        when (kind) {
            Btn.TONAL -> {
                b.backgroundTintList = ColorStateList.valueOf(secondaryContainer(ctx))
                b.setTextColor(onSecondaryContainer(ctx))
                b.iconTint = ColorStateList.valueOf(onSecondaryContainer(ctx))
            }
            Btn.TEXT -> {
                b.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                b.setTextColor(primary(ctx))
                b.iconTint = ColorStateList.valueOf(primary(ctx))
            }
            else -> {}
        }
        b.setOnClickListener { onClick() }
        b.pressable()
        return b
    }

    /** Tombol ikon (standar atau tonal). */
    fun iconButton(ctx: Context, icon: Int, desc: String, tonal: Boolean = false, onClick: () -> Unit): MaterialButton {
        val attr = if (tonal) MR.attr.materialIconButtonFilledTonalStyle else MR.attr.materialIconButtonStyle
        return MaterialButton(ctx, null, attr).apply {
            setIconResource(icon)
            contentDescription = desc
            setOnClickListener { onClick() }
            pressable()
        }
    }

    // ───── kartu ─────
    fun card(ctx: Context): MaterialCardView {
        val card = MaterialCardView(ctx, null, MR.attr.materialCardViewFilledStyle)
        card.radius = 28.dp(ctx).toFloat()
        card.cardElevation = 0f
        card.setCardBackgroundColor(containerHigh(ctx))
        card.strokeWidth = 0
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dp(ctx), 18.dp(ctx), 20.dp(ctx), 18.dp(ctx))
        }
        card.addView(body, FrameLayout.LayoutParams(-1, -2))
        return card
    }

    // ───── input ─────
    class Search(val layout: TextInputLayout, val edit: TextInputEditText)

    fun search(ctx: Context, hint: String = I18n.t("common.search_app")): Search {
        val til = TextInputLayout(ctx, null, MR.attr.textInputOutlinedStyle)
        til.hint = hint
        til.setStartIconDrawable(R.drawable.ic_search)
        val r = 28.dp(ctx).toFloat()
        til.setBoxCornerRadii(r, r, r, r)
        val et = TextInputEditText(til.context)
        et.isSingleLine = true
        et.inputType = InputType.TYPE_CLASS_TEXT
        // wajib LinearLayout.LayoutParams: TextInputLayout outlined meng-cast ke tipe ini
        til.addView(et, LinearLayout.LayoutParams(-1, -2))
        return Search(til, et)
    }

    fun choiceChip(ctx: Context, label: String): Chip {
        val chip = Chip(ctx)
        chip.setChipDrawable(ChipDrawable.createFromAttributes(ctx, null, 0, MR.style.Widget_Material3_Chip_Filter))
        chip.id = View.generateViewId()
        chip.text = label
        chip.isCheckable = true
        chip.isCheckedIconVisible = true
        return chip
    }

    // ───── ubin menu (tekan-tahan) ─────
    fun tile(ctx: Context, icon: Int, label: String, onClick: () -> Unit): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, 4.dp(ctx), 0, 4.dp(ctx))
            val iv = ImageView(ctx).apply {
                setImageResource(icon)
                imageTintList = ColorStateList.valueOf(onPrimaryContainer(ctx))
                background = rippleBg(ctx, primaryContainer(ctx), 32, oval = true)
                setPadding(18.dp(ctx), 18.dp(ctx), 18.dp(ctx), 18.dp(ctx))
            }
            addView(iv, LinearLayout.LayoutParams(68.dp(ctx), 68.dp(ctx)))
            addView(text(ctx, label, MR.style.TextAppearance_Material3_LabelLarge).apply {
                gravity = Gravity.CENTER
                setPadding(0, 8.dp(ctx), 0, 0)
            })
            iv.setOnClickListener { onClick() }
            setOnClickListener { onClick() }
            pressable()
        }

    // ───── layar penuh ─────
    /** Kerangka layar M3: tombol kembali + judul, edge-to-edge, ikon status mengikuti tema. */
    fun screen(act: Activity, title: String, subtitle: String?, content: View): View {
        WindowCompat.setDecorFitsSystemWindows(act.window, false)
        val bg = surface(act)
        val light = ColorUtils.calculateLuminance(bg) > 0.5
        WindowInsetsControllerCompat(act.window, act.window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
        val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val header = LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8.dp(act), 8.dp(act), 16.dp(act), 8.dp(act))
        }
        header.addView(iconButton(act, R.drawable.ic_arrow_back, I18n.t("common.back")) { act.finish() }, lp(-2, -2, r = 4.dp(act)))
        val tcol = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        tcol.addView(text(act, title, MR.style.TextAppearance_Material3_TitleLarge))
        if (subtitle != null) tcol.addView(muted(act, subtitle))
        header.addView(tcol, lp(0, -2, 1f))
        root.addView(header, lp(-1, -2))
        root.addView(content, lp(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, ins ->
            val b = ins.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            ins
        }
        stagger(listOf(header), 0)
        return root
    }

    // ───── sheet & dialog ─────
    fun sheet(act: Activity, build: (LinearLayout, () -> Unit) -> Unit): BottomSheetDialog {
        val d = BottomSheetDialog(act)
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.dp(act), 0, 24.dp(act), 28.dp(act))
        }
        col.addView(BottomSheetDragHandleView(act), lp(-1, -2))
        build(col) { d.dismiss() }
        d.setContentView(col)
        d.setOnShowListener {
            d.behavior.skipCollapsed = true
            d.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }
        d.show()
        return d
    }

    fun confirm(act: Activity, message: String, okLabel: String, onOk: () -> Unit) {
        MaterialAlertDialogBuilder(act)
            .setMessage(message)
            .setNegativeButton(I18n.t("common.cancel"), null)
            .setPositiveButton(okLabel) { _, _ -> onOk() }
            .show()
    }

    // ───── animasi ─────
    /** Masuk berurutan: naik + muncul (emphasized decelerate). */
    fun stagger(views: List<View>, startDelay: Long = 60L) {
        views.forEachIndexed { i, v ->
            v.alpha = 0f
            v.translationY = 28f * v.resources.displayMetrics.density
            v.animate().alpha(1f).translationY(0f)
                .setStartDelay(startDelay + i * 45L).setDuration(440L).setInterpolator(EMPHASIZED).start()
        }
    }

    /** Muncul dengan membesar + memudar, berurutan (ubin menu). */
    fun popIn(views: List<View>, startDelay: Long = 80L) {
        views.forEachIndexed { i, v ->
            v.alpha = 0f; v.scaleX = 0.6f; v.scaleY = 0.6f
            v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(startDelay + i * 60L).setDuration(380L).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
    }
}

/** Efek tekan: mengecil cepat, kembali dengan pegas. */
fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).setStartDelay(0).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(OvershootInterpolator(2.8f)).start()
        }
        false
    }
}
