package com.azerostudio.krum

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import org.json.JSONObject

/**
 * Notifikasi kerja tim (v1.8.2, polling adaptif v1.8.3): foreground
 * service (tipe dataSync) yang polling status tugas gateway
 * (GET /sessions) tiap 8 detik saat ada sesi running/queued dan
 * 20 detik saat standby (error gateway: coba lagi 30 detik) selama
 * app sudah pairing, supaya owner tahu dari notifikasi Android
 * siapa (Muse ketua / jcode / opencode) lagi kerja + tahapnya, tanpa
 * harus membuka app.
 *
 * - Notifikasi ongoing (channel IMPORTANCE_LOW): daftar anggota yang
 *   lagi kerja + tahap terakhirnya; kalau semua standby, teks standby.
 *   Notifikasi ini wajib ada selama foreground service jalan.
 * - Notifikasi selesai/gagal (channel IMPORTANCE_DEFAULT): sekali per
 *   tugas saat status berubah running/queued -> done/failed (termasuk
 *   tugas yang selesai saat service sempat mati, lewat lastPollTs).
 *   Status + id yang sudah dinotifikasi disimpan persisten, dan poll
 *   pertama setelah install/update hanya seeding (tidak spam riwayat).
 * - Tap notifikasi membuka app (selesai/gagal langsung tab Sesi).
 * - Tanpa token pairing service tidak jalan / berhenti sendiri.
 * - Izin POST_NOTIFICATIONS (Android 13+) diminta MainActivity;
 *   tanpa izin, sistem menyembunyikan notifikasi selesai/gagal.
 *
 * Service dimulai dari MainActivity (foreground) / setelah pairing
 * berhasil — bukan dari boot receiver (pembatasan FGS Android baru).
 * START_STICKY: kalau sistem membunuh proses, service dihidupkan lagi;
 * kalau tetap mati, membuka app sekali menghidupkannya kembali.
 */
class TeamWatchService : Service() {

