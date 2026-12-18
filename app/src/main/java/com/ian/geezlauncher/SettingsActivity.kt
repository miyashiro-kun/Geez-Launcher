package com.ian.geezlauncher

import android.content.Intent
import android.widget.Toast
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.R as MR
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.slider.Slider
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2

class SettingsActivity : AppCompatActivity() {

    private lateinit var store: GestureStore
    private lateinit var gestureCard: MaterialCardView
    private lateinit var trailCard: MaterialCardView
    private lateinit var flash: EdgeFlashView
    private lateinit var pager: ViewPager2

    private val MaterialCardView.body: LinearLayout get() = getChildAt(0) as LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LogRecorder.init(this)
        store = GestureStore(this)

        trailCard = Ui.card(this)
        gestureCard = Ui.card(this)

        // Pengaturan dibagi 3 tab yang bisa digeser: Gestur · Tampilan · Sistem.
        val tabs = listOf<Pair<String, List<View>>>(
            I18n.t("tab.gesture") to listOf(trailCard, gestureCard, sensitivityCard(), gapCard(), behaviorCard()),
            I18n.t("tab.display") to listOf(gridCard(), dimCard(), scrimCard(), edgeCard()),
            I18n.t("tab.system") to listOf(languageCard(), backupCard(), logCard(), systemCard(), aboutCard()))

