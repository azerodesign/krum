package com.azerostudio.krum

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Krum v1.1.0 — app Android buat ngendaliin tim AI barengan:
 * Muse ketua tim (mecah tugas + verifikasi), jcode & opencode anggota
 * yang ngerjain. User kasih perintah, tim yang jalan.
 *
 * v1.1.0: lane opencode TERHUBUNG ASLI via HTTP API `opencode serve`
 * (health/sesi/prompt_async/pesan/diff/permission — lihat
 * OpencodeClient.kt, terverifikasi melawan server asli). Mode Tugas
 * "opencode" mengirim perintah beneran dan menampilkan hasil server.
 * Lane Muse (bridge antrean) dan jcode (gateway WebSocket) BELUM
 * TERHUBUNG: mode Tim/Muse/jcode masih simulasi lokal berlabel DEMO.
 * Token pairing tersimpan terenkripsi (TokenStore, Android Keystore)
 * dan tidak pernah ditampilkan ulang / di-log.
 */

private val Bg = Color(0xFF090909)
private val Surface1 = Color(0xFF111113)
private val Surface2 = Color(0xFF17171A)
private val Surface3 = Color(0xFF1F1F23)
private val Border = Color(0xFF26262C)
private val Fg = Color(0xFFF5F5F5)
private val Muted = Color(0xFFA1A1AA)
private val Faint = Color(0xFF71717A)
private val Accent = Color(0xFF00E5FF)
private val Purple = Color(0xFF723EC3)
private val PurpleLight = Color(0xFF9D7BEB)
private val Green = Color(0xFF4ADE80)
private val Red = Color(0xFFF87171)
private val Amber = Color(0xFFFBBF24)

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

