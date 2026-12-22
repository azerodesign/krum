package com.azerostudio.krum

/**
 * Data DEMO lokal. Semua isi di sini contoh untuk mencoba alur UI —
 * BUKAN koneksi asli ke Muse, jcode, atau opencode. UI wajib
 * menampilkan label DEMO selama data ini yang dipakai.
 */
object MockData {

    val team: List<TeamMember> = listOf(
        TeamMember(Agent.CLAUDE, AgentStatus.WORKING, "Memverifikasi hasil jcode"),
        TeamMember(Agent.JCODE, AgentStatus.WAITING_PERMISSION, "Menunggu izin ubah MainActivity.kt"),
        TeamMember(Agent.OPENCODE, AgentStatus.READY, null),
    )

    val sessions: List<SessionInfo> = listOf(
        SessionInfo("demo-1", Agent.CLAUDE, "Tugas tim: rapikan layar Beranda", SessionStatus.RUNNING, "baru saja"),
        SessionInfo("demo-2", Agent.JCODE, "Implementasi kartu sesi", SessionStatus.WAITING_PERMISSION, "2 mnt lalu"),
        SessionInfo("demo-3", Agent.OPENCODE, "Pengecekan diff gabungan", SessionStatus.DONE, "18 mnt lalu"),
        SessionInfo("demo-4", Agent.JCODE, "Perbaiki status chip", SessionStatus.DONE, "1 jam lalu"),
    )

    val taskSteps: List<TaskStep> = listOf(
        TaskStep(Agent.CLAUDE, "Memecah tugas jadi 2 bagian", done = true),
        TaskStep(Agent.CLAUDE, "Assign: jcode implementasi, opencode pengecekan", done = true),
        TaskStep(Agent.JCODE, "Implementasi selesai, menunggu izin perubahan", done = false),
        TaskStep(Agent.OPENCODE, "Menunggu hasil jcode untuk dicek", done = false),
        TaskStep(Agent.CLAUDE, "Verifikasi + laporan akhir", done = false),
    )

    val permissionRequest = PermissionRequest(
        id = "demo-perm-1",
        agent = Agent.JCODE,
        filePath = "app/src/main/java/com/azerostudio/krum/MainActivity.kt",
        description = "jcode meminta izin mengubah MainActivity.kt (contoh demo).",
        lines = listOf(
            DiffLine(DiffLineKind.HUNK, "@@ -12,5 +12,6 @@ fun BerandaScreen()"),
            DiffLine(DiffLineKind.CONTEXT, "    Column(modifier = Modifier.padding(16.dp)) {"),
            DiffLine(DiffLineKind.REMOVE, "        Text(\"Beranda\")"),
            DiffLine(DiffLineKind.ADD, "        Text(\"Tim AI\", style = MaterialTheme.typography.headlineSmall)"),
            DiffLine(DiffLineKind.ADD, "        DemoBadge()"),
            DiffLine(DiffLineKind.CONTEXT, "        TeamCards(team)"),
            DiffLine(DiffLineKind.CONTEXT, "    }"),
        ),
    )
}
