package com.ian.geezlauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pemeriksa pembaruan lewat GitHub Releases. Status disimpan di sini (satu per proses), bukan di dialog,
 * sehingga unduhan terus berjalan dan progresnya tetap terlihat di layar Tentang walau dialog ditutup.
 * Semua pemberitahuan ke pendengar (UI) dikirim di thread utama.
 */
object Updater {
    const val REPO = "miyashiro-kun/Geez-Launcher"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val AUTO_INTERVAL_MS = 15L * 60 * 1000

    /** [shaUrl]: berkas `.sha256` di release yang sama (opsional); bila ada, unduhan diverifikasi sebelum bisa dipasang. */
    data class Release(val tag: String, val notes: String, val apkUrl: String, val size: Long, val shaUrl: String? = null)

    sealed class State {
        object Idle : State()
        object Checking : State()
        object UpToDate : State()
        data class Available(val r: Release) : State()
        data class Downloading(val r: Release, val done: Long, val total: Long) : State()
        data class Downloaded(val r: Release, val file: File) : State()
        data class Error(val msg: String, val r: Release?) : State()
    }

    @Volatile var state: State = State.Idle
        private set

    private val main = Handler(Looper.getMainLooper())
    private val listeners = LinkedHashSet<() -> Unit>()
    /** Nomor unduhan aktif. Dinaikkan saat unduhan baru dimulai atau dibatalkan, sehingga thread lama berhenti dan tidak mengganggu status. */
    @Volatile private var gen = 0

    fun listen(l: () -> Unit) { listeners.add(l) }
    fun unlisten(l: () -> Unit) { listeners.remove(l) }

