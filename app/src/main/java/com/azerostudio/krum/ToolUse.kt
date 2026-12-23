package com.azerostudio.krum

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/*
 * Krum v1.9.0 — tool-use UI. Langkah aktivitas gateway yang dulu
 * cuma baris teks trace sekarang jadi kartu tool per jenis: ikon,
 * nama manusiawi, status jalan/sukses/gagal, argumen ringkas yang
 * bisa di-expand, hasil, durasi dari timestamp langkah asli.
 * Klasifikasi deterministik dari teks langkah (format gateway:
 * "Tool: bash (running), edit (completed)", "… <preview milestone>",
 * "Minta izin: ...", "Assign: ..."). Status tidak dikarang: jalan
 * hanya langkah terakhir saat tugas jalan / status tool running,
 * gagal hanya kalau teksnya memang menyebut gagal/error.
 */

enum class ToolStatus { RUNNING, DONE, FAILED, INFO }

data class ToolEvent(
    val kind: String,
    val icon: Int,
    val title: String,
    val detail: String,
    val status: ToolStatus,
    val who: String,
    val time: String,
    val ts: Long,
)

private fun toolKindOf(name: String): Triple<String, Int, String> {
    val n = name.lowercase()
    return when {
        n.contains("diff") -> Triple("diff", R.drawable.ic_diff, "Lihat diff")
        n in listOf("bash", "exec", "shell", "terminal", "run", "command") ||
            n.contains("terminal") || n.contains("exec") ->
            Triple("terminal", R.drawable.ic_terminal, "Terminal")
        n.contains("edit") || n.contains("write") || n.contains("patch") ||
            n.contains("apply") -> Triple("edit", R.drawable.ic_edit, "Edit file")
        n.contains("read") || n.contains("view") || n.contains("cat") ||
            n.contains("open") -> Triple("file", R.drawable.ic_file, "Baca file")
        n.contains("grep") || n.contains("search") || n.contains("glob") ||
            n.contains("find") || n.contains("list") ->
            Triple("search", R.drawable.ic_search, "Cari di kode")
        n.contains("web") || n.contains("fetch") || n.contains("browser") ||
            n.contains("curl") || n.contains("http") ->
            Triple("web", R.drawable.ic_globe, "Web")
        n.contains("task") || n.contains("agent") || n.contains("subagent") ||
            n.contains("delegate") -> Triple("delegate", R.drawable.ic_branch, "Delegasi")
        n.contains("todo") || n.contains("plan") ->
            Triple("plan", R.drawable.ic_plan, "Rencana")
        n.contains("image") || n.contains("screenshot") ->
            Triple("image", R.drawable.ic_image, "Gambar")
        else -> Triple("tool", R.drawable.ic_tool, name.replaceFirstChar { it.uppercase() })
    }
}

private fun classifyText(text: String): Triple<String, Int, String> {
    val t = text.lowercase()
    return when {
        t.contains("minta izin") || (t.contains("izin") && t.contains("approve")) ->
            Triple("confirm", R.drawable.ic_shield, "Minta izin")
        t.contains("diff") -> Triple("diff", R.drawable.ic_diff, "Diff")
        t.contains("delegasi") || t.contains("handoff") || t.contains("diteruskan") ||
            t.contains("assign") -> Triple("delegate", R.drawable.ic_branch, "Delegasi")
        t.contains("rencana") || t.contains("plan") || t.contains("mecah tugas") ->
            Triple("plan", R.drawable.ic_plan, "Rencana")
        t.contains("antre") || t.contains("nunggu") || t.contains("menunggu") ->
            Triple("queue", R.drawable.ic_clock, "Antrean")
        t.contains("edit") || t.contains("nulis file") || t.contains("tulis file") ||
            t.contains("patch") || t.contains("ubah file") ->
            Triple("edit", R.drawable.ic_edit, "Edit file")
        t.contains("baca file") || t.contains("read ") || t.contains("cek file") ->
            Triple("file", R.drawable.ic_file, "Baca file")
        t.contains("grep") || t.contains("cari ") || t.contains("search") ||
            t.contains("nyari") -> Triple("search", R.drawable.ic_search, "Cari di kode")
        t.contains("build") || t.contains("compile") || t.contains("test") ||
            t.contains("deploy") || t.contains("jalanin") || t.contains("exec") ||
            t.contains("terminal") || t.contains("command") || t.contains("perintah") ->
            Triple("terminal", R.drawable.ic_terminal, "Terminal")
        t.contains("web") || t.contains("fetch") || t.contains("browser") ->
            Triple("web", R.drawable.ic_globe, "Web")
        else -> Triple("reasoning", R.drawable.ic_spark, "Aktivitas")
    }
}

