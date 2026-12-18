package com.ian.geezlauncher

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView

/** Tentang aplikasi: nama, versi, cara kerja singkat, dan info teknis. Ikut bahasa terpilih. */
class AboutActivity : AppCompatActivity() {

    private val MaterialCardView.body: LinearLayout get() = getChildAt(0) as LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "-" } catch (_: Exception) { "-" }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16.dp(context), 8.dp(context), 16.dp(context), 32.dp(context))
        }
        val cards = ArrayList<View>()
        fun addCard(v: View) { col.addView(v, Ui.lp(-1, -2, b = 12.dp(this))); cards.add(v) }

        // kartu utama: ikon, nama, tagline, versi
        val hero = Ui.card(this)
        hero.body.gravity = Gravity.CENTER_HORIZONTAL
        hero.body.setPadding(20.dp(this), 28.dp(this), 20.dp(this), 24.dp(this))
        hero.body.addView(ImageView(this).apply { setImageResource(R.mipmap.ic_launcher) },
            LinearLayout.LayoutParams(84.dp(this), 84.dp(this)))
        hero.body.addView(Ui.headline(this, "Geez Launcher").apply { gravity = Gravity.CENTER },
            Ui.lp(-2, -2, t = 14.dp(this)))
        hero.body.addView(Ui.muted(this, I18n.t("about.tagline")).apply { gravity = Gravity.CENTER },
            Ui.lp(-2, -2, t = 4.dp(this), b = 14.dp(this)))
        hero.body.addView(Ui.badge(this, "v$version"))
        addCard(hero)

        // pembaruan: cek, unduh (dengan progres), pasang
        val upd = Ui.card(this)
        upd.body.addView(Ui.title(this, I18n.t("upd.title")), Ui.lp(-1, -2, b = 8.dp(this)))
        upd.body.addView(UpdateUi.panel(this, null))
        addCard(upd)

        // deskripsi
        val desc = Ui.card(this)
        desc.body.addView(Ui.body(this, I18n.t("about.desc")))
        addCard(desc)

        // cara kerja
        val how = Ui.card(this)
        how.body.addView(Ui.title(this, I18n.t("about.how_title")), Ui.lp(-1, -2, b = 8.dp(this)))
        listOf("about.how1", "about.how2", "about.how3").forEachIndexed { i, k ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 6.dp(context), 0, 6.dp(context))
            }
            row.addView(Ui.badge(this, "${i + 1}"), Ui.lp(-2, -2, r = 14.dp(this)))
            row.addView(Ui.body(this, I18n.t(k)), Ui.lp(0, -2, 1f))
            how.body.addView(row)
        }
        addCard(how)

        // info teknis
        val info = Ui.card(this)
        fun infoRow(label: String, value: String) {
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8.dp(context), 0, 8.dp(context))
            }
            row.addView(Ui.muted(this, label), Ui.lp(0, -2, 1f))
            row.addView(Ui.body(this, value).apply { gravity = Gravity.END }, Ui.lp(0, -2, 1.4f))
            info.body.addView(row)
        }
        infoRow(I18n.t("about.version"), version)
        infoRow(I18n.t("about.license"), "GNU GPL v3")
        infoRow(I18n.t("about.platform"), "Android 8.1+ · Kotlin · Material 3")
        infoRow(I18n.t("lang.title"), I18n.current.native)
        addCard(info)

        setContentView(Ui.screen(this, I18n.t("about.title"), null,
            ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(col) }))
        Ui.stagger(cards, 80L)
    }
}
