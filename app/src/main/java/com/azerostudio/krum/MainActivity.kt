package com.azerostudio.krum

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Krum v1.8.9 — rilis atas perintah owner ("gas update"); slot
 * v1.8.8 terpakai rilis Diff/Approve asli, tiga upgrade ini naik
 * sebagai v1.8.9 (versionCode 18):
 * (1) Animasi smooth+interaktif: transisi layar/tab spring+fade,
 * item chat masuk stagger ringan sekali per item, tombol/chip press
 * scale, blob agent tap=squash+label, panel checkpoint/trace
 * expand-collapse animasi, chevron berputar. Reduce-motion sistem
 * dihormati; tidak ada loop baru (napas blob hanya saat lane kerja).
 * (2) Mention @ di composer: ketik @ -> daftar Muse (ketua), jcode,
 * opencode, Kumi, tim/semua; pilih = sisip @nama + highlight di
 * draft + chip mention; bubble terkirim highlight mention. Routing
 * NYATA lewat jalur mode/lane existing: @jcode/@opencode/@Muse
 * mengarahkan tugas ke lane itu, @tim/@semua (atau >1 lane) ke Tim
 * penuh; @kumi penanda visual (maskot, mode aktif tetap). Teks
 * @nama ikut terkirim apa adanya, konteks gateway menjelaskan
 * semantiknya ke agent. Foto + mention lane anggota ditolak jujur.
 * (3) Logo upgrade: launcher squircle glossy orange-obsidian,
 * monogram K + knob blob Kumi di ujung arm, monochrome siluet sama.
 * Basis v1.8.8 (avatar blob v1.8.7 + diff terstruktur gateway)
 * dipertahankan utuh. Signing stabil utuh.
 *
 * Krum v1.8.7 — avatar blob per agent (owner komplain belum jadi
 * update): tiap agent blob lembut glowing beda bentuk+warna+ekspresi,
 * mata putih simpel (AgentBlob.kt) — Muse kubah ember-orange knob
 * ketua mata tenang, jcode lebar-ceper kuning emas jambul runcing
 * wink+grin, opencode kotak-membulat sage-green mata pipih fokus,
 * Kumi bulat rose-pink kuping nub mata bahagia, Tim trio blob.
 * Terpasang di daftar tim, header chat + pill mode, bubble agent,
 * indikator kerja (blob bernapas saat lane kerja), status lane
 * Rencana & antrean, daftar sesi + thread tim, model picker,
 * pairing. Fungsionalitas v1.8.6 utuh, signing stabil tidak berubah.
 *
 * Krum v1.8.6 (dirilis atas perintah owner):
 * panel checkpoint riwayat buka-tutup default ringkas (aksi
 * Lanjutkan/Ulangi/Batalkan tetap selalu tampil); antrean
 * dikelompokkan per lane dengan Stop per lane yang hanya
 * menghentikan lane itu (termasuk mode Tim/Muse satu lane Muse);
 * ack lokal instan juga saat perintah antre (bubble tampil
 * sekarang, task yang sama lanjut saat dispatch) + rekonsiliasi
 * dedupe langkah/task saat ack & steps gateway balik.
 * Identitas orange/obsidian + attachment foto tidak berubah.
 *
 * Krum v1.8.4 — sesi + antrean PER LANE (keluhan owner: chat jcode
 * ikut antre saat Muse kerja karena saklar global): status kerja,
 * antrean lokal, dan sesi percakapan terpisah per lane/mode (Tim/
 * Muse = lane Muse, jcode, opencode jalan paralel); tombol Stop
 * per lane membatalkan tugas jalan + antrean lane itu (gateway
 * POST /task/:id/cancel); tombol Sesi baru per lane (sesi lama tetap
 * di tab Sesi); delegasi WAJIB ketua Muse di konteks gateway;
 * checkpoint: tugas jalan lanjut dipantau saat app dibuka lagi.
 *
 * Krum v1.9.0 — gabungan dua jalur v1.8.0: Usulan Update tim
 * (/proposals, rilis v1.8.0/v1.8.1) + panel Update Tim (/dev/…,
 * jalur dev yang belum rilis): owner minta tim mengembangkan Krum
 * sendiri (fitur/fix/update terstruktur), status antre/kerja/
 * verifikasi/siap rilis, approve/reject owner di kartu Pembaruan.
 * Photo picker tetap didaftarkan di root KrumApp (fix crash).
 *
 * Krum v1.8.0 — Usulan Update tim mulus dari dalam app: kartu Usulan
 * Update (tab Pairing) menampilkan usulan terstruktur tim (judul/
 * alasan/rencana/risiko) dari gateway GET /proposals; owner tap
 * Approve/Reject; approve = tugas gateway nyata ke Muse ketua
 * (delegasi jcode/opencode), progress + hasil (ringkasan diff/CI/
 * versi draft) balik ke kartu buat owner nilai. Guardrail keras:
 * tidak ada rilis publik/tag/merge main otomatis — hasil selalu
 * draft/usulan, rilis + install keputusan owner via updater.
 * Attachment foto (dari jalur v1.7.0 attachment, kini gabung dengan
 * rebranding orange/obsidian v1.7.0 terbit): photo picker sistem,
 * preview + batal, caption opsional, resize/re-encode maks 2048px
 * (EXIF/GPS terbuang), gateway validasi magic bytes maks 6 MB,
 * mode Tim/Muse saja.
 *
 * Krum v1.7.0 — BIG UPDATE rebranding + redesign: monogram K elegan
 * (stem+leg ivory, arm ember-orange) di obsidian hangat, TANPA ungu/
 * cyan; ikon family 24-grid stroke 1.8 round (skill icon-design);
 * pola interface agent ala shadcn AI Elements diadaptasi native
 * Compose: Trace seragam bisa dilipat (reasoning/tool/plan/subagent/
 * confirmation), subagent card per lane, confirmation approve/deny,
 * queue/plan checklist, prompt input + suggestion chips, model
 * selector. Kumi tetap maskot pendukung, identitas utama monogram.
 * Fungsionalitas v1.6.0 utuh (gateway pairing, lane asli, updater,
 * picker model). Sekalian: blok thread tim yang nyasar di dialog
 * model picker dipindah ke tab Sesi (tempat seharusnya).
 *
 * Krum v1.6.0 — app Android buat ngendaliin tim AI barengan:
 * Muse ketua tim (mecah tugas + verifikasi), jcode & opencode anggota
 * yang ngerjain. User kasih perintah, tim yang jalan.
 *
 * v1.6.0: pola OpenMausBot beneran — memori tim bersama persisten di
 * gateway (keputusan/file/hasil/handoff) disuntik ke semua lane,
 * handoff Muse -> jcode/opencode dengan verifikasi otomatis,
 * presence siapa-kerja-apa, satu thread tim di tab Sesi + kontak.
 * UX dirapikan (chat per-mode, aktivitas terlipat satu baris,
 * header/composer ringkas, kartu tim bisa ditap, demo disembunyikan saat
 * gateway terhubung, pairing terlipat saat sudah terhubung) + konteks
 * Krum disuntik gateway ke SEMUA lane (status gateway menampilkannya) +
 * jalur aman agent-update-Krum: tim mengusulkan, owner approve di app,
 * rilis/install tetap keputusan owner via updater.
 * v1.3.0: SEMUA lane TERHUBUNG ASLI via krum-gateway (satu pintu HTTPS
 * token-gated di VPS bot — lihat KrumGatewayClient.kt + gateway/):
 * Muse via antrean watcher, jcode & opencode via bridge VM ke VPS
 * agent. Semua mode asli kalau gateway ter-pairing. Tanpa pairing
 * gateway: mode opencode direct (v1.1.0) tetap bisa, mode lain DEMO.
 * Token tersimpan terenkripsi (TokenStore), tidak ditampilkan ulang.
 *
 * v1.5.0: model picker per agent (jcode/opencode dari GET /models
 * gateway, tersimpan lokal, dikirim per tugas; Muse info saja —
 * modelnya ikut akun), sesi ala kontak + unread, composer kaya
 * (lampiran placeholder jujur, chip model), auto-retry DNS/jaringan
 * backoff di KrumGatewayClient.
 * v1.4.0: layar Tugas jadi chat beneran + Sesi ala daftar kontak
 * (pola UI OpenMausBot, Apache-2.0 — pola diambil, kode ditulis
 * sendiri, identitas Krum/Kumi dipertahankan): bubble user/agent,
 * chip aktivitas tool/status, indikator kerja + timer, composer
 * floating tumbuh dengan antrean lokal, sesi gateway bisa dibuka
 * jadi chat (GET /task/{id}). Lampiran/stop-gateway tidak dipalsukan:
 * backend belum mendukungnya.
 *
 * v1.5.0: updater dalam app (Updater.kt) — cek GitHub Releases
 * azerodesign/krum (auto maks 1x/24 jam + tombol manual), banner +
 * badge tab Pairing, kartu update + catatan rilis di Pairing /
 * Pengaturan, download APK dengan progress, verifikasi package +
 * versionCode + pin tanda tangan, install via FileProvider +
 * installer sistem, notifikasi update (izin dihormati). Tanda
 * tangan stabil mulai versi ini (keystore via GitHub Secrets /
 * env lokal); update in-app baru bekerja mulai v1.5.0, versi lama
 * naik manual.
 */

// Palet v1.7.0: hitam obsidian hangat + SATU aksen utama ember-orange
// elegan. Teks netral hangat (ivory/sand), status semantik diredam
// (sage/merah bata/kuning madu) — bukan aksen kedua. Tanpa ungu/cyan,
// tanpa gradient/glow dekoratif.
private val Bg = Color(0xFF0B0908)          // obsidian
private val Surface1 = Color(0xFF141110)
private val Surface2 = Color(0xFF1C1815)
private val Surface3 = Color(0xFF26201B)
private val Border = Color(0xFF332A24)
private val Fg = Color(0xFFF7F0E8)          // ivory hangat
private val Muted = Color(0xFFB8A99A)
private val Faint = Color(0xFF8A7D6F)
private val Ember = Color(0xFFC75B12)       // orange elegant (fill)
private val EmberLight = Color(0xFFE07A2F)  // orange elegant (teks/ikon)
private val OnEmber = Color(0xFF1A0E04)     // teks di atas ember
private val Accent = Color(0xFFD9B380)      // sand hangat (sekunder netral)
private val Green = Color(0xFF86B06A)       // sage redam (status siap)
private val Red = Color(0xFFE0655A)         // merah bata (status gagal)
private val Amber = Color(0xFFE8A33D)       // madu (status kerja)

enum class Screen(val label: String, val icon: Int) {
    TEAM("Tim", R.drawable.ic_team),
    TASK("Tugas", R.drawable.ic_task),
    SESSIONS("Sesi", R.drawable.ic_sessions),
    DIFF("Diff", R.drawable.ic_diff),
    PAIRING("Pairing", R.drawable.ic_link),
}

enum class Mode(val label: String, val desc: String) {
    TEAM("Tim penuh", "Muse mecah tugas, jcode + opencode ngerjain, Muse verifikasi"),
    CLAUDE("Muse aja", "Langsung ke ketua, tanpa anggota"),
    JCODE("jcode", "Langsung ke lane jcode"),
    OPENCODE("opencode", "Langsung ke lane opencode"),
}

data class Member(
    val id: String,
    val name: String,
    val role: String,
    val desc: String,
    val color: Color,
    val icon: Int,
)

// Warna member = warna blob avatarnya (v1.8.7), biar teks/chip/status
// satu bahasa visual sama avatar di semua layar.
val MEMBERS = listOf(
    Member("Muse", "Muse", "Ketua tim", "Mecah perintah jadi tugas, bagi ke anggota, verifikasi hasil", blobColor("Muse"), R.drawable.ic_crown),
    Member("jcode", "jcode", "Anggota", "Lane coding cepat via jcode gateway", blobColor("jcode"), R.drawable.ic_bolt),
    Member("opencode", "opencode", "Anggota", "Lane coding via opencode server", blobColor("opencode"), R.drawable.ic_terminal),
)

// ---------------------------------------------------------------- v1.8.8
// Motion + mention. Semua animasi di sini dipicu interaksi/status,
// tidak ada loop tak berujung baru; reduce-motion sistem dihormati.

/**
 * Press scale halus buat tombol/chip: menyusut sedikit saat ditekan,
 * balik spring saat lepas. Reduce-motion = tanpa scale.
 */
@Composable
fun Modifier.pressClickable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val reduce = rememberReduceMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pressScale",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = interaction, indication = null,
            enabled = enabled, onClick = onClick,
        )
}

/**
 * Item chat masuk: fade + naik halus, stagger ringan per posisi.
 * Hanya sekali per key (caller menandai yang sudah tampil) supaya
 * scroll balik tidak memutar ulang animasi / bikin panas.
 */
