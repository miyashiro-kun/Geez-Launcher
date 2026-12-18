package com.ian.geezlauncher

import android.content.Context
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Perekam log sederhana (dinyalakan dari Pengaturan) untuk menelusuri masalah widget. */
object LogRecorder {
    private const val FILE = "geez.log"
    private const val MAX = 300_000L
    private var app: Context? = null
    @Volatile private var on = false
    private val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun init(ctx: Context) {
        app = ctx.applicationContext
        on = prefs(ctx).getBoolean("on", false)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("logrec", Context.MODE_PRIVATE)
    fun enabled() = on
    fun setEnabled(ctx: Context, v: Boolean) {
        on = v
        prefs(ctx).edit().putBoolean("on", v).apply()
        if (v) d("Log", "Perekaman dinyalakan")
    }

    private fun file(ctx: Context) = File(ctx.filesDir, FILE)

    @Synchronized
    fun d(tag: String, msg: String, t: Throwable? = null) {
        Log.d("Geez/$tag", msg, t)
        val ctx = app ?: return
        if (!on) return
        try {
            val f = file(ctx)
            if (f.length() > MAX) f.writeText(f.readText().takeLast((MAX / 2).toInt()))
            val sb = StringBuilder()
            sb.append(fmt.format(Date())).append(" [").append(tag).append("] ").append(msg).append('\n')
            if (t != null) sb.append(Log.getStackTraceString(t)).append('\n')
            f.appendText(sb.toString())
        } catch (_: Exception) { }
    }

    @Synchronized fun read(ctx: Context): String = try { file(ctx).takeIf { it.exists() }?.readText() ?: "" } catch (_: Exception) { "" }
    @Synchronized fun clear(ctx: Context) { try { file(ctx).delete() } catch (_: Exception) { } }
    fun size(ctx: Context) = file(ctx).takeIf { it.exists() }?.length() ?: 0L

    /** Warning/error dari proses ini (mis. kegagalan inflate RemoteViews oleh sistem). */
    private fun logcat(): String = try {
        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "400", "--pid=${android.os.Process.myPid()}", "*:W"))
        val out = p.inputStream.bufferedReader().readText()
        p.destroy()
        out.takeLast(60_000)
    } catch (e: Exception) { "(logcat tidak bisa dibaca: ${e.message})" }

    /** Teks lengkap untuk dibagikan. Jalankan di thread latar. */
    fun export(ctx: Context): String {
        val head = "Geez Launcher log\nPerangkat: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\n"
        return head + read(ctx).ifBlank { "(log aplikasi kosong)" } + "\n\n--- LOGCAT (W/E proses ini) ---\n" + logcat()
    }

    /** Ringkasan isi view widget: nama kelas dan teks yang tampil. */
    fun describe(v: View, depth: Int = 0, budget: IntArray = intArrayOf(60)): String {
        if (budget[0]-- <= 0) return ""
        val sb = StringBuilder()
        sb.append("  ".repeat(depth)).append(v.javaClass.simpleName)
        sb.append(" ${v.width}x${v.height}")
        if (v.visibility != View.VISIBLE) sb.append(" (tak terlihat)")
        if (v is TextView && v.text.isNotEmpty()) sb.append(" \"").append(v.text.toString().take(80)).append('"')
        sb.append('\n')
        if (v is ViewGroup && depth < 7) for (i in 0 until v.childCount) sb.append(describe(v.getChildAt(i), depth + 1, budget))
        return sb.toString()
    }
}