    private fun post(s: State) {
        val apply = { state = s; for (l in listeners.toList()) l() }
        if (Looper.myLooper() == Looper.getMainLooper()) apply() else main.post(apply)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("updater", Context.MODE_PRIVATE)

    fun installedVersion(ctx: Context): String =
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0" } catch (_: Exception) { "0" }

    private fun parts(v: String) =
        v.trim().removePrefix("v").removePrefix("V").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun dir(ctx: Context) = File(ctx.applicationContext.cacheDir, "updates").apply { mkdirs() }
    private fun apkName(tag: String) = "GeezLauncher-" + tag.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".apk"

    // ───────── cek ─────────

    /** Cek otomatis (dipanggil saat launcher dibuka), dibatasi tiap 15 menit. [onFound] dipanggil sekali per rilis (belum diabaikan dan belum pernah dimunculkan). */
    fun autoCheck(ctx: Context, onFound: (Release) -> Unit) {
        val p = prefs(ctx)
        if (System.currentTimeMillis() - p.getLong("last", 0L) < AUTO_INTERVAL_MS) return
        check(ctx, false, onFound)
    }

    /** [manual] = true: hasil "sudah terbaru" dan galat ditampilkan; false: diam-diam. */
    fun check(ctx: Context, manual: Boolean, onFound: ((Release) -> Unit)? = null) {
        val s = state
        if (s is State.Checking || s is State.Downloading) return
        if (s is State.Downloaded && !isNewer(s.r.tag, installedVersion(ctx))) post(State.Idle) else if (s is State.Downloaded) return
        val app = ctx.applicationContext
        val before = state
        if (manual) post(State.Checking)
        Thread {
            try {
                val r = fetchLatest()
                prefs(app).edit().putLong("last", System.currentTimeMillis()).apply()
                if (r == null || !isNewer(r.tag, installedVersion(app))) {
                    post(if (manual) State.UpToDate else if (before is State.Idle) State.Idle else before)
                    return@Thread
                }
                val f = File(dir(app), apkName(r.tag))
                val ready = f.exists() && (r.size <= 0 || f.length() == r.size)
                if (ready) post(State.Downloaded(r, f)) else post(State.Available(r))
                val p = prefs(app)
                if (p.getString("ignored", null) != r.tag && p.getString("notified", null) != r.tag) main.post { onFound?.invoke(r) }
            } catch (e: Exception) {
                LogRecorder.d("Updater", "cek gagal", e)
                post(if (manual) State.Error(e.message ?: e.javaClass.simpleName, null) else before)
            }
        }.start()
    }

    private fun fetchLatest(): Release? {
        val c = URL(API).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000; c.readTimeout = 15000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "GeezLauncher")
            if (c.responseCode == 404) return null          // belum ada release
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val assets = j.optJSONArray("assets")
            var url: String? = null; var size = 0L; var sha: String? = null
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name")
                if (url == null && name.endsWith(".apk", true)) {
                    url = a.optString("browser_download_url"); size = a.optLong("size")
                } else if (sha == null && name.endsWith(".apk.sha256", true)) {
                    sha = a.optString("browser_download_url").ifEmpty { null }
                }
            }
            if (url.isNullOrEmpty()) throw IllegalStateException(I18n.t("upd.no_apk"))
            val notes = j.optString("body").replace(Regex("(?m)^#+\\s*"), "").trim().take(600)
            return Release(j.getString("tag_name"), notes, url, size, sha)
        } finally { c.disconnect() }
    }

    /** Tandai popup untuk rilis ini sudah dimunculkan agar tidak muncul berulang tiap cek. */
    fun markNotified(ctx: Context, r: Release) {
        prefs(ctx).edit().putString("notified", r.tag).apply()
    }

    // ───────── abaikan ─────────

    fun ignore(ctx: Context, r: Release) {
        prefs(ctx).edit().putString("ignored", r.tag).apply()
        post(State.Idle)
    }

    // ───────── unduh ─────────

    fun download(ctx: Context, r: Release) {
        if (state is State.Downloading) return
        val app = ctx.applicationContext
        val my = ++gen
        fun emit(st: State) { if (gen == my) post(st) }
        post(State.Downloading(r, 0L, r.size))
        Thread {
            val d = dir(app)
            d.listFiles()?.forEach { if (it.name != apkName(r.tag) && !it.name.endsWith(".part$my")) it.delete() }
            val finalFile = File(d, apkName(r.tag))
            val part = File(d, finalFile.name + ".part$my")
            var c: HttpURLConnection? = null
            try {
                c = URL(r.apkUrl).openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 20000
                c.instanceFollowRedirects = true
                c.setRequestProperty("User-Agent", "GeezLauncher")
                if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
                val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
                var done = 0L
                var lastPost = 0L
                c.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            if (gen != my) throw InterruptedException()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            val now = SystemClock.uptimeMillis()
                            if (now - lastPost > 120) { lastPost = now; emit(State.Downloading(r, done, total)) }
                        }
                    }
                }
                if (total > 0 && part.length() != total) throw IllegalStateException(I18n.t("upd.incomplete"))
                // bila rilis menyertakan checksum, unduhan harus cocok sebelum bisa dipasang
                r.shaUrl?.let { u ->
                    val want = fetchText(u).trim().split(Regex("\\s+")).firstOrNull().orEmpty().lowercase()
                    if (want.length != 64 || want != sha256(part)) throw IllegalStateException(I18n.t("upd.hash_bad"))
                }
                if (gen != my) { part.delete(); return@Thread }
                finalFile.delete()
                if (!part.renameTo(finalFile)) throw IllegalStateException("rename gagal")
                emit(State.Downloaded(r, finalFile))
            } catch (e: InterruptedException) {
                part.delete()        // dibatalkan: status sudah dikembalikan oleh cancelDownload()
            } catch (e: Exception) {
                LogRecorder.d("Updater", "unduh gagal", e)
                part.delete()
                emit(State.Error(e.message ?: e.javaClass.simpleName, r))
            } finally { c?.disconnect() }
        }.start()
    }

    private fun fetchText(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000; c.readTimeout = 15000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "GeezLauncher")
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun sha256(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Hentikan unduhan sekarang juga: status langsung kembali ke "tersedia", tombol Download aktif lagi. */
    fun cancelDownload() {
        val s = state
        if (s is State.Downloading) { gen++; post(State.Available(s.r)) }
    }

    // ───────── pasang ─────────

    /** false bila izin "pasang aplikasi dari sumber ini" belum diberikan (pengaturannya dibuka). */
    fun install(act: Activity, file: File): Boolean {
        if (!act.packageManager.canRequestPackageInstalls()) {
            act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}")))
            return false
        }
        val uri = FileProvider.getUriForFile(act, "${act.packageName}.fileprovider", file)
        act.startActivity(Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        return true
    }
}