@Composable
fun ChatItemEnter(key: String, index: Int, animate: Boolean, content: @Composable () -> Unit) {
    val reduce = rememberReduceMotion()
    val progress = remember(key) { Animatable(if (animate && !reduce) 0f else 1f) }
    LaunchedEffect(key) {
        if (animate && !reduce && progress.value < 1f) {
            delay((index % 6) * 35L)
            progress.animateTo(
                1f,
                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 16f
        },
    ) { content() }
}

/** Target mention @: handle, peran, mode tujuan (null = visual saja). */
data class MentionTarget(
    val handle: String,
    val label: String,
    val role: String,
    val mode: Mode?,
    val blobId: String,
)

val MENTION_TARGETS = listOf(
    MentionTarget("Muse", "Muse", "Ketua tim · lane Muse", Mode.CLAUDE, "Muse"),
    MentionTarget("jcode", "jcode", "Anggota · lane jcode", Mode.JCODE, "jcode"),
    MentionTarget("opencode", "opencode", "Anggota · lane opencode", Mode.OPENCODE, "opencode"),
    MentionTarget("kumi", "Kumi", "Maskot · penanda, mode aktif tetap", null, "kumi"),
    MentionTarget("tim", "Tim", "Semua lane · Muse koordinasi", Mode.TEAM, "tim"),
    MentionTarget("semua", "Semua", "Semua lane · Muse koordinasi", Mode.TEAM, "tim"),
)

private val MENTION_REGEX =
    Regex("(?<![A-Za-z0-9_])@(Muse|jcode|opencode|kumi|tim|semua)\b", RegexOption.IGNORE_CASE)

/** Query mention yang lagi diketik di akhir draft ("@jc" -> "jc"), null kalau tidak. */
fun mentionQueryAtEnd(draft: String): String? =
    Regex("(?:^|\\s)@([A-Za-z]*)$").find(draft)?.groupValues?.get(1)

/** Semua target mention valid di teks (unik, urutan kemunculan). */
fun mentionsIn(text: String): List<MentionTarget> =
    MENTION_REGEX.findAll(text)
        .mapNotNull { m -> MENTION_TARGETS.firstOrNull { it.handle == m.groupValues[1].lowercase() } }
        .distinctBy { it.handle }
        .toList()

/**
 * Mode tujuan dari mention: satu lane = lane itu; @tim/@semua atau
 * lebih dari satu lane berbeda = Tim penuh (ketua koordinasi).
 * Hanya @kumi / tanpa mention = null (mode aktif tidak berubah).
 */
fun mentionRouteMode(text: String): Mode? {
    val modes = mentionsIn(text).mapNotNull { it.mode }.distinct()
    return when {
        modes.isEmpty() -> null
        modes.size == 1 -> modes.first()
        else -> Mode.TEAM
    }
}

/** Teks dengan mention ter-highlight buat bubble chat. */
fun mentionAnnotated(
    text: String, highlight: Color, highlightBg: Color,
): AnnotatedString = buildAnnotatedString {
    append(text)
    for (m in MENTION_REGEX.findAll(text)) {
        addStyle(
            SpanStyle(color = highlight, background = highlightBg, fontWeight = FontWeight.Bold),
            m.range.first, m.range.last + 1,
        )
    }
}

/** Highlight mention langsung di draft composer (visual transformation). */
class MentionVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = mentionAnnotated(
            text.text, EmberLight, Ember.copy(alpha = 0.22f),
        )
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

data class Step(val who: String, val text: String, val time: String)

data class TaskItem(
    val id: Long,
    val prompt: String,
    val mode: String,
    var status: String,
    val createdAt: Long,
    val steps: MutableList<Step> = mutableStateListOf(),
    /** true = tugas asli ke server opencode, bukan simulasi demo. */
    val real: Boolean = false,
    var sessionId: String? = null,
    /** Attachment foto: thumbnail hanya memori, hasImage persisten. */
    val hasImage: Boolean = false,
    val imageThumb: Bitmap? = null,
    /** Sesi percakapan per lane/mode (v1.8.4); "" = tugas lama. */
    var convId: String = "",
    /** Stop ditekan sebelum id tugas gateway balik: batalkan begitu dapat id. */
    var cancelRequested: Boolean = false,
    /** Checkpoint v1.8.5: stempel + fase checkpoint gateway terakhir. */
    var checkpointAt: Long = 0,
    var checkpointPhase: String = "",
    /** Error terakhir (gateway/jaringan) buat kartu checkpoint. */
    var lastError: String = "",
    /** Kartu checkpoint sudah ditutup owner. */
    var checkpointDismissed: Boolean = false,
    /** Ack v1.8.6: "" | antre | lokal | terkirim | gagal | batal. */
    var ackState: String = "",
    /** Id pesan lokal buat dedupe gateway (POST ulang = tugas sama). */
    var clientMsgId: String = "",
)

/** Foto terpilih yang sudah disiapkan buat kirim. */
data class PendingImage(val thumb: Bitmap, val image: GwImage, val label: String)

/** Perintah antre lokal saat agent kerja (foto ikut antre). */
data class QueuedCmd(
    val mode: Mode, val prompt: String, val image: PendingImage? = null,
    /** Task ack lokal yang sudah tampil di chat sejak antre (v1.8.6). */
    val taskId: Long = 0,
)

data class LaneSession(
    val id: String,
    val lane: String,
    val title: String,
    val status: String,
    val updatedAt: Long,
)

class AppState(private val context: Context) {
    private val prefs = context.getSharedPreferences("krum", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())

    var screen by mutableStateOf(Screen.TEAM)
    var mode by mutableStateOf(Mode.TEAM)
    var draft by mutableStateOf("")
    // v1.8.4: status kerja PER LANE, bukan saklar global. Dulu Muse
    // kerja = chat jcode ikut antre (keluhan owner). Lane: 0=Muse
    // (mode Tim penuh + Muse aja), 1=jcode, 2=opencode.
    val laneRunning = mutableStateListOf(false, false, false)
    val running: Boolean get() = laneRunning.any { it }
    fun laneIdx(m: Mode): Int = when (m) { Mode.JCODE -> 1; Mode.OPENCODE -> 2; else -> 0 }
    fun laneName(idx: Int): String = listOf("Muse", "jcode", "opencode")[idx]
    fun modeShortLabel(m: Mode): String = when (m) {
        Mode.TEAM -> "Tim"; Mode.CLAUDE -> "Muse"; Mode.JCODE -> "jcode"; Mode.OPENCODE -> "opencode"
    }
    fun isRunning(m: Mode): Boolean = laneRunning[laneIdx(m)]
    fun setLaneRunning(idx: Int, v: Boolean) { laneRunning[idx] = v }
    // Sesi percakapan aktif per mode (persisten); sesi lama tetap di
    // tab Sesi (gateway) dan bisa dibuka lagi.
    val currentConv = mutableStateListOf(
        prefs.getString("session_team", "") ?: "",
        prefs.getString("session_claude", "") ?: "",
        prefs.getString("session_jcode", "") ?: "",
        prefs.getString("session_opencode", "") ?: "",
    )
    fun convOf(m: Mode): String = currentConv[m.ordinal]
    fun setConv(m: Mode, id: String) {
        currentConv[m.ordinal] = id
        prefs.edit().putString("session_" + m.name.lowercase(), id).apply()
    }
    var laneNote by mutableStateOf("")

    /** Sesi baru per lane/mode: chat lane itu mulai kosong, sesi lama
     *  tetap tersimpan di tab Sesi. Lane lain tidak disentuh. */
    fun newSession(m: Mode = mode) {
        val localId = "ses" + System.currentTimeMillis().toString(36) +
            (1000..9999).random().toString(36)
        setConv(m, localId)
        laneNote = "Sesi baru ${modeShortLabel(m)} dimulai — sesi lama ada di tab Sesi."
        if (gatewayHasToken) {
            val modeKey = when (m) {
                Mode.TEAM -> "team"; Mode.CLAUDE -> "Muse"
                Mode.JCODE -> "jcode"; Mode.OPENCODE -> "opencode"
            }
            bg {
                try {
                    val gs = gwClient().newSession(modeKey)
                    main.post {
                        // Adopsi id gateway hanya kalau belum ada tugas
                        // yang memakai id lokal (gateway membuat sesi
                        // dari id lokal itu sendiri saat tugas pertama).
                        if (convOf(m) == localId && tasks.none { it.convId == localId }) {
                            setConv(m, gs.id)
                        }
                        checkGateway(silent = true)
                    }
                } catch (_: Exception) { /* id lokal tetap sah, gateway adopsi saat kirim */ }
            }
        }
    }

    /** Stop per lane: batalkan tugas jalan lane mode ini (+ antrean
     *  lokal lane itu), lane lain tidak disentuh. */
    fun stopLane(m: Mode = mode) {
        val idx = laneIdx(m)
        // v1.8.6: cari tugas jalan per LANE, bukan per label mode —
        // Tim penuh & Muse aja satu lane Muse; Stop dari mode
        // satunya tetap menghentikan tugas lane itu (dan hanya itu).
        // Ack antre lokal bukan tugas jalan.
        val active = tasks.firstOrNull {
            it.mode == m.label && it.ackState != "antre" &&
                (it.status.startsWith("jalan") || it.status == "menunggu koneksi")
        } ?: tasks.firstOrNull {
            laneIdx(Mode.entries.firstOrNull { mm -> mm.label == it.mode } ?: Mode.TEAM) == idx &&
                it.ackState != "antre" &&
                (it.status.startsWith("jalan") || it.status == "menunggu koneksi")
        }
        // Antrean lokal lane ini ikut dibatalkan (Stop = berhenti total lane ini).
        val droppedCmds = queue.filter { laneIdx(it.mode) == idx }
        val dropped = droppedCmds.size
        queue.removeAll { laneIdx(it.mode) == idx }
        for (q in droppedCmds) markQueuedCancelled(q, "Stop lane ${laneName(idx)}")
        if (active == null) {
            setLaneRunning(idx, false)
            if (dropped > 0) laneNote =
                "Antrean lane ${laneName(idx)} dibatalkan ($dropped) — lane lain tetap jalan."
            saveTasks()
            // Tugas/antrean gateway lane ini tetap dibatalkan walau
            // tidak ada task lokal jalan (mis. dari sesi lain).
            if (gatewayHasToken) {
                val gwQueuedIds = gwLanes.getOrNull(idx)?.queuedTasks
                    ?.map { it.id }?.filter { it.isNotBlank() } ?: emptyList()
                val gwCurrentId = gwLanes.getOrNull(idx)?.currentTaskId ?: ""
                if (gwQueuedIds.isNotEmpty() || gwCurrentId.isNotBlank()) {
                    bg {
                        try { gwClient().stopLane(laneName(idx)) } catch (_: Exception) {
                            for (qid in (listOf(gwCurrentId) + gwQueuedIds).filter { it.isNotBlank() }) {
                                try { gwClient().cancelTask(qid) } catch (_: Exception) { }
                            }
                        }
                        main.post { checkGateway(silent = true) }
                    }
                }
            }
            return
        }
        active.cancelRequested = true
        active.status = "dibatalkan"
        active.steps.add(Step(MEMBERS[idx].name,
            "Stop ditekan: tugas ${modeShortLabel(m)} dibatalkan, lane bebas sekarang." +
            if (dropped > 0) " Antrean lokal lane ini ($dropped) ikut dibatalkan." else "", now()))
        setLaneRunning(idx, false)
        if (memberStatus[idx] == "kerja") memberStatus[idx] = if (gatewayHasToken) "siap" else "demo"
        laneNote = "Lane ${laneName(idx)} dihentikan — lane lain tetap jalan."
        saveTasks()
        val gwId = active.sessionId
        // Antrean yang sudah di gateway lane ini ikut dibatalkan;
        // lane lain tidak disentuh sama sekali.
        val gwQueuedIds = gwLanes.getOrNull(idx)?.queuedTasks
            ?.map { it.id }?.filter { it.isNotBlank() && it != gwId } ?: emptyList()
        if (gatewayHasToken && (!gwId.isNullOrBlank() || gwQueuedIds.isNotEmpty())) {
            bg {
                // Endpoint Stop per lane gateway v1.8.6 (satu panggilan,
                // hanya lane ini); gateway lama: fallback cancel per id.
                try { gwClient().stopLane(laneName(idx)) } catch (_: Exception) {
                    if (!gwId.isNullOrBlank()) {
                        try { gwClient().cancelTask(gwId) } catch (_: Exception) { }
                    }
                    for (qid in gwQueuedIds) {
                        try { gwClient().cancelTask(qid) } catch (_: Exception) { }
                    }
                }
                main.post { checkGateway(silent = true) }
            }
        } else if (m == Mode.OPENCODE && !gatewayHasToken) {
            abortOc()
        }
        maybeSendQueued()
    }

    // status per anggota: "demo" | "kerja" | "siap" | "offline"
    val memberStatus = mutableStateListOf("demo", "demo", "demo")

    val tasks = mutableStateListOf<TaskItem>()
    /** Antrean lokal perintah saat agent kerja (gateway tanpa steer). */
    val queue = mutableStateListOf<QueuedCmd>()
    val sessions = mutableStateListOf<LaneSession>()

    // konfigurasi pairing per lane (disimpan lokal saja)
    var claudeAddr by mutableStateOf(prefs.getString("claude_addr", "") ?: "")
    // Token TIDAK pernah dimuat balik ke UI: field selalu mulai kosong,
    // yang ditampilkan cuma status "tersimpan". Isi baru = ganti token.
    // Di perangkat token tersimpan terenkripsi (TokenStore/Keystore).
    var claudeToken by mutableStateOf("")
    var claudeHasToken by mutableStateOf(TokenStore.has(context, "claude"))
    var jcodeAddr by mutableStateOf(prefs.getString("jcode_addr", "") ?: "")
    var jcodeToken by mutableStateOf("")
    var jcodeHasToken by mutableStateOf(TokenStore.has(context, "jcode"))
    var opencodeAddr by mutableStateOf(prefs.getString("opencode_addr", "") ?: "")
    var opencodeToken by mutableStateOf("")
    var opencodeHasToken by mutableStateOf(TokenStore.has(context, "opencode"))
    var pairingSaved by mutableStateOf(false)

    // --- gateway Krum (v1.3.0): satu pairing buat semua lane ---
    var gatewayAddr by mutableStateOf(prefs.getString("gateway_addr", "https://supermuse.kisora.tech/krum") ?: "")
    var gatewayToken by mutableStateOf("")
    var gatewayHasToken by mutableStateOf(TokenStore.has(context, "gateway"))
    var gwState by mutableStateOf(if (gatewayHasToken) "cek" else "belum")
    var gwError by mutableStateOf("")
    var pairCode by mutableStateOf("")
    var showAdvanced by mutableStateOf(false)
    var gwLastCheck by mutableStateOf("")
    var gwVersion by mutableStateOf("")
    var gwKrumContext by mutableStateOf(false)
    var gwSharedMemory by mutableStateOf(false)
    var gwTeam by mutableStateOf<GwTeam?>(null)
    val gwThread = mutableStateListOf<GwThreadMsg>()
    var handoffDraft by mutableStateOf("")
    var handoffLane by mutableStateOf("jcode")
    var handoffBusy by mutableStateOf(false)
    var handoffNote by mutableStateOf("")
    val gwLanes = mutableStateListOf<GwLane?>(null, null, null)
    val gwSessions = mutableStateListOf<GwSession>()
    // v1.8.3 kecepatan: satu checkGateway dalam satu waktu (tidak
    // tumpang tindih), data berat (models/team/thread) di-throttle,
    // tick presence hanya saat app foreground.
    @Volatile private var gwCheckInFlight = false
    @Volatile private var gwLastFullMs = 0L
    @Volatile private var foreground = true
    private var gwTick: Runnable? = null

    // --- model picker per agent (v1.5.0) ---
    // Pilihan tersimpan lokal per lane; "" = default server. Daftar
    // diambil dari gateway GET /models; fallback kurasi RawRouter yang
    // sama persis dengan gateway kalau belum terhubung.
    var jcodeModel by mutableStateOf(prefs.getString("model_jcode", "") ?: "")
    var opencodeModel by mutableStateOf(prefs.getString("model_opencode", "") ?: "")
    val gwModels = mutableStateListOf<GwLaneModels?>(null, null, null) // Muse, jcode, opencode
    var modelsSource by mutableStateOf("kurasi lokal (belum ambil dari gateway)")
    var pickerLane by mutableStateOf<String?>(null) // "jcode" | "opencode"
    var attachNote by mutableStateOf("")
    // --- attachment foto (v1.7.0) ---
    var pendingImage by mutableStateOf<PendingImage?>(null)
    var attachPreparing by mutableStateOf(false)

    fun clearPendingImage() { pendingImage = null; attachNote = "" }

    /**
     * Siapkan foto dari photo picker di background: decode hemat
     * memori (sample), betulkan rotasi EXIF, resize maks 2048px,
     * re-encode (JPEG q88 / PNG bila sumber PNG) — EXIF/GPS ikut
     * terbuang, ukuran jauh di bawah batas gateway 6 MB. GIF
     * diteruskan apa adanya (animasi utuh) maks 6 MB.
     */
    fun attachImage(uri: Uri) {
        attachPreparing = true; attachNote = ""
        bg {
            try {
                val prepared = prepareImage(uri)
                main.post { pendingImage = prepared; attachPreparing = false }
            } catch (e: Exception) {
                main.post {
                    attachPreparing = false
                    attachNote = "Foto gagal disiapkan: " + (e.message ?: "file tidak bisa dibaca")
                }
            }
        }
    }

    private fun prepareImage(uri: Uri): PendingImage {
        val cr = context.contentResolver
        val mime = cr.getType(uri) ?: ""
        if (mime == "image/gif") {
            val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                ?: throw Exception("file GIF tidak bisa dibuka")
            if (bytes.size > 6 * 1024 * 1024) throw Exception("GIF lebih dari 6 MB, pilih yang lebih kecil")
            val thumbBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw Exception("GIF tidak bisa didecode")
            return PendingImage(
                thumbBmp, GwImage("image/gif", Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size),
                "GIF · ${fmtBytes(bytes.size)}",
            )
        }
        // Bounds dulu, lalu decode dengan sample biar foto 50MP tidak OOM.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw Exception("bukan gambar yang bisa dibaca")
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 2048 || bounds.outHeight / (sample * 2) >= 2048) sample *= 2
        var bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw Exception("gambar tidak bisa didecode")
        // Rotasi EXIF (foto kamera sering miring tanpa ini).
        try {
            val deg = cr.openInputStream(uri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
            if (deg != 0f) {
                val m = Matrix().apply { postRotate(deg) }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
        } catch (_: Exception) { /* EXIF rusak: kirim apa adanya */ }
        // Resize + encode; kalau masih kegedean, turunkan bertahap.
        var maxDim = 2048
        var quality = 88
        val asPng = mime == "image/png"
        while (true) {
            val scaled = scaleDown(bmp, maxDim)
            val out = ByteArrayOutputStream()
            val ok = if (asPng) scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                     else scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (!ok) throw Exception("gambar gagal di-encode")
            val bytes = out.toByteArray()
            if (bytes.size <= 5_500_000 || maxDim <= 1024) {
                if (bytes.size > 6 * 1024 * 1024) throw Exception("foto tetap lebih dari 6 MB setelah dikecilkan")
                val outMime = if (asPng) "image/png" else "image/jpeg"
                val ext = if (asPng) "PNG" else "JPEG"
                return PendingImage(
                    scaleDown(scaled, 512),
                    GwImage(outMime, Base64.encodeToString(bytes, Base64.NO_WRAP), bytes.size),
                    "$ext ${scaled.width}×${scaled.height} · ${fmtBytes(bytes.size)}",
                )
            }
            maxDim = (maxDim * 3) / 4; quality = (quality - 10).coerceAtLeast(65)
        }
    }

    private fun scaleDown(bmp: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bmp.width, bmp.height)
        if (longest <= maxDim) return bmp
        val ratio = maxDim.toFloat() / longest
        return Bitmap.createScaledBitmap(
            bmp, (bmp.width * ratio).toInt().coerceAtLeast(1),
            (bmp.height * ratio).toInt().coerceAtLeast(1), true,
        )
    }

    private fun fmtBytes(n: Int): String =
        if (n >= 1024 * 1024) String.format(Locale("id", "ID"), "%.1f MB", n / 1048576.0)
        else "${(n / 1024).coerceAtLeast(1)} KB"



    // --- Usulan Update tim (v1.8.0): gateway /proposals ---
    val proposals = mutableStateListOf<GwProposal>()
    var proposalsBusy by mutableStateOf(false)
    var proposalsError by mutableStateOf("")
    var proposalsLoaded by mutableStateOf(false)

    fun loadProposals() {
        if (!gatewayHasToken || proposalsBusy) return
        proposalsBusy = true
        bg {
            try {
                val list = gwClient().proposals()
                main.post {
                    proposals.clear(); proposals.addAll(list)
                    proposalsError = ""; proposalsLoaded = true; proposalsBusy = false
                }
            } catch (e: Exception) {
                main.post {
                    proposalsBusy = false; proposalsLoaded = true
                    proposalsError = "Usulan gagal dimuat: " + (e.message ?: "gateway tidak menjawab") +
                        " (gateway lama? update gateway ke v1.8.0)"
                }
            }
        }
    }

    /** Minta tim audit + usulkan update (terstruktur, bukan rilis). */
    fun requestProposal() {
        if (!gatewayHasToken || proposalsBusy) return
        proposalsBusy = true; proposalsError = ""
        bg {
            try {
                gwClient().requestProposal(
                    currentVersionName,
                    mapOf("jcode" to jcodeModel, "opencode" to opencodeModel)
                        .filterValues { it.isNotBlank() },
                )
                main.post { proposalsBusy = false; loadProposals() }
            } catch (e: Exception) {
                main.post { proposalsBusy = false; proposalsError = "Minta usulan gagal: " + (e.message ?: "gateway tidak menjawab") }
            }
        }
    }

    /** Owner approve: gateway buat tugas nyata ke Muse ketua. */
    fun approveProposal(id: String) {
        if (!gatewayHasToken || proposalsBusy) return
        proposalsBusy = true; proposalsError = ""
        bg {
            try {
                gwClient().approveProposal(
                    id,
                    mapOf("jcode" to jcodeModel, "opencode" to opencodeModel)
                        .filterValues { it.isNotBlank() },
                )
                main.post { proposalsBusy = false; loadProposals(); checkGateway() }
            } catch (e: Exception) {
                main.post { proposalsBusy = false; proposalsError = "Approve gagal: " + (e.message ?: "gateway tidak menjawab") }
            }
        }
    }

    fun rejectProposal(id: String) {
        if (!gatewayHasToken || proposalsBusy) return
        proposalsBusy = true; proposalsError = ""
        bg {
            try {
                gwClient().rejectProposal(id)
                main.post { proposalsBusy = false; loadProposals() }
            } catch (e: Exception) {
                main.post { proposalsBusy = false; proposalsError = "Reject gagal: " + (e.message ?: "gateway tidak menjawab") }
            }
        }
    }

    fun modelOf(lane: String): String = if (lane == "jcode") jcodeModel else opencodeModel
    fun setModel(lane: String, model: String) {
        if (lane == "jcode") jcodeModel = model else opencodeModel = model
        prefs.edit().putString("model_$lane", model).apply()
        pickerLane = null
    }
    fun laneModels(lane: String): GwLaneModels {
        val idx = if (lane == "jcode") 1 else 2
        gwModels[idx]?.let { if (it.models.isNotEmpty()) return it }
        val ids = listOf(
            "gpt-6.2-sol", "gpt-6.2-astra", "gpt-6.1-sol", "gpt-6.1-terra",
            "gpt-6-sol", "gpt-6-luna", "gpt-6-astra", "gpt-5.6-sol",
            "gpt-5.6-terra", "gpt-5.6-luna", "deepseek-v4.1-flash",
            "deepseek-v4-pro", "glm-5.2", "glm-5.1", "kimi-k2.7", "kimi-k2.6",
            "minimax-m3", "minimax-m2.7",
        )
        return if (lane == "jcode") GwLaneModels(true, "gpt-6.2-sol", ids)
        else GwLaneModels(true, "rawrouter/gpt-6.2-sol", ids.map { "rawrouter/$it" })
    }
    fun modelLabel(lane: String): String =
        modelOf(lane).ifBlank { "default (${laneModels(lane).default})" }

    // --- unread sesi: sesi selesai/gagal yang belum dibuka = unread ---
    private val seenSessions: MutableSet<String> =
        (prefs.getStringSet("seen_sessions", emptySet()) ?: emptySet()).toMutableSet()
    var seenTick by mutableStateOf(0)
    fun isUnread(gs: GwSession): Boolean =
        (gs.status == "done" || gs.status == "failed") && gs.id !in seenSessions
    fun markSeen(id: String) {
        if (seenSessions.add(id)) {
            prefs.edit().putStringSet("seen_sessions", seenSessions.toList().takeLast(200).toSet()).apply()
            seenTick++
        }
    }

    // --- lane opencode asli (status dari respons server, bukan tebakan) ---
    // "belum" (belum pairing) | "cek" | "terhubung" | "gagal"
    var ocState by mutableStateOf(if (opencodeAddr.isBlank()) "belum" else "cek")
    var ocVersion by mutableStateOf("")
    var ocError by mutableStateOf("")
    val ocSessions = mutableStateListOf<OcSession>()
    val ocDiff = mutableStateListOf<OcDiffFile>()
    var ocDiffSessionId by mutableStateOf<String?>(null)
    val ocPermissions = mutableStateListOf<OcPermission>()
    var ocActiveSessionId by mutableStateOf<String?>(null)
    @Volatile var ocPolling = false

    // Diff asli gateway (v1.8.8)
    val gwDiffs = mutableStateListOf<GwDiff>()
    var diffsBusy by mutableStateOf(false)
    var diffsError by mutableStateOf("")
    fun loadDiffs() {
        if (!gatewayHasToken || diffsBusy) return
        diffsBusy = true
        bg {
            try {
                val list = gwClient().diffs()
                main.post { gwDiffs.clear(); gwDiffs.addAll(list); diffsError = ""; diffsBusy = false }
            } catch (e: Exception) {
                main.post { diffsError = e.message ?: "gagal memuat diff gateway"; diffsBusy = false }
            }
        }
    }
    fun decideGwDiff(taskId: String, decision: String) {
        if (diffsBusy) return
        diffsBusy = true; diffsError = ""
        bg {
            try {
                gwClient().decideDiff(taskId, decision)
                main.post { diffsBusy = false; loadDiffs() }
            } catch (e: Exception) {
                main.post { diffsError = "Keputusan gagal terkirim: " + (e.message ?: "gateway tidak menjawab"); diffsBusy = false }
            }
        }
    }

    // diff demo (keputusan dicatat lokal)
    var diffDecision by mutableStateOf(prefs.getString("diff_decision", null))
    fun decideDiff(d: String?) {
        diffDecision = d
        prefs.edit().apply { if (d == null) remove("diff_decision") else putString("diff_decision", d) }.apply()
    }

    // --- updater dalam app (v1.5.0, lihat Updater.kt) ---
    val currentVersionName: String = KrumUpdater.currentVersionName(context)
    val currentVersionCode: Long = KrumUpdater.currentVersionCode(context)
    // "idle" | "cek" | "terbaru" | "ada" | "unduh" | "gagal"
    var updState by mutableStateOf("idle")
    var updRelease by mutableStateOf<KrumUpdater.Release?>(null)
    var updError by mutableStateOf("")
    var updProgressPct by mutableStateOf(-1)
    var updProgressText by mutableStateOf("")
    var updBannerDismissed by mutableStateOf(false)
    var updLastCheckText by mutableStateOf(fmtUpdLastCheck())

    // --- Update Tim (v1.9.0): tim mengembangkan Krum sendiri ---
    val devTasks = mutableStateListOf<GwDevTask>()
    var devInfo by mutableStateOf<GwDevInfo?>(null)
    var devBusy by mutableStateOf(false)
    var devError by mutableStateOf("")
    var devKind by mutableStateOf("fitur")
    var devTitle by mutableStateOf("")
    var devDetail by mutableStateOf("")

    fun loadDev() {
        if (!gatewayHasToken || devBusy) return
        devBusy = true
        bg {
            try {
                val info = gwClient().devInfo()
                val tasks = gwClient().devTasks()
                main.post {
                    devInfo = info; devTasks.clear(); devTasks.addAll(tasks)
                    devError = ""; devBusy = false
                }
            } catch (e: Exception) {
                main.post { devError = e.message ?: "gagal memuat panel Update Tim"; devBusy = false }
            }
        }
    }

    fun createDevTask() {
        val title = devTitle.trim()
        if (title.isEmpty() || devBusy) return
        devBusy = true; devError = ""
        val kind = devKind; val detail = devDetail.trim()
        bg {
            try {
                gwClient().createDevTask(kind, title, detail)
                main.post { devTitle = ""; devDetail = ""; devBusy = false; loadDev() }
            } catch (e: Exception) {
                main.post { devError = e.message ?: "gagal membuat tugas pengembangan"; devBusy = false }
            }
        }
    }

    fun decideDevTask(task: GwDevTask, decision: String) {
        if (devBusy) return
        devBusy = true; devError = ""
        bg {
            try {
                gwClient().approveDevTask(task.id, decision)
                main.post { devBusy = false; loadDev() }
            } catch (e: Exception) {
                main.post { devError = e.message ?: "keputusan gagal dicatat gateway"; devBusy = false }
            }
        }
    }

    private fun fmtUpdLastCheck(): String {
        val ms = KrumUpdater.lastCheckMs(context)
        if (ms == 0L) return "belum pernah dicek"
        return "terakhir dicek " + SimpleDateFormat("d MMM HH:mm", Locale("id", "ID")).format(Date(ms))
    }

    /** Cek update. manual=false = auto-check saat app dibuka
     *  (dibatasi 1x/24 jam di init + notifikasi kalau ada versi baru). */
    fun checkUpdate(manual: Boolean) {
        if (updState == "cek" || updState == "unduh") return
        updState = "cek"; updError = ""
        KrumUpdater.check(context) { release, error ->
            main.post {
                updLastCheckText = fmtUpdLastCheck()
                when {
                    error != null -> {
                        // Auto-check gagal diam-diam saja (jangan ganggu
                        // buka app); cek manual errornya ditampilkan jujur.
                        if (manual) { updState = "gagal"; updError = error }
                        else updState = if (updRelease != null) "ada" else "idle"
                    }
                    release == null -> {
                        updState = "gagal"; updError = "Respons update kosong."
                    }
                    KrumUpdater.isNewer(release.tag, currentVersionName) -> {
                        updRelease = release
                        updState = "ada"
                        updBannerDismissed = false
                        if (!manual) KrumUpdater.notifyUpdateAvailable(context, release)
                    }
                    else -> {
                        updRelease = release
                        updState = "terbaru"
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val release = updRelease ?: return
        if (updState == "unduh") return
        updState = "unduh"; updError = ""; updProgressPct = 0; updProgressText = ""
        KrumUpdater.download(context, release,
            onProgress = { p ->
                main.post {
                    updProgressPct = p.pct
                    updProgressText = if (p.totalBytes > 0)
                        "${p.doneBytes / 1024 / 1024} / ${p.totalBytes / 1024 / 1024} MB"
                    else "${p.doneBytes / 1024 / 1024} MB"
                }
            },
            onDone = { file, error ->
                main.post {
                    when {
                        error != null -> { updState = "gagal"; updError = error }
                        file == null -> { updState = "gagal"; updError = "Download selesai tapi file tidak ada." }
                        else -> {
                            val installError = KrumUpdater.install(context, file)
                            if (installError != null) {
                                updState = "gagal"; updError = installError
                            } else {
                                // Installer sistem terbuka; status balik
                                // ke "ada" biar bisa diulang kalau batal.
                                updState = "ada"
                                updProgressText = "Installer sistem dibuka — konfirmasi di sana."
                            }
                        }
                    }
                }
            },
        )
    }

    init {
        loadTasks()
        // v1.8.6 rekonsiliasi ack lokal basi: antrean lokal tidak
        // persisten (foto di memori), ack "mengirim" tanpa id gateway
        // belum tentu sampai — tandai jujur, jangan pura-pura jalan
        // dan jangan auto-kirim ulang (risiko dobel di gateway).
        for (t in tasks) {
            if (t.sessionId.isNullOrBlank() && t.status.startsWith("jalan")) {
                when (t.ackState) {
                    "antre" -> {
                        t.ackState = "batal"
                        t.status = "dibatalkan"
                        t.steps.add(Step("Krum",
                            "Antrean lokal hilang saat app ditutup — perintah ini belum terkirim. Kirim ulang manual kalau masih perlu.", now()))
                    }
                    "lokal" -> {
                        t.ackState = "gagal"
                        t.status = "terputus (ack gateway belum tercatat)"
                        t.steps.add(Step("Krum",
                            "App ditutup sebelum ack gateway tercatat — cek tab Sesi dulu sebelum kirim ulang biar tidak dobel.", now()))
                    }
                }
            }
        }
        // Adopsi riwayat lama sebagai sesi aktif mode-nya (chat tidak
        // tiba-tiba kosong sesudah update ke sesi per lane).
        for (m in Mode.entries) {
            if (convOf(m).isBlank()) {
                val legacy = tasks.filter { it.mode == m.label && it.convId.isBlank() }
                if (legacy.isNotEmpty()) {
                    val id = "ses" + System.currentTimeMillis().toString(36) + m.ordinal
                    legacy.forEach { it.convId = id }
                    setConv(m, id)
                }
            }
        }
        seedSessions()
        // Auto-check update ringan: maks 1x/24 jam saat app dibuka.
        if (KrumUpdater.shouldAutoCheck(context)) checkUpdate(manual = false)
        // v1.8.3: presence/sesi terakhir dari cache tampil instan,
        // refresh asli jalan di belakang (silent kalau cache ada).
        if (gatewayHasToken) {
            val hadCache = loadGwCache()
            checkGateway(silent = hadCache)
        }
        if (opencodeAddr.isNotBlank()) checkOpencode()
        scheduleGwTick()
        // Checkpoint (usulan tim): tugas gateway yang masih jalan/antre
        // saat app ditutup lanjut dipantau per lane dari progres
        // terakhir tersimpan, bukan hilang/mulai nol.
        if (gatewayHasToken) {
            for (idx in 0..2) {
                val active = tasks.firstOrNull {
                    laneIdx(Mode.entries.firstOrNull { m -> m.label == it.mode } ?: Mode.TEAM) == idx &&
                        (it.status.startsWith("jalan") || it.status == "menunggu koneksi") &&
                        !it.sessionId.isNullOrBlank()
                }
                if (active != null) {
                    setLaneRunning(idx, true)
                    memberStatus[idx] = "kerja"
                    active.steps.add(Step(MEMBERS[idx].name,
                        "App dibuka lagi — lanjut mantau tugas ini dari checkpoint terakhir.", now()))
                    val gwId = active.sessionId!!
                    bg { pollGateway(active, gwId, idx) }
                }
            }
            saveTasks()
        }
    }

    private fun gwClient(): KrumGatewayClient =
        KrumGatewayClient(gatewayAddr, TokenStore.read(context, "gateway"))

    /** Tick presence adaptif (v1.8.3): 5 detik saat tugas aktif,
     *  20 detik saat idle, berhenti total saat app background
     *  (onBackground) dan lanjut + refresh langsung saat foreground. */
    private fun scheduleGwTick() {
        gwTick?.let { main.removeCallbacks(it) }
        if (!foreground) return
        val tick = object : Runnable {
            override fun run() {
                if (foreground && gatewayHasToken) checkGateway(silent = true)
                scheduleGwTick()
            }
        }
        gwTick = tick
        main.postDelayed(tick, if (running) 5_000 else 20_000)
    }

    fun onForeground() {
        foreground = true
        if (gatewayHasToken) checkGateway(silent = true)
        scheduleGwTick()
    }

    fun onBackground() {
        foreground = false
        gwTick?.let { main.removeCallbacks(it) }
    }

    /**
     * Tes koneksi asli ke gateway: GET /status dengan token pairing.
     * v1.8.3: (1) guard anti-tumpang-tindih — panggilan saat check
     * sebelumnya masih jalan dilewati, bukan antre request baru;
     * (2) request paralel, bukan berurutan 5x; (3) tick silent hanya
     * status+sessions (ringan), models/team/thread maks 1x/menit
     * atau saat refresh manual.
     */
    fun checkGateway(silent: Boolean = false) {
        if (!gatewayHasToken) { gwState = "belum"; return }
        synchronized(this) {
            if (gwCheckInFlight) return
            gwCheckInFlight = true
        }
        if (!silent) { gwState = "cek"; gwError = "" }
        val full = !silent || System.currentTimeMillis() - gwLastFullMs >= 60_000
        bg {
            try {
                val client = gwClient()
                var sess: List<GwSession> = emptyList()
                var models: Map<String, GwLaneModels> = emptyMap()
                var team: GwTeam? = null
                var thread: List<GwThreadMsg> = emptyList()
                val workers = mutableListOf<Thread>()
                workers += Thread { sess = try { client.sessions() } catch (_: Exception) { emptyList() } }
                if (full) {
                    workers += Thread { models = try { client.models() } catch (_: Exception) { emptyMap() } }
                    workers += Thread { team = try { client.team() } catch (_: Exception) { null } }
                    workers += Thread { thread = try { client.thread() } catch (_: Exception) { emptyList() } }
                }
                workers.forEach { it.start() }
                val gwStatus = try {
                    client.status()
                } catch (e: Exception) {
                    workers.forEach { it.join(12_000) }
                    throw e
                }
                workers.forEach { it.join(12_000) }
                if (full) gwLastFullMs = System.currentTimeMillis()
                val lanes = gwStatus.lanes
                main.post {
                    gwState = "terhubung"; gwError = ""; gwLastCheck = now()
                    gwVersion = gwStatus.version; gwKrumContext = gwStatus.krumContext
                    if (!silent) loadDev()
                    gwSharedMemory = gwStatus.sharedMemory
                    if (team != null) gwTeam = team
                    if (thread.isNotEmpty()) { gwThread.clear(); gwThread.addAll(thread) }
                    listOf("Muse", "jcode", "opencode").forEachIndexed { i, id ->
                        gwLanes[i] = lanes[id]
                        memberStatus[i] = when (lanes[id]?.state) {
                            "ready" -> "siap"; "working" -> "kerja"; else -> "offline"
                        }
                    }
                    gwSessions.clear(); gwSessions.addAll(sess)
                    if (models.isNotEmpty()) {
                        listOf("Muse", "jcode", "opencode").forEachIndexed { i, id ->
                            models[id]?.let { gwModels[i] = it }
                        }
                        modelsSource = "daftar dari gateway (GET /models)"
                    }
                    saveGwCache()
                }
            } catch (e: Exception) {
                main.post { gwState = "gagal"; gwError = e.message ?: "gagal terhubung gateway"; gwLastCheck = now() }
            } finally {
                gwCheckInFlight = false
            }
        }
    }

    /** Cache presence/sesi terakhir (v1.8.3): tampil instan saat app
     *  dibuka, label jujur "cache HH:mm" di gwLastCheck sampai refresh
     *  asli selesai. Semua defensif try/catch: cache rusak = abaikan,
     *  tidak boleh bikin crash startup. */
    private fun loadGwCache(): Boolean {
        return try {
            val raw = prefs.getString("gw_cache", null) ?: return false
            val o = JSONObject(raw)
            val ts = o.optLong("ts")
            if (ts <= 0 || System.currentTimeMillis() - ts > 12 * 3_600_000L) return false
            val lanes = o.optJSONArray("lanes") ?: return false
            var any = false
            for (i in 0 until minOf(3, lanes.length())) {
                val l = lanes.optJSONObject(i) ?: continue
                val lane = GwLane(
                    l.optString("state", "?"), l.optString("detail", ""),
                    l.optString("current", ""), l.optString("last", ""),
                )
                gwLanes[i] = lane
                memberStatus[i] = when (lane.state) {
                    "ready" -> "siap"; "working" -> "kerja"; else -> "offline"
                }
                any = true
            }
            if (!any) return false
            gwVersion = o.optString("version", "")
            gwKrumContext = o.optBoolean("krumContext", false)
            gwSharedMemory = o.optBoolean("sharedMemory", false)
            val sess = o.optJSONArray("sessions")
            if (sess != null) {
                gwSessions.clear()
                for (i in 0 until sess.length()) {
                    val s = sess.optJSONObject(i) ?: continue
                    gwSessions.add(GwSession(
                        s.optString("id"), s.optString("lane"), s.optString("title"),
                        s.optString("status"), s.optLong("updatedAt"),
                        s.optString("preview"), s.optString("model").ifBlank { null },
                        s.optString("mode"),
                    ))
                }
            }
            gwState = "terhubung"
            gwLastCheck = "cache " + fmtTime(ts)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun saveGwCache() {
        try {
            val lanes = JSONArray()
            for (l in gwLanes) {
                lanes.put(JSONObject()
                    .put("state", l?.state ?: "?").put("detail", l?.detail ?: "")
                    .put("current", l?.currentTask ?: "").put("last", l?.lastResult ?: ""))
            }
            val sess = JSONArray()
            for (s in gwSessions.take(50)) {
                sess.put(JSONObject()
                    .put("id", s.id).put("lane", s.lane).put("title", s.title)
                    .put("status", s.status).put("updatedAt", s.updatedAt)
                    .put("preview", s.preview).put("model", s.model ?: "")
                    .put("mode", s.mode))
            }
            val o = JSONObject()
                .put("ts", System.currentTimeMillis())
                .put("version", gwVersion)
                .put("krumContext", gwKrumContext)
                .put("sharedMemory", gwSharedMemory)
                .put("lanes", lanes).put("sessions", sess)
            prefs.edit().putString("gw_cache", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun ocClient(): OpencodeClient =
        OpencodeClient(opencodeAddr, TokenStore.read(context, "opencode"))

    private fun bg(block: () -> Unit) = Thread {
        try { block() } catch (_: Exception) { }
    }.start()

    /** Tes koneksi asli: GET /global/health dengan auth pairing. */
    fun checkOpencode() {
        if (opencodeAddr.isBlank()) { ocState = "belum"; return }
        ocState = "cek"; ocError = ""
        bg {
            try {
                val v = ocClient().health()
                main.post {
                    ocVersion = v; ocState = "terhubung"; memberStatus[2] = "siap"
                }
                refreshOcSessions()
                refreshOcPermissions()
            } catch (e: Exception) {
                main.post {
                    ocState = "gagal"; ocError = e.message ?: "gagal terhubung"
                    memberStatus[2] = "offline"
                }
            }
        }
    }

    fun refreshOcSessions() {
        if (opencodeAddr.isBlank()) return
        bg {
            try {
                val list = ocClient().listSessions()
                main.post { ocSessions.clear(); ocSessions.addAll(list) }
            } catch (e: Exception) {
                main.post { ocError = e.message ?: "" }
            }
        }
    }

    fun refreshOcPermissions() {
        if (opencodeAddr.isBlank()) return
        bg {
            try {
                val list = ocClient().permissions()
                main.post { ocPermissions.clear(); ocPermissions.addAll(list) }
            } catch (_: Exception) { }
        }
    }

    fun loadOcDiff(sessionId: String) {
        bg {
            try {
                val list = ocClient().diff(sessionId)
                main.post {
                    ocDiff.clear(); ocDiff.addAll(list); ocDiffSessionId = sessionId
                }
            } catch (e: Exception) {
                main.post { ocError = e.message ?: "" }
            }
        }
    }

    /** Approval asli: "once" = setujui sekali, "reject" = tolak. */
    fun replyOcPermission(requestId: String, approve: Boolean) {
        bg {
            try {
                ocClient().replyPermission(requestId, if (approve) "once" else "reject")
            } catch (e: Exception) {
                main.post { ocError = e.message ?: "" }
            }
            refreshOcPermissions()
        }
    }

    fun abortOc() {
        val sid = ocActiveSessionId ?: return
        bg {
            try { ocClient().abort(sid) } catch (_: Exception) { }
        }
    }

    private fun now(): String =
        SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date())

    private fun fmtTime(ts: Long): String =
        if (ts > 0) SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(ts)) else now()

    private fun seedSessions() {
        if (sessions.isNotEmpty()) return
        val t = System.currentTimeMillis()
        sessions.addAll(
            listOf(
                LaneSession("demo-claude-01", "Muse", "Contoh: rencana fitur login", "demo", t - 12 * 60_000),
                LaneSession("demo-jcode-01", "jcode", "Contoh: perbaiki bug kas", "demo", t - 3 * 3_600_000),
                LaneSession("demo-jcode-02", "jcode", "Contoh: refactor bot WA", "demo", t - 26 * 3_600_000),
                LaneSession("demo-opencode-01", "opencode", "Contoh: eksperimen UI dashboard", "demo", t - 5 * 3_600_000),
                LaneSession("demo-opencode-02", "opencode", "Contoh: tambah test API", "demo", t - 50 * 3_600_000),
            )
        )
    }

    /** Langkah utama pairing: tukar kode 6 digit sekali pakai jadi token permanen (otomatis, tersimpan terenkripsi). */
    fun pairWithCode() {
        val code = pairCode.filter { it.isDigit() }
        prefs.edit().putString("gateway_addr", gatewayAddr.trim()).apply()
        if (code.length != 6) {
            gwState = "gagal"
            gwError = "Kode pairing harus 6 angka. Kode ini BUKAN token permanen — ketik .kodekrum ke bot WA buat kode baru, lalu masukkan di sini sebelum kedaluwarsa."
            return
        }
        gwState = "cek"; gwError = ""
        bg {
            try {
                val token = KrumGatewayClient(gatewayAddr, "").pair(code)
                TokenStore.write(context, "gateway", token)
                main.post { pairCode = ""; gatewayHasToken = true; pairingSaved = true; TeamWatchService.start(context); checkGateway() }
            } catch (e: Exception) {
                main.post { gwState = "gagal"; gwError = e.message ?: "kode pairing ditolak" }
            }
        }
    }

    fun savePairing() {
        prefs.edit().putString("gateway_addr", gatewayAddr.trim()).apply()
        val gwInput = gatewayToken.trim()
        gatewayToken = ""
        if (gwInput.isNotBlank() && gwInput.replace(" ", "").all { it.isDigit() } && gwInput.replace(" ", "").length <= 8) {
            // Diisi kode 6 angka di field token? Itu kode pairing — tukar otomatis, jangan simpan sebagai token.
            gwState = "cek"; gwError = ""
            bg {
                try {
                    val token = KrumGatewayClient(gatewayAddr, "").pair(gwInput)
                    TokenStore.write(context, "gateway", token)
                    main.post { gatewayHasToken = true; TeamWatchService.start(context); checkGateway() }
                } catch (e: Exception) {
                    main.post { gwState = "gagal"; gwError = e.message ?: "kode pairing ditolak" }
                }
            }
        } else if (gwInput.isNotBlank()) { TokenStore.write(context, "gateway", gwInput); gatewayHasToken = true; TeamWatchService.start(context) }
        prefs.edit()
            .putString("claude_addr", claudeAddr.trim())
            .putString("jcode_addr", jcodeAddr.trim())
            .putString("opencode_addr", opencodeAddr.trim())
            .apply()
        if (claudeToken.isNotBlank()) { TokenStore.write(context, "claude", claudeToken.trim()); claudeHasToken = true }
        if (jcodeToken.isNotBlank()) { TokenStore.write(context, "jcode", jcodeToken.trim()); jcodeHasToken = true }
        if (opencodeToken.isNotBlank()) { TokenStore.write(context, "opencode", opencodeToken.trim()); opencodeHasToken = true }
        // kosongkan field token setelah simpan — tidak ditampilkan ulang
        claudeToken = ""; jcodeToken = ""; opencodeToken = ""
        pairingSaved = true
        if (gatewayHasToken) checkGateway()
        // Langsung buktikan koneksi opencode dari respons server.
        if (opencodeAddr.isNotBlank()) checkOpencode() else ocState = "belum"
    }

    fun clearToken(lane: String) {
        TokenStore.clear(context, lane)
        when (lane) {
            "gateway" -> { TeamWatchService.stop(context); gatewayHasToken = false; gatewayToken = ""; pairCode = ""; gwState = "belum"; gwError = ""; gwLastCheck = ""; for (i in gwLanes.indices) gwLanes[i] = null }
            "claude" -> { claudeHasToken = false; claudeToken = "" }
            "jcode" -> { jcodeHasToken = false; jcodeToken = "" }
            else -> { opencodeHasToken = false; opencodeToken = "" }
        }
        pairingSaved = false
    }

    fun laneConfigured(id: String): Boolean = when (id) {
        "Muse" -> claudeAddr.isNotBlank()
        "jcode" -> jcodeAddr.isNotBlank()
        else -> opencodeAddr.isNotBlank()
    }

    /**
     * Kirim perintah dari composer. Antrean + status kerja PER LANE
     * (v1.8.4): lane ini sibuk = antre di lane ini saja, lane lain
     * tetap bisa dikirim langsung paralel.
     */
    fun send() {
        val prompt = draft.trim()
        val image = pendingImage
        if (prompt.isEmpty() && image == null) return
        // Mention @ (v1.8.8): routing nyata lewat mode/lane existing.
        // Satu lane disebut = tugas ke lane itu; @tim/@semua atau
        // beberapa lane = Tim penuh. @kumi saja = visual, mode tetap.
        val routed = mentionRouteMode(prompt)
        if (routed != null && routed != mode) {
            val handles = mentionsIn(prompt).joinToString(" ") { "@" + it.handle }
            laneNote = "Mention $handles — tugas diarahkan ke ${modeShort(routed)}."
            mode = routed
        }
        if (image != null) {
            // Foto hanya jalur gateway ke Muse (ketua). Lane anggota
            // langsung + demo/direct tidak memegang file-nya — tolak
            // jujur, foto + caption tetap di composer, tidak hilang.
            if (!gatewayHasToken) {
                attachNote = "Foto butuh pairing gateway dulu (tab Pairing) — tanpa gateway foto tidak bisa dikirim."
                return
            }
            if (mode == Mode.JCODE || mode == Mode.OPENCODE) {
                attachNote = "Foto hanya bisa ke Tim penuh / Muse aja (ketua yang melihat gambar, lalu bisa delegasikan ke anggota). Mention/mode lane anggota tidak bisa menerima foto — ganti ke @Muse/@tim, foto tetap terlampir."
                return
            }
        }
        if (routed == null) laneNote = ""
        if (isRunning(mode)) {
            enqueueCmd(mode, prompt, image)
            draft = ""; pendingImage = null; attachNote = ""
            return
        }
        draft = ""; pendingImage = null; attachNote = ""
        dispatch(mode, prompt, image)
    }

    /** Jalankan perintah ke lane mode-nya tanpa menyentuh composer/mode UI. */
    private fun dispatch(
        m: Mode, prompt: String, image: PendingImage? = null,
        existing: TaskItem? = null,
    ) {
        if (convOf(m).isBlank()) {
            setConv(m, "ses" + System.currentTimeMillis().toString(36) + m.ordinal)
        }
        if (gatewayHasToken) { sendGateway(m, prompt, image, existing); return }
        if (m == Mode.OPENCODE) { sendOpencode(prompt, existing); return }
        val idx = laneIdx(m)
        setLaneRunning(idx, true)
        decideDiff(null)
        // Task ack antre dipakai lagi (bukan bubble kedua) — dedupe.
        val task = existing ?: TaskItem(System.currentTimeMillis(), prompt, m.label, "jalan (demo)",
            System.currentTimeMillis(), convId = convOf(m))
        task.status = "jalan (demo)"; task.ackState = "lokal"; task.convId = convOf(m)
        if (existing == null) tasks.add(0, task)
        val plan: List<Pair<Int?, Step>> = when (m) {
            Mode.TEAM -> listOf(
                0 to Step("Muse", "Perintah diterima. Gue pecah jadi 2 bagian: implementasi + pengecekan.", now()),
                0 to Step("Muse", "Assign: jcode pegang implementasi, opencode pegang test/cek.", now()),
                1 to Step("jcode", "Mulai ngerjain bagian implementasi… (demo)", now()),
                2 to Step("opencode", "Mulai nyiapin pengecekan… (demo)", now()),
                1 to Step("jcode", "Implementasi selesai, diff siap direview di tab Diff. (demo)", now()),
                2 to Step("opencode", "Pengecekan lolos, nggak ada regresi ketemu. (demo)", now()),
                0 to Step("Muse", "Verifikasi: hasil dua anggota konsisten. Nunggu approve kamu di tab Diff.", now()),
            )
            Mode.CLAUDE -> listOf(
                0 to Step("Muse", "Perintah diterima, gue kerjain sendiri tanpa anggota. (demo)", now()),
                0 to Step("Muse", "Selesai (demo). Hubungkan lane Muse buat hasil beneran.", now()),
            )
            Mode.JCODE -> listOf(
                1 to Step("jcode", "Perintah diterima langsung di lane jcode. (demo)", now()),
                1 to Step("jcode", "Selesai (demo), diff siap direview di tab Diff.", now()),
            )
            Mode.OPENCODE -> listOf(
                2 to Step("opencode", "Perintah diterima langsung di lane opencode. (demo)", now()),
                2 to Step("opencode", "Selesai (demo), diff siap direview di tab Diff.", now()),
            )
        }
        plan.forEachIndexed { i, (memberIdx, step) ->
            main.postDelayed({
                if (task.status == "dibatalkan") return@postDelayed
                if (memberIdx != null && !gatewayHasToken) memberStatus[memberIdx] = "kerja"
                task.steps.add(step.copy(time = now()))
                if (i == plan.lastIndex) {
                    task.status = "selesai (demo)"
                    setLaneRunning(idx, false)
                    if (!gatewayHasToken) {
                        memberStatus[idx] = if (idx == 2 && ocState == "terhubung") "siap" else "demo"
                    }
                    saveTasks()
                    maybeSendQueued()
                }
            }, 700L * (i + 1))
        }
        saveTasks()
    }

    /** Kirim perintah preset (usulan/approve update) sebagai tugas tim. */
    fun sendPreset(prompt: String) {
        mode = Mode.TEAM
        screen = Screen.TASK
        if (isRunning(Mode.TEAM)) { enqueueCmd(Mode.TEAM, prompt); return }
        dispatch(Mode.TEAM, prompt)
    }

    /** Handoff asli dari app: Muse (ketua) delegasikan subtugas ke
     *  jcode/opencode via gateway; memori bersama disuntik gateway,
     *  hasil balik diverifikasi Muse otomatis. */
    fun sendHandoff() {
        val prompt = handoffDraft.trim()
        if (prompt.isEmpty() || handoffBusy) return
        if (!gatewayHasToken) { handoffNote = "Pairing gateway dulu di tab Pairing — handoff butuh gateway asli."; return }
        handoffBusy = true; handoffNote = ""
        val lane = handoffLane
        bg {
            try {
                val h = gwClient().handoff(lane, prompt, modelOf(lane).ifBlank { null })
                main.post {
                    handoffBusy = false; handoffDraft = ""
                    handoffNote = "Handoff Muse -> $lane jalan (id ${h.id}). Hasilnya diverifikasi Muse otomatis."
                    checkGateway()
                    if (h.childTaskId.isNotBlank()) openGwSession(h.childTaskId)
                }
            } catch (e: Exception) {
                main.post { handoffBusy = false; handoffNote = "Handoff gagal: " + (e.message ?: "gateway tidak menjawab") }
            }
        }
    }

    // Usulan/approve update v1.8.0 lewat gateway /proposals
    // (requestProposal/approveProposal/rejectProposal di atas),
    // bukan lagi preset chat: status + hasil terstruktur di app.

    /** Jalanin antrean tiap lane yang bebas (per lane, bukan global).
     *  Tidak membajak mode/draft composer yang lagi dibuka owner. */
    fun maybeSendQueued() {
        var progressed = true
        while (progressed) {
            progressed = false
            for (m in Mode.entries) {
                if (isRunning(m)) continue
                val qi = queue.indexOfFirst { it.mode == m }
                if (qi >= 0) {
                    val q = queue.removeAt(qi)
                    dispatch(q.mode, q.prompt, q.image,
                        tasks.firstOrNull { it.id == q.taskId })
                    progressed = true
                }
            }
        }
    }


    /** Teks bubble buat perintah (foto = prefix kamera, sama di semua jalur). */
    fun shownPrompt(prompt: String, image: PendingImage?): String = when {
        image == null -> prompt
        prompt.isBlank() -> "📷 Foto"
        else -> "📷 $prompt"
    }

    /**
     * Antre + ack lokal instan (v1.8.6): bubble user tampil SEKARANG
     * walau lane sibuk, status "antre lokal" + posisi per lane.
     * Saat lane bebas, task yang sama yang di-dispatch (taskId di
     * QueuedCmd) — tidak ada bubble/step dobel.
     */
    fun enqueueCmd(m: Mode, prompt: String, image: PendingImage? = null) {
        if (convOf(m).isBlank()) {
            setConv(m, "ses" + System.currentTimeMillis().toString(36) + m.ordinal)
        }
        val idx = laneIdx(m)
        val pos = queue.count { laneIdx(it.mode) == idx } + 1
        val task = TaskItem(
            System.currentTimeMillis(), shownPrompt(prompt, image), m.label,
            "jalan (antre lokal · lane ${laneName(idx)})",
            System.currentTimeMillis(),
            real = gatewayHasToken || m == Mode.OPENCODE,
            hasImage = image != null, imageThumb = image?.thumb,
            convId = convOf(m), ackState = "antre",
            clientMsgId = "cm" + System.currentTimeMillis().toString(36) +
                (100000..999999).random().toString(36),
        )
        task.steps.add(Step(MEMBERS[idx].name,
            "Diterima lokal — antre #$pos di lane ${laneName(idx)}. " +
            "Lane lain tetap bisa jalan; Stop lane ${laneName(idx)} hanya membatalkan lane ini.", now()))
        tasks.add(0, task)
        queue.add(QueuedCmd(m, prompt, image, task.id))
        laneNote = "Antre #$pos di lane ${laneName(idx)} — lane lain tetap bisa jalan."
        saveTasks()
    }

    /** Batalkan satu antrean: bubble ack-nya ditandai batal, bukan hilang diam-diam. */
    fun cancelQueued(q: QueuedCmd) {
        queue.remove(q)
        markQueuedCancelled(q, "dibatalkan owner")
        saveTasks()
    }

    /**
     * Coba lagi ack gagal (v1.8.6): kirim ulang prompt yang sama
     * memakai TaskItem + clientMsgId yang SAMA — gateway dedupe,
     * jadi kalau POST pertama sebenarnya sampai, tidak jadi tugas
     * dobel. Foto gagal tidak dikirim diam-diam tanpa foto (file
     * aslinya tidak disimpan): owner diminta lampirkan ulang.
     */
    fun retryFailed(t: TaskItem) {
        if (t.ackState != "gagal") return
        val m = Mode.entries.firstOrNull { it.label == t.mode } ?: Mode.TEAM
        if (t.hasImage) {
            t.steps.add(Step(MEMBERS[laneIdx(m)].name,
                "Foto aslinya tidak tersimpan buat kirim ulang otomatis — lampirkan lagi fotonya di composer, lalu kirim ulang manual.", now()))
            saveTasks(); return
        }
        t.lastError = ""
        if (isRunning(m)) {
            val idx = laneIdx(m)
            val pos = queue.count { laneIdx(it.mode) == idx } + 1
            t.ackState = "antre"
            t.status = "jalan (antre lokal · lane ${laneName(idx)})"
            t.steps.add(Step(MEMBERS[idx].name,
                "Coba lagi: diterima lokal — antre #$pos di lane ${laneName(idx)} (id kiriman sama, anti dobel).", now()))
            queue.add(QueuedCmd(m, t.prompt, null, t.id))
            saveTasks()
        } else {
            dispatch(m, t.prompt, null, t)
        }
    }

    fun markQueuedCancelled(q: QueuedCmd, why: String) {
        val t = tasks.firstOrNull { it.id == q.taskId } ?: return
        if (t.ackState != "antre") return
        t.ackState = "batal"; t.status = "dibatalkan"
        t.steps.add(Step(MEMBERS[laneIdx(q.mode)].name,
            "Antrean lokal dibatalkan ($why) — perintah belum terkirim ke gateway.", now()))
    }

    /** Tambah step kalau teks persis sama belum ada (anti step dobel). */
    fun addStepOnce(task: TaskItem, who: String, text: String) {
        if (task.steps.none { it.who == who && it.text == text }) {
            task.steps.add(Step(who, text, now()))
        }
    }

    /**
     * Rekonsiliasi steps gateway (v1.8.6): steps server jadi urutan
     * utama, ack lokal (antre/mengirim/terkirim) dipertahankan di
     * depan, duplikat (who+teks ternormalisasi) dibuang. Mengganti
     * clear()+addAll lama yang menghapus ack / bisa mendobelkan.
     */
    fun mergeServerSteps(task: TaskItem, mapped: List<Step>) {
        if (mapped.isEmpty()) return
        fun key(st: Step) = st.who.lowercase() + "|" +
            st.text.trim().lowercase().replace(Regex("\\s+"), " ")
        val serverKeys = mapped.map { key(it) }.toSet()
        val localAck = task.steps.filter { st ->
            key(st) !in serverKeys && (
                st.text.startsWith("Diterima lokal") ||
                st.text.startsWith("Mengirim perintah") ||
                st.text.startsWith("Gateway menerima tugas"))
        }
        val seen = mutableSetOf<String>()
        val merged = (localAck + mapped).filter { seen.add(key(it)) }
        val same = task.steps.size == merged.size &&
            task.steps.zip(merged).all { (a, b) -> a.who == b.who && a.text == b.text }
        if (!same) {
            task.steps.clear(); task.steps.addAll(merged); saveTasks()
        }
    }

    /** Ulangi perintah task lama (mode sama); antre di lane-nya kalau sibuk. */
    fun retryTask(t: TaskItem) {
        val m = Mode.entries.firstOrNull { it.label == t.mode } ?: Mode.TEAM
        if (t.convId.isNotBlank()) setConv(m, t.convId)
        if (isRunning(m)) { enqueueCmd(m, t.prompt); return }
        dispatch(m, t.prompt)
    }

    /** Aksi kartu checkpoint v1.8.5: continue = lanjut dari ringkasan
     *  checkpoint gateway (agent verifikasi dulu), retry = ulangi dari
     *  awal, cancel = batalkan tugas lane ini. Gateway menolak dobel
     *  (409) — error tampil jujur. Sesi percakapan lane dipertahankan. */
    fun checkpointAction(task: TaskItem, action: String) {
        val gwId = task.sessionId
        val m = Mode.entries.firstOrNull { it.label == task.mode } ?: Mode.TEAM
        val idx = laneIdx(m)
        if (gwId.isNullOrBlank() || !gatewayHasToken) {
            if (action == "cancel") { task.checkpointDismissed = true; saveTasks() }
            else retryTask(task)
            return
        }
        if (laneRunning[idx] && action != "cancel") return
        bg {
            try {
                val gw = gwClient().resumeTask(gwId, action)
                main.post {
                    if (action == "cancel") {
                        task.cancelRequested = true
                        task.status = "dibatalkan"
                        task.checkpointPhase = "dibatalkan"
                        task.checkpointDismissed = true
                        task.steps.add(Step(MEMBERS[idx].name,
                            "Dibatalkan dari checkpoint. Hasil yang datang belakangan diabaikan gateway.", now()))
                        memberStatus[idx] = "siap"; setLaneRunning(idx, false)
                        saveTasks(); maybeSendQueued(); checkGateway(silent = true)
                    } else {
                        task.checkpointDismissed = true
                        val shown = if (action == "continue")
                            "Lanjutkan dari checkpoint: " + task.prompt else task.prompt
                        val next = TaskItem(
                            System.currentTimeMillis(), shown, task.mode,
                            "jalan (asli)", System.currentTimeMillis(),
                            real = true, sessionId = gw.id, convId = task.convId,
                        )
                        next.checkpointPhase = gw.checkpoint.phase
                        next.steps.add(Step(MEMBERS[idx].name,
                            if (action == "continue")
                                "Melanjutkan dari checkpoint — agent verifikasi ringkasan perubahan dulu sebelum lanjut…"
                            else "Mengulangi perintah dari awal…", now()))
                        tasks.add(0, next)
                        setLaneRunning(idx, true); memberStatus[idx] = "kerja"
                        saveTasks()
                        bg { pollGateway(next, gw.id, idx) }
                    }
                }
            } catch (e: Exception) {
                main.post {
                    val msg = e.message ?: "gateway tidak menjawab"
                    task.lastError = if (msg.contains("404") || msg.contains("route tidak ada"))
                        "Gateway belum mendukung resume checkpoint (perlu gateway v1.8.5). " + msg else msg
                    task.steps.add(Step(MEMBERS[idx].name,
                        "Aksi checkpoint gagal: " + task.lastError, now()))
                    saveTasks()
                }
            }
        }
    }

    fun dismissCheckpoint(task: TaskItem) {
        task.checkpointDismissed = true; saveTasks()
    }

    /** Buka sesi gateway jadi chat (v1.8.4): GET /session/{id} semua
     *  tugas percakapan lane itu; id tugas lama juga diterima gateway. */
    fun openGwSession(id: String) {
        markSeen(id)
        bg {
            try {
                val list = gwClient().sessionTasks(id)
                main.post {
                    gwError = ""
                    val first = list.firstOrNull()
                    val known = gwSessions.firstOrNull { it.id == id }
                    val modeKey = first?.mode ?: known?.mode ?: "team"
                    val m = when (modeKey) {
                        "Muse" -> Mode.CLAUDE; "jcode" -> Mode.JCODE
                        "opencode" -> Mode.OPENCODE; else -> Mode.TEAM
                    }
                    val conv = first?.sessionId?.takeIf { it.isNotBlank() } ?: id
                    mode = m
                    setConv(m, conv)
                    for (gw in list) {
                        val existing = tasks.firstOrNull { it.sessionId == gw.id }
                            ?: if (gw.clientMsgId.isNotBlank())
                                tasks.firstOrNull { it.clientMsgId == gw.clientMsgId }
                            else null
                        val task = existing ?: TaskItem(
                            if (gw.createdAt > 0) gw.createdAt else System.currentTimeMillis(),
                            gw.prompt.ifBlank { "(perintah dari sesi gateway)" }, m.label,
                            "jalan (asli)", if (gw.createdAt > 0) gw.createdAt else System.currentTimeMillis(),
                            real = true, sessionId = gw.id, convId = conv,
                        )
                        task.convId = conv
                        if (task.sessionId.isNullOrBlank()) task.sessionId = gw.id
                        if (gw.clientMsgId.isNotBlank()) task.clientMsgId = gw.clientMsgId
                        task.checkpointAt = gw.checkpoint.updatedAt
                        task.checkpointPhase = gw.checkpoint.phase
                        task.lastError = gw.error ?: gw.checkpoint.lastError ?: ""
                        if (task.status != "dibatalkan") {
                            task.status = when (gw.status) {
                                "done" -> "selesai (asli)"; "failed" -> "gagal (asli)"
                                "cancelled" -> "dibatalkan"
                                "interrupted" -> "terputus (checkpoint)"
                                "queued" -> "jalan (antre di lane ${laneName(laneIdx(m))})"
                                else -> "jalan (asli)"
                            }
                        }
                        if (task.ackState == "lokal" || task.ackState == "antre") {
                            task.ackState = "terkirim"
                        }
                        mergeServerSteps(task, gw.steps.map { st ->
                            val who = when (st.who) {
                                "Muse" -> "Muse"; "jcode" -> "jcode"
                                "opencode" -> "opencode"; else -> st.who
                            }
                            Step(who, st.text, fmtTime(st.ts))
                        })
                        // Dedupe: satu id gateway = satu task lokal.
                        tasks.removeAll { it !== task && it.sessionId == gw.id }
                        if (existing == null) tasks.add(0, task)
                    }
                    screen = Screen.TASK
                    saveTasks()
                    // Lanjut pantau tugas aktif sesi ini (checkpoint),
                    // hanya lane-nya sendiri.
                    val idx = laneIdx(m)
                    val activeGw = list.lastOrNull { it.status == "running" || it.status == "queued" }
                    if (activeGw != null && !laneRunning[idx]) {
                        val task = tasks.firstOrNull { it.sessionId == activeGw.id }
                        if (task != null && task.status != "dibatalkan") {
                            setLaneRunning(idx, true)
                            memberStatus[idx] = "kerja"
                            bg { pollGateway(task, activeGw.id, idx) }
                        }
                    }
                }
            } catch (e: Exception) {
                main.post { gwError = "Gagal buka sesi: " + (e.message ?: "gateway tidak menjawab") }
            }
        }
    }

    /** Perintah asli ke lane opencode: buat sesi -> prompt_async -> pantau hasil server. */
    private fun sendOpencode(prompt: String, existing: TaskItem? = null) {
        val task = existing ?: TaskItem(
            System.currentTimeMillis(), prompt, Mode.OPENCODE.label,
            "jalan (mengirim…)", System.currentTimeMillis(), real = true,
            convId = convOf(Mode.OPENCODE),
        )
        task.status = "jalan (mengirim…)"; task.ackState = "lokal"
        task.convId = convOf(Mode.OPENCODE)
        if (existing == null) tasks.add(0, task)
        addStepOnce(task, "opencode", "Mengirim perintah ke server opencode…")
        if (opencodeAddr.isBlank()) {
            task.status = "gagal (belum pairing)"; task.ackState = "gagal"
            task.steps.add(Step("opencode", "Belum pairing: isi alamat server opencode serve + password-nya di tab Pairing dulu. Perintah tidak dikirim ke mana-mana.", now()))
            saveTasks()
            return
        }
        setLaneRunning(2, true)
        memberStatus[2] = "kerja"
        bg {
            try {
                val client = ocClient()
                val version = client.health()
                main.post {
                    ocVersion = version; ocState = "terhubung"
                    task.steps.add(Step("opencode", "Terhubung ke server opencode v$version (health OK).", now()))
                }
                val session = client.createSession("Krum: " + prompt.take(60))
                task.sessionId = session.id
                main.post {
                    ocActiveSessionId = session.id
                    task.steps.add(Step("opencode", "Sesi asli dibuat: ${session.id}", now()))
                }
                client.promptAsync(session.id, prompt)
                main.post {
                    task.status = "jalan (terkirim, menunggu tim)"; task.ackState = "terkirim"
                    addStepOnce(task, "opencode", "Perintah diterima server (prompt_async 204), agent mulai kerja…")
                    saveTasks()
                }
                pollOpencode(client, task, session.id)
            } catch (e: Exception) {
                main.post {
                    ocState = "gagal"; ocError = e.message ?: "gagal"
                    task.status = "gagal (asli)"
                    task.steps.add(Step("opencode", "Gagal: ${e.message}", now()))
                    memberStatus[2] = "offline"
                    setLaneRunning(2, false)
                    saveTasks()
                    maybeSendQueued()
                }
            }
        }
        saveTasks()
    }

    /** Perintah asli via krum-gateway: semua mode (tim/Muse/jcode/opencode). */
    private fun sendGateway(
        m: Mode, prompt: String, image: PendingImage? = null,
        existing: TaskItem? = null,
    ) {
        // v1.8.3 ack instan + v1.8.6: task ack antre dipakai lagi,
        // status lokal -> terkirim saat ack gateway balik.
        val memberIdx = laneIdx(m)
        val conv = convOf(m)
        val task = existing ?: TaskItem(
            System.currentTimeMillis(), shownPrompt(prompt, image), m.label,
            "jalan (mengirim…)", System.currentTimeMillis(), real = true,
            hasImage = image != null, imageThumb = image?.thumb, convId = conv,
        )
        task.status = "jalan (mengirim…)"; task.ackState = "lokal"; task.convId = conv
        if (task.clientMsgId.isBlank()) {
            task.clientMsgId = "cm" + System.currentTimeMillis().toString(36) +
                (100000..999999).random().toString(36)
        }
        if (existing == null) tasks.add(0, task)
        addStepOnce(task, MEMBERS[memberIdx].name,
            "Mengirim perintah ke gateway (sesi ${modeShortLabel(m)})…")
        setLaneRunning(memberIdx, true)
        memberStatus[memberIdx] = "kerja"
        val modeKey = when (m) {
            Mode.TEAM -> "team"; Mode.CLAUDE -> "Muse"
            Mode.JCODE -> "jcode"; Mode.OPENCODE -> "opencode"
        }
        bg {
            try {
                val client = gwClient()
                val gw = when (m) {
                    Mode.JCODE -> client.createTask(modeKey, prompt, model = jcodeModel.ifBlank { null }, sessionId = conv, clientMsgId = task.clientMsgId)
                    Mode.OPENCODE -> client.createTask(modeKey, prompt, model = opencodeModel.ifBlank { null }, sessionId = conv, clientMsgId = task.clientMsgId)
                    Mode.TEAM -> client.createTask(
                        modeKey, prompt,
                        models = mapOf(
                            "jcode" to jcodeModel, "opencode" to opencodeModel,
                        ).filterValues { it.isNotBlank() },
                        image = image?.image, sessionId = conv,
                        clientMsgId = task.clientMsgId,
                    )
                    Mode.CLAUDE -> client.createTask(modeKey, prompt, image = image?.image, sessionId = conv, clientMsgId = task.clientMsgId)
                }
                task.sessionId = gw.id
                if (gw.sessionId.isNotBlank()) task.convId = gw.sessionId
                if (task.cancelRequested) {
                    // Stop ditekan sebelum id balik: batalkan sekarang.
                    try { client.cancelTask(gw.id) } catch (_: Exception) { }
                    main.post { checkGateway(silent = true) }
                    return@bg
                }
                main.post {
                    gwState = "terhubung"
                    if (gw.sessionId.isNotBlank() && convOf(m) == conv) setConv(m, gw.sessionId)
                    // Rekonsiliasi dedupe: id gateway ini hanya boleh
                    // dipegang satu task lokal (ack lokal = task ini).
                    tasks.removeAll { it !== task && it.sessionId == gw.id }
                    // Ack asli dari gateway: bedakan dari optimistis.
                    if (task.status.startsWith("jalan")) {
                        task.ackState = "terkirim"
                        task.status = if (gw.status == "queued")
                            "jalan (antre di lane ${laneName(memberIdx)})"
                        else "jalan (terkirim, menunggu tim)"
                        addStepOnce(task, MEMBERS[memberIdx].name,
                            if (gw.status == "queued")
                                "Gateway menerima tugas, antre di lane ${laneName(memberIdx)} (lane lain tetap jalan)…"
                            else "Gateway menerima tugas, ${modeShortLabel(m)} mulai kerja…")
                        saveTasks()
                    }
                }
                pollGateway(task, gw.id, memberIdx)
                checkGateway()
            } catch (e: Exception) {
                main.post {
                    gwState = "gagal"; gwError = e.message ?: "gagal"
                    task.status = "gagal (asli)"; task.ackState = "gagal"
                    task.steps.add(Step(MEMBERS[memberIdx].name, "Gagal: " + e.message, now()))
                    memberStatus[memberIdx] = "offline"; setLaneRunning(memberIdx, false); saveTasks()
                    maybeSendQueued()
                }
            }
        }
        saveTasks()
    }


    /** Pantau tugas gateway sampai selesai (dipakai kirim baru + buka sesi). */
    private fun pollGateway(task: TaskItem, gwId: String, memberIdx: Int) {
        // v1.8.2: polling tahan putus jaringan / app ditinggal.
        // Error jaringan sesaat (DNS/timeout/putus) TIDAK menandai tugas
        // gagal: tugas di gateway tetap jalan, kita retry sampai ~3 menit
        // gagal beruntun. Hanya status failed dari gateway = gagal beneran.
        val client = gwClient()
        var rounds = 0
        var failStreak = 0
        var lastError = ""
        while (true) {
            if (task.cancelRequested) return
            val gw = try {
                val r = client.task(gwId)
                if (failStreak > 0) {
                    failStreak = 0
                    main.post {
                        task.status = "jalan (asli)"
                        task.steps.add(Step(MEMBERS[memberIdx].name,
                            "Koneksi pulih, lanjut mantau tugas di gateway.", now()))
                        saveTasks()
                    }
                }
                r
            } catch (e: Exception) {
                failStreak++
                lastError = e.message ?: "gagal menghubungi gateway"
                if (failStreak == 1) {
                    main.post {
                        task.status = "menunggu koneksi"
                        task.steps.add(Step(MEMBERS[memberIdx].name,
                            "Koneksi ke gateway putus sesaat — tugas tetap jalan di gateway, " +
                            "Krum nyoba nyambung lagi otomatis. ($lastError)", now()))
                        saveTasks()
                    }
                }
                if (failStreak >= 30) {
                    // ~3 menit gagal beruntun: berhenti mantau, tapi jujur
                    // tugas mungkin masih jalan di gateway, bukan gagal.
                    main.post {
                        gwState = "gagal"; gwError = lastError
                        task.lastError = lastError; task.checkpointPhase = "menunggu koneksi"
                        task.status = "masih jalan di gateway"
                        task.steps.add(Step(MEMBERS[memberIdx].name,
                            "Belum bisa nyambung lagi setelah dicoba berulang kali. " +
                            "Tugas TIDAK dibatalkan — cek lagi nanti, hasil tetap disimpan gateway. ($lastError)", now()))
                        memberStatus[memberIdx] = "siap"; setLaneRunning(memberIdx, false); saveTasks(); maybeSendQueued()
                    }
                    return
                }
                // v1.8.3: retry rapat di awal (pulih cepat kerasa),
                // melambat kalau putus lama. 30x tetap ~3 menit total.
                Thread.sleep(when {
                    failStreak <= 2 -> 2000L
                    failStreak <= 6 -> 4000L
                    else -> 6000L
                })
                continue
            }
            val snap = gw
            main.post {
                task.checkpointAt = if (snap.checkpoint.updatedAt > 0)
                    snap.checkpoint.updatedAt else System.currentTimeMillis()
                if (snap.checkpoint.phase.isNotBlank())
                    task.checkpointPhase = snap.checkpoint.phase
                task.lastError = snap.error ?: snap.checkpoint.lastError ?: task.lastError
                if (snap.status == "running" || snap.status == "queued") {
                    if (task.status != "menunggu koneksi" && task.status != "dibatalkan") {
                        task.status = if (snap.status == "queued")
                            "jalan (antre di lane ${laneName(memberIdx)})" else "jalan (asli)"
                    }
                }
                // v1.8.6 rekonsiliasi: ack lokal dipertahankan,
                // steps server didedupe (mergeServerSteps).
                if (task.ackState == "lokal" || task.ackState == "antre") {
                    task.ackState = "terkirim"
                }
                mergeServerSteps(task, snap.steps.map { st ->
                    val who = when (st.who) {
                        "Muse" -> "Muse"; "jcode" -> "jcode"
                        "opencode" -> "opencode"; else -> st.who
                    }
                    Step(who, st.text, fmtTime(st.ts))
                })
            }
            if (gw.status != "running" && gw.status != "queued") {
                main.post {
                    task.status = when (gw.status) {
                        "done" -> "selesai (asli)"
                        "failed" -> "gagal (asli)"
                        "cancelled" -> "dibatalkan"
                        "interrupted" -> "terputus (checkpoint)"
                        else -> "masih jalan di gateway"
                    }
                    if (gw.status == "done") task.checkpointDismissed = true
                    task.lastError = gw.error ?: gw.checkpoint.lastError ?: task.lastError
                    if (gw.checkpoint.phase.isNotBlank())
                        task.checkpointPhase = gw.checkpoint.phase
                    memberStatus[memberIdx] = "siap"; setLaneRunning(memberIdx, false); saveTasks(); maybeSendQueued()
                }
                checkGateway()
                return
            }
            if (++rounds > 345) {
                main.post {
                    task.status = "masih jalan di gateway"
                    memberStatus[memberIdx] = "siap"; setLaneRunning(memberIdx, false); saveTasks(); maybeSendQueued()
                }
                return
            }
            // v1.8.3 polling adaptif: 1 detik untuk 10 putaran pertama
            // (hasil cepat kerasa langsung), lalu 2 detik, dan 3 detik
            // setelah tugas jalan >2 menit (putaran ke-66+, hemat
            // baterai/data). Batas 345 putaran = total tidur
            // 10x1 + 55x2 + 280x3 = 960 detik, pantau tetap ~16 menit
            // sama seperti v1.8.2 (320x3 detik).
            Thread.sleep(when {
                rounds <= 10 -> 1000L
                rounds <= 65 -> 2000L
                else -> 3000L
            })
        }
    }

    /** Pantau sesi asli sampai selesai/gagal/timeout pantau (10 menit). */
    private fun pollOpencode(client: OpencodeClient, task: TaskItem, sessionId: String) {
        ocPolling = true
        var lastText = ""
        var lastTools = ""
        val seenPermissions = mutableSetOf<String>()
        var idleRounds = 0
        try {
            for (round in 0 until 400) {
                Thread.sleep(if (round < 40) 1500L else 3000L)
                val status = try { client.sessionStatus()[sessionId] ?: "idle" } catch (_: Exception) { "busy" }
                val msgs = try { client.messages(sessionId) } catch (_: Exception) { emptyList() }
                val assistant = msgs.lastOrNull { it.role == "assistant" }
                val perms = try { client.permissions().filter { it.sessionId == sessionId } } catch (_: Exception) { emptyList() }
                main.post {
                    ocPermissions.clear(); ocPermissions.addAll(perms)
                }
                for (perm in perms) {
                    if (seenPermissions.add(perm.id)) {
                        main.post {
                            task.steps.add(Step("opencode", "Minta izin: ${perm.permission} ${perm.patterns.joinToString(", ")} — setujui/tolak di tab Diff.", now()))
                        }
                    }
                }
                if (assistant != null) {
                    val tools = assistant.toolNotes.joinToString(", ")
                    if (tools.isNotBlank() && tools != lastTools) {
                        lastTools = tools
                        main.post { task.steps.add(Step("opencode", "Tool: $tools", now())) }
                    }
                    if (assistant.text.isNotBlank() && assistant.text != lastText) {
                        lastText = assistant.text
                        val snapshot = assistant.text
                        main.post {
                            // Ganti langkah hasil terakhir, jangan spam tiap polling.
                            val idx = task.steps.indexOfLast { it.text.startsWith("Hasil:") }
                            val step = Step("opencode", "Hasil: $snapshot", now())
                            if (idx >= 0) task.steps[idx] = step else task.steps.add(step)
                        }
                    }
                    if (assistant.error != null) {
                        val err = assistant.error
                        main.post {
                            task.status = "gagal (asli)"
                            task.steps.add(Step("opencode", "Agent error: $err", now()))
                            memberStatus[2] = "siap"; setLaneRunning(2, false); saveTasks(); maybeSendQueued()
                        }
                        loadOcDiff(sessionId); refreshOcSessions()
                        return
                    }
                }
                if (status != "busy" && status != "retry") {
                    idleRounds++
                    // Dua kali idle berturut-turut + pesan assistant tuntas = selesai.
                    if (idleRounds >= 2 && (assistant == null || assistant.completed || lastText.isNotBlank())) {
                        main.post {
                            task.status = "selesai (asli)"
                            if (lastText.isBlank()) {
                                task.steps.add(Step("opencode", "Sesi selesai tanpa teks balasan. Cek diff di tab Diff.", now()))
                            }
                            memberStatus[2] = "siap"; setLaneRunning(2, false); saveTasks(); maybeSendQueued()
                        }
                        loadOcDiff(sessionId); refreshOcSessions(); refreshOcPermissions()
                        return
                    }
                } else {
                    idleRounds = 0
                }
            }
            main.post {
                task.status = "masih jalan di server"
                task.steps.add(Step("opencode", "Pantau 10 menit habis, sesi mungkin masih jalan di server. Cek tab Sesi, atau Stop buat abort.", now()))
                memberStatus[2] = "siap"; setLaneRunning(2, false); saveTasks(); maybeSendQueued()
            }
            loadOcDiff(sessionId); refreshOcSessions()
        } finally {
            ocPolling = false
        }
    }

    private fun saveTasks() {
        try {
            val arr = JSONArray()
            for (t in tasks.take(30)) {
                val o = JSONObject()
                o.put("id", t.id); o.put("prompt", t.prompt); o.put("mode", t.mode)
                o.put("status", t.status); o.put("createdAt", t.createdAt)
                o.put("real", t.real); o.put("sessionId", t.sessionId ?: "")
                o.put("hasImage", t.hasImage); o.put("convId", t.convId)
                o.put("checkpointAt", t.checkpointAt); o.put("checkpointPhase", t.checkpointPhase)
                o.put("lastError", t.lastError); o.put("checkpointDismissed", t.checkpointDismissed)
                o.put("ackState", t.ackState); o.put("clientMsgId", t.clientMsgId)
                val steps = JSONArray()
                for (s in t.steps) {
                    val so = JSONObject()
                    so.put("who", s.who); so.put("text", s.text); so.put("time", s.time)
                    steps.put(so)
                }
                o.put("steps", steps)
                arr.put(o)
            }
            prefs.edit().putString("tasks", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadTasks() {
        try {
            val raw = prefs.getString("tasks", null) ?: return
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val t = TaskItem(
                    o.optLong("id"), o.optString("prompt"), o.optString("mode"),
                    o.optString("status", "selesai (demo)"), o.optLong("createdAt"),
                    real = o.optBoolean("real", false),
                    sessionId = o.optString("sessionId").takeIf { it.isNotBlank() },
                    hasImage = o.optBoolean("hasImage", false), convId = o.optString("convId", ""),
                    checkpointAt = o.optLong("checkpointAt", 0),
                    checkpointPhase = o.optString("checkpointPhase"),
                    lastError = o.optString("lastError"),
                    checkpointDismissed = o.optBoolean("checkpointDismissed", false),
                    ackState = o.optString("ackState", ""),
                    clientMsgId = o.optString("clientMsgId", ""),
                )
                val steps = o.optJSONArray("steps")
                if (steps != null) {
                    for (j in 0 until steps.length()) {
                        val so = steps.getJSONObject(j)
                        t.steps.add(Step(so.optString("who"), so.optString("text"), so.optString("time")))
                    }
                }
                tasks.add(t)
            }
        } catch (_: Exception) {
        }
    }
}

class MainActivity : ComponentActivity() {
    companion object {
        /** Extra dari notifikasi update: buka langsung tab Pairing. */
        const val EXTRA_OPEN_UPDATE = "open_update"
        /** Extra dari notifikasi tugas selesai: buka langsung tab Sesi. */
        const val EXTRA_OPEN_SESSIONS = "open_sessions"
    }

    private var openUpdateTab by mutableStateOf(false)
    private var openSessionsTab by mutableStateOf(false)
    private var appState: AppState? = null

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATE, false)) openUpdateTab = true
        if (intent.getBooleanExtra(EXTRA_OPEN_SESSIONS, false)) openSessionsTab = true
    }

    override fun onResume() {
        super.onResume()
        // v1.8.2: hidupkan lagi pemantau notifikasi kerja tim tiap
        // app dibuka (no-op kalau belum pairing / sudah jalan).
        TeamWatchService.start(this)
    }

    override fun onStart() {
        super.onStart()
        // v1.8.3: polling presence lanjut + refresh langsung.
        appState?.onForeground()
    }

    override fun onStop() {
        // v1.8.3: polling presence berhenti saat background
        // (notifikasi kerja tim tetap dipegang TeamWatchService).
        appState?.onBackground()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(EXTRA_OPEN_UPDATE, false) == true) openUpdateTab = true
        if (intent?.getBooleanExtra(EXTRA_OPEN_SESSIONS, false) == true) openSessionsTab = true
        TeamWatchService.start(this)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = EmberLight, secondary = Accent, background = Bg, surface = Surface1,
                    onPrimary = OnEmber, surfaceVariant = Surface2,
                    onBackground = Fg, onSurface = Fg, outline = Border,
                ),
                shapes = Shapes(
                    small = RoundedCornerShape(8.dp),
                    medium = RoundedCornerShape(12.dp),
                    large = RoundedCornerShape(16.dp),
                ),
            ) {
                val context = LocalContext.current
                val state = remember { AppState(context.applicationContext).also { appState = it } }
                KrumApp(state, openUpdateTab, openSessionsTab)
            }
        }
    }
}

@Composable
fun KrumApp(state: AppState, openUpdateTab: Boolean = false, openSessionsTab: Boolean = false) {
    var showSplash by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        Handler(Looper.getMainLooper()).postDelayed({ showSplash = false }, 650)
    }
    // Tap notifikasi update -> langsung tab Pairing (kartu update).
    androidx.compose.runtime.LaunchedEffect(openUpdateTab) {
        if (openUpdateTab) state.screen = Screen.PAIRING
    }
    // Tap notifikasi tugas selesai/gagal -> langsung tab Sesi.
    androidx.compose.runtime.LaunchedEffect(openSessionsTab) {
        if (openSessionsTab) state.screen = Screen.SESSIONS
    }
    // Minta izin notifikasi (Android 13+): buat notif update +
    // notifikasi kerja tim v1.8.2. Flag v182 = minta lagi sekali
    // karena fiturnya baru; ditolak lagi = dihormati, tidak diulang.
    val notifContext = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    // Photo picker didaftarkan di root (komposisi awal onCreate).
    // Di TaskScreen dia baru terdaftar saat tab Tugas pertama dibuka
    // (activity sudah RESUMED) -> IllegalStateException, app crash.
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) state.attachImage(uri) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            val prefs = notifContext.getSharedPreferences("krum", Context.MODE_PRIVATE)
            val granted = ContextCompat.checkSelfPermission(
                notifContext, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted && !prefs.getBoolean("notif_asked_v182", false)) {
                prefs.edit().putBoolean("notif_asked_v182", true).apply()
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    if (showSplash) {
        Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Identitas utama: monogram K. Kumi = maskot pendukung.
                Box(
                    Modifier.size(132.dp).clip(RoundedCornerShape(32.dp))
                        .background(Surface1)
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_krum_logo),
                        contentDescription = "Monogram Krum",
                        tint = Color.Unspecified, modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "KRUM", color = Fg, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 10.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text("Satu perintah, tim AI yang kerja.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Chip("v${state.currentVersionName} · Muse ketua · jcode + opencode anggota", EmberLight)
                Spacer(Modifier.height(16.dp))
                TeamBlob(76.dp)
            }
        }
        return
    }
    state.pickerLane?.let { lane -> ModelPickerDialog(state, lane) }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface1) {
                for (s in Screen.entries) {
                    NavigationBarItem(
                        selected = state.screen == s,
                        onClick = { state.screen = s },
                        icon = {
                            val iconScale by animateFloatAsState(
                                targetValue = if (state.screen == s) 1.14f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                                label = "navIconScale",
                            )
                            Box(Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }) {
                            // Badge titik di tab Pairing kalau update tersedia.
                            if (s == Screen.PAIRING && state.updState == "ada") {
                                BadgedBox(badge = { Badge(containerColor = EmberLight) }) {
                                    Icon(
                                        painterResource(s.icon), contentDescription = s.label,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    painterResource(s.icon), contentDescription = s.label,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            }
                        },
                        label = { Text(s.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EmberLight, selectedTextColor = EmberLight,
                            unselectedIconColor = Faint, unselectedTextColor = Faint,
                            indicatorColor = Ember.copy(alpha = 0.18f),
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // Banner update tersedia (semua tab kecuali Pairing,
            // di sana kartu update lengkapnya).
            if (state.updState == "ada" && !state.updBannerDismissed &&
                state.screen != Screen.PAIRING
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Ember.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                        .clickable { state.screen = Screen.PAIRING },
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_bolt), null, tint = EmberLight, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Update Krum ${state.updRelease?.tag ?: ""} tersedia", color = EmberLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Tap buat lihat catatan rilis + install dari dalam app.", color = Muted, fontSize = 11.sp)
                        }
                        Icon(
                            painterResource(R.drawable.ic_close), "Tutup banner update", tint = Muted,
                            modifier = Modifier.size(18.dp).clickable { state.updBannerDismissed = true },
                        )
                    }
                }
            }
            // Transisi layar/tab v1.8.8: geser arah urutan tab + fade,
            // spring halus; reduce-motion = fade singkat saja.
            val reduceMotion = rememberReduceMotion()
            AnimatedContent(
                targetState = state.screen,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(90)) togetherWith fadeOut(tween(90))
                    } else {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(
                            spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                        ) { w -> dir * w / 5 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(
                                spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                            ) { w -> -dir * w / 7 } + fadeOut(tween(140)))
                    }
                },
                label = "screenTransition",
            ) { screen ->
                when (screen) {
                    Screen.TEAM -> TeamScreen(state)
                    Screen.TASK -> TaskScreen(state) {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    Screen.SESSIONS -> SessionsScreen(state)
                    Screen.DIFF -> DiffScreen(state)
                    Screen.PAIRING -> PairingScreen(state)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- komponen

@Composable
fun Chip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Text(
            text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

fun statusColor(status: String): Color = when (status) {
    "kerja" -> Amber
    "siap" -> Green
    "offline" -> Red
    else -> EmberLight // demo
}

@Composable
fun Header(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Surface1)
                .padding(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_krum_logo), contentDescription = "Monogram Krum",
                tint = Color.Unspecified, modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
        }
    }
}

/** Judul section seragam (pola AI Elements: label kecil + ikon). */
@Composable
fun SectionTitle(icon: Int, title: String, subtitle: String? = null) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, tint = EmberLight, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(title, color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        if (subtitle != null) {
            Text(subtitle, color = Faint, fontSize = 11.sp, lineHeight = 14.sp,
                modifier = Modifier.padding(start = 22.dp, top = 2.dp))
        }
    }
}

