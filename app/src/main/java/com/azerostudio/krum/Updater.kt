package com.azerostudio.krum

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Updater dalam app Krum (v1.5.0+): cek GitHub Releases
 * azerodesign/krum, download APK asset dengan progress,
 * verifikasi package + versionCode lebih tinggi + tanda tangan
 * (cert SHA-256 harus sama dengan yang terpasang DAN pin di bawah),
 * lalu serahkan ke installer sistem via FileProvider.
 *
 * Batas jujur: update in-app baru bekerja MULAI versi yang memuat
 * updater ini (v1.5.0). Versi <= v1.4.0 tidak punya updater dan
 * tanda tangannya beda-beda tiap rilis, jadi naik ke v1.5.0 harus
 * manual (kemungkinan uninstall dulu). Mulai v1.5.0 semua rilis
 * ditandatangani keystore stabil yang sama (CI via GitHub Secrets,
 * build lokal via env yang sama) supaya update in-app mulus.
 *
 * Auto-check: maks 1x/24 jam saat app dibuka (lihat AppState),
 * notifikasi hanya kalau izin notifikasi diberikan.
 */
object KrumUpdater {
    private const val LATEST_URL =
        "https://api.github.com/repos/azerodesign/krum/releases/latest"
    private const val PACKAGE = "com.azerostudio.krum"

    /** Pin cert keystore stabil Krum (mulai v1.5.0). APK update yang
     *  cert-nya beda dari ini DITOLAK sebelum installer dibuka. */
    const val EXPECTED_CERT_SHA256 =
        "86da1351c62d7a82afe47f1d2b737685ec43a6ed0bed14ef011fbef95cc1bbec"

    private const val PREFS = "krum_update"
    private const val KEY_LAST_CHECK = "last_check_ms"
    private const val KEY_LAST_NOTIFIED = "last_notified_tag"
    const val AUTO_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

    data class Release(
        val tag: String,          // mis. "v1.6.0"
        val name: String,         // judul rilis
        val notes: String,        // catatan rilis (body)
        val apkUrl: String,
        val apkName: String,
        val sizeBytes: Long,
        val htmlUrl: String,
        val publishedAt: String,
    )

    data class Progress(val pct: Int, val doneBytes: Long, val totalBytes: Long)

    fun currentVersionName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    fun currentVersionCode(ctx: Context): Long = runCatching {
        versionCodeOf(ctx.packageManager.getPackageInfo(ctx.packageName, 0))
    }.getOrDefault(0L)

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
        else info.versionCode.toLong()

    private fun parseVer(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V")
            .split(".", "-", "+")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }

    /** true kalau [remote] (tag/versionName) lebih baru dari [current]. */
    fun isNewer(remote: String, current: String): Boolean {
        val r = parseVer(remote); val c = parseVer(current)
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }; val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    // ---------------------------------------------------------- auto-check

    fun shouldAutoCheck(ctx: Context): Boolean {
        val last = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK, 0L)
        return System.currentTimeMillis() - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun lastCheckMs(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK, 0L)

