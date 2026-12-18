package com.ian.geezlauncher

import android.content.Context

/** Bahasa yang didukung. Urutan = indeks kolom di tabel terjemahan. */
enum class Lang(val code: String, val native: String) {
    ID("id", "Bahasa Indonesia"),
    JV("jv", "Basa Jawa"),
    JA("ja", "日本語"),
    JA_ROMAJI("ja-Latn", "Nihongo (Romaji)"),
    EN("en", "English")
}

/**
 * Terjemahan sederhana tanpa resource XML: `I18n.t("kunci", arg0, arg1)`; `{0}`, `{1}` diganti argumen.
 * Kunci yang tidak ditemukan mengembalikan kuncinya sendiri; teks kosong jatuh ke bahasa Indonesia.
 */
object I18n {
    private const val PREFS = "i18n"

    @Volatile var current: Lang = Lang.ID
        private set

    fun init(ctx: Context) {
        val code = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lang", null)
        current = Lang.values().firstOrNull { it.code == code } ?: Lang.ID
    }

    fun set(ctx: Context, l: Lang) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lang", l.code).apply()
        current = l
    }

    fun t(key: String, vararg args: Any?): String {
        val row = TABLE[key] ?: return key
        var s = row[current.ordinal].ifEmpty { row[0] }
        for (i in args.indices) s = s.replace("{" + i + "}", args[i].toString())
        return s
    }

    /** Seperti [t], tetapi memakai [fallback] bila kunci tidak ada. */
    fun tOr(key: String, fallback: String): String {
        val row = TABLE[key] ?: return fallback
        return row[current.ordinal].ifEmpty { fallback }
    }

    private fun r(vararg v: String): Array<String> = arrayOf(*v)

    // urutan kolom: id, jv, ja, ja-Latn (romaji), en
    private val TABLE: Map<String, Array<String>> = hashMapOf(
        "common.delete" to r("Hapus", "Busak", "削除", "Sakujo", "Delete"),
        "common.cancel" to r("Batal", "Batal", "キャンセル", "Kyanseru", "Cancel"),
        "common.back" to r("Kembali", "Bali", "戻る", "Modoru", "Back"),
        "common.search_app" to r("Cari aplikasi", "Goleki aplikasi", "アプリを検索", "Apuri o kensaku", "Search apps"),
        "common.copy" to r("Salin", "Salin", "コピー", "Kopī", "Copy"),
        "common.share" to r("Bagikan", "Bagekna", "共有", "Kyōyū", "Share"),
        "common.size" to r("Ukuran", "Ukuran", "サイズ", "Saizu", "Size"),
        "common.strength" to r("Kekuatan", "Kekuwatan", "強さ", "Tsuyosa", "Strength"),
        "apps.cant_open" to r("Tidak bisa dibuka", "Ora bisa dibuka", "開けません", "Akemasen", "Can't open"),
        "apps.title" to r("Aplikasi", "Aplikasi", "アプリ", "Apuri", "Apps"),
        "apps.loading" to r("Memuat…", "Lagi dimuat…", "読み込み中…", "Yomikomi-chū…", "Loading…"),
        "apps.count" to r("{0} aplikasi terpasang", "{0} aplikasi wis dipasang", "{0}個のアプリがインストール済み", "{0}-ko no apuri ga insutōru-zumi", "{0} apps installed"),
        "apps.has_gesture" to r("Ada gestur", "Ana gestur", "ジェスチャーあり", "Jesuchā ari", "Has gesture"),
        "apps.gesture" to r("Gestur", "Gestur", "ジェスチャー", "Jesuchā", "Gesture"),
        "gc.max" to r("Maksimal {0} goresan", "Maksimal {0} goresan", "最大{0}ストロークまで", "Saidai {0} sutorōku made", "Maximum {0} strokes"),
        "gc.hint" to r("Gambar gestur di sini · boleh beberapa goresan", "Gambar gestur ing kene · bisa pirang-pirang goresan", "ここにジェスチャーを描く · 複数ストローク可", "Koko ni jesuchā o kaku · fukusū sutorōku ka", "Draw a gesture here · multiple strokes allowed"),
        "launcher.not_found" to r("{0} tidak ditemukan", "{0} ora ketemu", "{0}が見つかりません", "{0} ga mitsukarimasen", "{0} not found"),
        "menu.title" to r("Menu", "Menu", "メニュー", "Menyū", "Menu"),
        "menu.wallpaper" to r("Wallpaper", "Wallpaper", "壁紙", "Kabegami", "Wallpaper"),
        "menu.widget" to r("Widget", "Widget", "ウィジェット", "Wijetto", "Widgets"),
        "menu.settings" to r("Pengaturan", "Setelan", "設定", "Settei", "Settings"),
        "wallpaper.unavailable" to r("Pemilih wallpaper tidak tersedia", "Pamilih wallpaper ora kasedhiya", "壁紙の選択アプリがありません", "Kabegami no sentaku apuri ga arimasen", "Wallpaper picker unavailable"),
        "widget.grid_full_hidden" to r("Grid penuh, sebagian widget disembunyikan", "Grid kebak, sawetara widget disdidhelikake", "グリッドがいっぱいで、一部のウィジェットは非表示です", "Guriddo ga ippai de, ichibu no wijetto wa hihyōji desu", "Grid is full, some widgets are hidden"),
        "widget.load_failed" to r("Gagal memuat widget ({0})", "Widget gagal dimuat ({0})", "ウィジェットを読み込めませんでした（{0}）", "Wijetto o yomikomemasen deshita ({0})", "Failed to load widget ({0})"),
        "widget.no_resize" to r("Widget ini tidak bisa diubah ukurannya", "Widget iki ora bisa diowahi ukurane", "このウィジェットはサイズを変更できません", "Kono wijetto wa saizu o henkō dekimasen", "This widget can't be resized"),
        "widget.fallback_name" to r("Widget {0}", "Widget {0}", "ウィジェット {0}", "Wijetto {0}", "Widget {0}"),
        "widget.none" to r("Belum ada widget di layar.", "Durung ana widget ing layar.", "画面にウィジェットはまだありません。", "Gamen ni wijetto wa mada arimasen.", "No widgets on screen yet."),
        "widget.count" to r("{0} widget di layar. Tekan-tahan lalu geser widget untuk memindahkan atau membuangnya.", "{0} widget ing layar. Pencet lan tahan, banjur geser widget kanggo mindhah utawa mbuwang.", "画面に{0}個のウィジェットがあります。長押ししてドラッグすると、移動または削除できます。", "Gamen ni {0}-ko no wijetto ga arimasu. Naga-oshi shite doraggu suru to, idō mata wa sakujo dekimasu.", "{0} widgets on screen. Press and hold, then drag a widget to move or remove it."),
        "widget.add" to r("Tambah widget", "Tambah widget", "ウィジェットを追加", "Wijetto o tsuika", "Add widget"),
        "widget.grid_full" to r("Grid penuh. Hapus widget atau perbesar grid di Pengaturan.", "Grid kebak. Busak widget utawa gedhekna grid ing Setelan.", "グリッドがいっぱいです。ウィジェットを削除するか、設定でグリッドを大きくしてください。", "Guriddo ga ippai desu. Wijetto o sakujo suru ka, settei de guriddo o ōkiku shite kudasai.", "Grid is full. Remove a widget or enlarge the grid in Settings."),
        "widget.cant_install" to r("Widget ini tidak bisa dipasang ({0})", "Widget iki ora bisa dipasang ({0})", "このウィジェットは追加できません（{0}）", "Kono wijetto wa tsuika dekimasen ({0})", "This widget can't be added ({0})"),
        "widget.confirm_delete" to r("Hapus widget {0}?", "Busak widget {0}?", "ウィジェット「{0}」を削除しますか？", "Wijetto {0} o sakujo shimasu ka?", "Delete widget {0}?"),
        "widget.unavailable" to r("Widget tidak tersedia", "Widget ora kasedhiya", "ウィジェットは利用できません", "Wijetto wa riyō dekimasen", "Widget unavailable"),
        "reg.reset" to r("Ulangi dari awal", "Baleni saka wiwitan", "最初からやり直す", "Saisho kara yarinaosu", "Start over"),
        "reg.undo" to r("Urungkan goresan terakhir", "Batalna goresan pungkasan", "最後のストロークを取り消す", "Saigo no sutorōku o torikesu", "Undo last stroke"),
        "reg.save" to r("Simpan gestur", "Simpen gestur", "ジェスチャーを保存", "Jesuchā o hozon", "Save gesture"),
        "reg.pick" to r("Pilih aplikasi", "Pilih aplikasi", "アプリを選択", "Apuri o sentaku", "Choose app"),
        "reg.sub_for" to r("Untuk {0} · boleh beberapa goresan", "Kanggo {0} · bisa pirang-pirang goresan", "{0}用 · 複数ストローク可", "{0}-yō · fukusū sutorōku ka", "For {0} · multiple strokes allowed"),
        "reg.sub" to r("Boleh beberapa goresan, mis. G lalu T", "Bisa pirang-pirang goresan, upamane G banjur T", "複数ストロークも可（例：Gの次にT）", "Fukusū sutorōku mo ka (rei: G no tsugi ni T)", "Multiple strokes allowed, e.g. G then T"),
        "reg.title" to r("Daftarkan gestur", "Daftarna gestur", "ジェスチャーを登録", "Jesuchā o tōroku", "Register gesture"),
        "reg.none" to r("Belum ada goresan", "Durung ana goresan", "ストロークがまだありません", "Sutorōku ga mada arimasen", "No strokes yet"),
        "reg.short" to r("{0} goresan · terlalu pendek, gambar lebih besar", "{0} goresan · cendhak banget, gambar sing luwih gedhe", "{0}ストローク · 短すぎます。もっと大きく描いてください", "{0} sutorōku · mijikasugimasu. Motto ōkiku egaite kudasai", "{0} strokes · too short, draw it bigger"),
        "reg.ok" to r("{0} goresan · jumlah dan urutan goresan harus sama saat dipakai", "{0} goresan · cacah lan urutane goresan kudu padha nalika dipakai", "{0}ストローク · 使うときはストロークの数と順序を同じにしてください", "{0} sutorōku · tsukau toki wa sutorōku no kazu to junjo o onaji ni shite kudasai", "{0} strokes · the number and order of strokes must match when used"),
        "reg.similar" to r("Terlalu mirip dengan gestur untuk {0}. Gambar yang berbeda.", "Mirip banget karo gestur kanggo {0}. Gambar sing beda.", "{0}のジェスチャーと似すぎています。別の形にしてください。", "{0} no jesuchā to nisugite imasu. Betsu no katachi ni shite kudasai.", "Too similar to the gesture for {0}. Draw something different."),
        "rg.title" to r("Gestur terdaftar", "Gestur sing wis didaftar", "登録済みジェスチャー", "Tōroku-zumi jesuchā", "Registered gestures"),
        "rg.sub" to r("Coretan untuk membuka aplikasi", "Coretan kanggo mbukak aplikasi", "アプリを開く手書きの形", "Apuri o hiraku tegaki no katachi", "Doodles that open apps"),
        "rg.empty" to r("Belum ada gestur. Daftarkan satu untuk membuka aplikasi dengan coretan, boleh beberapa goresan.", "Durung ana gestur. Daftarna siji kanggo mbukak aplikasi nganggo coretan, bisa pirang-pirang goresan.", "ジェスチャーはまだありません。手書きでアプリを開くために1つ登録しましょう（複数ストローク可）。", "Jesuchā wa mada arimasen. Tegaki de apuri o hiraku tame ni hitotsu tōroku shimashō (fukusū sutorōku ka).", "No gestures yet. Register one to open an app with a doodle, multiple strokes allowed."),
        "rg.strokes" to r("{0} goresan", "{0} goresan", "{0}ストローク", "{0} sutorōku", "{0} strokes"),
        "rg.delete_desc" to r("Hapus gestur {0}", "Busak gestur {0}", "{0}のジェスチャーを削除", "{0} no jesuchā o sakujo", "Delete gesture {0}"),
        "rg.confirm" to r("Hapus gestur untuk {0}?", "Busak gestur kanggo {0}?", "{0}のジェスチャーを削除しますか？", "{0} no jesuchā o sakujo shimasu ka?", "Delete the gesture for {0}?"),
        "rg.link_none" to r("Belum ada · daftarkan coretan untuk membuka aplikasi", "Durung ana · daftarna coretan kanggo mbukak aplikasi", "まだありません · 手書きでアプリを開くには登録してください", "Mada arimasen · Tegaki de apuri o hiraku ni wa tōroku shite kudasai", "None yet · register a doodle to open apps"),
        "rg.link_count" to r("{0} gestur · lihat animasi garis dan kelola", "{0} gestur · deleng animasi garis lan kelola", "{0}件 · 線のアニメーションを見る／管理", "{0}-ken · Sen no animēshon o miru / kanri", "{0} gestures · view line animation and manage"),
        "tab.gesture" to r("Gestur", "Gestur", "ジェスチャー", "Jesuchā", "Gestures"),
        "tab.display" to r("Tampilan", "Tampilan", "表示", "Hyōji", "Display"),
        "tab.system" to r("Sistem", "Sistem", "システム", "Shisutemu", "System"),
        "set.title" to r("Pengaturan", "Setelan", "設定", "Settei", "Settings"),
        "set.sub" to r("Jejak, gestur, dan perilaku launcher", "Jejak, gestur, lan cara kerja launcher", "軌跡・ジェスチャー・ランチャーの動作", "Kiseki, jesuchā, ranchā no dōsa", "Trails, gestures and launcher behavior"),
        "trail.title" to r("Jejak gestur", "Jejak gestur", "ジェスチャーの軌跡", "Jesuchā no kiseki", "Gesture trail"),
        "trail.link_sub" to r("{0} · efek saat kamu menggambar di layar utama", "{0} · efek nalika sampeyan nggambar ing layar utama", "{0} · ホーム画面で描くときのエフェクト", "{0} · Hōmu gamen de kaku toki no efekuto", "{0} · effect while you draw on the home screen"),
        "trail.try" to r("Coba gambar di sini", "Coba nggambar ing kene", "ここで描いてみよう", "Koko de egaite miyō", "Try drawing here"),
        "trail.pick" to r("Ketuk gaya untuk memakainya", "Ketok gaya kanggo nganggo", "タップしてスタイルを選ぶ", "Tappu shite sutairu o erabu", "Tap a style to use it"),
        "sens.title" to r("Ketepatan gestur", "Ketepatan gestur", "ジェスチャーの精度", "Jesuchā no seido", "Gesture accuracy"),
        "sens.strict" to r("Ketat", "Ketat", "厳しい", "Kibishii", "Strict"),
        "sens.balanced" to r("Seimbang", "Imbang", "標準", "Hyōjun", "Balanced"),
        "sens.loose" to r("Longgar", "Longgar", "ゆるい", "Yurui", "Loose"),
        "sens.desc" to r("Makin longgar, coretan yang kurang rapi tetap dikenali (risiko salah buka naik).", "Saya longgar, coretan sing kurang rapi isih dikenali (risiko salah mbukak mundhak).", "ゆるくするほど、雑な手書きでも認識されます（誤って開くリスクが上がります）。", "Yuruku suru hodo, zatsu na tegaki demo ninshiki saremasu (ayamatte hiraku risuku ga agarimasu).", "The looser it is, the messier doodles are still recognized (higher risk of opening the wrong app)."),
        "gap.title" to r("Jeda antar goresan", "Jeda antarane goresan", "ストローク間の待ち時間", "Sutorōku-kan no machi jikan", "Pause between strokes"),
        "gap.unit" to r("{0} dtk", "{0} dtk", "{0}秒", "{0}-byō", "{0} s"),
        "gap.desc" to r("Waktu menunggu goresan berikutnya sebelum gestur dibaca. Perpanjang jika gestur banyak goresan sering terpotong.", "Wektu ngenteni goresan sabanjure sadurunge gestur diwaca. Dawakna yen gestur sing akeh goresane kerep kepotong.", "次のストロークを待つ時間です。ストロークの多いジェスチャーが途中で切れるときは長くしてください。", "Tsugi no sutorōku o matsu jikan desu. Sutorōku no ōi jesuchā ga tochū de kireru toki wa nagaku shite kudasai.", "How long to wait for the next stroke before the gesture is read. Increase it if multi-stroke gestures get cut off."),
        "grid.title" to r("Tata letak widget", "Tata letak widget", "ウィジェットのレイアウト", "Wijetto no reiauto", "Widget layout"),
        "grid.cols" to r("Kolom", "Kolom", "列", "Retsu", "Columns"),
        "grid.rows" to r("Baris", "Baris", "行", "Gyō", "Rows"),
        "grid.bg" to r("Latar semi-transparan di belakang widget (0 = mati)", "Latar semi-transparan ing mburi widget (0 = mati)", "ウィジェット背面の半透明の背景（0 = オフ）", "Wijetto haimen no hantōmei no haikei (0 = ofu)", "Semi-transparent background behind widgets (0 = off)"),
        "scrim.title" to r("Gradasi bilah sistem", "Gradasi bilah sistem", "システムバーのグラデーション", "Shisutemu bā no guradēshon", "System bar gradient"),
        "scrim.desc" to r("Tambahkan bayangan gelap di bawah ikon status bar / navigasi supaya tetap terlihat di wallpaper cerah.", "Tambahake bayangan peteng ing ngisor ikon status bar / navigasi supaya tetep katon ing wallpaper padhang.", "ステータスバー／ナビゲーションのアイコンの下に暗い影を付け、明るい壁紙でも見やすくします。", "Sutētasu bā / nabigēshon no aikon no shita ni kurai kage o tsuke, akarui kabegami demo miyasuku shimasu.", "Adds a dark shadow under the status bar / navigation icons so they stay visible on bright wallpapers."),
        "scrim.top" to r("Status bar (atas)", "Status bar (ndhuwur)", "ステータスバー（上）", "Sutētasu bā (ue)", "Status bar (top)"),
        "scrim.bottom" to r("Navigasi (bawah)", "Navigasi (ngisor)", "ナビゲーション（下）", "Nabigēshon (shita)", "Navigation (bottom)"),
        "dim.title" to r("Redupkan layar saat gestur", "Redupake layar nalika gestur", "ジェスチャー中に画面を暗くする", "Jesuchā-chū ni gamen o kuraku suru", "Dim screen during gestures"),
        "dim.desc" to r("Layar memudar gelap perlahan begitu kamu mulai menggambar, lalu terang lagi setelah gestur selesai.", "Layar alon-alon dadi peteng nalika sampeyan wiwit nggambar, banjur padhang maneh sawise gestur rampung.", "描き始めると画面がゆっくり暗くなり、ジェスチャーが終わると元の明るさに戻ります。", "Kakihajimeru to gamen ga yukkuri kuraku nari, jesuchā ga owaru to moto no akarusa ni modorimasu.", "The screen slowly fades dark when you start drawing, then brightens again when the gesture ends."),
        "dim.enable" to r("Aktifkan", "Aktifake", "オンにする", "On ni suru", "Enable"),
        "dim.fade" to r("Durasi fade", "Durasi fade", "フェードの長さ", "Fēdo no nagasa", "Fade duration"),
        "edge.title" to r("Edge light", "Edge light", "エッジライト", "Ejji raito", "Edge light"),
        "edge.desc" to r("Cahaya di sisi layar sebagai pengganti notifikasi. Pilih warna untuk tiap kejadian.", "Cahya ing pinggir layar minangka gantine notifikasi. Pilih warna kanggo saben kedadeyan.", "通知の代わりに画面の端が光ります。イベントごとに色を選べます。", "Tsūchi no kawari ni gamen no hashi ga hikarimasu. Ibento goto ni iro o erabemasu.", "A glow on the screen edge instead of notifications. Pick a color for each event."),
        "edge.error" to r("Gestur tidak dikenali", "Gestur ora dikenali", "ジェスチャーが認識されません", "Jesuchā ga ninshiki saremasen", "Gesture not recognized"),
        "edge.added" to r("Gestur berhasil ditambahkan", "Gestur kasil ditambahake", "ジェスチャーを追加しました", "Jesuchā o tsuika shimashita", "Gesture added"),
        "edge.try" to r("Coba", "Coba", "試す", "Tamesu", "Try"),
        "edge.custom" to r("Warna kustom (geser untuk memilih corak)", "Warna kustom (geser kanggo milih corak)", "カスタムカラー（スライドして色相を選ぶ）", "Kasutamu karā (suraido shite shisō o erabu)", "Custom color (slide to pick a hue)"),
        "log.title" to r("Rekam log", "Rekam log", "ログを記録", "Rogu o kiroku", "Record log"),
        "log.desc" to r("Untuk menelusuri masalah (mis. widget tidak muncul). Nyalakan, ulangi langkah yang bermasalah, lalu bagikan log-nya.", "Kanggo nelusuri masalah (upamane widget ora metu). Urupna, baleni langkah sing ana masalahe, banjur bagekna lognya.", "不具合の調査用です（例：ウィジェットが表示されない）。オンにして問題の操作を繰り返し、ログを共有してください。", "Fuguai no chōsa-yō desu (rei: wijetto ga hyōji sarenai). On ni shite mondai no sōsa o kurikaeshi, rogu o kyōyū shite kudasai.", "For tracking down problems (e.g. a widget not showing). Turn it on, repeat the problematic steps, then share the log."),
        "log.size" to r("Log tersimpan: {0} KB", "Log kesimpen: {0} KB", "保存済みログ：{0} KB", "Hozon-zumi rogu: {0} KB", "Saved log: {0} KB"),
        "log.preparing" to r("Menyiapkan log…", "Nyiapake log…", "ログを準備中…", "Rogu o junbi-chū…", "Preparing log…"),
        "log.share_chooser" to r("Bagikan log", "Bagekna log", "ログを共有", "Rogu o kyōyū", "Share log"),
        "log.copied" to r("Log disalin", "Log wis disalin", "ログをコピーしました", "Rogu o kopī shimashita", "Log copied"),
        "sys.apps" to r("Lihat semua aplikasi", "Deleng kabeh aplikasi", "すべてのアプリを見る", "Subete no apuri o miru", "View all apps"),
        "sys.apps_sub" to r("Cari dan buka aplikasi terpasang", "Goleki lan bukak aplikasi sing wis dipasang", "インストール済みのアプリを検索して開く", "Insutōru-zumi no apuri o kensaku shite hiraku", "Search and open installed apps"),
        "sys.default" to r("Jadikan launcher default", "Jadekna launcher standar", "デフォルトのランチャーにする", "Deforuto no ranchā ni suru", "Set as default launcher"),
        "sys.default_sub" to r("Buka pengaturan aplikasi layar utama", "Bukak setelan aplikasi layar utama", "ホームアプリの設定を開く", "Hōmu apuri no settei o hiraku", "Open home app settings"),
        "lang.title" to r("Bahasa", "Basa", "言語", "Gengo", "Language"),
        "lang.sub" to r("Pilih bahasa tampilan aplikasi", "Pilih basa kanggo tampilan aplikasi", "アプリの表示言語を選びます", "Apuri no hyōji gengo o erabimasu", "Choose the app's display language"),
        "about.title" to r("Tentang aplikasi", "Bab aplikasi", "アプリについて", "Apuri ni tsuite", "About"),
        "about.sub" to r("Versi, lisensi, dan cara kerja", "Versi, lisensi, lan cara kerja", "バージョン・ライセンス・仕組み", "Bājon, raisensu, shikumi", "Version, license and how it works"),
        "about.tagline" to r("Tanpa ikon. Tanpa drawer. Cukup gambar.", "Tanpa ikon. Tanpa drawer. Cukup nggambar.", "アイコンなし、ドロワーなし。描くだけ。", "Aikon nashi, dorowā nashi. Kaku dake.", "No icons. No drawer. Just draw."),
        "about.desc" to r("Geez Launcher membuka aplikasi lewat coretan gestur di layar utama. Gambar satu atau beberapa goresan, dan aplikasinya langsung terbuka.", "Geez Launcher mbukak aplikasi liwat coretan gestur ing layar utama. Gambar siji utawa pirang-pirang goresan, aplikasine langsung kebukak.", "Geez Launcherは、ホーム画面に描いたジェスチャーでアプリを開くランチャーです。1つまたは複数のストロークを描くだけで、アプリがすぐに開きます。", "Geez Launcher wa, hōmu gamen ni egaita jesuchā de apuri o hiraku ranchā desu. Hitotsu mata wa fukusū no sutorōku o kaku dake de, apuri ga sugu ni hirakimasu.", "Geez Launcher opens apps with gesture doodles drawn on the home screen. Draw one or more strokes and the app opens right away."),
        "about.how_title" to r("Cara kerja", "Cara kerja", "使い方", "Tsukaikata", "How it works"),
        "about.how1" to r("Daftarkan gestur untuk sebuah aplikasi di Pengaturan.", "Daftarna gestur kanggo aplikasi ing Setelan.", "設定でアプリにジェスチャーを登録します。", "Settei de apuri ni jesuchā o tōroku shimasu.", "Register a gesture for an app in Settings."),
        "about.how2" to r("Di layar utama, gambar goresan satu per satu.", "Ing layar utama, gambar goresan siji-siji.", "ホーム画面でストロークを1つずつ描きます。", "Hōmu gamen de sutorōku o hitotsu zutsu egakimasu.", "On the home screen, draw the strokes one by one."),
        "about.how3" to r("Setelah jeda sebentar, gestur dikenali dan aplikasi terbuka.", "Sawise jeda sedhela, gestur dikenali lan aplikasi kebukak.", "少し待つとジェスチャーが認識され、アプリが開きます。", "Sukoshi matsu to jesuchā ga ninshiki sare, apuri ga hirakimasu.", "After a short pause the gesture is recognized and the app opens."),
        "about.version" to r("Versi", "Versi", "バージョン", "Bājon", "Version"),
        "about.license" to r("Lisensi", "Lisensi", "ライセンス", "Raisensu", "License"),
        "about.platform" to r("Platform", "Platform", "プラットフォーム", "Purattofōmu", "Platform"),
        "wp.title" to r("Pilih widget", "Pilih widget", "ウィジェットを選択", "Wijetto o sentaku", "Choose widget"),
        "wp.search" to r("Cari widget", "Goleki widget", "ウィジェットを検索", "Wijetto o kensaku", "Search widgets"),
        "tt.sumi" to r("Tinta Sumi", "Tinta Sumi", "墨", "Sumi", "Sumi Ink"),
        "tt.ripple" to r("Riak Air", "Riak Banyu", "水の波紋", "Mizu no hamon", "Water Ripple"),
        "tt.neon" to r("Cahaya Neon", "Cahya Neon", "ネオン", "Neon", "Neon Glow"),
        "tt.ember" to r("Bara Api", "Bara Geni", "残り火", "Nokoribi", "Embers"),
        "tt.sparkle" to r("Kilau Bintang", "Kilau Lintang", "きらめく星", "Kirameku hoshi", "Star Sparkle"),
        "tt.aurora" to r("Aurora", "Aurora", "オーロラ", "Ōrora", "Aurora"),
        "tt.comet" to r("Komet", "Komet", "彗星", "Suisei", "Comet"),
        "tt.bubble" to r("Gelembung", "Gelembung", "シャボン玉", "Shabondama", "Bubbles"),
        "tt.lightning" to r("Petir", "Bledheg", "稲妻", "Inazuma", "Lightning"),
        "tt.sakura" to r("Sakura", "Sakura", "桜", "Sakura", "Sakura"),
        "tt.firefly" to r("Kunang-kunang", "Kunang-kunang", "蛍", "Hotaru", "Fireflies"),
        "tt.heart" to r("Hati", "Ati", "ハート", "Hāto", "Hearts"),
        "tt.pixel" to r("Piksel", "Piksel", "ピクセル", "Pikuseru", "Pixels"),
        "tt.matrix" to r("Hujan Digital", "Udan Digital", "デジタルレイン", "Dejitaru rein", "Digital Rain"),
        "tt.smoke" to r("Asap", "Kukus", "煙", "Kemuri", "Smoke"),
        "tt.snow" to r("Salju", "Salju", "雪", "Yuki", "Snow"),
        "tt.firework" to r("Kembang Api", "Kembang Api", "花火", "Hanabi", "Fireworks"),
        "tt.confetti" to r("Konfeti", "Konfeti", "紙吹雪", "Kamifubuki", "Confetti"),
        "tt.glitch" to r("Glitch", "Glitch", "グリッチ", "Guritchi", "Glitch"),
        "tt.helix" to r("DNA Heliks", "DNA Heliks", "DNAらせん", "DNA rasen", "DNA Helix"),
        "tt.constellation" to r("Rasi Bintang", "Rasi Lintang", "星座", "Seiza", "Constellation"),
        "tt.paw" to r("Jejak Kaki", "Tapak Sikil", "足あと", "Ashiato", "Paw Prints"),
        "tt.splatter" to r("Cipratan Cat", "Cipratan Cet", "ペンキ飛び散り", "Penki tobichiri", "Paint Splatter"),
        "tt.circuit" to r("Sirkuit", "Sirkuit", "回路", "Kairo", "Circuit"),
        "tt.rain" to r("Hujan", "Udan", "雨", "Ame", "Rain"),
        "tt.ice" to r("Kristal Es", "Kristal Es", "氷の結晶", "Kōri no kesshō", "Ice Crystals"),
        "tt.orbit" to r("Orbit Planet", "Orbit Planet", "惑星の軌道", "Wakusei no kidō", "Planet Orbit"),
        "tt.vortex" to r("Pusaran", "Pusaran", "渦", "Uzu", "Vortex"),
        "tt.watercolor" to r("Cat Air", "Cet Banyu", "水彩", "Suisai", "Watercolor"),
        "tt.chalk" to r("Kapur", "Kapur", "チョーク", "Chōku", "Chalk"),
        "tt.equalizer" to r("Equalizer", "Equalizer", "イコライザー", "Ikoraizā", "Equalizer"),
        "tt.crack" to r("Kaca Retak", "Kaca Retak", "ひび割れガラス", "Hibiware garasu", "Cracked Glass"),
        "tt.ribbon" to r("Pita Satin", "Pita Satin", "サテンリボン", "Saten ribon", "Satin Ribbon"),
        "tt.butterfly" to r("Kupu-kupu", "Kupu-kupu", "蝶", "Chō", "Butterflies"),
        "tt.hex" to r("Sarang Lebah", "Sarang Tawon", "ハニカム", "Hanikamu", "Honeycomb"),
        "tt.waterflow" to r("Aliran Air", "Aliran Banyu", "水の流れ", "Mizu no nagare", "Water Flow"),
        "upd.title" to r("Pembaruan", "Pembaruan", "アップデート", "Appudēto", "Updates"),
        "upd.current" to r("Versi terpasang v{0}", "Versi kapasang v{0}", "インストール済み v{0}", "Insutōru zumi v{0}", "Installed version v{0}"),
        "upd.uptodate" to r("Sudah versi terbaru (v{0})", "Wis versi paling anyar (v{0})", "最新バージョンです (v{0})", "Saishin bājon desu (v{0})", "You're up to date (v{0})"),
        "upd.check" to r("Cek pembaruan", "Cek pembaruan", "更新を確認", "Kōshin o kakunin", "Check for updates"),
        "upd.checking" to r("Memeriksa pembaruan…", "Lagi mriksa pembaruan…", "更新を確認中…", "Kōshin o kakunin-chū…", "Checking for updates…"),
        "upd.available" to r("Versi {0} tersedia", "Versi {0} kasedhiya", "バージョン {0} があります", "Bājon {0} ga arimasu", "Version {0} is available"),
        "upd.ignore" to r("Abaikan", "Anggep wae", "無視", "Mushi", "Ignore"),
        "upd.download" to r("Download", "Download", "ダウンロード", "Daunrōdo", "Download"),
        "upd.downloading" to r("Mengunduh {0}…", "Lagi ngunduh {0}…", "{0} をダウンロード中…", "{0} o daunrōdo-chū…", "Downloading {0}…"),
        "upd.downloaded" to r("{0} selesai diunduh", "{0} rampung diundhuh", "{0} のダウンロード完了", "{0} no daunrōdo kanryō", "{0} downloaded"),
        "upd.ready" to r("Siap dipasang.", "Siap dipasang.", "インストールできます。", "Insutōru dekimasu.", "Ready to install."),
        "upd.install" to r("Install", "Install", "インストール", "Insutōru", "Install"),
        "upd.later" to r("Nanti", "Mengko", "あとで", "Atode", "Later"),
        "upd.retry" to r("Coba lagi", "Coba maneh", "再試行", "Saishikō", "Retry"),
        "upd.error" to r("Gagal: {0}", "Gagal: {0}", "失敗しました: {0}", "Shippai shimashita: {0}", "Failed: {0}"),
        "upd.allow_install" to r("Izinkan Geez Launcher memasang aplikasi, lalu tekan Install lagi.", "Ijinke Geez Launcher masang aplikasi, banjur pencet Install maneh.", "Geez Launcherにアプリのインストールを許可してから、もう一度インストールを押してください。", "Geez Launcher ni apuri no insutōru o kyoka shite kara, mō ichido insutōru o oshite kudasai.", "Allow Geez Launcher to install apps, then tap Install again."),
        "upd.no_apk" to r("Release tidak memiliki file APK", "Release ora duwe file APK", "リリースにAPKがありません", "Rirīsu ni APK ga arimasen", "The release has no APK file"),
        "upd.incomplete" to r("Unduhan tidak lengkap", "Undhuhan ora lengkap", "ダウンロードが不完全です", "Daunrōdo ga fukanzen desu", "Download incomplete")
    )
}