    @Volatile private var running = false
    private var thread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
        startForegroundCompat(ongoingNotification("Memantau status tim Krum…", standby = true))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) {
            running = true
            thread = Thread({ pollLoop() }, "krum-team-watch").apply { isDaemon = true; start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        thread?.interrupt()
        super.onDestroy()
    }

    private fun startForegroundCompat(notif: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ONGOING, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ONGOING, notif)
        }
    }

    private fun pollLoop() {
        while (running) {
            val delayMs = try {
                pollOnce()
            } catch (_: Exception) {
                POLL_ERROR_MS
            }
            if (!running) break
            try {
                Thread.sleep(delayMs)
            } catch (_: InterruptedException) {
                break
            }
        }
    }

    /** Jeda sebelum poll berikutnya (adaptif, lihat POLL_*_MS). */
    private fun pollOnce(): Long {
        val prefs = getSharedPreferences("krum", Context.MODE_PRIVATE)
        val token = TokenStore.read(this, "gateway")
        val addr = prefs.getString("gateway_addr", "") ?: ""
        if (token.isBlank() || addr.isBlank()) {
            // Pairing dicabut / belum pairing: berhenti, jangan polling kosong.
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            running = false
            return POLL_STANDBY_MS // tidak dipakai: loop berhenti
        }
        val sessions = try {
            KrumGatewayClient(addr, token).sessions()
        } catch (_: Exception) {
            notifyOngoing("Tidak bisa hubungi gateway — dicoba lagi otomatis.", standby = true)
            return POLL_ERROR_MS
        }
        val working = handleSessions(sessions)
        return if (working) POLL_ACTIVE_MS else POLL_STANDBY_MS
    }

    /** true kalau ada sesi running/queued (poll berikutnya lebih rapat). */
    private fun handleSessions(sessions: List<GwSession>): Boolean {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seeded = prefs.getBoolean(KEY_SEEDED, false)
        val lastPollTs = prefs.getLong(KEY_LAST_POLL, 0L)
        val prev = try {
            JSONObject(prefs.getString(KEY_STATUSES, "{}") ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        val notified = (prefs.getStringSet(KEY_NOTIFIED, emptySet()) ?: emptySet()).toMutableSet()

        if (seeded) {
            for (s in sessions) {
                if (s.status != "done" && s.status != "failed") continue
                if (s.id in notified) continue
                val prevStatus = if (prev.has(s.id)) prev.optString(s.id) else null
                val transitioned = prevStatus == "running" || prevStatus == "queued" ||
                    // Selesai saat service mati: baru muncul + updatedAt
                    // setelah poll terakhir yang tercatat.
                    (prevStatus == null && s.updatedAt > lastPollTs)
                if (transitioned) {
                    notifyFinished(s)
                    notified.add(s.id)
                }
            }
        }

        val working = sessions.filter { it.status == "running" || it.status == "queued" }
        if (working.isEmpty()) {
            notifyOngoing("Tim standby — notifikasi muncul saat ada yang kerja.", standby = true)
        } else {
            val lines = working.map { s ->
                val tahap = s.preview.ifBlank { s.title }.replace(Regex("\\s+"), " ").trim()
                "${laneLabel(s.lane, s.mode)}: ${tahap.take(140)}"
            }
            val title = if (working.size == 1) {
                "${laneLabel(working[0].lane, working[0].mode)} lagi kerja"
            } else {
                "Tim Krum lagi kerja (${working.size} tugas)"
            }
            notifyOngoing(lines.joinToString("\n"), standby = false, title = title)
        }

        // Simpan status terakhir (maks sesi yang dilaporkan gateway)
        // + id yang sudah dinotifikasi (dipotong biar tidak membengkak).
        val next = JSONObject()
        for (s in sessions) next.put(s.id, s.status)
        val keepNotified = notified.filter { id -> sessions.any { it.id == id } }
            .takeLast(100).toSet()
        prefs.edit()
            .putBoolean(KEY_SEEDED, true)
            .putLong(KEY_LAST_POLL, System.currentTimeMillis())
            .putString(KEY_STATUSES, next.toString())
            .putStringSet(KEY_NOTIFIED, keepNotified)
            .apply()
        return working.isNotEmpty()
    }

    private fun laneLabel(lane: String, mode: String): String = when {
        mode == "team" -> "Tim (Muse ketua)"
        lane == "Muse" -> "Muse (ketua)"
        lane == "jcode" -> "jcode"
        lane == "opencode" -> "opencode"
        else -> lane.ifBlank { "tim" }
    }

    private fun openAppIntent(requestCode: Int, openSessions: Boolean): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openSessions) putExtra(MainActivity.EXTRA_OPEN_SESSIONS, true)
        }
        return PendingIntent.getActivity(
            this, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ongoingNotification(text: String, standby: Boolean, title: String = "Krum — tim"): Notification {
        val builder = Notification.Builder(this, CHANNEL_WORK)
            .setSmallIcon(R.drawable.ic_krum_mark)
            .setColor(0xFFE07A2F.toInt()) // ember-orange, sama updater
            .setContentTitle(title)
            .setContentText(text.lineSequence().firstOrNull() ?: text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(2001, openSessions = false))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (!standby) builder.setProgress(0, 0, true) // indeterminate: lagi kerja
        return builder.build()
    }

    private fun notifyOngoing(text: String, standby: Boolean, title: String = "Krum — tim") {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(NOTIF_ONGOING, ongoingNotification(text, standby, title)) }
    }

    private fun notifyFinished(s: GwSession) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val done = s.status == "done"
        val who = laneLabel(s.lane, s.mode)
        val body = s.preview.ifBlank { s.title }.replace(Regex("\\s+"), " ").trim()
        val notif = Notification.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_krum_mark)
            .setColor(0xFFE07A2F.toInt())
            .setContentTitle(if (done) "✅ $who selesai" else "❌ $who gagal")
            .setContentText(body.take(160))
            .setStyle(Notification.BigTextStyle().bigText(body.take(600)))
            .setContentIntent(openAppIntent(2002 + (s.id.hashCode() and 0x3FF), openSessions = true))
            .setAutoCancel(true)
            .build()
        // Id stabil per tugas: update yang sama tidak menumpuk.
        runCatching { nm.notify(3000 + (s.id.hashCode() and 0x3FF), notif) }
    }

    companion object {
        private const val CHANNEL_WORK = "krum_team_work"
        private const val CHANNEL_DONE = "krum_team_done"
        private const val NOTIF_ONGOING = 2001
        // v1.8.3 polling adaptif: rapat saat ada yang kerja (notifikasi
        // selesai lebih cepat), longgar saat standby (hemat baterai).
        private const val POLL_ACTIVE_MS = 8_000L
        private const val POLL_STANDBY_MS = 20_000L
        private const val POLL_ERROR_MS = 30_000L
        private const val PREFS = "krum_team_watch"
        private const val KEY_SEEDED = "seeded"
        private const val KEY_LAST_POLL = "last_poll_ts"
        private const val KEY_STATUSES = "statuses"
        private const val KEY_NOTIFIED = "notified"

        fun ensureChannels(ctx: Context) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_WORK, "Tim Krum lagi kerja", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Status ongoing siapa yang lagi kerja + tahapnya" },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Tugas tim selesai", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Notifikasi saat tugas tim Krum selesai atau gagal" },
            )
        }

        /** Mulai pantau kalau sudah pairing; aman dipanggil berulang. */
        fun start(ctx: Context) {
            val prefs = ctx.getSharedPreferences("krum", Context.MODE_PRIVATE)
            val addr = prefs.getString("gateway_addr", "") ?: ""
            if (addr.isBlank() || !TokenStore.has(ctx, "gateway")) return
            ensureChannels(ctx)
            runCatching {
                ContextCompat.startForegroundService(ctx, Intent(ctx, TeamWatchService::class.java))
            }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.stopService(Intent(ctx, TeamWatchService::class.java)) }
        }
    }
}
