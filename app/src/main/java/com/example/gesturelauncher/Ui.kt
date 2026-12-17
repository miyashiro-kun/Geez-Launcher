package com.example.gesturelauncher

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Design system kecil: "Neo-Glass" (gelap, kartu kaca transparan, aksen lime, sudut besar). */
object Ui {
    val BG1 = 0xFF0B1020.toInt()
    val BG2 = 0xFF1A1038.toInt()
    val ACCENT = 0xFFB8FF5A.toInt()
    val ACCENT2 = 0xFF6EE7F9.toInt()
    val TEXT = 0xFFF4F5FA.toInt()
    val MUTED = 0x99FFFFFF.toInt()
    val CARD = 0x17FFFFFF.toInt()
    val STROKE = 0x26FFFFFF.toInt()
    val ON_ACCENT = 0xFF0B1020.toInt()

    fun shape(color: Int, radius: Float, strokeColor: Int = 0, strokeW: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            if (strokeW > 0) setStroke(strokeW, strokeColor)
        }

    fun lp(w: Int, h: Int, weight: Float = 0f, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(l, t, r, b) }

    fun tv(ctx: Context, text: String, sp: Float, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            this.text = text
            textSize = sp
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    fun card(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(CARD, 24.dp(ctx).toFloat(), STROKE, 1.dp(ctx))
        setPadding(18.dp(ctx), 16.dp(ctx), 18.dp(ctx), 16.dp(ctx))
    }

    fun pill(ctx: Context, label: String, filled: Boolean, onClick: () -> Unit): TextView =
        TextView(ctx).apply {
            text = label
            textSize = 15f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (filled) ON_ACCENT else TEXT)
            background = if (filled) shape(ACCENT, 100.dp(ctx).toFloat())
            else shape(CARD, 100.dp(ctx).toFloat(), STROKE, 1.dp(ctx))
            setPadding(24.dp(ctx), 14.dp(ctx), 24.dp(ctx), 14.dp(ctx))
            setOnClickListener { onClick() }
            pressable()
        }

    fun chip(ctx: Context, label: String, accent: Boolean = false, onClick: () -> Unit): TextView =
        TextView(ctx).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (accent) ACCENT else TEXT)
            background = shape(if (accent) 0x1FB8FF5A else CARD, 100.dp(ctx).toFloat(),
                if (accent) 0x66B8FF5A else STROKE, 1.dp(ctx))
            setPadding(14.dp(ctx), 7.dp(ctx), 14.dp(ctx), 7.dp(ctx))
            setOnClickListener { onClick() }
            pressable()
        }

    fun searchField(ctx: Context, hint: String = "🔍  Cari aplikasi"): EditText = EditText(ctx).apply {
        this.hint = hint
        setHintTextColor(MUTED)
        setTextColor(TEXT)
        textSize = 15f
        isSingleLine = true
        inputType = InputType.TYPE_CLASS_TEXT
        background = shape(CARD, 18.dp(ctx).toFloat(), STROKE, 1.dp(ctx))
        setPadding(18.dp(ctx), 14.dp(ctx), 18.dp(ctx), 14.dp(ctx))
    }

    fun tile(ctx: Context, emoji: String, label: String, onClick: () -> Unit): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val c = TextView(ctx).apply {
                text = emoji
                textSize = 24f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setShape(GradientDrawable.OVAL)
                    setColor(CARD)
                    setStroke(1.dp(ctx), STROKE)
                }
            }
            addView(c, LinearLayout.LayoutParams(64.dp(ctx), 64.dp(ctx)))
            addView(tv(ctx, label, 11f).apply {
                gravity = Gravity.CENTER
                setPadding(0, 8.dp(ctx), 0, 0)
            })
            setOnClickListener { onClick() }
            pressable()
        }

    /** Bungkus konten halaman: latar gradien + edge-to-edge + padding insets. */
    fun page(act: Activity, content: View): View {
        WindowCompat.setDecorFitsSystemWindows(act.window, false)
        act.window.statusBarColor = Color.TRANSPARENT
        act.window.navigationBarColor = Color.TRANSPARENT
        WindowInsetsControllerCompat(act.window, act.window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        val root = FrameLayout(act)
        root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(BG1, BG2))
        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, ins ->
            val b = ins.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, b.top, 0, b.bottom)
            ins
        }
        return root
    }

    /** Bottom sheet kaca dengan animasi naik dan blur latar (Android 12+). */
    fun sheet(act: Activity, build: (LinearLayout, () -> Unit) -> Unit): Dialog {
        val d = Dialog(act)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            val r = 32.dp(act).toFloat()
            background = GradientDrawable().apply {
                setColor(0xF2121830.toInt())
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(1.dp(act), STROKE)
            }
            setPadding(24.dp(act), 12.dp(act), 24.dp(act), 28.dp(act))
        }
        val bar = View(act).apply { background = shape(0x40FFFFFF, 4.dp(act).toFloat()) }
        col.addView(bar, LinearLayout.LayoutParams(40.dp(act), 4.dp(act)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = 16.dp(act)
        })
        build(col) { d.dismiss() }
        d.setContentView(col)
        val w = d.window
        if (w != null) {
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.BOTTOM)
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val a = w.attributes
            a.dimAmount = 0.5f
            if (Build.VERSION.SDK_INT >= 31) {
                w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                a.blurBehindRadius = 40
            }
            w.attributes = a
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        d.setOnShowListener {
            col.translationY = 600f
            col.animate().translationY(0f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
        }
        d.show()
        return d
    }

    fun confirm(act: Activity, message: String, okLabel: String, onOk: () -> Unit) {
        sheet(act) { col, dismiss ->
            col.addView(tv(act, message, 17f, TEXT, true))
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(pill(act, "Batal", false) { dismiss() }, lp(0, -2, 1f, r = 8.dp(act)))
            row.addView(pill(act, okLabel, true) { dismiss(); onOk() }, lp(0, -2, 1f, l = 8.dp(act)))
            col.addView(row, lp(-1, -2, t = 20.dp(act)))
        }
    }
}

fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
        }
        false
    }
}
