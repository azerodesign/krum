package com.azerostudio.krum

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Klien HTTP asli untuk krum-gateway (v1.3.0) — satu pintu HTTPS
 * token-gated di VPS bot (Caddy -> 127.0.0.1:7643) buat semua lane:
 * - Muse (ketua): antrean watcher SUPERMUSEBOT
 * - jcode / opencode: bridge VM -> SSH -> VPS agent
 *
 * API gateway:
 * - GET  /health          -> {ok, service, version, pipeAlive}
 * - GET  /status          -> {lanes:{Muse|jcode|opencode:{state,detail}}}
 * - POST /task {mode,prompt} -> 202 tugas {id,status,steps,...}
 * - GET  /task/{id}       -> tugas + langkah streaming (polling)
 * - GET  /sessions        -> riwayat tugas gateway per lane
 * - POST /pair {code}     -> {token} tukar kode sekali pakai
 * Auth: Authorization: Bearer <token permanen> (didapat otomatis via POST /pair {code} kode 6 angka sekali pakai). Token tidak pernah
 * di-log / masuk pesan error. Semua method blocking (background thread).
 */
class GatewayException(message: String) : Exception(message)

data class GwLane(val state: String, val detail: String)
data class GwStep(val who: String, val text: String, val ts: Long)
data class GwTask(
    val id: String, val lane: String, val mode: String, val status: String,
    val steps: List<GwStep>, val result: String?, val error: String?,
    val prompt: String = "", val createdAt: Long = 0, val updatedAt: Long = 0,
)
data class GwSession(val id: String, val lane: String, val title: String, val status: String, val updatedAt: Long)

class KrumGatewayClient(rawAddress: String, private val token: String) {

    val baseUrl: String = normalize(rawAddress)

    private fun normalize(raw: String): String {
        var a = raw.trim().trimEnd('/')
        if (a.isEmpty()) throw GatewayException("Alamat gateway kosong — isi dulu di tab Pairing.")
        if (!a.startsWith("http://") && !a.startsWith("https://")) a = "https://$a"
        return a
    }

    private fun request(method: String, path: String, jsonBody: JSONObject? = null): JSONObject {
        val conn = try {
            (URL(baseUrl + path).openConnection() as HttpURLConnection)
        } catch (e: Exception) {
            throw GatewayException("Alamat gateway tidak valid: ${e.message}")
        }
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("Accept", "application/json")
            if (token.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $token")
            if (jsonBody != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(jsonBody.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            } ?: ""
            val obj = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
            if (code == 401) {
                throw GatewayException(
                    "Gateway menolak token tersimpan (HTTP 401). Kemungkinan: (1) yang tersimpan kode pairing 6 angka, bukan token permanen; " +
                    "(2) token sudah dirotasi/diganti di server; (3) token kepotong saat ditempel. " +
                    "Solusi paling gampang: hapus token lama di bawah, minta kode pairing baru ke Muse/bot, lalu hubungkan pakai kode itu — token baru dibuatkan otomatis."
                )
            }
            if (code == 403) {
                throw GatewayException(
                    "Kode pairing ditolak gateway (HTTP 403): " + obj.optString("error", "kode salah/kedaluwarsa") +
                    ". Kode cuma sekali pakai dan cepat kedaluwarsa — minta kode baru, jangan pakai kode yang sama dua kali."
                )
            }
            if (code == 429) {
                throw GatewayException("Terlalu banyak percobaan (HTTP 429). Tunggu semenit, lalu coba lagi / minta kode baru.")
            }
            if (code !in 200..299) {
                throw GatewayException("Gateway balas HTTP $code: ${obj.optString("error", body.take(160))}")
            }
            return obj
        } catch (e: GatewayException) {
            throw e
        } catch (e: Exception) {
            throw GatewayException("Tidak bisa menghubungi gateway (${e.javaClass.simpleName}: ${e.message ?: "tanpa detail"}). Cek alamat + koneksi internet HP.")
        } finally {
            conn.disconnect()
        }
    }

    /** Bukti koneksi + token asli: status semua lane dari gateway. */
    fun status(): Map<String, GwLane> {
        val lanes = request("GET", "/status").optJSONObject("lanes")
            ?: throw GatewayException("Respons gateway tidak punya lanes.")
        val out = mutableMapOf<String, GwLane>()
        for (id in listOf("Muse", "jcode", "opencode")) {
            val o = lanes.optJSONObject(id) ?: continue
            out[id] = GwLane(o.optString("state", "?"), o.optString("detail", ""))
        }
        if (out.isEmpty()) throw GatewayException("Gateway tidak melaporkan lane apa pun.")
        return out
    }

    /** Tukar kode pairing sekali pakai jadi token gateway. */
    fun pair(code: String): String {
        val body = JSONObject().put("code", code)
        val token = request("POST", "/pair", body).optString("token")
        if (token.isBlank()) throw GatewayException("Gateway tidak mengembalikan token pairing.")
        return token
    }

    fun createTask(mode: String, prompt: String): GwTask {
        val body = JSONObject().put("mode", mode).put("prompt", prompt)
        return parseTask(request("POST", "/task", body))
    }

    fun task(id: String): GwTask = parseTask(request("GET", "/task/$id"))

    fun sessions(): List<GwSession> {
        val arr = request("GET", "/sessions").optJSONArray("sessions") ?: return emptyList()
        val out = mutableListOf<GwSession>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(GwSession(o.optString("id"), o.optString("lane"), o.optString("title"),
                o.optString("status"), o.optLong("updatedAt")))
        }
        return out
    }

    private fun parseTask(o: JSONObject): GwTask {
        val steps = mutableListOf<GwStep>()
        val arr = o.optJSONArray("steps")
        if (arr != null) for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            steps.add(GwStep(s.optString("who"), s.optString("text"), s.optLong("ts")))
        }
        return GwTask(
            id = o.optString("id"), lane = o.optString("lane"), mode = o.optString("mode"),
            status = o.optString("status"), steps = steps,
            result = o.optString("result").takeIf { it.isNotBlank() && it != "null" },
            error = o.optString("error").takeIf { it.isNotBlank() && it != "null" },
            prompt = o.optString("prompt"),
            createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt"),
        )
    }
}