        val land = isLandscape()
        val pages = tabs.map { (_, cards) ->
            val content: View = if (land) {
                // Landscape: kartu tiap tab dibagi dua kolom, kiri dan kanan (selang-seling agar tinggi seimbang).
                val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                cards.forEachIndexed { i, c ->
                    (if (i % 2 == 0) left else right).addView(c, Ui.lp(-1, -2, b = 12.dp(this)))
                }
                LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    isBaselineAligned = false
                    setPadding(16.dp(context), 8.dp(context), 16.dp(context), 32.dp(context))
                    addView(left, Ui.lp(0, -2, 1f, r = 6.dp(context)))
                    addView(right, Ui.lp(0, -2, 1f, l = 6.dp(context)))
                }
            } else {
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(16.dp(context), 8.dp(context), 16.dp(context), 32.dp(context))
                    for (c in cards) addView(c, Ui.lp(-1, -2, b = 12.dp(context)))
                }
            }
            ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(content) } as View
        }

        pager = ViewPager2(this).apply {
            adapter = PageAdapter(pages)
            offscreenPageLimit = pages.size
        }
        val tabBar = TabLayout(this).apply {
            tabMode = TabLayout.MODE_FIXED
            tabGravity = TabLayout.GRAVITY_FILL
        }
        TabLayoutMediator(tabBar, pager) { tab, i -> tab.text = tabs[i].first }.attach()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(tabBar, Ui.lp(-1, -2))
            addView(pager, Ui.lp(-1, 0, 1f))
        }

        flash = EdgeFlashView(this)
        setContentView(android.widget.FrameLayout(this).apply {
            addView(Ui.screen(this@SettingsActivity, I18n.t("set.title"), I18n.t("set.sub"), content),
                android.widget.FrameLayout.LayoutParams(-1, -1))
            addView(flash, android.widget.FrameLayout.LayoutParams(-1, -1))
        })
        // tetap di tab yang sama setelah layar diputar
        val startTab = savedInstanceState?.getInt("tab", 0) ?: 0
        if (startTab in tabs.indices && startTab != 0) pager.setCurrentItem(startTab, false)
        else Ui.stagger(tabs[0].second, 90L)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::pager.isInitialized) outState.putInt("tab", pager.currentItem)
    }

    /** Tiap tab = satu halaman yang sudah jadi; ViewPager2 hanya menggesernya. */
    private class PageAdapter(private val pages: List<View>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = pages.size
        override fun getItemViewType(position: Int) = position
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val v = pages[viewType]
            v.layoutParams = ViewGroup.LayoutParams(-1, -1)
            return object : RecyclerView.ViewHolder(v) {}
        }
        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {}
    }

    override fun onResume() {
        super.onResume()
        refreshGestures()
        refreshTrail()
    }

    // ───────── jejak gestur (menu) ─────────

    private fun refreshTrail() {
        val b = trailCard.body
        b.removeAllViews()
        b.addView(linkRow(R.drawable.ic_brush, I18n.t("trail.title"),
            I18n.t("trail.link_sub", store.trailType.title)) {
            startActivity(Intent(this, TrailSettingsActivity::class.java))
        })
    }

    // ───────── gestur terdaftar ─────────

    private fun refreshGestures() {
        val b = gestureCard.body
        b.removeAllViews()
        val n = store.all().size
        val sub = if (n == 0) I18n.t("rg.link_none")
                  else I18n.t("rg.link_count", n)
        b.addView(linkRow(R.drawable.ic_gesture, I18n.t("rg.title"), sub) {
            startActivity(Intent(this, RegisteredGesturesActivity::class.java))
        })
        b.addView(linkRow(R.drawable.ic_check, I18n.t("test.title"), I18n.t("test.link_sub")) {
            startActivity(Intent(this, GestureTestActivity::class.java))
        })
    }

    // ───────── slider ─────────

    private fun levelText(p: Int) = when {
        p < 34 -> I18n.t("sens.strict")
        p < 67 -> I18n.t("sens.balanced")
        else -> I18n.t("sens.loose")
    }

    private fun slider(from: Float, to: Float, step: Float, value: Float, onChange: (Float) -> Unit): Slider =
        Slider(this).apply {
            valueFrom = from; valueTo = to; stepSize = step
            // Material Slider melempar IllegalStateException bila nilai awal tidak
            // tepat kelipatan stepSize (mis. hue 348,36 dengan step 1). Selaraskan dulu.
            val snapped = from + Math.round((value - from) / step) * step
            this.value = snapped.coerceIn(from, to)
            addOnChangeListener { _, v, fromUser -> if (fromUser) onChange(v) }
        }

    private fun sensitivityCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, I18n.t("sens.title")), Ui.lp(0, -2, 1f))
        val level = Ui.badge(this, levelText(store.sensitivity))
        head.addView(level)
        b.addView(head)
        b.addView(Ui.muted(this, I18n.t("sens.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        b.addView(slider(0f, 100f, 1f, store.sensitivity.toFloat()) { v ->
            val p = v.toInt()
            store.sensitivity = p
            level.text = levelText(p)
        })
        return c
    }

    private fun gapText(ms: Int) = I18n.t("gap.unit", String.format(java.util.Locale.US, "%.1f", ms / 1000f))

    private fun gapCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, I18n.t("gap.title")), Ui.lp(0, -2, 1f))
        val value = Ui.badge(this, gapText(store.strokeGapMs))
        head.addView(value)
        b.addView(head)
        b.addView(Ui.muted(this, I18n.t("gap.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        b.addView(slider(300f, 1500f, 50f, store.strokeGapMs.toFloat()) { v ->
            store.strokeGapMs = v.toInt()
            value.text = gapText(v.toInt())
        })
        return c
    }

    // ───────── perilaku gestur ─────────

    private fun behaviorCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("beh.title")))
        b.addView(Ui.muted(this, I18n.t("beh.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        b.addView(switchRow(I18n.t("beh.instant"), store.instantLaunch) { store.instantLaunch = it })
        b.addView(switchRow(I18n.t("beh.double"), store.doubleTapApps) { store.doubleTapApps = it })
        b.addView(switchRow(I18n.t("beh.haptic"), store.hapticOnLaunch) { store.hapticOnLaunch = it })
        return c
    }

    // ───────── cadangan gestur ─────────

    private fun backupCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("bak.title")))
        b.addView(Ui.muted(this, I18n.t("bak.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        val row = LinearLayout(this)
        row.addView(Ui.button(this, I18n.t("bak.export"), Ui.Btn.FILLED) {
            if (store.all().isEmpty()) {
                Toast.makeText(this, I18n.t("bak.empty"), Toast.LENGTH_SHORT).show()
            } else {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Geez Launcher gestures")
                    .putExtra(Intent.EXTRA_TEXT, store.exportJson()), I18n.t("bak.export")))
            }
        }, Ui.lp(0, -2, 1f, r = 6.dp(this)))
        row.addView(Ui.button(this, I18n.t("bak.import"), Ui.Btn.TONAL) {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            val text = if (clip != null && clip.itemCount > 0)
                clip.getItemAt(0).coerceToText(this).toString() else ""
            val n = store.importJson(text)
            Toast.makeText(this, when {
                n < 0 -> I18n.t("bak.invalid")
                n == 0 -> I18n.t("bak.none_new")
                else -> I18n.t("bak.imported", n)
            }, Toast.LENGTH_SHORT).show()
            refreshGestures()
        }, Ui.lp(0, -2, 1f, l = 6.dp(this)))
        b.addView(row, Ui.lp(-1, -2, t = 8.dp(this)))
        return c
    }

    // ───────── grid widget ─────────

    private fun gridCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.title(this, I18n.t("grid.title")), Ui.lp(0, -2, 1f))
        fun size() = "${GridPrefs.cols(this)} × ${GridPrefs.rows(this)}"
        val badge = Ui.badge(this, size())
        head.addView(badge)
        b.addView(head)
        for ((key, label, range, value) in listOf(
            Axis("cols", I18n.t("grid.cols"), GridPrefs.COLS, GridPrefs.cols(this)),
            Axis("rows", I18n.t("grid.rows"), GridPrefs.ROWS, GridPrefs.rows(this)))) {
            b.addView(Ui.muted(this, label), Ui.lp(-1, -2, t = 8.dp(this)))
            b.addView(slider(range.first.toFloat(), range.last.toFloat(), 1f, value.toFloat()) { v ->
                GridPrefs.prefs(this).edit().putInt(key, v.toInt()).apply()
                badge.text = size()
            })
        }
        b.addView(Ui.muted(this, I18n.t("grid.bg")), Ui.lp(-1, -2, t = 8.dp(this)))
        b.addView(slider(0f, 80f, 5f, GridPrefs.bg(this).toFloat()) { v ->
            GridPrefs.prefs(this).edit().putInt("bg", v.toInt()).apply()
        })
        return c
    }

    // ───────── gradasi bilah sistem ─────────

    private fun switchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(Ui.body(context, title), Ui.lp(0, -2, 1f))
            addView(com.google.android.material.materialswitch.MaterialSwitch(context).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, v -> onChange(v) }
            })
        }

    private fun scrimCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("scrim.title")))
        b.addView(Ui.muted(this, I18n.t("scrim.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        b.addView(switchRow(I18n.t("scrim.top"), ScrimPrefs.top(this)) { ScrimPrefs.setTop(this, it) })
        b.addView(switchRow(I18n.t("scrim.bottom"), ScrimPrefs.bottom(this)) { ScrimPrefs.setBottom(this, it) })

        val sizeHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        sizeHead.addView(Ui.muted(this, I18n.t("common.size")), Ui.lp(0, -2, 1f))
        val sizeBadge = Ui.badge(this, "${ScrimPrefs.size(this)} dp")
        sizeHead.addView(sizeBadge)
        b.addView(sizeHead, Ui.lp(-1, -2, t = 10.dp(this)))
        b.addView(slider(20f, 200f, 5f, ScrimPrefs.size(this).toFloat()) { v ->
            ScrimPrefs.setSize(this, v.toInt()); sizeBadge.text = "${v.toInt()} dp"
        })

        val strHead = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        strHead.addView(Ui.muted(this, I18n.t("common.strength")), Ui.lp(0, -2, 1f))
        val strBadge = Ui.badge(this, "${ScrimPrefs.strength(this)}%")
        strHead.addView(strBadge)
        b.addView(strHead, Ui.lp(-1, -2, t = 4.dp(this)))
        b.addView(slider(10f, 100f, 5f, ScrimPrefs.strength(this).toFloat()) { v ->
            ScrimPrefs.setStrength(this, v.toInt()); strBadge.text = "${v.toInt()}%"
        })
        return c
    }

    private fun labeledSlider(b: LinearLayout, label: String, badgeText: String, topMargin: Int,
                              from: Float, to: Float, step: Float, value: Float,
                              fmt: (Int) -> String, onChange: (Int) -> Unit) {
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.muted(this, label), Ui.lp(0, -2, 1f))
        val badge = Ui.badge(this, badgeText)
        head.addView(badge)
        b.addView(head, Ui.lp(-1, -2, t = topMargin))
        b.addView(slider(from, to, step, value) { v -> onChange(v.toInt()); badge.text = fmt(v.toInt()) })
    }

    private fun dimCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("dim.title")))
        b.addView(Ui.muted(this, I18n.t("dim.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        b.addView(switchRow(I18n.t("dim.enable"), ScrimPrefs.dim(this)) { ScrimPrefs.setDim(this, it) })
        labeledSlider(b, I18n.t("common.strength"), "${ScrimPrefs.dimStrength(this)}%", 10.dp(this), 10f, 90f, 5f,
            ScrimPrefs.dimStrength(this).toFloat(), { "$it%" }) { ScrimPrefs.setDimStrength(this, it) }
        labeledSlider(b, I18n.t("dim.fade"), "${ScrimPrefs.dimMs(this)} ms", 4.dp(this), 100f, 600f, 50f,
            ScrimPrefs.dimMs(this).toFloat(), { "$it ms" }) { ScrimPrefs.setDimMs(this, it) }
        return c
    }

    // ───────── warna edge light ─────────

    private fun edgeCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("edge.title")))
        b.addView(Ui.muted(this, I18n.t("edge.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 4.dp(context)) })
        colorPicker(b, I18n.t("edge.error"), 10.dp(this), EdgeLightPrefs.errorColor(this), { EdgeLightPrefs.setErrorColor(this, it) })
        colorPicker(b, I18n.t("edge.added"), 14.dp(this), EdgeLightPrefs.addColor(this), { EdgeLightPrefs.setAddColor(this, it) })
        return c
    }

    private val swatches = intArrayOf(
        0xFFFF1744.toInt(), 0xFFFF9100.toInt(), 0xFFFFC400.toInt(), 0xFF00E676.toInt(), 0xFF1DE9B6.toInt(),
        0xFF00E5FF.toInt(), 0xFF2979FF.toInt(), 0xFFD500F9.toInt(), 0xFFFF4081.toInt(), 0xFFFFFFFF.toInt())

    private fun colorPicker(b: LinearLayout, label: String, topMargin: Int, initial: Int, save: (Int) -> Unit) {
        var current = initial
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(Ui.body(this, label), Ui.lp(0, -2, 1f))
        head.addView(Ui.button(this, I18n.t("edge.try"), Ui.Btn.TONAL) { flash.flash(current) })
        b.addView(head, Ui.lp(-1, -2, t = topMargin))

        val dots = ArrayList<View>()
        fun refresh() {
            swatches.forEachIndexed { i, col ->
                val on = col == current
                dots[i].background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(col)
                    setStroke(if (on) 3.dp(this@SettingsActivity) else 1.dp(this@SettingsActivity),
                        if (on) Ui.primary(this@SettingsActivity) else 0x55888888)
                }
            }
        }
        val row = LinearLayout(this).apply { setPadding(0, 8.dp(context), 0, 4.dp(context)) }
        swatches.forEach { col ->
            val v = View(this).apply {
                setOnClickListener { current = col; save(col); refresh(); flash.flash(col) }
                pressable()
            }
            dots.add(v)
            row.addView(v, Ui.lp(36.dp(this), 36.dp(this), r = 10.dp(this)))
        }
        b.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; addView(row)
        })
        refresh()

        val hsv = FloatArray(3)
        Color.colorToHSV(initial, hsv)
        b.addView(Ui.muted(this, I18n.t("edge.custom")), Ui.lp(-1, -2, t = 4.dp(this)))
        b.addView(slider(0f, 360f, 1f, hsv[0]) { h ->
            current = Color.HSVToColor(floatArrayOf(h, 1f, 1f)); save(current); refresh()
        })
    }

    // ───────── rekam log ─────────

    private fun logCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("log.title")))
        b.addView(Ui.muted(this, I18n.t("log.desc"))
            .apply { setPadding(0, 4.dp(context), 0, 8.dp(context)) })
        val status = Ui.muted(this, "")
        fun refresh() { status.text = I18n.t("log.size", LogRecorder.size(this) / 1024) }
        b.addView(switchRow(I18n.t("log.title"), LogRecorder.enabled()) { LogRecorder.setEnabled(this, it); refresh() })
        b.addView(status, Ui.lp(-1, -2, t = 4.dp(this)))
        refresh()
        val row = LinearLayout(this)
        row.addView(Ui.button(this, I18n.t("common.share"), Ui.Btn.FILLED) {
            Toast.makeText(this, I18n.t("log.preparing"), Toast.LENGTH_SHORT).show()
            Thread {
                val text = LogRecorder.export(this)
                runOnUiThread {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Geez Launcher log")
                        .putExtra(Intent.EXTRA_TEXT, text.takeLast(200_000)), I18n.t("log.share_chooser")))
                }
            }.start()
        }, Ui.lp(0, -2, 1f, r = 6.dp(this)))
        row.addView(Ui.button(this, I18n.t("common.copy"), Ui.Btn.TONAL) {
            Thread {
                val text = LogRecorder.export(this)
                runOnUiThread {
                    val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Geez log", text.takeLast(200_000)))
                    Toast.makeText(this, I18n.t("log.copied"), Toast.LENGTH_SHORT).show()
                }
            }.start()
        }, Ui.lp(0, -2, 1f, l = 3.dp(this), r = 3.dp(this)))
        row.addView(Ui.button(this, I18n.t("common.delete"), Ui.Btn.TONAL) {
            LogRecorder.clear(this); refresh()
        }, Ui.lp(0, -2, 1f, l = 6.dp(this)))
        b.addView(row, Ui.lp(-1, -2, t = 12.dp(this)))
        return c
    }

    private data class Axis(val key: String, val label: String, val range: IntRange, val value: Int)

    // ───────── sistem ─────────

    private fun linkRow(icon: Int, title: String, sub: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rippleBg(context, 0x00000000, 16)
            setPadding(0, 12.dp(context), 0, 12.dp(context))
            addView(ImageView(context).apply {
                setImageResource(icon)
                imageTintList = android.content.res.ColorStateList.valueOf(Ui.onSecondaryContainer(context))
                background = Ui.shape(Ui.secondaryContainer(context), 100.dp(context).toFloat())
                setPadding(10.dp(context), 10.dp(context), 10.dp(context), 10.dp(context))
            }, Ui.lp(44.dp(context), 44.dp(context), r = 16.dp(context)))
            val t = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(Ui.body(context, title))
                addView(Ui.muted(context, sub))
            }
            addView(t, Ui.lp(0, -2, 1f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = android.content.res.ColorStateList.valueOf(Ui.onSurfaceVariant(context))
            })
            setOnClickListener { onClick() }
        }

    // ───────── bahasa & tentang ─────────

    private fun languageCard(): MaterialCardView {
        val c = Ui.card(this)
        c.body.addView(linkRow(R.drawable.ic_language, I18n.t("lang.title"), I18n.current.native) { showLanguageSheet() })
        return c
    }

    private fun showLanguageSheet() {
        Ui.sheet(this) { col, dismiss ->
            col.addView(Ui.headline(this, I18n.t("lang.title")), Ui.lp(-1, -2))
            col.addView(Ui.muted(this, I18n.t("lang.sub")), Ui.lp(-1, -2, b = 14.dp(this)))
            for (l in Lang.values()) {
                val on = l == I18n.current
                val row = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = Ui.rippleBg(context, if (on) Ui.secondaryContainer(context) else 0x00000000, 16)
                    setPadding(16.dp(context), 14.dp(context), 16.dp(context), 14.dp(context))
                    addView(Ui.body(context, l.native), Ui.lp(0, -2, 1f))
                    if (on) addView(ImageView(context).apply {
                        setImageResource(R.drawable.ic_check)
                        imageTintList = android.content.res.ColorStateList.valueOf(Ui.primary(context))
                    }, LinearLayout.LayoutParams(22.dp(context), 22.dp(context)))
                    setOnClickListener {
                        dismiss()
                        if (l != I18n.current) {
                            I18n.set(this@SettingsActivity, l)
                            this@SettingsActivity.recreate()
                        }
                    }
                }
                col.addView(row, Ui.lp(-1, -2, b = 4.dp(this)))
            }
        }
    }

    private fun aboutCard(): MaterialCardView {
        val c = Ui.card(this)
        c.body.addView(linkRow(R.drawable.ic_info, I18n.t("about.title"), I18n.t("about.sub")) {
            startActivity(Intent(this, AboutActivity::class.java))
        })
        return c
    }

    private fun systemCard(): MaterialCardView {
        val c = Ui.card(this)
        val b = c.body
        b.addView(Ui.title(this, I18n.t("tab.system")), Ui.lp(-1, -2, b = 4.dp(this)))
        b.addView(linkRow(R.drawable.ic_apps, I18n.t("sys.apps"), I18n.t("sys.apps_sub")) {
            startActivity(Intent(this, AppsActivity::class.java))
        })
        b.addView(linkRow(R.drawable.ic_home, I18n.t("sys.default"), I18n.t("sys.default_sub")) {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        })
        return c
    }
}