    private fun markChecked(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    // --------------------------------------------------------------- check

    /**
     * Cek rilis terbaru. Callback dipanggil dari background thread;
     * pemanggil yang post ke main thread. Error selalu jujur:
     * jaringan, HTTP, asset APK tidak ada.
     */
    fun check(ctx: Context, onResult: (Release?, String?) -> Unit) {
        Thread {
            try {
                val conn = URL(LATEST_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000; conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "Krum-Updater")
                when (val code = conn.responseCode) {
                    404 -> {
                        markChecked(ctx)
                        onResult(null, "Belum ada rilis di GitHub (404).")
                        return@Thread
                    }
                    403, 429 -> {
                        onResult(null, "GitHub membatasi permintaan (HTTP $code, rate limit). Coba lagi nanti.")
                        return@Thread
                    }
                    !in 200..299 -> {
                        onResult(null, "Server update menjawab HTTP $code.")
                        return@Thread
                    }
                }
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                val tag = json.optString("tag_name")
                var apkUrl = ""; var apkName = ""; var apkSize = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = a.optString("browser_download_url")
                        apkName = name
                        apkSize = a.optLong("size", 0L)
                        // Utamakan asset krum-*.apk kalau ada beberapa.
                        if (name.startsWith("krum-", ignoreCase = true)) break
                    }
                }
                markChecked(ctx)
                when {
                    tag.isBlank() ->
                        onResult(null, "Respons GitHub tidak berisi tag rilis.")
                    apkUrl.isBlank() ->
                        onResult(null, "Rilis $tag ditemukan tapi tidak ada asset APK-nya. Update manual lewat halaman Releases.")
                    else -> onResult(
                        Release(
                            tag = tag,
                            name = json.optString("name").ifBlank { tag },
                            notes = json.optString("body").trim(),
                            apkUrl = apkUrl,
                            apkName = apkName,
                            sizeBytes = apkSize,
                            htmlUrl = json.optString("html_url"),
                            publishedAt = json.optString("published_at"),
                        ), null,
                    )
                }
            } catch (e: Exception) {
                onResult(null, "Gagal cek update (jaringan?): ${e.message ?: e.javaClass.simpleName}")
            }
        }.start()
    }

    // ------------------------------------------------------------ download

    /**
     * Download APK ke cache dengan progress, lalu verifikasi:
     * package harus Krum, versionCode harus LEBIH TINGGI dari yang
     * terpasang, cert tanda tangan harus sama dengan pin + terpasang.
     * Callback dari background thread.
     */
    fun download(
        ctx: Context,
        release: Release,
        onProgress: (Progress) -> Unit,
        onDone: (File?, String?) -> Unit,
    ) {
        Thread {
            try {
                val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
                val out = File(dir, "krum-update.apk")
                val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
                conn.connectTimeout = 15_000; conn.readTimeout = 30_000
                conn.setRequestProperty("User-Agent", "Krum-Updater")
                conn.instanceFollowRedirects = true
                if (conn.responseCode !in 200..299) {
                    onDone(null, "Download gagal: server menjawab HTTP ${conn.responseCode}.")
                    return@Thread
                }
                val total = conn.contentLengthLong
                    .takeIf { it > 0 } ?: release.sizeBytes
                var done = 0L; var lastPct = -1
                onProgress(Progress(0, 0L, total))
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n); done += n
                            val pct = if (total > 0)
                                (done * 100 / total).toInt().coerceIn(0, 100) else -1
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(Progress(pct, done, total))
                            }
                        }
                    }
                }
                if (done == 0L) {
                    onDone(null, "Download kosong (0 byte). Coba lagi.")
                    return@Thread
                }
                onProgress(Progress(100, done, if (total > 0) total else done))

                // --- verifikasi sebelum installer dibuka ---
                val flags = if (Build.VERSION.SDK_INT >= 28)
                    PackageManager.GET_SIGNING_CERTIFICATES
                else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
                val info = ctx.packageManager.getPackageArchiveInfo(out.absolutePath, flags)
                val curCode = currentVersionCode(ctx)
                when {
                    info == null ->
                        onDone(null, "File yang diunduh bukan APK valid.")
                    info.packageName != PACKAGE ->
                        onDone(null, "Package APK salah: ${info.packageName} (harus $PACKAGE). Update dibatalkan.")
                    versionCodeOf(info) <= curCode ->
                        onDone(null, "Versi APK (${info.versionName}, code ${versionCodeOf(info)}) tidak lebih baru dari yang terpasang (code $curCode). Update dibatalkan.")
                    else -> {
                        val apkCert = certSha256(info)
                        val installedCert = runCatching {
                            certSha256(ctx.packageManager.getPackageInfo(ctx.packageName, flags))
                        }.getOrNull()
                        when {
                            apkCert == null ->
                                onDone(null, "Tanda tangan APK tidak bisa dibaca. Update dibatalkan.")
                            apkCert != EXPECTED_CERT_SHA256 ->
                                onDone(null, "Tanda tangan APK tidak cocok dengan pin Krum. Update dibatalkan demi keamanan.")
                            installedCert != null && apkCert != installedCert ->
                                onDone(null, "Tanda tangan APK beda dari Krum yang terpasang, installer pasti menolak. Uninstall Krum lama dulu, lalu install APK ini manual.")
                            else -> onDone(out, null)
                        }
                    }
                }
            } catch (e: Exception) {
                onDone(null, "Download gagal (jaringan?): ${e.message ?: e.javaClass.simpleName}")
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun certSha256(info: PackageInfo): String? {
        val bytes: ByteArray = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                ?: return null
        } else {
            info.signatures?.firstOrNull()?.toByteArray() ?: return null
        }
        return MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }

    // ------------------------------------------------------------- install

    /**
     * Serahkan APK terverifikasi ke installer sistem via FileProvider.
     * Mengembalikan pesan error, atau null kalau installer terbuka.
     * Kalau izin "install aplikasi tidak dikenal" belum ada, buka
     * layar pengaturannya dan jelaskan langkah berikutnya.
     */
    fun install(ctx: Context, apk: File): String? {
        if (Build.VERSION.SDK_INT >= 26 &&
            !ctx.packageManager.canRequestPackageInstalls()
        ) {
            runCatching {
                ctx.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${ctx.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return "Izinkan dulu \"Install aplikasi tidak dikenal\" untuk Krum di layar yang baru dibuka, lalu tekan Download & install lagi."
        }
        val uri = FileProvider.getUriForFile(
            ctx, "${ctx.packageName}.fileprovider", apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { ctx.startActivity(intent); null }
            .getOrElse { "Installer tidak bisa dibuka: ${it.message ?: it.javaClass.simpleName}" }
    }

    // ---------------------------------------------------------- notifikasi

    /**
     * Notifikasi "update tersedia" — hanya kalau izin notifikasi
     * diberikan (Android 13+), dan hanya sekali per tag rilis.
     */
    fun notifyUpdateAvailable(ctx: Context, release: Release) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED, null) == release.tag) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return // hormati izin: tanpa izin, tidak ada notifikasi

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "krum_updates"
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Pembaruan Krum", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Notifikasi kalau versi Krum baru tersedia" },
        )
        val open = Intent(ctx, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_UPDATE, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, 1001, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = Notification.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_krum_mark)
            .setColor(0xFFE07A2F.toInt()) // ember-orange v1.7.0
            .setContentTitle("Krum ${release.tag} tersedia")
            .setContentText("Tap buat lihat catatan rilis dan update dari dalam app.")
            .setStyle(
                Notification.BigTextStyle().bigText(
                    "Versi baru Krum ${release.tag} sudah rilis. " +
                        "Tap buat buka Pairing / Pengaturan, lalu Download & install.",
                ),
            )
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching {
            nm.notify(1001, notif)
            prefs.edit().putString(KEY_LAST_NOTIFIED, release.tag).apply()
        }
    }
}