private fun failedText(t: String): Boolean {
    val l = t.lowercase()
    return l.contains("gagal") || l.contains("error") || l.contains("❌") ||
        Regex("exit\\s*(code\\s*)?[1-9]").containsMatchIn(l) ||
        l.contains("tidak bisa") && l.contains("gagal")
}

fun parseToolEvents(steps: List<Step>, taskRunning: Boolean): List<ToolEvent> {
    val out = mutableListOf<ToolEvent>()
    val toolIndex = mutableMapOf<String, Int>()
    steps.forEachIndexed { idx, st ->
        val isLast = idx == steps.lastIndex
        val text = st.text.trim()
        when {
            text.startsWith("Tool:") -> {
                val body = text.removePrefix("Tool:").trim()
                // "bash (running), edit (completed)" — pisah koma di luar kurung.
                val parts = mutableListOf<String>()
                var depth = 0
                var cur = StringBuilder()
                for (c in body) {
                    when (c) {
                        '(' -> depth++
                        ')' -> depth--
                        ',' -> if (depth == 0) { parts.add(cur.toString()); cur = StringBuilder(); continue }
                    }
                    cur.append(c)
                }
                if (cur.isNotBlank()) parts.add(cur.toString())
                for (part in parts) {
                    val p = part.trim()
                    if (p.isEmpty()) continue
                    val m = Regex("^([A-Za-z0-9_.-]+)\\s*(?:\\(([^)]*)\\))?\\s*(.*)$").find(p)
                    val name = m?.groupValues?.get(1) ?: p
                    val rawStatus = m?.groupValues?.get(2)?.lowercase().orEmpty()
                    val args = m?.groupValues?.get(3)?.trim().orEmpty()
                    val (kind, icon, title) = toolKindOf(name)
                    val status = when {
                        rawStatus.contains("run") || rawStatus.contains("pending") ||
                            rawStatus.contains("progress") -> ToolStatus.RUNNING
                        rawStatus.contains("error") || rawStatus.contains("fail") ->
                            ToolStatus.FAILED
                        rawStatus.contains("complet") || rawStatus.contains("done") ||
                            rawStatus.contains("success") -> ToolStatus.DONE
                        taskRunning && isLast -> ToolStatus.RUNNING
                        else -> ToolStatus.DONE
                    }
                    val detail = when {
                        args.isNotBlank() -> args
                        rawStatus.isNotBlank() -> "$name · $rawStatus"
                        else -> name
                    }
                    val ev = ToolEvent(kind, icon, title, detail, status, st.who, st.time, st.ts)
                    val key = name.lowercase()
                    val prev = toolIndex[key]
                    if (prev != null && out[prev].detail.startsWith("$name ·") &&
                        ev.detail.startsWith("$name ·")) {
                        // Tool sama dilaporkan ulang tiap polling: update
                        // statusnya, jangan tumpuk kartu duplikat.
                        out[prev] = ev.copy(ts = out[prev].ts, time = out[prev].time)
                    } else {
                        toolIndex[key] = out.size
                        out.add(ev)
                    }
                }
            }
            else -> {
                val clean = text.removePrefix("…").trim()
                if (clean.isEmpty()) return@forEachIndexed
                if (out.lastOrNull()?.detail == clean) return@forEachIndexed
                val (kind, icon, title) = classifyText(clean)
                val status = when {
                    failedText(clean) -> ToolStatus.FAILED
                    taskRunning && isLast -> ToolStatus.RUNNING
                    kind == "queue" && taskRunning -> ToolStatus.RUNNING
                    else -> ToolStatus.DONE
                }
                out.add(ToolEvent(kind, icon, title, clean, status, st.who, st.time, st.ts))
            }
        }
    }
    return out
}

