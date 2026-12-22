package com.azerostudio.krum

/**
 * Antarmuka klien gateway tim AI.
 *
 * Jalur per lane (v1.1.0):
 * - opencode: TERHUBUNG ASLI — [OpencodeClient] HTTP ke `opencode serve`
 *   (health/sesi/prompt_async/pesan/diff/permission), terverifikasi
 *   melawan server asli. Lane ini tidak lewat antarmuka demo ini.
 * - jcode: BELUM TERHUBUNG — gateway WebSocket port 7643 di sisi server
 *   (menerjemahkan ke harness API jcode, Unix socket jcode-api.sock,
 *   NDJSON) belum dibangun/diuji.
 * - Muse (ketua tim): BELUM TERHUBUNG — bridge antrean watcher yang ada
 *   internal bot, belum ada endpoint aman + auth buat HP.
 *
 * [DemoGatewayClient] hanya data contoh lokal buat lane yang belum
 * terhubung. Jangan klaim terhubung sebelum terverifikasi melawan
 * server/gateway asli.
 */
interface GatewayClient {
    val isDemo: Boolean
    fun team(): List<TeamMember>
    fun sessions(): List<SessionInfo>
    fun taskSteps(): List<TaskStep>
    fun pendingPermission(): PermissionRequest?
}

/** Klien demo: semua data dari [MockData], selalu berlabel DEMO di UI. */
class DemoGatewayClient : GatewayClient {
    override val isDemo: Boolean = true
    override fun team(): List<TeamMember> = MockData.team
    override fun sessions(): List<SessionInfo> = MockData.sessions
    override fun taskSteps(): List<TaskStep> = MockData.taskSteps
    override fun pendingPermission(): PermissionRequest = MockData.permissionRequest
}

/** Konfigurasi pairing per lane, disimpan lokal di HP (belum tersambung). */
data class PairingConfig(
    val agent: Agent,
    val address: String = "",
    val token: String = "",
) {
    /** Port default gateway jcode. */
    companion object {
        const val JCODE_GATEWAY_PORT = 7643
    }
}
