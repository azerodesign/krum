package com.azerostudio.krum

/** Anggota tim AI di Krum. Muse ketua tim; jcode & opencode anggota. */
enum class Agent(val label: String, val role: String) {
    CLAUDE("Muse", "Ketua tim"),
    JCODE("jcode", "Anggota — implementasi cepat"),
    OPENCODE("opencode", "Anggota — implementasi / pengecekan"),
}

enum class AgentStatus(val label: String) {
    READY("Siap"),
    WORKING("Kerja"),
    WAITING_PERMISSION("Menunggu izin"),
    OFFLINE("Offline"),
}

enum class SessionStatus(val label: String) {
    RUNNING("Berjalan"),
    WAITING_PERMISSION("Menunggu izin"),
    DONE("Selesai"),
    FAILED("Gagal"),
}

/** Satu sesi agent. [demo] true = data contoh lokal, bukan koneksi asli. */
data class SessionInfo(
    val id: String,
    val agent: Agent,
    val title: String,
    val status: SessionStatus,
    val updatedLabel: String,
    val demo: Boolean = true,
)

data class TeamMember(
    val agent: Agent,
    val status: AgentStatus,
    val currentTask: String?,
    val demo: Boolean = true,
)

/** Satu langkah di log tugas tim (mecah tugas -> assign -> hasil -> verifikasi). */
data class TaskStep(
    val agent: Agent,
    val text: String,
    val done: Boolean,
)

enum class DiffLineKind { CONTEXT, ADD, REMOVE, HUNK }

data class DiffLine(val kind: DiffLineKind, val text: String)

/** Permintaan izin perubahan kode, ditampilkan sebagai diff untuk approve/reject. */
data class PermissionRequest(
    val id: String,
    val agent: Agent,
    val filePath: String,
    val description: String,
    val lines: List<DiffLine>,
    val demo: Boolean = true,
) {
    val additions: Int get() = lines.count { it.kind == DiffLineKind.ADD }
    val removals: Int get() = lines.count { it.kind == DiffLineKind.REMOVE }
}

enum class PermissionDecision { APPROVED, REJECTED }
