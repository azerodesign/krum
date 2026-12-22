package com.azerostudio.krum

/**
 * Antarmuka klien gateway tim AI.
 *
 * Jalur per lane (v1.2.0):
 * - SEMUA lane TERHUBUNG ASLI via [KrumGatewayClient] ke krum-gateway
 *   (HTTPS token-gated di VPS bot): Muse via antrean watcher,
 *   jcode & opencode via bridge VM ke VPS agent. Terverifikasi E2E.
 * - opencode direct ([OpencodeClient], v1.1.0) tetap ada sebagai jalur
 *   alternatif tanpa gateway, lengkap sesi/diff/permission asli.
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
