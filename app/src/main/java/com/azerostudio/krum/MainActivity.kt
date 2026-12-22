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
 * Krum v1.0.0 — app Android buat ngendaliin tim AI barengan:
 * Muse ketua tim (mecah tugas + verifikasi), jcode & opencode anggota
 * yang ngerjain. User kasih perintah, tim yang jalan.
 *
 * MVP ini DEMO LOKAL: belum ada lane yang terhubung beneran. Alamat
 * server + token per lane bisa disimpan lokal di layar Pairing, tapi
 * transport-nya (jcode gateway / opencode server / Muse via
 * bot-bridge) belum diimplementasikan — status selalu jujur
 * BELUM TERHUBUNG sampai pairing beneran ada. Alur tim di layar Tugas
 * adalah simulasi lokal berlabel DEMO, bukan hasil agent asli.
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
    var claudeToken by mutableStateOf("")
    var claudeHasToken by mutableStateOf(!prefs.getString("claude_token", "").isNullOrBlank())
    var jcodeAddr by mutableStateOf(prefs.getString("jcode_addr", "") ?: "")
    var jcodeToken by mutableStateOf("")
    var jcodeHasToken by mutableStateOf(!prefs.getString("jcode_token", "").isNullOrBlank())
    var opencodeAddr by mutableStateOf(prefs.getString("opencode_addr", "") ?: "")
    var opencodeToken by mutableStateOf("")
    var opencodeHasToken by mutableStateOf(!prefs.getString("opencode_token", "").isNullOrBlank())
    var pairingSaved by mutableStateOf(false)

    // diff demo (keputusan dicatat lokal)
    var diffDecision by mutableStateOf(prefs.getString("diff_decision", null))
    fun setDiffDecision(d: String?) {
        diffDecision = d
        prefs.edit().apply { if (d == null) remove("diff_decision") else putString("diff_decision", d) }.apply()
    }

    init {
        loadTasks()
        seedSessions()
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
        val e = prefs.edit()
            .putString("claude_addr", claudeAddr.trim())
            .putString("jcode_addr", jcodeAddr.trim())
            .putString("opencode_addr", opencodeAddr.trim())
        if (claudeToken.isNotBlank()) { e.putString("claude_token", claudeToken.trim()); claudeHasToken = true }
        if (jcodeToken.isNotBlank()) { e.putString("jcode_token", jcodeToken.trim()); jcodeHasToken = true }
        if (opencodeToken.isNotBlank()) { e.putString("opencode_token", opencodeToken.trim()); opencodeHasToken = true }
        e.apply()
        // kosongkan field token setelah simpan — tidak ditampilkan ulang
        claudeToken = ""; jcodeToken = ""; opencodeToken = ""
        pairingSaved = true
    }

    fun clearToken(lane: String) {
        prefs.edit().remove(lane + "_token").apply()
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

    /** Kirim perintah: jalanin simulasi alur tim lokal (DEMO). */
    fun send() {
        val prompt = draft.trim()
        if (prompt.isEmpty() || running) return
        draft = ""
        running = true
        setDiffDecision(null)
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
                    for (j in memberStatus.indices) memberStatus[j] = "demo"
                    running = false
                    saveTasks()
                }
            }, 700L * (i + 1))
        }
        saveTasks()
    }

    private fun saveTasks() {
        try {
            val arr = JSONArray()
            for (t in tasks.take(30)) {
                val o = JSONObject()
                o.put("id", t.id); o.put("prompt", t.prompt); o.put("mode", t.mode)
                o.put("status", t.status); o.put("createdAt", t.createdAt)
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
                Chip("MVP DEMO · BELUM TERHUBUNG", Amber)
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
                        Chip("v1.0.0 DEMO LOKAL", Amber)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Satu perintah, tim AI yang kerja: Muse ketua, jcode + opencode anggota.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("BELUM TERHUBUNG", Red)
                        Chip("3 lane", Accent)
                        Chip(if (state.running) "kerja (demo)" else "idle (demo)", if (state.running) Amber else PurpleLight)
                    }
                }
                }
            }
        }
        item { Spacer(Modifier.height(10.dp)); DemoBanner("MVP demo lokal: belum ada lane yang terhubung beneran. Isi alamat server di tab Pairing buat langkah berikutnya.") }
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
                            if (state.laneConfigured(m.id)) "Alamat tersimpan — tetap BELUM TERHUBUNG (transport belum ada)"
                            else "Belum pairing — isi di tab Pairing",
                            color = Faint, fontSize = 10.sp,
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
        DemoBanner("Mode demo lokal: langkah tim di bawah ini simulasi, bukan agent asli. Lane beneran belum terhubung.")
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
                            Chip("DEMO", PurpleLight)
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
        item { DemoBanner("Daftar sesi contoh (demo). Sesi asli muncul setelah lane terhubung beneran.") }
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
                    Chip("BELUM TERHUBUNG", Red)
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
        DemoBanner("Diff contoh (demo). Approve/Reject di sini cuma nyatet keputusan lokal, belum ngirim apa-apa ke lane mana pun.")
        Spacer(Modifier.height(12.dp))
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
                            onClick = { state.setDiffDecision("approve") },
                            colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Color(0xFF052E12)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(painterResource(R.drawable.ic_check), null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp)); Text("Approve", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { state.setDiffDecision("reject") },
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
                        modifier = Modifier.clickable { state.setDiffDecision(null) }.padding(4.dp),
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
        DemoBanner("BELUM TERHUBUNG: v1.0.0 belum punya transport ke lane mana pun. Nyimpen alamat di sini belum bikin app nyambung — ini persiapan pairing berikutnya.")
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
                        Chip("BELUM TERHUBUNG", Red)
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
                Text("Tersimpan lokal. Status tetap BELUM TERHUBUNG sampai transport lane jadi.", color = Green, fontSize = 11.sp)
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
                    "Krum v1.0.0 (MVP demo lokal) · com.azerostudio.krum\n" +
                        "Tim: Muse ketua + jcode + opencode anggota.\n" +
                        "Token yang kamu isi cuma disimpan di HP ini (SharedPreferences), nggak dikirim ke mana-mana di versi ini. Jangan isi secret produksi sebelum transport + enkripsinya jelas.",
                    color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