val MEMBERS = listOf(
    Member("Muse", "Muse", "Ketua tim", "Mecah perintah jadi tugas, bagi ke anggota, verifikasi hasil", PurpleLight, R.drawable.ic_crown),
    Member("jcode", "jcode", "Anggota", "Lane coding cepat via jcode gateway", Accent, R.drawable.ic_bolt),
    Member("opencode", "opencode", "Anggota", "Lane coding via opencode server", Green, R.drawable.ic_terminal),
)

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
    var running by mutableStateOf(false)

    // status per anggota: "demo" | "kerja" | "siap" | "offline"
    val memberStatus = mutableStateListOf("demo", "demo", "demo")

    val tasks = mutableStateListOf<TaskItem>()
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

    // diff demo (keputusan dicatat lokal)
    var diffDecision by mutableStateOf(prefs.getString("diff_decision", null))
    fun decideDiff(d: String?) {
        diffDecision = d
        prefs.edit().apply { if (d == null) remove("diff_decision") else putString("diff_decision", d) }.apply()
    }

    init {
        loadTasks()
        seedSessions()
        if (opencodeAddr.isNotBlank()) checkOpencode()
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

    fun savePairing() {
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
        // Langsung buktikan koneksi opencode dari respons server.
        if (opencodeAddr.isNotBlank()) checkOpencode() else ocState = "belum"
    }

    fun clearToken(lane: String) {
        TokenStore.clear(context, lane)
        when (lane) {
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
     * Kirim perintah. Mode opencode = ASLI ke server opencode serve.
     * Mode lain masih simulasi lokal berlabel DEMO (lane Muse & jcode
     * belum terhubung).
     */
    fun send() {
        val prompt = draft.trim()
        if (prompt.isEmpty() || running) return
        if (mode == Mode.OPENCODE) { sendOpencode(prompt); return }
        draft = ""
        running = true
        decideDiff(null)
        val task = TaskItem(System.currentTimeMillis(), prompt, mode.label, "jalan (demo)", System.currentTimeMillis())
        tasks.add(0, task)

        val plan: List<Pair<Int?, Step>> = when (mode) {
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
                if (memberIdx != null) {
                    for (j in memberStatus.indices) memberStatus[j] = if (j == memberIdx) "kerja" else "demo"
                }
                task.steps.add(step.copy(time = now()))
                if (i == plan.lastIndex) {
                    task.status = "selesai (demo)"
                    for (j in memberStatus.indices) {
                        memberStatus[j] = if (j == 2 && ocState == "terhubung") "siap" else "demo"
                    }
                    running = false
                    saveTasks()
                }
            }, 700L * (i + 1))
        }
        saveTasks()
    }

    /** Perintah asli ke lane opencode: buat sesi -> prompt_async -> pantau hasil server. */
    private fun sendOpencode(prompt: String) {
        draft = ""
        val task = TaskItem(
            System.currentTimeMillis(), prompt, Mode.OPENCODE.label,
            "jalan (asli)", System.currentTimeMillis(), real = true,
        )
        tasks.add(0, task)
        if (opencodeAddr.isBlank()) {
            task.status = "gagal (belum pairing)"
            task.steps.add(Step("opencode", "Belum pairing: isi alamat server opencode serve + password-nya di tab Pairing dulu. Perintah tidak dikirim ke mana-mana.", now()))
            saveTasks()
            return
        }
        running = true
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
                    task.steps.add(Step("opencode", "Perintah diterima server (prompt_async 204), agent mulai kerja…", now()))
                }
                pollOpencode(client, task, session.id)
            } catch (e: Exception) {
                main.post {
                    ocState = "gagal"; ocError = e.message ?: "gagal"
                    task.status = "gagal (asli)"
                    task.steps.add(Step("opencode", "Gagal: ${e.message}", now()))
                    memberStatus[2] = "offline"
                    running = false
                    saveTasks()
                }
            }
        }
        saveTasks()
    }

    /** Pantau sesi asli sampai selesai/gagal/timeout pantau (10 menit). */
    private fun pollOpencode(client: OpencodeClient, task: TaskItem, sessionId: String) {
        ocPolling = true
        var lastText = ""
        var lastTools = ""
        val seenPermissions = mutableSetOf<String>()
        var idleRounds = 0
        try {
            for (round in 0 until 200) {
                Thread.sleep(3000)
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
                            memberStatus[2] = "siap"; running = false; saveTasks()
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
                            memberStatus[2] = "siap"; running = false; saveTasks()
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
                memberStatus[2] = "siap"; running = false; saveTasks()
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = PurpleLight, secondary = Accent, background = Bg, surface = Surface1,
                    onBackground = Fg, onSurface = Fg, outline = Border,
                ),
                shapes = Shapes(
                    small = RoundedCornerShape(10.dp),
                    medium = RoundedCornerShape(14.dp),
                    large = RoundedCornerShape(20.dp),
                ),
            ) {
                val context = LocalContext.current
                val state = remember { AppState(context.applicationContext) }
                KrumApp(state)
            }
        }
    }
}