fun fmtDuration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return when {
        s < 60 -> "${s}d"
        s < 3600 -> "${s / 60}m ${(s % 60).toString().padStart(2, '0')}d"
        else -> "${s / 3600}j ${((s % 3600) / 60).toString().padStart(2, '0')}m"
    }
}

@Composable
private fun StatusPill(status: ToolStatus) {
    val (label, color, icon) = when (status) {
        ToolStatus.RUNNING -> Triple("Jalan", Amber, R.drawable.ic_clock)
        ToolStatus.DONE -> Triple("Sukses", Green, R.drawable.ic_check)
        ToolStatus.FAILED -> Triple("Gagal", Red, R.drawable.ic_x)
        ToolStatus.INFO -> Triple("Info", Faint, R.drawable.ic_spark)
    }
    AnimatedContent(
        targetState = status,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
        label = "toolStatus",
    ) { st ->
        val (l, c, ic) = when (st) {
            ToolStatus.RUNNING -> Triple("Jalan", Amber, R.drawable.ic_clock)
            ToolStatus.DONE -> Triple("Sukses", Green, R.drawable.ic_check)
            ToolStatus.FAILED -> Triple("Gagal", Red, R.drawable.ic_x)
            ToolStatus.INFO -> Triple("Info", Faint, R.drawable.ic_spark)
        }
        Surface(color = c.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
            Row(
                Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (st == ToolStatus.RUNNING) PulseDot(c, 6)
                else Icon(painterResource(ic), l, tint = c, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(4.dp))
                Text(l, color = c, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    // label/color/icon di atas dipakai AnimatedContent; hindari unused.
    @Suppress("UNUSED_EXPRESSION") label; @Suppress("UNUSED_EXPRESSION") color
    @Suppress("UNUSED_EXPRESSION") icon
}

@Composable
private fun ToolEventCard(
    ev: ToolEvent,
    durationMs: Long?,
    onOpenDiff: () -> Unit,
) {
    var expanded by remember(ev.title, ev.detail) { mutableStateOf(false) }
    val longDetail = ev.detail.length > 150 || ev.detail.count { it == '\n' } >= 3
    val accent = when (ev.status) {
        ToolStatus.RUNNING -> Amber
        ToolStatus.FAILED -> Red
        ToolStatus.DONE -> EmberLight
        ToolStatus.INFO -> Faint
    }
    Surface(
        color = Surface2, shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (ev.status == ToolStatus.RUNNING) Amber.copy(alpha = 0.45f) else Border,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(ev.icon), ev.title, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        ev.title, color = Fg, fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${ev.who} · ${ev.time}" +
                            (if (durationMs != null && durationMs >= 1000)
                                " · ${fmtDuration(durationMs)}" else ""),
                        color = Faint, fontSize = 10.sp, maxLines = 1,
                    )
                }
                StatusPill(ev.status)
            }
            Spacer(Modifier.height(7.dp))
            // Argumen/isi: monospace kalau kelihatan kayak perintah/path.
            val mono = ev.kind in listOf("terminal", "file", "edit", "search") ||
                ev.detail.contains("/") && ev.detail.length < 220
            AnimatedContent(
                targetState = expanded,
                transitionSpec = {
                    (expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) +
                        fadeIn(tween(150))) togetherWith
                        (shrinkVertically(tween(150)) + fadeOut(tween(100)))
                },
                label = "toolDetail",
            ) { open ->
                Text(
                    ev.detail, color = Muted,
                    fontSize = if (mono) 11.5.sp else 12.sp,
                    lineHeight = 16.sp,
                    fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
                    maxLines = if (open || !longDetail) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Bg.copy(alpha = 0.55f))
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                )
            }
            if (longDetail || ev.kind == "diff") {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (longDetail) {
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable { expanded = !expanded }
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val rot by animateFloatAsState(
                                targetValue = if (expanded) 180f else 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "toolChevron",
                            )
                            Icon(
                                painterResource(R.drawable.ic_chevron_down),
                                if (expanded) "Tutup detail" else "Lihat detail",
                                tint = EmberLight,
                                modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = rot },
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                if (expanded) "Tutup detail" else "Lihat detail",
                                color = EmberLight, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (ev.kind == "diff") {
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenDiff() }
                                .padding(horizontal = 4.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_diff), "Buka tab Diff",
                                tint = Accent, modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Lihat di tab Diff", color = Accent, fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Grup aktivitas satu tugas: header ringkas (status + hitungan +
 * durasi) yang expand jadi kartu tool per langkah dengan rel
 * timeline. Pengganti trace teks lama.
 */
@Composable
fun ToolActivityGroup(
    steps: List<Step>,
    taskRunning: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenDiff: () -> Unit,
) {
    val events = remember(steps, taskRunning) { parseToolEvents(steps, taskRunning) }
    if (events.isEmpty()) return
    val running = events.any { it.status == ToolStatus.RUNNING }
    val failed = events.count { it.status == ToolStatus.FAILED }
    val done = events.count { it.status == ToolStatus.DONE }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(running) {
        while (running) { nowMs = System.currentTimeMillis(); delay(1000) }
    }
    val firstTs = events.minOf { it.ts }
    val lastTs = events.maxOf { it.ts }
    val durationMs = if (running) nowMs - firstTs else lastTs - firstTs
    val current = events.lastOrNull { it.status == ToolStatus.RUNNING } ?: events.last()

    Column(Modifier.fillMaxWidth().padding(start = 44.dp)) {
        Surface(
            color = Surface1, shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (running) Amber.copy(alpha = 0.5f)
                else if (failed > 0) Red.copy(alpha = 0.4f) else Border,
            ),
            modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        ) {
            Row(
                Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                        .background(
                            (if (running) Amber else EmberLight).copy(alpha = 0.14f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(current.icon), null,
                        tint = if (running) Amber else EmberLight,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (running) "${current.title} lagi jalan…"
                        else "Aktivitas · ${events.size} langkah",
                        color = Fg, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            if (running) append(current.detail.replace("\n", " ").take(64))
                            else {
                                append("$done sukses")
                                if (failed > 0) append(" · $failed gagal")
                                if (durationMs >= 1000) append(" · ${fmtDuration(durationMs)}")
                            }
                        },
                        color = Muted, fontSize = 11.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (running) {
                    Text(
                        fmtDuration(durationMs), color = Amber, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(6.dp))
                    PulseDot(Amber, 7)
                    Spacer(Modifier.width(6.dp))
                }
                val chevRot by animateFloatAsState(
                    targetValue = if (expanded) 90f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "activityChevron",
                )
                Icon(
                    painterResource(R.drawable.ic_chevron),
                    if (expanded) "Tutup aktivitas" else "Lihat aktivitas",
                    tint = Faint,
                    modifier = Modifier.size(15.dp).graphicsLayer { rotationZ = chevRot },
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
                Spacer(Modifier.height(6.dp))
                events.forEachIndexed { idx, ev ->
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(18.dp).fillMaxHeight(),
                        ) {
                            Box(
                                Modifier.size(9.dp).clip(CircleShape)
                                    .background(
                                        when (ev.status) {
                                            ToolStatus.RUNNING -> Amber
                                            ToolStatus.FAILED -> Red
                                            ToolStatus.DONE -> Green
                                            ToolStatus.INFO -> Faint
                                        },
                                    ),
                            )
                            if (idx != events.lastIndex) {
                                Box(
                                    Modifier.width(1.5.dp).weight(1f)
                                        .background(Border),
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f).padding(bottom = 7.dp)) {
                            val nextTs = events.getOrNull(idx + 1)?.ts
                            ToolEventCard(
                                ev,
                                durationMs = when {
                                    ev.status == ToolStatus.RUNNING -> nowMs - ev.ts
                                    nextTs != null && nextTs > ev.ts -> nextTs - ev.ts
                                    else -> null
                                },
                                onOpenDiff = onOpenDiff,
                            )
                        }
                    }
                }
            }
        }
    }
}
