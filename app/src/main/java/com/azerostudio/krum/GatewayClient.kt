package com.azerostudio.krum

/**
 * Antarmuka klien gateway tim AI.
 *
 * Rencana jalur asli (belum diaktifkan — pairing diparkir):
 * - jcode: gateway WebSocket port 7643 di sisi server, menerjemahkan ke
 *   harness API jcode (Unix socket jcode-api.sock, NDJSON).
 * - opencode: opencode serve (HTTP API) lewat gateway yang sama.
 * - Muse (ketua tim): bridge bot / antrean watcher yang sudah berjalan.
 *
 * Implementasi sekarang hanya [DemoGatewayClient] (data contoh lokal).
 * Jangan klaim terhubung sebelum implementasi WebSocket benar-benar
 * terverifikasi melawan gateway asli.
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