@Composable
fun KrumApp(state: AppState) {
    var showSplash by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        Handler(Looper.getMainLooper()).postDelayed({ showSplash = false }, 1300)
    }
    if (showSplash) {
        Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painterResource(R.drawable.kumi_logo), contentDescription = "Kumi, maskot Krum",
                    modifier = Modifier.size(168.dp).clip(RoundedCornerShape(36.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.height(16.dp))
                Text("Krum", color = Fg, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text("Kumi memimpin, kru mengerjakan.", color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Chip("v1.1.0 · opencode ASLI · lane lain DEMO", Amber)
            }
        }
        return
    }
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface1) {
                for (s in Screen.entries) {
                    NavigationBarItem(
                        selected = state.screen == s,
                        onClick = { state.screen = s },
                        icon = {
                            Icon(
                                painterResource(s.icon), contentDescription = s.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { Text(s.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PurpleLight, selectedTextColor = PurpleLight,
                            unselectedIconColor = Faint, unselectedTextColor = Faint,
                            indicatorColor = Surface3,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (state.screen) {
                Screen.TEAM -> TeamScreen(state)
                Screen.TASK -> TaskScreen(state)
                Screen.SESSIONS -> SessionsScreen(state)
                Screen.DIFF -> DiffScreen(state)
                Screen.PAIRING -> PairingScreen(state)
            }
        }
    }
}

// ---------------------------------------------------------------- komponen

@Composable
fun Chip(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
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
    else -> PurpleLight // demo
}

@Composable
fun Header(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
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

// ------------------------------------------------------------------- Tim

@Composable
fun TeamScreen(state: AppState) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            // hero
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Purple.copy(alpha = 0.55f), Bg)))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painterResource(R.drawable.kumi_logo), contentDescription = "Kumi, maskot Krum",
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Krum", color = Fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Chip("v1.1.0", Amber)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Satu perintah, tim AI yang kerja: Muse ketua, jcode + opencode anggota.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(
                            when (state.ocState) {
                                "terhubung" -> "opencode TERHUBUNG v${state.ocVersion}"
                                "cek" -> "opencode: ngecek…"
                                "gagal" -> "opencode GAGAL"
                                else -> "opencode BELUM PAIRING"
                            },
                            if (state.ocState == "terhubung") Green else Red,
                        )
                        Chip("Muse+jcode DEMO", Amber)
                        Chip(if (state.running) "kerja" else "idle", if (state.running) Amber else PurpleLight)
                    }
                }
                }
            }
        }
        item { Spacer(Modifier.height(10.dp)); DemoBanner("Lane opencode asli via opencode serve (pairing di tab Pairing). Lane Muse & jcode masih DEMO / BELUM TERHUBUNG.") }
        item {
            Text(
                "Anggota tim", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        items(MEMBERS.indices.toList()) { i ->
            val m = MEMBERS[i]
            val status = state.memberStatus[i]
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface1),
                border = BorderStroke(1.dp, Border),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(m.color.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(m.icon), null, tint = m.color, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(6.dp))
                            Text(m.role, color = m.color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(m.desc, color = Muted, fontSize = 11.sp, lineHeight = 14.sp)
                        Text(
                            when (m.id) {
                                "opencode" -> when (state.ocState) {
                                    "terhubung" -> "TERHUBUNG ASLI ke opencode serve v${state.ocVersion}"
                                    "cek" -> "Ngecek koneksi ke server…"
                                    "gagal" -> "Gagal: ${state.ocError}"
                                    else -> "Belum pairing — isi alamat + password server di tab Pairing"
                                }
                                "jcode" -> "BELUM TERHUBUNG — gateway WebSocket jcode belum dibangun"
                                else -> "BELUM TERHUBUNG — bridge antrean Muse belum diekspos aman ke HP"
                            },
                            color = Faint, fontSize = 10.sp, lineHeight = 13.sp,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Chip(status.uppercase(), statusColor(status))
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(status)))
                    }
                }
            }
        }
        item {
            Text(
                "Tugas aktif tim", color = Fg, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        if (state.tasks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Belum ada tugas.", color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Kasih perintah pertama di tab Tugas, tim langsung jalan (demo).", color = Muted, fontSize = 11.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { state.screen = Screen.TASK },
                            colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White),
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

@Composable
fun TaskCard(t: TaskItem) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Surface1),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Chip(t.mode, Accent)
                Spacer(Modifier.width(6.dp))
                Chip(t.status.uppercase(), if (t.status.startsWith("jalan")) Amber else Green)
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

@Composable
fun TaskScreen(state: AppState) {
    Column(Modifier.fillMaxSize()) {
        Header("Tugas", "Kasih perintah, tim yang mecah + ngerjain + verifikasi")
        if (state.mode == Mode.OPENCODE) {
            DemoBanner(
                when (state.ocState) {
                    "terhubung" -> "Mode opencode ASLI: perintah dikirim ke server opencode serve v${state.ocVersion}, hasil di bawah dari server."
                    "gagal" -> "Mode opencode ASLI tapi koneksi gagal: ${state.ocError}"
                    "cek" -> "Mode opencode ASLI: lagi ngecek koneksi server…"
                    else -> "Mode opencode ASLI tapi belum pairing: isi alamat + password server di tab Pairing."
                }
            )
        } else {
            DemoBanner("Mode ini masih DEMO lokal (lane Muse & jcode BELUM TERHUBUNG). Mode opencode sudah asli.")
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (m in Mode.entries) {
                FilterChip(
                    selected = state.mode == m,
                    onClick = { state.mode = m },
                    label = { Text(m.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Purple, selectedLabelColor = Color.White,
                        containerColor = Surface2, labelColor = Muted,
                    ),
                    border = BorderStroke(1.dp, Border),
                )
            }
        }
        Text(
            state.mode.desc, color = Faint, fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = { state.draft = it },
                placeholder = { Text("Contoh: tambahin fitur export CSV di KasFlow…", color = Faint, fontSize = 13.sp) },
                modifier = Modifier.weight(1f),
                minLines = 2, maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PurpleLight, unfocusedBorderColor = Border,
                    focusedContainerColor = Surface1, unfocusedContainerColor = Surface1,
                    focusedTextColor = Fg, unfocusedTextColor = Fg,
                ),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { state.send() },
                enabled = !state.running && state.draft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White),
                modifier = Modifier.height(52.dp),
            ) {
                Icon(painterResource(R.drawable.ic_send), null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (state.running) "Jalan…" else "Kirim", fontSize = 13.sp)
            }
            if (state.running && state.mode == Mode.OPENCODE) {
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { state.abortOc() },
                    border = BorderStroke(1.dp, Red),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                    modifier = Modifier.height(52.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_stop), null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp)); Text("Stop", fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Border)
        Text(
            "Riwayat + log langkah tim", color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp),
        )
        if (state.tasks.isEmpty()) {
            Text(
                "Belum ada perintah. Kirim yang pertama di atas.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(state.tasks) { t ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Chip(t.mode, Accent)
                            Spacer(Modifier.width(6.dp))
                            Chip(t.status.uppercase(), if (t.status.startsWith("jalan")) Amber else Green)
                            Spacer(Modifier.width(6.dp))
                            if (t.real) Chip("ASLI · opencode", Green) else Chip("DEMO", PurpleLight)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(t.prompt, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
                        Spacer(Modifier.height(8.dp))
                        for (s in t.steps) {
                            val member = MEMBERS.firstOrNull { it.name == s.who }
                            Row(Modifier.padding(vertical = 3.dp)) {
                                Box(
                                    Modifier.size(24.dp).clip(CircleShape)
                                        .background((member?.color ?: Muted).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painterResource(member?.icon ?: R.drawable.ic_task), null,
                                        tint = member?.color ?: Muted, modifier = Modifier.size(13.dp),
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Row {
                                        Text(s.who, color = member?.color ?: Fg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.time, color = Faint, fontSize = 10.sp)
                                    }
                                    Text(s.text, color = Muted, fontSize = 12.sp, lineHeight = 15.sp)
                                }
                            }
                        }
                        if (t.steps.isEmpty()) {
                            Text("Nunggu langkah pertama…", color = Faint, fontSize = 11.sp)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ------------------------------------------------------------------ Sesi

@Composable
fun SessionsScreen(state: AppState) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { Header("Sesi", "Sesi per lane — Muse, jcode, opencode") }
        item {
            DemoBanner(
                if (state.ocState == "terhubung")
                    "Sesi opencode di bawah ASLI dari server v${state.ocVersion}. Sesi Muse & jcode masih contoh demo."
                else "Sesi opencode asli muncul setelah pairing + koneksi berhasil. Daftar di bawah contoh demo."
            )
        }
        if (state.ocState == "terhubung") {
            item {
                Row(
                    Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_terminal), null, tint = Green, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("opencode (asli)", color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Chip("${state.ocSessions.size} sesi", Green)
                    Spacer(Modifier.width(6.dp))
                    Chip("TERHUBUNG", Green)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Muat ulang", color = Accent, fontSize = 11.sp,
                        modifier = Modifier.clickable { state.refreshOcSessions() }.padding(end = 16.dp),
                    )
                }
            }
            if (state.ocSessions.isEmpty()) {
                item { Text("Belum ada sesi di server. Kirim perintah mode opencode di tab Tugas.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp)) }
            }
            items(state.ocSessions) { s ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable { state.loadOcDiff(s.id); state.screen = Screen.DIFF },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                s.id + " · " + SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date(s.updatedAt)),
                                color = Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                            )
                        }
                        Chip("ASLI", Green)
                        Spacer(Modifier.width(4.dp))
                        Icon(painterResource(R.drawable.ic_chevron), null, tint = Faint, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        for (m in MEMBERS) {
            val laneSessions = state.sessions.filter { it.lane == m.id }
            item {
                Row(
                    Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(m.icon), null, tint = m.color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(m.name, color = Fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(6.dp))
                    Chip("${laneSessions.size} sesi", m.color)
                    Spacer(Modifier.width(6.dp))
                    if (m.id == "opencode" && state.ocState == "terhubung") Chip("contoh demo di bawah", Amber)
                    else Chip("BELUM TERHUBUNG", Red)
                }
            }
            if (laneSessions.isEmpty()) {
                item {
                    Text(
                        "Belum ada sesi di lane ini.", color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(laneSessions) { s ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Surface1),
                    border = BorderStroke(1.dp, Border),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable { state.screen = Screen.TASK },
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, color = Fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${s.id} · " + SimpleDateFormat("dd MMM HH:mm", Locale("id", "ID")).format(Date(s.updatedAt)),
                                color = Faint, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                            )
                        }
                        Chip(s.status.uppercase(), PurpleLight)
                        Spacer(Modifier.width(4.dp))
                        Icon(painterResource(R.drawable.ic_chevron), null, tint = Faint, modifier = Modifier.size(18.dp))
                    }
                }
            }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header("Diff / Approve", "Review perubahan dari tim sebelum diterima")
        if (state.ocPermissions.isNotEmpty() || state.ocDiff.isNotEmpty()) {
            DemoBanner("Bagian opencode di bawah ASLI dari server. Approval izin dikirim beneran ke server (sekali / tolak).")
        } else {
            DemoBanner("Belum ada diff/izin asli dari opencode. Diff contoh demo di bawah; approve/reject demo cuma catatan lokal.")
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { state.replyOcPermission(perm.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color(0xFF052E12)),
                            modifier = Modifier.weight(1f),
                        ) { Text("Setujui sekali", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { state.replyOcPermission(perm.id, false) },
                            border = BorderStroke(1.dp, Red),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                            modifier = Modifier.weight(1f),
                        ) { Text("Tolak", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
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
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0D0D10))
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
        if (state.ocDiff.isNotEmpty() || state.ocPermissions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Contoh demo di bawah ini bukan dari server:", color = Faint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(6.dp))
        }
        Card(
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
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0D0D10))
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
                    else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { state.decideDiff("approve") },
                            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color(0xFF052E12)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_check), null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp)); Text("Approve", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { state.decideDiff("reject") },
                            border = BorderStroke(1.dp, Red),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Red),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_close), null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp)); Text("Reject", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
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
            focusedBorderColor = PurpleLight, unfocusedBorderColor = Border,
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
        Header("Pairing / Pengaturan", "Alamat server + token per lane, disimpan lokal di HP")
        DemoBanner("Lane opencode ASLI: isi alamat opencode serve + password-nya, simpan, status dicek langsung ke server. Lane Muse & jcode BELUM TERHUBUNG (alamatnya baru disimpan).")
        Spacer(Modifier.height(12.dp))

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
                        Icon(painterResource(m.icon), null, tint = m.color, modifier = Modifier.size(20.dp))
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

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { state.savePairing() },
            colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp),
        ) { Text("Simpan lokal", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        if (state.pairingSaved) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_check), null, tint = Green, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tersimpan lokal (token terenkripsi). Status opencode dicek ke server; lane lain tetap BELUM TERHUBUNG.", color = Green, fontSize = 11.sp)
            }
        }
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
                    "Krum v1.1.0 · com.azerostudio.krum\n" +
                        "Tim: Muse ketua + jcode + opencode anggota. Lane opencode terhubung asli; Muse & jcode masih demo.\n" +
                        "Token tersimpan terenkripsi di HP ini (Android Keystore), tidak ditampilkan ulang, dan hanya dikirim sebagai basic-auth ke alamat server yang kamu isi. Transport http polos tidak terenkripsi — pakai Tailscale/tunnel/https.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