/**
 * Confirmation (pola AI Elements): pasangan approve/deny seragam di
 * semua tempat yang minta keputusan owner (izin opencode, diff,
 * approve update). Approve = ember, deny = outline merah bata.
 */
@Composable
fun ConfirmationActions(
    approveLabel: String, denyLabel: String,
    onApprove: () -> Unit, onDeny: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onApprove,
            colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
            shape = RoundedCornerShape(50), modifier = Modifier.weight(1f).height(42.dp),
        ) {
            Icon(painterResource(R.drawable.ic_check), null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(approveLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onDeny, border = BorderStroke(1.dp, Red.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
            shape = RoundedCornerShape(50), modifier = Modifier.weight(1f).height(42.dp),
        ) {
            Icon(painterResource(R.drawable.ic_close), null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(denyLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Suggestion chip (pola AI Elements) buat prompt input. */
@Composable
fun SuggestionChip(text: String, onClick: () -> Unit) {
    Surface(
        color = Surface1, shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.pressClickable { onClick() },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_spark), null, tint = EmberLight, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun DemoBanner(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Amber.copy(alpha = 0.10f)),
        border = BorderStroke(1.dp, Amber.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_shield), null, tint = Amber, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = Amber, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

// ---------------------------------------------------------- model picker

@Composable
fun ModelChip(state: AppState, lane: String) {
    val member = MEMBERS.first { it.id == lane }
    // Model Selector (pola AI Elements): chip netral obsidian, titik
    // warna lane, nama model mono, chevron = bisa diganti.
    Surface(
        color = Surface2, shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.clickable { state.pickerLane = lane },
    ) {
        Row(
            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(member.color))
            Spacer(Modifier.width(6.dp))
            Icon(painterResource(R.drawable.ic_model), null, tint = Faint, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "$lane · ${state.modelLabel(lane).removePrefix("rawrouter/").removePrefix("default (").removeSuffix(")")}",
                color = Fg, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(3.dp))
            Icon(painterResource(R.drawable.ic_chevron_down), "Ganti model $lane", tint = EmberLight, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
fun ModelPickerDialog(state: AppState, lane: String) {
    val member = MEMBERS.first { it.id == lane }
    val info = state.laneModels(lane)
    val current = state.modelOf(lane)
    var query by remember(lane) { mutableStateOf("") }
    var custom by remember(lane) { mutableStateOf(if (current.isNotBlank() && current !in info.models) current else "") }
    val filtered = info.models.filter { query.isBlank() || it.contains(query, ignoreCase = true) }
    Dialog(onDismissRequest = { state.pickerLane = null }) {
        Surface(color = Surface1, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, Border)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AgentBlob(member.id, 46.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Model $lane", color = Fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Provider RawRouter · ${state.modelsSource}. Pilihan tersimpan di HP dan dikirim tiap tugas.",
                            color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_close), "Tutup", tint = Muted,
                        modifier = Modifier.size(20.dp).clickable { state.pickerLane = null }.padding(2.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Cari model…", color = Faint, fontSize = 13.sp) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                        focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
                        focusedTextColor = Fg, unfocusedTextColor = Fg,
                    ),
                    textStyle = TextStyle(fontSize = 13.sp),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    item {
                        val sel = current.isBlank()
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (sel) Ember.copy(alpha = 0.20f) else Surface2)
                                .clickable { state.setModel(lane, "") }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Default server", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(info.default, color = Faint, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                            if (sel) Icon(painterResource(R.drawable.ic_check), null, tint = EmberLight, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    items(filtered, key = { it }) { m ->
                        val sel = current == m
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (sel) Ember.copy(alpha = 0.20f) else Color.Transparent)
                                .clickable { state.setModel(lane, m) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                m, color = if (sel) Fg else Muted, fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (m == info.default) Chip("DEFAULT", Green)
                            if (sel) {
                                Spacer(Modifier.width(6.dp))
                                Icon(painterResource(R.drawable.ic_check), null, tint = Green, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
        if (filtered.isEmpty()) {
                        item {
                            Text(
                                "Nggak ada model cocok — pakai kolom custom di bawah.",
                                color = Faint, fontSize = 12.sp, modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Model custom (nama persis provider)", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = custom, onValueChange = { custom = it.trim() },
                        placeholder = {
                            Text(
                                if (lane == "jcode") "mis. gpt-6-luna" else "mis. rawrouter/gpt-6-luna",
                                color = Faint, fontSize = 12.sp,
                            )
                        },
                        singleLine = true, modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                            focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
                            focusedTextColor = Fg, unfocusedTextColor = Fg,
                        ),
                        textStyle = TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (custom.isNotBlank()) state.setModel(lane, custom) },
                        enabled = custom.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                        shape = RoundedCornerShape(50),
                    ) { Text("Pakai", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                Text(
                    "Model yang salah nama bakal ditolak agent saat tugas jalan — errornya tampil apa adanya di chat.",
                    color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

// ------------------------------------------------------------------- Tim

@Composable
fun TeamScreen(state: AppState) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            // hero
            Box(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Monogram = identitas utama; Kumi pendukung kecil di kanan.
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                            .background(Surface1).padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_krum_logo),
                            contentDescription = "Monogram Krum",
                            tint = Color.Unspecified, modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Krum", color = Fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Chip("v${state.currentVersionName}", EmberLight)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Satu perintah, tim AI yang kerja: Muse ketua, jcode + opencode anggota.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(
                            when (state.gwState) {
                                "terhubung" -> "GATEWAY TERHUBUNG · 3 lane asli"
                                "cek" -> "gateway: ngecek…"
                                "gagal" -> "gateway GAGAL"
                                else -> "gateway BELUM PAIRING"
                            },
                            when (state.gwState) { "terhubung" -> Green; "cek" -> Amber; "gagal" -> Red; else -> EmberLight },
                        )
                        if (state.ocState == "terhubung") Chip("opencode direct v${state.ocVersion}", Green)
                        Chip(
                            if (state.running) "kerja: " + (0..2).filter { state.laneRunning[it] }
                                .joinToString(", ") { state.laneName(it) }
                            else "idle",
                            if (state.running) Amber else EmberLight,
                        )
                    }
                }
                AgentBlob("kumi", 52.dp, interactive = true, label = "Kumi · maskot Krum")
                }
            }
        }
        if (state.gwState != "terhubung") {
            item { Spacer(Modifier.height(10.dp)); DemoBanner(when (state.gwState) { "gagal" -> "Gateway gagal: " + state.gwError + " — tes ulang di tab Pairing."; "cek" -> "Ngecek koneksi gateway…"; else -> "Belum pairing: masukkan kode 6 angka di tab Pairing biar semua lane asli. Tanpa itu mode selain opencode direct masih DEMO." }) }
        } else {
            item {
                Text(
                    "Semua lane asli via gateway" +
                        (if (state.gwVersion.isNotBlank()) " v${state.gwVersion}" else "") +
                        when {
                            state.gwSharedMemory -> " · memori tim bersama + handoff aktif"
                            state.gwKrumContext -> " · konteks Krum aktif, memori tim belum (gateway lama)"
                            else -> " · gateway lama: konteks Krum belum aktif"
                        },
                    color = if (state.gwSharedMemory) Green else Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        item {
            Button(
                onClick = { state.mode = Mode.TEAM; state.screen = Screen.TASK },
                colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
            ) { Text("Kasih perintah ke tim", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }
        item {
            SectionTitle(
                R.drawable.ic_branch, "Subagent · lane tim",
                "Muse ketua membagi + verifikasi; jcode & opencode mengerjakan. Tap kartu buat chat lane-nya.",
            )
        }
        items(MEMBERS.indices.toList()) { i ->
            val m = MEMBERS[i]
            val status = state.memberStatus[i]
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable {
                        state.mode = when (m.id) { "jcode" -> Mode.JCODE; "opencode" -> Mode.OPENCODE; else -> Mode.CLAUDE }
                        state.screen = Screen.TASK
                    },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AgentBlob(m.id, 54.dp, working = status == "kerja")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Text(m.role, color = m.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(m.desc, color = Muted, fontSize = 11.sp, lineHeight = 14.sp)
                        if (m.id == "Muse") {
                            Text(
                                "Model: mengikuti akun Muse (tidak ada picker)",
                                color = Faint, fontSize = 10.sp,
                            )
                        } else {
                            Spacer(Modifier.height(4.dp))
                            ModelChip(state, m.id)
                        }
                        Text(
                            when {
                                state.gwState == "terhubung" -> "Tap buat chat langsung · " + (state.gwLanes[i]?.detail ?: "via gateway")
                                m.id == "opencode" && state.ocState == "terhubung" -> "Direct ke opencode serve v${state.ocVersion}"
                                else -> "Belum pairing — kode 6 angka di tab Pairing"
                            },
                            color = Faint, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val lanePresence = state.gwLanes[i]
                        if (lanePresence != null && lanePresence.currentTask.isNotBlank()) {
                            Text("▶ lagi: ${lanePresence.currentTask}", color = Amber, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        } else if (lanePresence != null && lanePresence.lastResult.isNotBlank()) {
                            Text("terakhir: ${lanePresence.lastResult}", color = Faint, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Chip(status.uppercase(), statusColor(status))
                        Spacer(Modifier.height(6.dp))
                        Icon(
                            painterResource(R.drawable.ic_chevron), "Chat ${m.name}",
                            tint = Faint, modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        item { PlanQueueCard(state) }
        item { TeamMemoryCard(state) }
        item { SectionTitle(R.drawable.ic_task, "Tugas aktif tim") }
        if (state.tasks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Belum ada tugas.", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(if (state.gwState == "terhubung") "Kasih perintah pertama, tim langsung kerja beneran." else "Kasih perintah pertama di tab Tugas.", color = Muted, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { state.screen = Screen.TASK },
                            colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                        ) { Text("Kasih perintah", fontSize = 12.sp) }
                    }
                }
            }
        } else {
            items(state.tasks.take(3)) { t -> TaskCard(t) }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

/** Plan + Queue (pola AI Elements): checklist langkah tugas aktif dan
 *  antrean perintah lokal, satu kartu seragam. Kosong = jujur kosong. */
@Composable
fun PlanQueueCard(state: AppState) {
    val actives = (0..2).mapNotNull { idx ->
        state.tasks.firstOrNull {
            it.ackState != "antre" &&
                (it.status.startsWith("jalan") || it.status == "menunggu koneksi") &&
                state.laneIdx(Mode.entries.firstOrNull { m -> m.label == it.mode } ?: Mode.TEAM) == idx
        }
    }
    val active = actives.firstOrNull()
    val planSteps = active?.steps?.takeLast(6) ?: emptyList()
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_plan), null, tint = EmberLight, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text("Rencana & antrean", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Chip(
                    when {
                        actives.isNotEmpty() -> "JALAN: " + actives.joinToString(", ") {
                            state.laneName(state.laneIdx(
                                Mode.entries.firstOrNull { m -> m.label == it.mode } ?: Mode.TEAM))
                        }
                        state.queue.isNotEmpty() -> "${state.queue.size} ANTRE"
                        else -> "IDLE"
                    },
                    if (active != null) Amber else EmberLight,
                )
            }
            Spacer(Modifier.height(8.dp))
            if (active == null && state.queue.isEmpty()) {
                Text(
                    "Belum ada rencana jalan atau antrean. Kirim perintah di tab Tugas — langkah agent tampil di sini sebagai checklist dan sebagai Trace di chat.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
            for (act in actives.drop(1)) {
                Text("▶ ${act.mode}: ${act.prompt}", color = Amber, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (active != null) {
                Text(active.prompt, color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                if (planSteps.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulseDot(Amber, 7); Spacer(Modifier.width(7.dp))
                        Text("Menunggu langkah pertama agent…", color = Muted, fontSize = 11.sp)
                    }
                }
                planSteps.forEachIndexed { i, st ->
                    val last = i == planSteps.lastIndex
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                        if (last) {
                            Box(Modifier.padding(top = 2.dp)) { PulseDot(Amber, 8) }
                        } else {
                            Icon(painterResource(R.drawable.ic_check), null, tint = Green,
                                modifier = Modifier.size(13.dp).padding(top = 1.dp))
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "${st.who} · ${st.text.replace("\n", " ")}",
                            color = if (last) Fg else Muted, fontSize = 11.sp, lineHeight = 15.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            // Antrean per lane v1.8.6: dikelompokkan per lane
            // (nomor urut di dalam lane-nya), Stop per lane hanya
            // menghentikan lane itu — lane lain tetap jalan.
            for (idx in 0..2) {
                val laneQueue = state.queue.filter { state.laneIdx(it.mode) == idx }
                val laneActive = actives.firstOrNull {
                    state.laneIdx(Mode.entries.firstOrNull { m -> m.label == it.mode } ?: Mode.TEAM) == idx
                }
                val gwQueuedCount = state.gwLanes.getOrNull(idx)?.queued ?: 0
                // Ketiga lane SELALU tampil (v1.8.6): lane idle pun
                // jelas statusnya (siap/offline dari gateway, antre 0),
                // bukan hilang dari panel.
                val laneIdle = laneQueue.isEmpty() && laneActive == null && gwQueuedCount == 0
                val gwState = state.gwLanes.getOrNull(idx)?.state ?: ""
                val repMode = laneQueue.firstOrNull()?.mode
                    ?: Mode.entries.firstOrNull { it.label == laneActive?.mode }
                    ?: listOf(Mode.TEAM, Mode.JCODE, Mode.OPENCODE)[idx]
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AgentBlob(state.laneName(idx), 26.dp, working = laneActive != null)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Lane ${state.laneName(idx)}" +
                            (when {
                                laneActive != null -> " · kerja"
                                gwState == "offline" -> " · offline"
                                gwState == "working" -> " · kerja (gateway)"
                                else -> " · siap"
                            }) +
                            (if (laneQueue.isNotEmpty()) " · ${laneQueue.size} antre lokal" else "") +
                            (if (gwQueuedCount > 0) " · $gwQueuedCount antre gateway" else "") +
                            (if (laneIdle) " · antre 0" else ""),
                        color = if (laneIdle) Muted else EmberLight,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!laneIdle) Surface(
                        color = Red.copy(alpha = 0.14f), shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Red.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { state.stopLane(repMode) },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_stop),
                                "Stop lane ${state.laneName(idx)} saja", tint = Red,
                                modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Stop lane ini", color = Red, fontSize = 10.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                val gwQueued = state.gwLanes.getOrNull(idx)?.queuedTasks
                    ?.filter { qt -> state.tasks.none { it.sessionId == qt.id && it.ackState == "antre" } }
                    ?: emptyList()
                gwQueued.forEach { qt ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                        Icon(painterResource(R.drawable.ic_clock), null, tint = Accent,
                            modifier = Modifier.size(13.dp).padding(top = 1.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "antre di gateway #${qt.position} · ${qt.mode}: ${qt.prompt}",
                            color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                laneQueue.forEachIndexed { i, qcmd ->
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
                        Icon(painterResource(R.drawable.ic_clock), null, tint = Amber,
                            modifier = Modifier.size(13.dp).padding(top = 1.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "${i + 1}. ${modeShort(qcmd.mode)}: " +
                                (if (qcmd.image != null) "📷 " else "") +
                                qcmd.prompt.ifBlank { "Foto" },
                            color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painterResource(R.drawable.ic_close),
                            "Batalkan antrean lane ${state.laneName(idx)} ini", tint = Amber,
                            modifier = Modifier.size(14.dp)
                                .clickable { state.cancelQueued(qcmd) }.padding(1.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TeamMemoryCard(state: AppState) {
    val team = state.gwTeam
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Memori tim bersama", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Chip(if (state.gwSharedMemory) "AKTIF" else "GATEWAY LAMA", if (state.gwSharedMemory) Green else Amber)
            }
            Text(
                "Keputusan, file disentuh, hasil + handoff tersimpan persisten di gateway dan disuntik ke tugas Muse/jcode/opencode berikutnya — tiap agent tahu kerja sesamanya.",
                color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
            )
            if (team == null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    if (state.gwState == "terhubung") "Gateway belum melaporkan memori tim (versi lama) — update gateway ke v1.6.0."
                    else "Pairing gateway dulu biar memori tim kebaca.",
                    color = Amber, fontSize = 11.sp,
                )
            } else {
                if (team.decisions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Keputusan", color = EmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    team.decisions.takeLast(4).forEach { Text("• $it", color = Fg, fontSize = 11.sp, lineHeight = 15.sp) }
                }
                if (team.files.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("File disentuh", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(team.files.takeLast(10).joinToString(", "), color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, lineHeight = 14.sp)
                }
                if (team.recent.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Hasil terakhir tim", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    team.recent.take(4).forEach {
                        Text(it, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (team.handoffs.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Handoff", color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    team.handoffs.take(5).forEach { h ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (h.childTaskId.isNotBlank()) state.openGwSession(h.childTaskId)
                            }.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Chip(h.status.uppercase(), when (h.status) {
                                "verified", "done" -> Green; "failed", "verify_failed" -> Red; else -> Amber
                            })
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${h.from} -> ${h.to}: ${h.prompt}", color = Fg, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val note = h.verdict.ifBlank { h.result }
                                if (note.isNotBlank()) Text(note, color = Muted, fontSize = 10.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Delegasikan (handoff dari Muse)", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                for (lane in listOf("jcode", "opencode")) {
                    val sel = state.handoffLane == lane
                    Surface(
                        color = if (sel) Ember else Surface2, shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (sel) Ember else Border),
                        modifier = Modifier.clickable { state.handoffLane = lane },
                    ) {
                        Text(lane, color = if (sel) OnEmber else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
                ModelChip(state, state.handoffLane)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.handoffDraft,
                onValueChange = { state.handoffDraft = it },
                placeholder = { Text("Subtugas buat ${state.handoffLane}… hasil balik diverifikasi Muse", color = Faint, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                    focusedTextColor = Fg, unfocusedTextColor = Fg,
                ),
                minLines = 2, maxLines = 4,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { state.sendHandoff() },
                enabled = state.handoffDraft.isNotBlank() && !state.handoffBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Text(if (state.handoffBusy) "Mengirim handoff…" else "Handoff Muse -> ${state.handoffLane}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (state.handoffNote.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(state.handoffNote, color = Amber, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
fun TaskCard(t: TaskItem) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.mode == Mode.TEAM.label) TeamBlob(30.dp)
                else AgentBlob(
                    when (t.mode) {
                        Mode.JCODE.label -> "jcode"
                        Mode.OPENCODE.label -> "opencode"
                        else -> "Muse"
                    },
                    30.dp, working = t.status.startsWith("jalan"),
                )
                Spacer(Modifier.width(6.dp))
                Chip(t.mode, Accent)
                Spacer(Modifier.width(6.dp))
                Chip(when { t.status.startsWith("jalan") -> "KERJA"; t.status == "dibatalkan" -> "DIBATALKAN"; t.status.startsWith("gagal") -> "GAGAL"; t.status.contains("demo") -> "DEMO"; else -> "SELESAI" }, when { t.status.startsWith("jalan") -> Amber; t.status.startsWith("gagal") -> Red; t.status == "dibatalkan" -> Muted; else -> Green })
                Spacer(Modifier.weight(1f))
                Text(
                    SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date(t.createdAt)),
                    color = Faint, fontSize = 10.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(t.prompt, color = Fg, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (t.steps.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Terakhir: ${t.steps.last().who} — ${t.steps.last().text}",
                    color = Muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ----------------------------------------------------------------- Tugas
// Layar chat ala OpenMausBot (pola, bukan kode): agent = kontak,
// bubble user kanan, jawaban agent kiri ber-avatar, langkah tool/status
// jadi chip aktivitas ringkas yang bisa dibuka, indikator kerja
// berdenyut + timer, tombol lompat ke pesan terbaru, composer floating
// membulat yang tumbuh, tombol kirim bundar panah-atas (jadi jam =
// antre saat agent kerja), stop hanya kalau backend beneran bisa abort.

private data class ChatRow(val key: String, val kind: String, val task: TaskItem, val step: Step? = null, val group: List<Step> = emptyList())

private fun isActivityStep(text: String): Boolean {
    val t = text.lowercase()
    if (text.startsWith("…") || text.startsWith("Tool:")) return true
    if (text.length > 190) return false
    return listOf(
        "antrean", "diteruskan", "nunggu", "menunggu", "mulai ngerjain",
        "mulai nyiapin", "terhubung ke server", "sesi asli dibuat",
        "perintah diterima", "perintah masuk", "assign:", "minta izin",
        "lagi kerja", "preview",
    ).any { t.contains(it) }
}

@Composable
fun WorkingDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0..2) {
            val alpha by transition.animateFloat(
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(450, delayMillis = i * 150),
                    repeatMode = RepeatMode.Reverse,
                ), label = "dot$i",
            )
            Box(Modifier.size(7.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
        }
    }
}

@Composable
fun PulseDot(color: Color, size: Int = 8) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulseAlpha",
    )
    Box(Modifier.size(size.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
}

private fun modeShort(m: Mode): String = when (m) {
    Mode.TEAM -> "Tim"; Mode.CLAUDE -> "Muse"; Mode.JCODE -> "jcode"; Mode.OPENCODE -> "opencode"
}

private fun modeMember(m: Mode): Member = when (m) {
    Mode.JCODE -> MEMBERS[1]; Mode.OPENCODE -> MEMBERS[2]; else -> MEMBERS[0]
}

@Composable
fun TaskScreen(state: AppState, onPickPhoto: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var composerFocused by remember { mutableStateOf(false) }
    // Key item chat yang sudah pernah tampil: stagger hanya sekali.
    val seenChatKeys = remember { mutableSetOf<String>() }
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.running) {
        while (state.running) { tick = System.currentTimeMillis(); delay(1000) }
    }
    // Antrean lokal PER LANE (v1.8.4): lane bebas langsung jalanin
    // antreannya sendiri, lane lain yang sibuk tidak menahan.
    LaunchedEffect(state.laneRunning.toList(), state.queue.size) {
        if (state.queue.isNotEmpty()) state.maybeSendQueued()
    }
    val laneRun = state.isRunning(state.mode)

    // Chat per-mode + per-sesi (v1.8.4): segmented = kontak yang
    // dibuka, hanya sesi aktif lane itu yang tampil; sesi lama lane
    // yang sama ada di tab Sesi, lane lain tidak nyampur.
    val conv = state.convOf(state.mode)
    val ordered = state.tasks.filter {
        it.mode == state.mode.label && (conv.isBlank() || it.convId == conv)
    }.sortedBy { it.createdAt }
    val rows = mutableListOf<ChatRow>()
    for (t in ordered) {
        rows.add(ChatRow("u${t.id}", "user", t))
        // Langkah aktivitas berurutan dilipat jadi SATU baris expandable,
        // bukan chip per preview streaming yang berisik.
        var pending = mutableListOf<Step>()
        var groupIdx = 0
        fun flush() {
            if (pending.isNotEmpty()) {
                rows.add(ChatRow("a${t.id}-${groupIdx++}", "activity", t, pending.last(), pending.toList()))
                pending = mutableListOf()
            }
        }
        for (st in t.steps) {
            if (isActivityStep(st.text)) pending.add(st) else { flush(); rows.add(ChatRow("s${t.id}-${rows.size}", "agent", t, st)) }
        }
        flush()
        if (!t.status.startsWith("jalan")) rows.add(ChatRow("f${t.id}", "footer", t))
    }
    val lastStepLen = ordered.lastOrNull()?.steps?.lastOrNull()?.text?.length ?: 0

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var atBottom by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || last >= info.totalItemsCount - 1
        }.collect { atBottom = it }
    }
    LaunchedEffect(state.tasks.size) {
        if (rows.isNotEmpty()) listState.scrollToItem(rows.lastIndex)
    }
    LaunchedEffect(rows.size, lastStepLen, laneRun) {
        if (atBottom && rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
    }

    val member = modeMember(state.mode)
    val realMode = state.gatewayHasToken || (state.mode == Mode.OPENCODE && state.ocState == "terhubung")

    Column(Modifier.fillMaxSize().imePadding()) {
        // Header kontak: siapa yang lagi diajak ngobrol + statusnya.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                if (state.mode == Mode.TEAM) {
                    TeamBlob(50.dp, working = laneRun, interactive = true,
                        label = "Tim Krum · Muse ketua")
                } else {
                    AgentBlob(member.id, 50.dp, working = laneRun, interactive = true,
                        label = "${member.name} · ${member.role}")
                }
                Box(
                    Modifier.size(12.dp).clip(CircleShape)
                        .background(if (laneRun) Amber else if (state.gwState == "terhubung") Green else Faint)
                        .align(Alignment.BottomEnd)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (state.mode == Mode.TEAM) "Tim Krum" else member.name,
                        color = Fg, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    )
                    if (!realMode) { Spacer(Modifier.width(6.dp)); Chip("DEMO", EmberLight) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (laneRun) { PulseDot(Amber, 7); Spacer(Modifier.width(5.dp)) }
                    Text(
                        when {
                            laneRun -> {
                                val last = ordered.lastOrNull { it.status.startsWith("jalan") }
                                    ?.steps?.lastOrNull()?.text?.replace("\n", " ")?.take(70)
                                if (last.isNullOrBlank()) "${member.name} lagi kerja…"
                                else "${member.name} kerja · $last"
                            }
                            state.gwState == "terhubung" -> state.mode.desc
                            state.gwState == "cek" -> "ngecek gateway…"
                            state.gwState == "gagal" -> "gateway gagal: ${state.gwError.take(60)}"
                            state.mode == Mode.OPENCODE && state.ocState == "terhubung" ->
                                "opencode direct v${state.ocVersion} · siap"
                            else -> "belum pairing gateway · mode demo"
                        },
                        color = when {
                            laneRun -> Amber
                            state.gwState == "gagal" -> Red
                            state.gwState == "terhubung" -> Green
                            else -> Muted
                        },
                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                color = Surface2, shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.clickable { state.newSession(state.mode) },
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_sessions), "Sesi baru ${modeShort(state.mode)}",
                        tint = EmberLight, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sesi baru", color = Fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (state.gatewayHasToken) {
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Surface2)
                        .clickable { state.checkGateway() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_refresh), "Muat ulang status gateway", tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Pilihan lane/mode: segmented pill, selalu kelihatan di atas chat.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(50)).background(Surface1)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (m in Mode.entries) {
                val sel = state.mode == m
                val mm = modeMember(m)
                val pillBg by animateColorAsState(
                    targetValue = if (sel) Ember else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "modePillBg",
                )
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .pressClickable { state.mode = m }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (m == Mode.TEAM) TeamBlob(21.dp, working = state.isRunning(m))
                    else AgentBlob(mm.id, 21.dp, working = state.isRunning(m))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        modeShort(m), color = if (sel) OnEmber else Muted,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                    if (state.isRunning(m)) {
                        Spacer(Modifier.width(4.dp))
                        PulseDot(if (sel) OnEmber else Amber, 6)
                    }
                    val qn = state.queue.count { it.mode == m }
                    if (qn > 0) {
                        Spacer(Modifier.width(3.dp))
                        Text("+$qn", color = if (sel) OnEmber else Amber,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (state.gwState == "gagal") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Red.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Gateway gagal: ${state.gwError}", color = Red, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text("Tes ulang", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { state.checkGateway() }.padding(4.dp))
            }
        }
        // Model per agent sesuai mode: tim = dua chip anggota, langsung =
        // satu chip, Muse = info saja (model ikut akun, bukan picker palsu).
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state.mode) {
                Mode.TEAM -> { ModelChip(state, "jcode"); ModelChip(state, "opencode") }
                Mode.JCODE -> ModelChip(state, "jcode")
                Mode.OPENCODE -> ModelChip(state, "opencode")
                Mode.CLAUDE -> Text(
                    "Model Muse mengikuti akun Muse — tidak bisa diganti dari Krum.",
                    color = Faint, fontSize = 11.sp,
                )
            }
        }

        Box(Modifier.weight(1f)) {
            if (rows.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (state.mode == Mode.TEAM) TeamBlob(104.dp, interactive = true,
                        label = "Tim Krum · Muse ketua")
                    else AgentBlob(member.id, 104.dp, interactive = true,
                        label = "${member.name} · ${member.role}")
                    Spacer(Modifier.height(14.dp))
                    Text("Chat ${modeShort(state.mode)} masih kosong", color = Fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (realMode) "${state.mode.desc}. Agent tahu konteks Krum dan perannya; hasil muncul di sini kayak chat."
                        else "Mode demo lokal — pairing kode 6 angka di tab Pairing biar tim kerja beneran.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    for (sug in listOf(
                        "Cek status semua lane, lapor ringkas",
                        "Review pekerjaan terakhir, kasih 3 perbaikan prioritas",
                        "Buat rencana fitur baru + langkah implementasinya",
                    )) {
                        Box(Modifier.padding(vertical = 3.dp)) {
                            SuggestionChip(sug) { state.draft = sug }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(rows, key = { _, row -> row.key }) { index, row ->
                      ChatItemEnter(row.key, index, animate = seenChatKeys.add(row.key)) {
                        when (row.kind) {
                            "user" -> UserBubble(state, row.task)
                            "activity" -> ActivityChipRow(row, expanded.contains(row.key)) {
                                expanded = if (expanded.contains(row.key)) expanded - row.key else expanded + row.key
                            }
                            "agent" -> AgentBubble(row)
                            else -> TaskFooter(
                                row.task,
                                copied = copiedKey == row.key,
                                onCopy = {
                                    val txt = row.task.steps.lastOrNull { !isActivityStep(it.text) }?.text
                                        ?: row.task.steps.lastOrNull()?.text ?: row.task.prompt
                                    clipboard.setText(AnnotatedString(txt.removePrefix("Hasil: ")))
                                    copiedKey = row.key
                                },
                                onRetry = { state.retryTask(row.task) },
                            )
                        }
                      }
                    }
                    if (laneRun) {
                        item(key = "working") {
                            val active = ordered.lastOrNull { it.status.startsWith("jalan") }
                            val elapsed = if (active != null) ((tick - active.createdAt) / 1000).coerceAtLeast(0) else 0
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                AgentBlob(member.id, 36.dp, working = true)
                                Spacer(Modifier.width(8.dp))
                                Surface(color = Surface2, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, Border)) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        WorkingDots(member.color)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "${member.name} lagi kerja · ${elapsed / 60}:${(elapsed % 60).toString().padStart(2, '0')}",
                                            color = Muted, fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!atBottom && rows.size > 6) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 10.dp)
                        .size(40.dp).clip(CircleShape).background(Ember)
                        .clickable { scope.launch { listState.animateScrollToItem(rows.lastIndex) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_chevron_down), "Lompat ke pesan terbaru", tint = OnEmber, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Kartu checkpoint v1.8.6: panel riwayat buka-tutup, default ringkas
        // sebelum lanjut, aksi Lanjutkan/Ulangi/Batalkan (usulan owner).
        val cpTask = ordered.lastOrNull {
            it.real && !it.sessionId.isNullOrBlank() && !it.checkpointDismissed &&
                (it.status.startsWith("jalan") || it.status.startsWith("gagal") ||
                    it.status.startsWith("terputus") || it.status == "masih jalan di gateway" ||
                    it.status == "menunggu koneksi")
        }
        if (cpTask != null) CheckpointCard(state, cpTask)

        // Prompt Input (pola AI Elements): suggestion chips saat draft
        // kosong, antrean (queue) di atas composer, composer floating
        // tumbuh multiline, kirim bundar panah-atas / jam-antre, stop
        // cuma opencode direct.
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (state.draft.isBlank() && rows.isNotEmpty() && !laneRun) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (sug in listOf(
                        "Lanjutkan, verifikasi hasilnya",
                        "Ringkas jadi 3 poin",
                        "Cek status semua lane",
                    )) { SuggestionChip(sug) { state.draft = sug } }
                }
            }
            if (state.laneNote.isNotBlank()) {
                Text(state.laneNote, color = Amber, fontSize = 11.sp, lineHeight = 14.sp,
                    modifier = Modifier.padding(bottom = 6.dp))
            }
            val myQueue = state.queue.filter { it.mode == state.mode }
            if (myQueue.isNotEmpty()) {
                Text(
                    "Antrean lane ${modeShort(state.mode)} · ${myQueue.size} — urutan kirim lane ini saja",
                    color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            val otherQueue = state.queue.filter { it.mode != state.mode }
            if (otherQueue.isNotEmpty()) {
                Text(
                    "Lane lain: " + (0..2).mapNotNull { idx ->
                        val n = otherQueue.count { state.laneIdx(it.mode) == idx }
                        if (n > 0) "${state.laneName(idx)} $n antre" else null
                    }.joinToString(", ") + " (tidak ikut Stop lane ini)",
                    color = Faint, fontSize = 10.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            state.queue.withIndex().filter { it.value.mode == state.mode }
                .forEachIndexed { pos, (qi, qcmd) ->
                val qm = qcmd.mode; val qp = qcmd.prompt
                Surface(
                    color = Amber.copy(alpha = 0.10f), shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Amber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        .clickable {
                            if (state.draft.isBlank() && state.pendingImage == null) {
                                // Balik ke composer buat diedit: ack
                                // antre-nya dicabut, bukan didobelkan.
                                state.mode = qm; state.draft = qp
                                state.pendingImage = qcmd.image
                                state.queue.removeAt(qi)
                                state.tasks.removeAll { it.id == qcmd.taskId }
                            }
                        },
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_clock), null, tint = Amber, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Antre ${pos + 1} · lane ${modeShort(qm)}: ${if (qcmd.image != null) "📷 " else ""}${qp.ifBlank { "Foto" }}", color = Amber, fontSize = 11.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painterResource(R.drawable.ic_close), "Batalkan antrean", tint = Amber,
                            modifier = Modifier.size(16.dp)
                                .clickable { state.cancelQueued(qcmd) }.padding(2.dp),
                        )
                    }
                }
            }
            // Preview foto terlampir + batal (attachment).
            val pending = state.pendingImage
            if (state.attachPreparing) {
                Text("Menyiapkan foto…", color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp))
            } else if (pending != null) {
                Surface(
                    color = Surface2, shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = pending.thumb.asImageBitmap(),
                            contentDescription = "Foto terlampir, siap kirim",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Foto siap kirim", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(pending.label + " · ke Tim/Muse", color = Muted, fontSize = 11.sp)
                        }
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Surface3)
                                .clickable { state.clearPendingImage() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_close), "Batalkan foto terlampir",
                                tint = Muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (state.attachNote.isNotBlank()) {
                Text(state.attachNote, color = Amber, fontSize = 11.sp, lineHeight = 14.sp,
                    modifier = Modifier.padding(bottom = 6.dp))
            }
            // Mention @ v1.8.8: ketik @ -> daftar anggota+ketua;
            // pilih = sisip @nama (routing lane saat kirim, lihat
            // AppState.send). Chip mention aktif bisa ditap buat cabut.
            val mentionQuery = mentionQueryAtEnd(state.draft)
            val mentionOptions = if (mentionQuery == null) emptyList()
                else MENTION_TARGETS.filter {
                    it.handle.startsWith(mentionQuery.lowercase()) ||
                        it.label.lowercase().startsWith(mentionQuery.lowercase())
                }
            AnimatedVisibility(
                visible = mentionOptions.isNotEmpty(),
                enter = expandVertically(
                    spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                ) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
            ) {
                Surface(
                    color = Surface1, shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(
                            "Mention — tugas diarahkan ke lane-nya",
                            color = Faint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                        for (target in mentionOptions) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .pressClickable {
                                        val q = mentionQuery ?: ""
                                        state.draft = state.draft.dropLast(q.length + 1) +
                                            "@" + target.handle + " "
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (target.blobId == "tim") TeamBlob(34.dp)
                                else AgentBlob(target.blobId, 34.dp)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "@${target.handle}", color = EmberLight,
                                        fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    )
                                    Text(target.role, color = Muted, fontSize = 11.sp)
                                }
                                Text(
                                    when (target.mode) {
                                        Mode.TEAM -> "→ Tim penuh"
                                        Mode.CLAUDE -> "→ lane Muse"
                                        Mode.JCODE -> "→ lane jcode"
                                        Mode.OPENCODE -> "→ lane opencode"
                                        null -> "visual"
                                    },
                                    color = Faint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            val activeMentions = mentionsIn(state.draft)
            if (activeMentions.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val route = mentionRouteMode(state.draft)
                    Text(
                        if (route != null) "Kirim ke ${modeShort(route)}:"
                        else "Mention visual:",
                        color = Faint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    )
                    for (target in activeMentions) {
                        Surface(
                            color = Ember.copy(alpha = 0.16f), shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.55f)),
                            modifier = Modifier.pressClickable {
                                state.draft = state.draft
                                    .replace(Regex("(?i)@${target.handle}\\b ?"), "")
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "@${target.handle}", color = EmberLight,
                                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    painterResource(R.drawable.ic_close),
                                    "Cabut mention @${target.handle}",
                                    tint = EmberLight, modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }
            }
            Surface(
                color = Surface2, shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, if (composerFocused) EmberLight else Border),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 8.dp)) {
                    BasicTextField(
                        value = state.draft,
                        onValueChange = { state.draft = it },
                        visualTransformation = remember { MentionVisualTransformation() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 132.dp)
                            .onFocusChanged { composerFocused = it.isFocused },
                        textStyle = TextStyle(color = Fg, fontSize = 15.sp, lineHeight = 21.sp),
                        cursorBrush = SolidColor(EmberLight),
                        maxLines = 6,
                        decorationBox = { inner ->
                            Box {
                                if (state.draft.isEmpty()) {
                                    Text(
                                        when {
                                            state.pendingImage != null -> "Tambah caption (opsional)…"
                                            laneRun -> "Antrekan perintah berikutnya ke lane ini…"
                                            state.mode == Mode.TEAM -> "Perintah buat tim… (@ buat mention)"
                                            else -> "Perintah buat ${member.name}… (@ buat mention)"
                                        },
                                        color = Faint, fontSize = 15.sp,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(7.dp).clip(CircleShape).background(
                                when {
                                    laneRun -> Amber
                                    realMode -> Green
                                    else -> EmberLight
                                }
                            )
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when {
                                laneRun -> "${modeShort(state.mode)} kerja · kirim = antre lane ini"
                                state.gwState == "terhubung" -> "${modeShort(state.mode)} · siap"
                                state.mode == Mode.OPENCODE && state.ocState == "terhubung" -> "opencode direct · siap"
                                else -> "demo lokal"
                            },
                            color = Faint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.weight(1f))
                        if (state.draft.length > 200) {
                            Text(
                                "${state.draft.length}/3000",
                                color = if (state.draft.length > 3000) Red else Faint, fontSize = 10.sp,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        if (laneRun) {
                            // Stop per lane (v1.8.4): batalkan tugas jalan
                            // lane ini saja, lane lain tetap kerja.
                            Surface(
                                color = Red.copy(alpha = 0.16f), shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Red.copy(alpha = 0.5f)),
                                modifier = Modifier.pressClickable { state.stopLane(state.mode) },
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(painterResource(R.drawable.ic_stop),
                                        "Stop ${modeShort(state.mode)}", tint = Red, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop ${modeShort(state.mode)}", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        // Tombol lampiran foto: photo picker sistem.
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (state.pendingImage != null) Ember.copy(alpha = 0.25f) else Surface3)
                                .pressClickable { onPickPhoto() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_image), "Lampirkan foto",
                                tint = if (state.pendingImage != null) EmberLight else Muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val canSend = (state.draft.isNotBlank() || state.pendingImage != null) &&
                            state.draft.length <= 3000 && !state.attachPreparing
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (canSend) Ember else Surface3)
                                .pressClickable(enabled = canSend) { state.send() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(if (laneRun) R.drawable.ic_clock else R.drawable.ic_arrow_up),
                                if (laneRun) "Antrekan perintah ke lane ini" else "Kirim perintah",
                                tint = if (canSend) OnEmber else Faint,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserBubble(state: AppState, t: TaskItem) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth(0.86f)) {
            Surface(
                color = Ember, shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    if (t.imageThumb != null) {
                        Image(
                            bitmap = t.imageThumb.asImageBitmap(),
                            contentDescription = "Foto yang dikirim",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        mentionAnnotated(t.prompt, Color(0xFFFFE3C2), OnEmber.copy(alpha = 0.28f)),
                        color = OnEmber, fontSize = 14.sp, lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!t.real) { Chip("DEMO", EmberLight); Spacer(Modifier.width(5.dp)) }
                // Ack v1.8.6: keadaan kirim kelihatan di bubble-nya.
                when (t.ackState) {
                    "antre" -> { Chip("ANTRE LOKAL", Amber); Spacer(Modifier.width(5.dp)) }
                    "lokal" -> { Chip("MENGIRIM…", Amber); Spacer(Modifier.width(5.dp)) }
                    "terkirim" -> { Chip("TERKIRIM", Green); Spacer(Modifier.width(5.dp)) }
                    "gagal" -> {
                        Chip("BELUM TERKIRIM", Red); Spacer(Modifier.width(5.dp))
                        Text(
                            "Coba lagi", color = EmberLight, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { state.retryFailed(t) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    "batal" -> { Chip("DIBATALKAN", Red); Spacer(Modifier.width(5.dp)) }
                }
                Text(
                    SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(t.createdAt)),
                    color = Faint, fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun AgentBubble(row: ChatRow) {
    val s = row.step ?: return
    val member = MEMBERS.firstOrNull { it.name == s.who || it.id == s.who.lowercase() }
    val color = member?.color ?: blobColor(s.who)
    Row(Modifier.fillMaxWidth()) {
        // "Krum" (langkah sistem) tampil sebagai blob Kumi maskot.
        AgentBlob(member?.id ?: s.who, 36.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.fillMaxWidth(0.88f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.who, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(s.time, color = Faint, fontSize = 10.sp)
            }
            Spacer(Modifier.height(3.dp))
            Surface(
                color = Surface2,
                shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                border = BorderStroke(1.dp, Border),
            ) {
                Text(
                    mentionAnnotated(
                        s.text.removePrefix("Hasil: "),
                        EmberLight, Ember.copy(alpha = 0.22f),
                    ),
                    color = Fg, fontSize = 14.sp, lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** Klasifikasi langkah buat Trace: satu bentuk, ikon per jenis. */
private fun traceKind(text: String): Pair<Int, String> {
    val t = text.lowercase()
    return when {
        t.contains("minta izin") || t.contains("izin") && t.contains("approve") ->
            R.drawable.ic_shield to "Confirmation"
        text.startsWith("Tool:") || text.startsWith("…") || t.contains("tool") ->
            R.drawable.ic_tool to "Tool"
        t.contains("handoff") || t.contains("delegasi") || t.contains("diteruskan") ->
            R.drawable.ic_branch to "Subagent"
        t.contains("assign") || t.contains("rencana") || t.contains("plan") ->
            R.drawable.ic_plan to "Plan"
        else -> R.drawable.ic_spark to "Reasoning"
    }
}

/**
 * Trace (pola AI Elements): semua langkah agent — reasoning, tool,
 * plan, subagent, confirmation — satu bentuk baris seragam yang bisa
 * dilipat. Header = ringkasan/status, isi = timeline vertikal.
 */
@Composable
private fun ActivityChipRow(row: ChatRow, expanded: Boolean, onToggle: () -> Unit) {
    val steps = if (row.group.isNotEmpty()) row.group else listOfNotNull(row.step)
    if (steps.isEmpty()) return
    val running = row.task.status.startsWith("jalan")
    val (headIcon, _) = traceKind(steps.last().text)
    Column(Modifier.fillMaxWidth().padding(start = 44.dp)) {
        Surface(
            color = Surface1, shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (running) EmberLight.copy(alpha = 0.45f) else Border),
            modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        ) {
            Row(
                Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(headIcon), null,
                    tint = if (running) EmberLight else Faint, modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    if (running) steps.last().text.replace("\n", " ").take(64)
                    else "Trace · ${steps.size} langkah",
                    color = if (running) Fg else Muted, fontSize = 11.sp,
                    fontWeight = if (running) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (running) { PulseDot(Amber, 6); Spacer(Modifier.width(6.dp)) }
                val chevRot by animateFloatAsState(
                    targetValue = if (expanded) 90f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "traceChevron",
                )
                Icon(
                    painterResource(R.drawable.ic_chevron),
                    if (expanded) "Tutup trace" else "Lihat trace",
                    tint = Faint,
                    modifier = Modifier.size(14.dp)
                        .graphicsLayer { rotationZ = chevRot },
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
        ) {
          Column {
            Spacer(Modifier.height(4.dp))
            Surface(
                color = Surface1, shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    steps.forEachIndexed { i, st ->
                        val (icon, kind) = traceKind(st.text)
                        Row(verticalAlignment = Alignment.Top) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(22.dp).clip(CircleShape)
                                        .background(Surface2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(painterResource(icon), null, tint = EmberLight, modifier = Modifier.size(12.dp))
                                }
                                if (i != steps.lastIndex) {
                                    Box(Modifier.width(1.dp).height(14.dp).background(Border))
                                }
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f).padding(bottom = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(kind, color = EmberLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(6.dp))
                                    Text("${st.who} · ${st.time}", color = Faint, fontSize = 10.sp)
                                }
                                Text(st.text, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
          }
        }
    }
}

@Composable
private fun TaskFooter(t: TaskItem, copied: Boolean, onCopy: () -> Unit, onRetry: () -> Unit) {
    val failed = t.status.startsWith("gagal")
    Row(
        Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            when { failed -> "Gagal"; t.status.contains("demo") -> "Selesai (demo)"; t.status.startsWith("selesai") -> "Selesai"; else -> t.status },
            color = when { failed -> Red; t.status.startsWith("selesai") -> Green; else -> Amber },
            fontSize = 11.sp, fontWeight = FontWeight.Bold,
        )
        Row(
            Modifier.clickable { onCopy() }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_copy), null, tint = if (copied) Green else Faint, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(if (copied) "Kesalin" else "Salin", color = if (copied) Green else Faint, fontSize = 11.sp)
        }
        Row(
            Modifier.clickable { onRetry() }.padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_refresh), null, tint = Accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(if (failed) "Kirim ulang" else "Ulangi", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}


/** Kartu checkpoint & pemulihan sesi (v1.8.5, panel riwayat
 *  buka-tutup v1.8.6): default RINGKAS satu-dua baris (fase, waktu,
 *  langkah terakhir) biar chat tidak ketutup panel; tap header /
 *  "Riwayat" buat buka riwayat langkah + error terakhir. Aksi
 *  Lanjutkan / Ulangi / Batalkan SELALU tampil, ringkas maupun
 *  terbuka. Tanpa auto-merge/rilis. */
@Composable
private fun CheckpointCard(state: AppState, t: TaskItem) {
    val runningTask = t.status.startsWith("jalan") || t.status == "menunggu koneksi"
    val phase = t.checkpointPhase.ifBlank {
        when {
            runningTask -> "kerja"; t.status.startsWith("gagal") -> "gagal"
            t.status.startsWith("terputus") -> "terputus"; else -> t.status
        }
    }
    var expanded by remember(t.id, t.sessionId) { mutableStateOf(false) }
    Surface(
        color = Surface1, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (runningTask) Amber.copy(alpha = 0.45f) else EmberLight.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_clock), null, tint = EmberLight, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Checkpoint · $phase", color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (!runningTask) {
                    // Ringkas tapi tegas: owner tahu panel ini nunggu
                    // keputusan Lanjutkan/Ulangi/Batalkan di bawah.
                    Spacer(Modifier.width(6.dp))
                    Text("· perlu tindakan", color = Red, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold)
                }
                if (t.checkpointAt > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(SimpleDateFormat("HH:mm", Locale("id", "ID")).format(Date(t.checkpointAt)),
                        color = Faint, fontSize = 11.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("${t.steps.size} langkah", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.width(6.dp))
                Text(if (expanded) "Tutup riwayat" else "Riwayat",
                    color = EmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val cpChevRot by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "checkpointChevron",
                )
                Icon(painterResource(R.drawable.ic_chevron_down),
                    if (expanded) "Tutup riwayat checkpoint" else "Buka riwayat checkpoint",
                    tint = EmberLight,
                    modifier = Modifier.size(15.dp)
                        .graphicsLayer { rotationZ = cpChevRot })
            }
            AnimatedContent(
                targetState = expanded,
                transitionSpec = {
                    (expandVertically(
                        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                    ) + fadeIn(tween(160))) togetherWith
                        (shrinkVertically(tween(160)) + fadeOut(tween(120)))
                },
                label = "checkpointExpand",
            ) { isExpanded ->
              Column {
            if (!isExpanded) {
                // Ringkas: perintah + langkah terakhir, satu baris.
                val last = t.steps.lastOrNull()
                Text(
                    t.prompt.replace("\n", " ").take(90) +
                        (if (last != null) " — ${last.who}: ${last.text.replace("\n", " ").take(70)}" else ""),
                    color = Muted, fontSize = 11.sp, lineHeight = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (t.lastError.isNotBlank() && !runningTask) {
                    Text("Error terakhir: ${t.lastError.take(90)}", color = Red,
                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Spacer(Modifier.height(4.dp))
                Text(t.prompt.replace("\n", " ").take(160), color = Muted, fontSize = 11.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (t.steps.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Column(
                        Modifier.heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        for (st in t.steps) {
                            Text("• ${st.who} ${st.time}: ${st.text.replace("\n", " ").take(180)}",
                                color = Faint, fontSize = 11.sp, lineHeight = 14.sp,
                                maxLines = 3, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 1.dp))
                        }
                    }
                }
                if (t.lastError.isNotBlank() && !runningTask) {
                    Spacer(Modifier.height(4.dp))
                    Text("Error terakhir: ${t.lastError.take(180)}", color = Red,
                        fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3,
                        overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (runningTask) "Progres tersimpan tiap fase — app ditutup pun bisa dilanjutkan."
                    else "Lanjutkan = agent verifikasi ringkasan di atas dulu, bukan asal jalan. Batalkan = tutup checkpoint ini.",
                    color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
                )
            }
              }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (runningTask || t.status == "masih jalan di gateway") {
                    Text("Lanjutkan pantau", color = EmberLight, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            t.sessionId?.let { state.openGwSession(it) }
                        }.padding(vertical = 4.dp))
                } else {
                    Text("Lanjutkan dari checkpoint", color = EmberLight, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { state.checkpointAction(t, "continue") }
                            .padding(vertical = 4.dp))
                    Text("Ulangi", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { state.checkpointAction(t, "retry") }
                            .padding(vertical = 4.dp))
                }
                Text("Batalkan", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        if (runningTask) state.checkpointAction(t, "cancel")
                        else state.dismissCheckpoint(t)
                    }.padding(vertical = 4.dp))
            }
        }
    }
}

// ------------------------------------------------------------------ Sesi
// Daftar sesi ala sidebar kontak OpenMausBot (pola): avatar lane,
// judul, preview status, waktu relatif, titik kerja berdenyut, cari +
// filter lane. Tap sesi gateway = buka chat-nya beneran (GET /task/id),
// sesi opencode = diff asli, demo = contoh berlabel.

data class SessionRow(
    val id: String, val lane: String, val title: String, val preview: String,
    val status: String, val updatedAt: Long, val kind: String, // gateway|opencode|demo
    val model: String? = null, val unread: Boolean = false,
)

private fun relativeTime(ts: Long): String {
    val diff = System.currentTimeMillis() - ts
    return when {
        diff < 60_000 -> "baru aja"
        diff < 3_600_000 -> "${diff / 60_000} mnt"
        diff < 86_400_000 -> "${diff / 3_600_000} jam"
        else -> SimpleDateFormat("dd MMM", Locale("id", "ID")).format(Date(ts))
    }
}

@Composable
fun SessionsScreen(state: AppState) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Semua") }

    val all = mutableListOf<SessionRow>()
    val seenTick = state.seenTick // baca biar recompose saat unread berubah
    for (gs in state.gwSessions) {
        all.add(
            SessionRow(
                gs.id, gs.lane, gs.title,
                (if (gs.taskCount > 1) "${gs.taskCount} tugas · " else "") + gs.preview.ifBlank {
                    when (gs.status) {
                        "done" -> "selesai · tap buat buka chat-nya"
                        "failed" -> "gagal · tap buat lihat detail"
                        "cancelled" -> "dibatalkan (Stop) · tap buat lihat"
                        "new" -> "sesi baru · belum ada pesan"
                        "queued" -> "antre di lane-nya…"
                        else -> "lagi kerja di gateway…"
                    }
                },
                gs.status, gs.updatedAt, "gateway",
                model = gs.model, unread = state.isUnread(gs),
            )
        )
    }
    for (s in state.ocSessions) {
        all.add(SessionRow(s.id, "opencode", s.title, "sesi opencode direct · tap buat diff", "asli", s.updatedAt, "opencode"))
    }
    // Demo cuma tampil sebelum pairing; sesudah terhubung daftar = asli saja.
    if (state.gwState != "terhubung") {
        for (s in state.sessions) {
            all.add(SessionRow(s.id, s.lane, s.title, "contoh demo lokal", "demo", s.updatedAt, "demo"))
        }
    }
    val filtered = all
        .filter { filter == "Semua" || it.lane == filter || (filter == "Demo" && it.kind == "demo") }
        .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.id.contains(query, ignoreCase = true) }
        .sortedByDescending { it.updatedAt }
    val working = all.count { it.status == "running" || it.status == "queued" }
    val unreadCount = all.count { it.unread }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sesi", color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            state.gwState == "terhubung" -> "${state.gwSessions.size} sesi gateway asli" +
                                (if (working > 0) " · $working lagi kerja" else " · semua beres") +
                                (if (unreadCount > 0) " · $unreadCount belum dibuka" else "")
                            state.gwState == "cek" -> "ngecek gateway…"
                            state.gwState == "gagal" -> "gateway gagal: ${state.gwError.take(70)}"
                            else -> "belum pairing — yang tampil contoh demo"
                        },
                        color = if (state.gwState == "gagal") Red else Muted, fontSize = 12.sp,
                    )
                }
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Surface2)
                        .clickable {
                            if (state.gatewayHasToken) state.checkGateway()
                            if (state.opencodeAddr.isNotBlank()) state.refreshOcSessions()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_refresh), "Muat ulang sesi", tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
        }
        item {
            // Sesi baru per lane: chat lane itu mulai kosong, sesi lama
            // tetap di daftar ini.
            Row(
                Modifier.horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (m in Mode.entries) {
                    Surface(
                        color = Surface2, shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable {
                            state.newSession(m); state.mode = m; state.screen = Screen.TASK
                        },
                    ) {
                        Text("+ Sesi ${modeShort(m)}", color = EmberLight, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                color = Surface2, shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_search), null, tint = Faint, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(color = Fg, fontSize = 14.sp),
                        cursorBrush = SolidColor(EmberLight),
                        singleLine = true,
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) Text("Cari sesi…", color = Faint, fontSize = 14.sp)
                                inner()
                            }
                        },
                    )
                    if (query.isNotEmpty()) {
                        Icon(
                            painterResource(R.drawable.ic_close), "Hapus pencarian", tint = Faint,
                            modifier = Modifier.size(16.dp).clickable { query = "" },
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (f in if (state.gwState == "terhubung") listOf("Semua", "Muse", "jcode", "opencode") else listOf("Semua", "Muse", "jcode", "opencode", "Demo")) {
                    val sel = filter == f
                    val count = all.count { f == "Semua" || it.lane == f || (f == "Demo" && it.kind == "demo") }
                    Surface(
                        color = if (sel) Ember else Surface2, shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (sel) Ember else Border),
                        modifier = Modifier.clickable { filter = f },
                    ) {
                        Text(
                            "$f · $count", color = if (sel) OnEmber else Muted,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
            if (state.gwThread.isNotEmpty()) {
    item {
        Text(
            "Thread tim — semua lane + handoff", color = Fg, fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 2.dp),
        )
        Text(
            "Utas gabungan dari gateway (GET /thread). Tap pesan buat buka tugasnya; kirim perintah baru dari composer tab Tugas.",
            color = Muted, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
    }
    items(state.gwThread.takeLast(30).reversed(), key = { "th-" + it.id }) { msg ->
        val member = MEMBERS.firstOrNull { it.id == msg.lane }
        val color = when (msg.kind) {
            "handoff" -> Amber; "prompt" -> EmberLight; else -> member?.color ?: Muted
        }
        Row(
            Modifier.fillMaxWidth()
                .clickable { if (msg.taskId.isNotBlank()) state.openGwSession(msg.taskId) }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AgentBlob(member?.id ?: msg.lane, 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(msg.lane, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Chip(msg.kind.uppercase(), color)
                    Spacer(Modifier.width(6.dp))
                    Text(relativeTime(msg.ts), color = Faint, fontSize = 10.sp)
                }
                Text(msg.text, color = Fg, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    item {
        Text(
            "Sesi per agent", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
        )
    }
}
        if (state.gwError.isNotBlank() && state.gwState == "terhubung") {
            item {
                Text(
                    state.gwError, color = Red, fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
        if (filtered.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(72.dp).clip(RoundedCornerShape(22.dp))
                            .background(Surface1).padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_krum_logo),
                            contentDescription = "Monogram Krum",
                            tint = Color.Unspecified, modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (query.isNotBlank()) "Nggak ada sesi cocok \"$query\"" else "Belum ada sesi di filter ini",
                        color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    )
                    Text(
                        "Kirim perintah di tab Tugas, sesinya muncul di sini dan bisa dibuka lagi.",
                        color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { state.screen = Screen.TASK },
                        colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                        shape = RoundedCornerShape(50),
                    ) { Text("Ke Tugas", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
        items(filtered, key = { it.kind + it.id }) { s ->
            val member = MEMBERS.firstOrNull { it.id == s.lane }
            val color = member?.color ?: EmberLight
            val isWorking = s.status == "running" || s.status == "queued"
            Row(
                Modifier.fillMaxWidth()
                    .clickable {
                        when (s.kind) {
                            "gateway" -> state.openGwSession(s.id)
                            "opencode" -> { state.loadOcDiff(s.id); state.screen = Screen.DIFF }
                            else -> state.screen = Screen.TASK
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    AgentBlob(member?.id ?: s.lane, 54.dp, working = isWorking)
                    Box(Modifier.align(Alignment.BottomEnd)) {
                        if (isWorking) PulseDot(Amber, 11)
                        else Box(
                            Modifier.size(11.dp).clip(CircleShape).background(
                                when (s.status) {
                                    "done", "asli" -> Green
                                    "failed" -> Red
                                    else -> Faint
                                }
                            )
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            member?.name ?: s.lane, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        )
                        // mode sesi gateway (team/claude/jcode/opencode)
                        state.gwSessions.firstOrNull { it.id == s.id }?.mode
                            ?.takeIf { it.isNotBlank() }?.let { md ->
                                Spacer(Modifier.width(5.dp))
                                Chip(md.uppercase(), Accent)
                            }
                        Spacer(Modifier.width(5.dp))
                        if (s.kind != "gateway") Chip(
                            if (s.kind == "opencode") "DIRECT" else "DEMO",
                            if (s.kind == "opencode") Accent else EmberLight,
                        )
                    }
                    Text(
                        s.title, color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        s.preview,
                        color = if (isWorking) Amber else if (s.unread) Fg else Muted,
                        fontSize = 11.sp,
                        fontWeight = if (s.unread) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (s.model != null) {
                        Text(
                            "model ${s.model}", color = Faint, fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            relativeTime(s.updatedAt),
                            color = if (s.unread) EmberLight else Faint, fontSize = 10.sp,
                            fontWeight = if (s.unread) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (s.unread) {
                            Spacer(Modifier.width(5.dp))
                            Box(
                                Modifier.size(18.dp).clip(CircleShape).background(Ember),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("1", color = OnEmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Chip(
                        when (s.status) {
                            "done" -> "SELESAI"; "failed" -> "GAGAL"; "running" -> "KERJA"
                            "queued" -> "ANTRE"; "cancelled" -> "DIBATALKAN"; "new" -> "BARU"
                            "asli" -> "ASLI"; else -> "DEMO"
                        },
                        when (s.status) {
                            "done", "asli" -> Green; "failed" -> Red
                            "running", "queued" -> Amber; "cancelled" -> Muted; else -> EmberLight
                        },
                    )
                }
            }
            HorizontalDivider(color = Border.copy(alpha = 0.5f), modifier = Modifier.padding(start = 76.dp))
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}


// ------------------------------------------------------------------ Diff

private val DEMO_DIFF = listOf(
    "diff --git a/src/export.ts b/src/export.ts" to "meta",
    "--- a/src/export.ts" to "meta",
    "+++ b/src/export.ts" to "meta",
    "@@ -12,6 +12,14 @@" to "hunk",
    " export function toCsv(rows: Row[]) {" to "ctx",
    "-  return rows.map(r => r.join(',')).join('\\n')" to "del",
    "+  const head = 'tanggal,keterangan,jumlah'" to "add",
    "+  const body = rows.map(r => r.join(',')).join('\\n')" to "add",
    "+  return head + '\\n' + body" to "add",
    " }" to "ctx",
    "+// TODO: escape koma di keterangan" to "add",
)

@Composable
fun DiffScreen(state: AppState) {
    var showDemo by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Diff / Approve", "Review perubahan dari tim sebelum diterima")
        LaunchedEffect(Unit) { state.loadDiffs() }
        if (state.gwDiffs.isNotEmpty()) {
            DemoBanner("Diff di bawah ASLI dari gateway. Approve/reject tercatat dan diteruskan ke Muse ketua sebagai tugas lanjutan.")
        } else if (state.ocPermissions.isNotEmpty() || state.ocDiff.isNotEmpty()) {
            DemoBanner("Bagian opencode di bawah ASLI dari server. Approval izin dikirim beneran ke server (sekali / tolak).")
        } else {
            DemoBanner("Belum ada diff asli. Tugas tim yang mengubah file sekarang wajib menyertakan diff asli — begitu selesai, diff-nya muncul di sini buat kamu approve/reject.")
        }
        if (state.diffsError.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(state.diffsError, color = Red, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.diffsBusy) "Memuat diff…" else "Muat ulang diff",
            color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp).clickable { state.loadDiffs() }.padding(vertical = 6.dp),
        )
        // Diff asli gateway per tugas + approve/reject beneran.
        for (d in state.gwDiffs) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(1.dp, if (d.decision == null) Amber.copy(alpha = 0.45f) else Border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_diff), null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(d.prompt.ifBlank { "Tugas tim" }, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Chip("+${d.additions}", Green); Spacer(Modifier.width(4.dp)); Chip("-${d.deletions}", Red)
                    }
                    Text("Diff ASLI gateway · lane ${d.lane} · ${d.files.size} file", color = Faint, fontSize = 10.sp)
                    for (df in d.files) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(df.path, color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Chip(df.status, Muted); Spacer(Modifier.width(4.dp))
                            Chip("+${df.additions}", Green); Spacer(Modifier.width(4.dp)); Chip("-${df.deletions}", Red)
                        }
                        if (df.patch.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0D0A08))
                                    .horizontalScroll(rememberScrollState()).padding(10.dp)
                            ) {
                                Column {
                                    for (line in df.patch.lines().take(300)) {
                                        val color = when {
                                            line.startsWith("+") && !line.startsWith("+++") -> Green
                                            line.startsWith("-") && !line.startsWith("---") -> Red
                                            line.startsWith("@@") -> Accent
                                            else -> Muted
                                        }
                                        Text(line.ifBlank { " " }, color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when (d.decision) {
                        "approve" -> Text("Di-approve — keputusan diteruskan ke Muse ketua.", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        "reject" -> Text("Di-reject — tim diminta revisi, perubahan tidak diterima.", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        else -> ConfirmationActions(
                            approveLabel = "Approve", denyLabel = "Reject",
                            onApprove = { state.decideGwDiff(d.taskId, "approve") },
                            onDeny = { state.decideGwDiff(d.taskId, "reject") },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // Izin asli yang menunggu keputusan (approval card beneran).
        for (perm in state.ocPermissions) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Amber.copy(alpha = 0.08f)),
                border = BorderStroke(1.dp, Amber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_shield), null, tint = Amber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("opencode minta izin (ASLI)", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f)); Chip("MENUNGGU IZIN", Amber)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        perm.permission + if (perm.patterns.isNotEmpty()) ": " + perm.patterns.joinToString(", ") else "",
                        color = Muted, fontSize = 12.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(10.dp))
                    ConfirmationActions(
                        approveLabel = "Setujui sekali", denyLabel = "Tolak",
                        onApprove = { state.replyOcPermission(perm.id, true) },
                        onDeny = { state.replyOcPermission(perm.id, false) },
                    )
                }
            }
        }
        // Diff asli sesi opencode terakhir.
        for (df in state.ocDiff) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(1.dp, Green.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_diff), null, tint = Green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(df.file, color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Chip("+${df.additions}", Green); Spacer(Modifier.width(4.dp)); Chip("-${df.deletions}", Red)
                    }
                    Text("Diff ASLI dari server opencode · ${df.status} · sesi ${state.ocDiffSessionId ?: "-"}", color = Faint, fontSize = 10.sp)
                    if (df.patch.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0D0A08))
                                .horizontalScroll(rememberScrollState()).padding(10.dp)
                        ) {
                            Column {
                                for (line in df.patch.lines().take(300)) {
                                    val color = when {
                                        line.startsWith("+") && !line.startsWith("+++") -> Green
                                        line.startsWith("-") && !line.startsWith("---") -> Red
                                        line.startsWith("@@") -> Accent
                                        else -> Muted
                                    }
                                    Text(line.ifBlank { " " }, color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (showDemo) "Sembunyikan contoh demo \u25b2" else "Lihat contoh tampilan diff (demo, bukan dari server) \u25bc",
            color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp).clickable { showDemo = !showDemo }.padding(vertical = 6.dp),
        )
        if (showDemo) Card(
            colors = CardDefaults.cardColors(containerColor = Surface1),
            border = BorderStroke(1.dp, Border),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_diff), null, tint = Accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("src/export.ts", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.weight(1f))
                    Chip("+4", Green); Spacer(Modifier.width(4.dp)); Chip("-1", Red)
                }
                Text("Dari jcode (implementasi), diverifikasi Muse — contoh demo", color = Faint, fontSize = 10.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0D0A08))
                        .horizontalScroll(rememberScrollState()).padding(10.dp)
                ) {
                    Column {
                        for ((line, kind) in DEMO_DIFF) {
                            val color = when (kind) {
                                "add" -> Green
                                "del" -> Red
                                "hunk" -> Accent
                                "meta" -> Faint
                                else -> Muted
                            }
                            val bg = when (kind) {
                                "add" -> Green.copy(alpha = 0.10f)
                                "del" -> Red.copy(alpha = 0.10f)
                                else -> Color.Transparent
                            }
                            Text(
                                line, color = color, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                                lineHeight = 15.sp, modifier = Modifier.background(bg).padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (state.diffDecision) {
                    "approve" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_check), null, tint = Green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Di-approve (demo, lokal aja).", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    "reject" -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_close), null, tint = Red, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Di-reject (demo, lokal aja). Tim bakal revisi kalau lane beneran nyambung.", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    else -> ConfirmationActions(
                        approveLabel = "Approve", denyLabel = "Reject",
                        onApprove = { state.decideDiff("approve") },
                        onDeny = { state.decideDiff("reject") },
                    )
                }
                if (state.diffDecision != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Reset keputusan", color = Accent, fontSize = 11.sp,
                        modifier = Modifier.clickable { state.decideDiff(null) }.padding(4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// --------------------------------------------------------------- Pairing

@Composable
fun LaneField(label: String, value: String, placeholder: String, secret: Boolean, onChange: (String) -> Unit) {
    Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder, color = Faint, fontSize = 12.sp) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
            focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
            focusedTextColor = Fg, unfocusedTextColor = Fg,
        ),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
fun PairingScreen(state: AppState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Pairing / Pengaturan", "Hubungkan HP ini ke tim AI kamu — sekali aja, pakai kode 6 angka")
        // Penjelasan beda kode vs token (akar error 401 kemarin) — cuma sebelum terhubung
        if (state.gwState != "terhubung") Card(
            colors = CardDefaults.cardColors(containerColor = Ember.copy(alpha = 0.12f)),
            border = BorderStroke(1.dp, EmberLight.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AgentBlob("kumi", 54.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kode pairing \u2260 token", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Kode 6 angka = sekali pakai, buat login pertama. Token permanen dibuatkan otomatis oleh gateway dan disimpan terenkripsi di HP — kamu nggak perlu lihat/tempel token sama sekali.",
                        color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = Surface1),
            border = BorderStroke(1.dp, when (state.gwState) { "terhubung" -> Green.copy(alpha = 0.5f); "gagal" -> Red.copy(alpha = 0.5f); else -> Border }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_link), null, tint = Green, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Gateway Krum", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("Satu koneksi = Muse + jcode + opencode asli", color = Faint, fontSize = 10.sp)
                    }
                    Chip(when (state.gwState) {
                        "terhubung" -> "TERHUBUNG"; "cek" -> "NGECEK\u2026"
                        "gagal" -> "GAGAL"; else -> "BELUM PAIRING"
                    }, when (state.gwState) { "terhubung" -> Green; "cek" -> Amber; "gagal" -> Red; else -> EmberLight })
                }
                if (state.gwLastCheck.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Terakhir dicek ${state.gwLastCheck} \u00b7 status lane diperbarui otomatis tiap 15 detik", color = Faint, fontSize = 10.sp)
                }
                if (state.gwState == "terhubung") {
                    Spacer(Modifier.height(10.dp))
                    for ((i, m) in MEMBERS.withIndex()) {
                        Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(state.memberStatus[i])))
                            Spacer(Modifier.width(6.dp))
                            AgentBlob(m.id, 24.dp, working = state.memberStatus[i] == "kerja")
                            Spacer(Modifier.width(6.dp))
                            Text(m.name, color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(84.dp))
                            Text(state.memberStatus[i].uppercase(), color = statusColor(state.memberStatus[i]), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text(state.gwLanes[i]?.detail ?: "", color = Faint, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (state.gwState != "terhubung") {
                Spacer(Modifier.height(12.dp))
                Text("1. Minta kode pairing 6 angka ke Muse (chat ini / bot Kuro). Kode berlaku sebentar dan cuma bisa dipakai sekali.", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("2. Masukkan kodenya di sini:", color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.pairCode,
                    onValueChange = { state.pairCode = it.filter { c -> c.isDigit() }.take(6) },
                    placeholder = { Text("000000", color = Faint, fontSize = 26.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                        focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
                        focusedTextColor = Fg, unfocusedTextColor = Fg,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 26.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, letterSpacing = 8.sp),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { state.pairWithCode() },
                    enabled = state.pairCode.length == 6 && state.gwState != "cek",
                    colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) { Text(if (state.gwState == "cek") "Menghubungkan\u2026" else "3. Hubungkan dengan kode ini", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
                if (state.gwState == "gagal" && state.gwError.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Red.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, Red.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("Belum terhubung", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(state.gwError, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { state.checkGateway() }, border = BorderStroke(1.dp, Accent),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
                                    modifier = Modifier.weight(1f)) { Text("Tes ulang", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                if (state.gatewayHasToken) OutlinedButton(onClick = { state.clearToken("gateway") }, border = BorderStroke(1.dp, Red),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                                    modifier = Modifier.weight(1f)) { Text("Hapus token lama", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Minta kode baru: chat Muse \"minta kode pairing Krum\" \u2014 kode lama otomatis batal begitu kode baru dibuat.", color = Faint, fontSize = 10.sp, lineHeight = 13.sp)
                        }
                    }
                }
                if (state.gwState == "terhubung") {
                    Spacer(Modifier.height(8.dp))
                    Text("Beres \u2014 token tersimpan terenkripsi di HP ini." + (if (state.gwKrumContext) " Konteks Krum aktif: semua agent tahu peran + ketuanya." else " Gateway versi lama: konteks Krum belum aktif.") + (if (state.gwVersion.isNotBlank()) " Gateway v${state.gwVersion}." else ""), color = Green, fontSize = 11.sp, lineHeight = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedButton(onClick = { state.checkGateway() }, border = BorderStroke(1.dp, Green),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Green),
                            modifier = Modifier.weight(1f)) { Text("Tes ulang koneksi", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { state.clearToken("gateway") }, border = BorderStroke(1.dp, Red),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                            modifier = Modifier.weight(1f)) { Text("Putuskan / hapus token", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (state.showAdvanced) "Sembunyikan pengaturan lanjutan \u25b2" else "Pengaturan lanjutan (alamat gateway, token manual, per-lane) \u25bc",
                    color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { state.showAdvanced = !state.showAdvanced }.padding(vertical = 4.dp))
                if (state.showAdvanced) {
                    Spacer(Modifier.height(6.dp))
                    LaneField("Alamat gateway", state.gatewayAddr, "https://supermuse.kisora.tech/krum", false) { state.gatewayAddr = it; state.pairingSaved = false }
                    LaneField("Token permanen (manual, lanjutan)", state.gatewayToken, if (state.gatewayHasToken) "\u2022\u2022\u2022\u2022\u2022\u2022 tersimpan terenkripsi \u2014 isi buat ganti" else "token panjang dari VPS \u2014 BUKAN kode 6 angka", true) { state.gatewayToken = it; state.pairingSaved = false }
                    Text("Jalur normal pakai kode 6 angka di atas. Field ini cuma kalau kamu pegang token permanennya langsung. Token = akses penuh tim agent, jangan sebar.", color = Faint, fontSize = 10.sp, lineHeight = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { state.savePairing() }, border = BorderStroke(1.dp, Green),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Green),
                        modifier = Modifier.fillMaxWidth()) { Text("Simpan + tes koneksi gateway", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!state.showAdvanced) {
            Text("Pairing per-lane (opsional / direct) ada di Pengaturan lanjutan di atas.", color = Faint, fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        if (state.showAdvanced) {
        Text("Pairing per-lane (opsional / direct)", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        val lanes = listOf(
            Triple(MEMBERS[0], "Alamat bridge Muse (bot/bridge)", "alamat bridge bot Muse (host:port)"),
            Triple(MEMBERS[1], "Alamat jcode gateway", "ws://host:7643 (gateway jcode)"),
            Triple(MEMBERS[2], "Alamat opencode server", "http://host:4096 (opencode serve)"),
        )
        for ((m, addrLabel, addrHint) in lanes) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AgentBlob(m.id, 32.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(m.name, color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text(m.role, color = m.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (m.id == "opencode") {
                            Chip(
                                when (state.ocState) {
                                    "terhubung" -> "TERHUBUNG v${state.ocVersion}"
                                    "cek" -> "NGECEK…"
                                    "gagal" -> "GAGAL"
                                    else -> "BELUM PAIRING"
                                },
                                if (state.ocState == "terhubung") Green else Red,
                            )
                        } else if (state.gwState == "terhubung") {
                            Chip("ASLI VIA GATEWAY", Green)
                        } else {
                            Chip("BELUM TERHUBUNG", Red)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    when (m.id) {
                        "Muse" -> {
                            LaneField(addrLabel, state.claudeAddr, addrHint, false) { state.claudeAddr = it; state.pairingSaved = false }
                            LaneField("Token bridge Muse", state.claudeToken, if (state.claudeHasToken) "•••••• tersimpan — isi buat ganti" else "token (disimpan lokal, tak ditampilkan ulang)", true) { state.claudeToken = it; state.pairingSaved = false }
                            if (state.claudeHasToken) Text("Hapus token tersimpan", color = Red, fontSize = 11.sp, modifier = Modifier.clickable { state.clearToken("claude") }.padding(bottom = 8.dp))
                        }
                        "jcode" -> {
                            LaneField(addrLabel, state.jcodeAddr, addrHint, false) { state.jcodeAddr = it; state.pairingSaved = false }
                            LaneField("Token jcode gateway", state.jcodeToken, if (state.jcodeHasToken) "•••••• tersimpan — isi buat ganti" else "token (disimpan lokal, tak ditampilkan ulang)", true) { state.jcodeToken = it; state.pairingSaved = false }
                            if (state.jcodeHasToken) Text("Hapus token tersimpan", color = Red, fontSize = 11.sp, modifier = Modifier.clickable { state.clearToken("jcode") }.padding(bottom = 8.dp))
                        }
                        else -> {
                            LaneField(addrLabel, state.opencodeAddr, addrHint, false) { state.opencodeAddr = it; state.pairingSaved = false }
                            LaneField("Token/password opencode", state.opencodeToken, if (state.opencodeHasToken) "•••••• tersimpan — isi buat ganti" else "token (disimpan lokal, tak ditampilkan ulang)", true) { state.opencodeToken = it; state.pairingSaved = false }
                            if (state.opencodeHasToken) Text("Hapus token tersimpan", color = Red, fontSize = 11.sp, modifier = Modifier.clickable { state.clearToken("opencode") }.padding(bottom = 8.dp))
                            Text(
                                "Di server: OPENCODE_SERVER_PASSWORD=<password> opencode serve --port 4096 --hostname <host>. " +
                                    "Token di sini = password itu (username default opencode; username khusus: isi username:password). " +
                                    "Jangan ekspos port ini ke internet tanpa password; http polos bisa disadap — pakai Tailscale/WireGuard/SSH tunnel atau https reverse proxy.",
                                color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { state.savePairing() },
                                border = BorderStroke(1.dp, Green),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Green),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Simpan + tes koneksi opencode", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            if (state.ocState == "gagal" && state.ocError.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(state.ocError, color = Red, fontSize = 11.sp, lineHeight = 14.sp)
                            }
                            if (state.ocState == "terhubung") {
                                Spacer(Modifier.height(6.dp))
                                Text("Terhubung asli: server opencode v${state.ocVersion} menjawab health OK.", color = Green, fontSize = 11.sp, lineHeight = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        } // akhir pengaturan lanjutan
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { state.savePairing() },
            colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
        ) { Text("Simpan lokal", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        if (state.pairingSaved) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_check), null, tint = Green, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tersimpan lokal (token terenkripsi). Status gateway + opencode dicek ke server.", color = Green, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        UpdateCard(state)
        Spacer(Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Surface1),
            border = BorderStroke(1.dp, Border),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_settings), null, tint = Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tentang Krum", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Krum v${state.currentVersionName} (code ${state.currentVersionCode}) · com.azerostudio.krum\n" +
                        "Tim: Muse ketua + jcode + opencode anggota, semua lane asli via krum-gateway (HTTPS + token).\n" +
                        "Yang baru v1.8.9: animasi smooth+interaktif (transisi spring, item chat stagger, press scale, blob tap=squash+label, panel checkpoint/trace expand animasi, reduce-motion dihormati), mention @ di composer (ketik @ pilih Muse/jcode/opencode/Kumi/tim — tugas diarahkan ke lane-nya, highlight di draft + bubble), logo launcher squircle glossy orange-obsidian monogram K + knob Kumi, diff terstruktur gateway di tab Diff.\n" +
                        "Token tersimpan terenkripsi di HP ini (Android Keystore), tidak ditampilkan ulang, dan hanya dikirim sebagai basic-auth ke alamat server yang kamu isi. Transport http polos tidak terenkripsi — pakai Tailscale/tunnel/https.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ------------------------------------------------- updater (v1.5.0)

@Composable
fun UpdateCard(state: AppState) {
    val release = state.updRelease
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(
            1.dp,
            when (state.updState) {
                "ada" -> Amber.copy(alpha = 0.6f)
                "gagal" -> Red.copy(alpha = 0.5f)
                "terbaru" -> Green.copy(alpha = 0.5f)
                else -> Border
            },
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_refresh), null, tint = Amber, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pembaruan aplikasi", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Terpasang: v${state.currentVersionName} (code ${state.currentVersionCode}) · ${state.updLastCheckText}",
                        color = Faint, fontSize = 10.sp,
                    )
                }
                Chip(
                    when (state.updState) {
                        "cek" -> "NGECEK…"
                        "ada" -> "UPDATE ${release?.tag ?: ""}"
                        "unduh" -> "DOWNLOAD ${state.updProgressPct}%"
                        "terbaru" -> "TERBARU"
                        "gagal" -> "GAGAL"
                        else -> "BELUM DICEK"
                    },
                    when (state.updState) {
                        "ada", "unduh" -> Amber
                        "terbaru" -> Green
                        "gagal" -> Red
                        else -> EmberLight
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            when (state.updState) {
                "idle" -> Text(
                    "Krum ngecek rilis terbaru di GitHub otomatis maks 1x/24 jam pas app dibuka. " +
                        "Bisa juga cek manual kapan aja pakai tombol di bawah.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                )
                "cek" -> Text("Ngecek GitHub Releases azerodesign/krum…", color = Muted, fontSize = 11.sp)
                "terbaru" -> Text(
                    "Sudah versi terbaru (${release?.tag ?: "v${state.currentVersionName}"}). Nggak ada yang perlu diinstall.",
                    color = Green, fontSize = 11.sp, lineHeight = 15.sp,
                )
                "ada", "unduh" -> {
                    if (release != null) {
                        Text(
                            "${release.name} · ${release.apkName}" +
                                if (release.sizeBytes > 0) " · ${release.sizeBytes / 1024 / 1024} MB" else "",
                            color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        )
                        if (release.notes.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Catatan rilis:", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Box(
                                Modifier.fillMaxWidth().heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                                    .background(Surface2, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                            ) {
                                Text(release.notes, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
                "gagal" -> Text(state.updError, color = Red, fontSize = 11.sp, lineHeight = 15.sp)
            }
            if (state.updState == "unduh") {
                Spacer(Modifier.height(10.dp))
                if (state.updProgressPct in 0..100) {
                    LinearProgressIndicator(
                        progress = { state.updProgressPct / 100f },
                        color = Amber, trackColor = Surface3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    LinearProgressIndicator(
                        color = Amber, trackColor = Surface3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Download ${state.updProgressPct}% · ${state.updProgressText} — " +
                        "setelah selesai, APK diverifikasi (package + versi + tanda tangan) lalu installer sistem dibuka.",
                    color = Muted, fontSize = 11.sp, lineHeight = 14.sp,
                )
            } else if (state.updProgressText.isNotBlank() && state.updState == "ada") {
                Spacer(Modifier.height(6.dp))
                Text(state.updProgressText, color = Green, fontSize = 11.sp, lineHeight = 14.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { state.checkUpdate(manual = true) },
                    enabled = state.updState != "cek" && state.updState != "unduh",
                    border = BorderStroke(1.dp, Accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
                    modifier = Modifier.weight(1f),
                ) { Text("Cek update", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                if (state.updState == "ada" || state.updState == "unduh" ||
                    (state.updState == "gagal" && release != null &&
                        KrumUpdater.isNewer(release.tag, state.currentVersionName))
                ) {
                    Button(
                        onClick = { state.downloadAndInstallUpdate() },
                        enabled = state.updState != "unduh",
                        colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            if (state.updState == "unduh") "Mengunduh…" else "Download & install",
                            fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "APK update diverifikasi package, versionCode lebih tinggi, dan tanda tangan stabil Krum sebelum installer dibuka.",
                color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Border)
            Spacer(Modifier.height(12.dp))
            ProposalSection(state)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Border)
            Spacer(Modifier.height(12.dp))
            DevUpdateSection(state)
        }
    }
}
// ------------------------------------------------- Update Tim (v1.9.0)

/**
 * Panel Update Tim: owner minta tim mengembangkan Krum sendiri
 * (fitur/fix/update) sebagai tugas terstruktur gateway /dev/tasks;
 * status antre/kerja/verifikasi/siap rilis/gagal apa adanya,
 * approve hanya menyiapkan branch/PR + release DRAFT. Rilis publik
 * + install final tetap keputusan owner lewat updater di atas.
 */
@Composable
fun DevUpdateSection(state: AppState) {
    LaunchedEffect(state.gwState) { if (state.gatewayHasToken) state.loadDev() }
    val devActive = state.devTasks.any { it.status in listOf("antre", "kerja", "verifikasi") }
    LaunchedEffect(devActive, state.devTasks.size) {
        while (devActive) { delay(5000); state.loadDev() }
    }
    Text("Update Tim — tim mengembangkan Krum sendiri", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(4.dp))
    Text(
        "Minta tim bikin fitur, benerin bug, atau menyiapkan update Krum. " +
            "Alurnya: tugas terstruktur → tim kerja → verifikasi terpisah → " +
            "siap rilis → kamu approve/reject di sini. Approve hanya menyiapkan " +
            "branch/PR + release DRAFT; rilis publik + install final tetap kamu " +
            "yang putuskan lewat updater di atas.",
        color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
    )
    if (state.gwState != "terhubung") {
        Spacer(Modifier.height(6.dp))
        Text("Hubungkan gateway dulu (kode pairing di atas) buat panel Update Tim.", color = Amber, fontSize = 11.sp)
    } else {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("fitur" to "Fitur", "fix" to "Fix bug", "update" to "Update").forEach { (kind, label) ->
                FilterChip(
                    selected = state.devKind == kind,
                    onClick = { state.devKind = kind },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmberLight.copy(alpha = 0.18f),
                        selectedLabelColor = EmberLight,
                        labelColor = Muted,
                    ),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.devTitle,
            onValueChange = { state.devTitle = it },
            placeholder = { Text("Judul tugas, mis. tambah mode gelap jadwal", color = Faint, fontSize = 12.sp) },
            singleLine = true,
            textStyle = TextStyle(color = Fg, fontSize = 12.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.devDetail,
            onValueChange = { state.devDetail = it },
            placeholder = { Text("Detail (opsional): mau seperti apa, batasannya apa", color = Faint, fontSize = 12.sp) },
            minLines = 2, maxLines = 4,
            textStyle = TextStyle(color = Fg, fontSize = 12.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmberLight, unfocusedBorderColor = Border,
                focusedContainerColor = Surface2, unfocusedContainerColor = Surface2,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { state.createDevTask() },
                enabled = !state.devBusy && state.devTitle.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                modifier = Modifier.weight(1f),
            ) { Text(if (state.devBusy) "Mengirim…" else "Kirim ke tim", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { state.loadDev() },
                enabled = !state.devBusy,
                border = BorderStroke(1.dp, Border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Muted),
            ) { Text("Refresh", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        if (state.devError.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(state.devError, color = Red, fontSize = 11.sp, lineHeight = 14.sp)
        }
        state.devInfo?.let { info ->
            Spacer(Modifier.height(10.dp))
            Text("Build / tugas terakhir", color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(info.lastBuildSummary, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        if (state.devTasks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Tugas pengembangan", color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            state.devTasks.take(5).forEach { task ->
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth()
                        .background(Surface2, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title, color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${task.kind} · ${relativeTime(task.updatedAt)} lalu" +
                                    if (task.phase == "rilis") " · fase draft rilis" else "",
                                color = Faint, fontSize = 10.sp,
                            )
                        }
                        Chip(
                            when (task.status) {
                                "antre" -> "ANTRE"
                                "kerja" -> "KERJA"
                                "verifikasi" -> "VERIFIKASI"
                                "siap_rilis" -> "SIAP RILIS"
                                "gagal" -> "GAGAL"
                                else -> task.status.uppercase()
                            },
                            when (task.status) {
                                "siap_rilis" -> Green
                                "gagal" -> Red
                                "kerja", "verifikasi" -> EmberLight
                                else -> Muted
                            },
                        )
                    }
                    val body = task.error ?: task.verdict ?: task.result
                    if (!body.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            body.take(600),
                            color = if (task.status == "gagal") Red else Muted,
                            fontSize = 11.sp, lineHeight = 15.sp,
                        )
                    }
                    if (task.approvalState != "menunggu") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Keputusan owner: ${task.approvalState}" +
                                (task.approvalNote?.let { " — $it" } ?: ""),
                            color = EmberLight, fontSize = 11.sp,
                        )
                    }
                    if (task.status == "siap_rilis" && task.approvalState == "menunggu") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { state.decideDevTask(task, "approve") },
                                enabled = !state.devBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color(0xFF10240F)),
                                modifier = Modifier.weight(1f),
                            ) { Text("Approve draft", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            OutlinedButton(
                                onClick = { state.decideDevTask(task, "reject") },
                                enabled = !state.devBusy,
                                border = BorderStroke(1.dp, Red),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                                modifier = Modifier.weight(1f),
                            ) { Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        state.devInfo?.takeIf { it.changelog.isNotEmpty() }?.let { info ->
            Spacer(Modifier.height(12.dp))
            Text("Riwayat versi", color = Fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            info.changelog.take(6).forEach { (version, notes) ->
                Spacer(Modifier.height(6.dp))
                Row {
                    Chip("v$version", if (version == state.currentVersionName) EmberLight else Muted)
                    Spacer(Modifier.width(8.dp))
                    Text(notes, color = Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}


// ------------------------------------------------- Usulan Update tim (v1.8.0)

/**
 * Kartu Usulan Update: tim (Muse ketua + jcode/opencode) mengajukan
 * usulan terstruktur lewat gateway; owner Approve/Reject di sini;
 * approve menjalankan tugas gateway nyata, progress + hasil draft
 * tampil di kartu ini. Tidak ada rilis publik otomatis dari sini.
 */
@Composable
fun ProposalSection(state: AppState) {
    var confirmApproveId by remember { mutableStateOf<String?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    // Muat saat kartu tampil + polling selama ada audit/pengerjaan jalan.
    LaunchedEffect(state.gwState) { if (state.gatewayHasToken) state.loadProposals() }
    val active = state.proposals.any { it.status == "auditing" || it.status == "working" }
    LaunchedEffect(active, state.proposals.size) {
        while (active) { delay(5000); state.loadProposals() }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_spark), null, tint = EmberLight, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Usulan Update tim", color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        val pendingCount = state.proposals.count { it.status == "pending" }
        if (pendingCount > 0) Chip("$pendingCount MENUNGGU KEPUTUSANMU", Amber)
    }
    Spacer(Modifier.height(4.dp))
    Text(
        "Tim boleh mengembangkan Krum sendiri, tapi tidak bisa merilis sendiri. " +
            "Alurnya: 1) tim audit + usulkan (judul/alasan/rencana/risiko) \u2192 muncul di sini, " +
            "2) kamu Approve/Reject, 3) approve = Muse ketua kerjakan (delegasi jcode/opencode), " +
            "progress tampil di sini, hasil draft (diff/CI/versi) balik buat kamu nilai. " +
            "Rilis publik + install tetap keputusanmu lewat updater di atas — tidak ada tag/merge/rilis otomatis.",
        color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { state.requestProposal() },
            enabled = state.gwState == "terhubung" && !state.proposalsBusy && !active,
            colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                when {
                    state.proposals.any { it.status == "auditing" } -> "Tim lagi audit…"
                    state.proposals.any { it.status == "working" } -> "Tim lagi kerja…"
                    else -> "Minta usulan update"
                },
                fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
        }
        OutlinedButton(
            onClick = { state.loadProposals() },
            enabled = state.gatewayHasToken && !state.proposalsBusy,
            border = BorderStroke(1.dp, Accent),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
        ) { Text("Muat ulang", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
    if (state.gwState != "terhubung") {
        Spacer(Modifier.height(6.dp))
        Text("Hubungkan gateway dulu (kode pairing di atas) buat minta usulan ke tim.", color = Amber, fontSize = 11.sp)
    }
    if (state.proposalsError.isNotBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(state.proposalsError, color = Red, fontSize = 11.sp, lineHeight = 14.sp)
    }
    if (state.proposalsLoaded && state.proposals.isEmpty() && state.proposalsError.isBlank()) {
        Spacer(Modifier.height(8.dp))
        Text("Belum ada usulan. Tap \u201cMinta usulan update\u201d — tim audit Krum lalu usulannya muncul di sini buat kamu putuskan.",
            color = Faint, fontSize = 11.sp, lineHeight = 14.sp)
    }
    for (pr in state.proposals.take(10)) {
        Spacer(Modifier.height(10.dp))
        ProposalCard(
            pr = pr,
            expanded = expandedId == pr.id || pr.status == "pending",
            busy = state.proposalsBusy,
            onToggle = { expandedId = if (expandedId == pr.id) null else pr.id },
            onApprove = { confirmApproveId = pr.id },
            onReject = { state.rejectProposal(pr.id) },
            onOpenTask = { tid -> state.openGwSession(tid) },
        )
    }
    val approveTarget = state.proposals.firstOrNull { it.id == confirmApproveId }
    if (approveTarget != null) {
        Dialog(onDismissRequest = { confirmApproveId = null }) {
            Surface(color = Surface1, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, Border)) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_shield), null, tint = EmberLight, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Approve usulan ini?", color = Fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(approveTarget.title, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Muse (ketua) akan mengerjakannya sekarang (delegasi jcode/opencode bila cocok), " +
                            "verifikasi CI, lalu menyiapkan branch/PR + release DRAFT. Progress + hasilnya " +
                            "tampil di kartu ini. Tidak ada rilis publik/tag/merge main otomatis — " +
                            "publikasi + install tetap keputusanmu berikutnya.",
                        color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    ConfirmationActions(
                        approveLabel = "Approve & kerjakan", denyLabel = "Batal",
                        onApprove = { val id = approveTarget.id; confirmApproveId = null; state.approveProposal(id) },
                        onDeny = { confirmApproveId = null },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProposalCard(
    pr: GwProposal, expanded: Boolean, busy: Boolean,
    onToggle: () -> Unit, onApprove: () -> Unit, onReject: () -> Unit,
    onOpenTask: (String) -> Unit,
) {
    val (statusLabel, statusColor) = when (pr.status) {
        "auditing" -> "TIM AUDIT…" to Amber
        "pending" -> "MENUNGGU KEPUTUSANMU" to Amber
        "working" -> "TIM KERJA…" to Amber
        "done" -> "DRAFT SIAP DINILAI" to Green
        "rejected" -> "DITOLAK" to Red
        "failed" -> "GAGAL" to Red
        else -> pr.status.uppercase() to Muted
    }
    Surface(
        color = Surface2, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pr.title, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    lineHeight = 17.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Chip(statusLabel, statusColor)
            }
            Text(
                (if (pr.source == "owner-request") "dari permintaanmu" else "usulan tim") +
                    " · " + SimpleDateFormat("d MMM HH:mm", Locale("id", "ID")).format(Date(pr.createdAt)),
                color = Faint, fontSize = 10.sp,
            )
            if (expanded) {
                if (pr.reason.isNotBlank()) ProposalField("Alasan", pr.reason)
                if (pr.plan.isNotBlank()) ProposalField("Rencana", pr.plan)
                if (pr.risk.isNotBlank()) ProposalField("Risiko", pr.risk)
            } else if (pr.reason.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(pr.reason, color = Muted, fontSize = 11.sp, lineHeight = 14.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (pr.status == "auditing" || pr.status == "working") {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(color = Amber, trackColor = Surface3, modifier = Modifier.fillMaxWidth())
                for (step in pr.progress.takeLast(3)) {
                    Spacer(Modifier.height(4.dp))
                    Text("· ${step.who}: ${step.text}", color = Muted, fontSize = 11.sp, lineHeight = 14.sp,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (pr.status == "done" && !pr.result.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Hasil tim (draft — belum rilis, nilai dulu):", color = Green,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .background(Surface1, RoundedCornerShape(10.dp)).padding(10.dp),
                ) {
                    Text(pr.result, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
            if (!pr.error.isNullOrBlank() && pr.status != "done") {
                Spacer(Modifier.height(6.dp))
                Text(pr.error, color = if (pr.status == "rejected") Muted else Red,
                    fontSize = 11.sp, lineHeight = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pr.status == "pending") {
                    Button(
                        onClick = onApprove, enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Ember, contentColor = OnEmber),
                        modifier = Modifier.weight(1f),
                    ) { Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = onReject, enabled = !busy,
                        border = BorderStroke(1.dp, Red),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                        modifier = Modifier.weight(1f),
                    ) { Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
                val taskId = pr.taskId ?: pr.auditTaskId
                if (!taskId.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenTask(taskId) },
                        border = BorderStroke(1.dp, Accent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
                    ) { Text("Lihat di Tugas", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    if (expanded) "Tutup" else "Detail", color = EmberLight, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onToggle() }.padding(4.dp),
                )
            }
        }
    }
}

@Composable
private fun ProposalField(label: String, value: String) {
    Spacer(Modifier.height(6.dp))
    Text(label, color = EmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Text(value, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
}
