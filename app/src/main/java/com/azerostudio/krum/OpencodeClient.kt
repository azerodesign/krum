package com.azerostudio.krum

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Klien HTTP asli untuk `opencode serve` (lane opencode Krum v1.1.0).
 *
 * API yang dipakai (terverifikasi melawan opencode serve 1.19.6 lokal,
 * spec OpenAPI dari endpoint /doc server itu sendiri):
 * - GET    /global/health                  -> {healthy, version}
 * - GET    /session                        -> [Session]
 * - POST   /session {title}                -> Session
 * - GET    /session/status                 -> {sessionID: {type: busy|idle|retry}}
 * - POST   /session/{id}/prompt_async      -> 204 (body {parts:[{type:"text",text}]})
 * - GET    /session/{id}/message           -> [{info, parts}]
 * - GET    /session/{id}/diff              -> [{file, patch, additions, deletions, status}]
 * - GET    /permission                     -> [PermissionRequest]
 * - POST   /permission/{id}/reply {reply:"once"|"always"|"reject"} -> true
 * - POST   /session/{id}/abort             -> true
 *
 * Auth: HTTP Basic, username default "opencode", password dari
 * OPENCODE_SERVER_PASSWORD di server. Token pairing di app = password itu.
 * Kalau server memakai OPENCODE_SERVER_USERNAME khusus, isi token dengan
 * format "username:password".
 *
 * Semua method blocking — panggil dari background thread. Token tidak
 * pernah di-log dan tidak pernah masuk pesan error.
 */
class OpencodeException(message: String) : Exception(message)

data class OcSession(val id: String, val title: String, val updatedAt: Long)
data class OcMessage(val role: String, val text: String, val toolNotes: List<String>, val error: String?, val completed: Boolean)
data class OcDiffFile(val file: String, val patch: String, val additions: Int, val deletions: Int, val status: String)
data class OcPermission(val id: String, val sessionId: String, val permission: String, val patterns: List<String>)

class OpencodeClient(rawAddress: String, private val token: String) {

    /** Base URL ternormalisasi, mis. http://host:4096 (tanpa slash akhir). */
    val baseUrl: String = normalize(rawAddress)

    private fun normalize(raw: String): String {
        var a = raw.trim().trimEnd('/')
        if (a.isEmpty()) throw OpencodeException("Alamat opencode kosong — isi dulu di tab Pairing.")
        if (!a.startsWith("http://") && !a.startsWith("https://")) a = "http://$a"
        return a
    }

    private data class Resp(val code: Int, val body: String)

    private fun request(method: String, path: String, jsonBody: JSONObject? = null, readTimeoutMs: Int = 30_000): Resp {
        val conn = try {
            (URL(baseUrl + path).openConnection() as HttpURLConnection)
        } catch (e: Exception) {
            throw OpencodeException("Alamat tidak valid: ${e.message}")
        }
        val bodyBytes = jsonBody?.toString()?.toByteArray(Charsets.UTF_8)
        try {
            conn.requestMethod = method
            conn.connectTimeout = 8_000
            conn.readTimeout = readTimeoutMs
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Connection", "keep-alive") // v1.8.3
            if (token.isNotBlank()) {
                val user: String
                val pass: String
                val idx = token.indexOf(':')
                if (idx > 0) { user = token.substring(0, idx); pass = token.substring(idx + 1) }
                else { user = "opencode"; pass = token }
                val cred = Base64.encodeToString("$user:$pass".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                conn.setRequestProperty("Authorization", "Basic $cred")
            }
            if (bodyBytes != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(bodyBytes) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            } ?: ""
            if (code == 401 || code == 403) {
                throw OpencodeException("Server menolak auth (HTTP $code) — password/token pairing salah atau server belum diset OPENCODE_SERVER_PASSWORD.")
            }
            if (code !in 200..299) {
                val snippet = body.replace(Regex("\\s+"), " ").take(200)
                throw OpencodeException("Server balas HTTP $code${if (snippet.isNotBlank()) ": $snippet" else ""}")
            }
            return Resp(code, body)
        } catch (e: OpencodeException) {
            throw e
        } catch (e: Exception) {
            // Pesan jujur tanpa token: jenis gagal + sebab jaringan.
            throw OpencodeException("Tidak bisa menghubungi server opencode (${e.javaClass.simpleName}: ${e.message ?: "tanpa detail"}). Cek alamat, server jalan, dan jalur jaringan (Tailscale/tunnel).")
        }
        // Tanpa disconnect(): koneksi kembali ke pool keep-alive
        // buat polling berikutnya (body dibaca tuntas, v1.8.3).
    }

    /** GET /global/health -> versi server. Bukti koneksi + auth asli. */
    fun health(): String {
        val o = JSONObject(request("GET", "/global/health").body)
        if (!o.optBoolean("healthy", false)) throw OpencodeException("Server menjawab tapi healthy=false.")
        return o.optString("version", "?")
    }

    fun listSessions(): List<OcSession> {
        val arr = JSONArray(request("GET", "/session").body)
        val out = mutableListOf<OcSession>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                OcSession(
                    id = o.optString("id"),
                    title = o.optString("title", "(tanpa judul)"),
                    updatedAt = o.optJSONObject("time")?.optLong("updated", 0L) ?: 0L,
                )
            )
        }
        return out.sortedByDescending { it.updatedAt }
    }

    fun createSession(title: String): OcSession {
        val body = JSONObject().put("title", title.take(120))
        val o = JSONObject(request("POST", "/session", body).body)
        return OcSession(
            id = o.getString("id"),
            title = o.optString("title", title),
            updatedAt = o.optJSONObject("time")?.optLong("updated", 0L) ?: 0L,
        )
    }

    /** Kirim perintah tanpa menunggu model selesai (204 = diterima server). */
    fun promptAsync(sessionId: String, text: String) {
        val part = JSONObject().put("type", "text").put("text", text)
        val body = JSONObject().put("parts", JSONArray().put(part))
        request("POST", "/session/${enc(sessionId)}/prompt_async", body)
    }

    /** Status per sesi: "busy" | "idle" | "retry". Sesi tak terdaftar = idle. */
    fun sessionStatus(): Map<String, String> {
        val o = JSONObject(request("GET", "/session/status").body)
        val out = mutableMapOf<String, String>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = o.optJSONObject(k)?.optString("type", "idle") ?: "idle"
        }
        return out
    }

    fun messages(sessionId: String): List<OcMessage> {
        val arr = JSONArray(request("GET", "/session/${enc(sessionId)}/message").body)
        val out = mutableListOf<OcMessage>()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val info = item.optJSONObject("info") ?: JSONObject()
            val parts = item.optJSONArray("parts") ?: JSONArray()
            val texts = mutableListOf<String>()
            val tools = mutableListOf<String>()
            for (j in 0 until parts.length()) {
                val p = parts.getJSONObject(j)
                when (p.optString("type")) {
                    "text" -> p.optString("text").takeIf { it.isNotBlank() }?.let { texts.add(it) }
                    "tool" -> {
                        val tool = p.optString("tool", "tool")
                        val st = p.optJSONObject("state")?.optString("status", "") ?: ""
                        tools.add(if (st.isNotBlank()) "$tool ($st)" else tool)
                    }
                }
            }
            val err = info.optJSONObject("error")?.let { e ->
                e.optJSONObject("data")?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: e.optString("name").takeIf { it.isNotBlank() }
            }
            val completed = info.optJSONObject("time")?.has("completed") == true
            out.add(OcMessage(info.optString("role", "?"), texts.joinToString("\n"), tools, err, completed))
        }
        return out
    }

    fun diff(sessionId: String): List<OcDiffFile> {
        val arr = JSONArray(request("GET", "/session/${enc(sessionId)}/diff").body)
        val out = mutableListOf<OcDiffFile>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                OcDiffFile(
                    file = o.optString("file", o.optString("path", "(file)")),
                    patch = o.optString("patch", ""),
                    additions = o.optInt("additions", 0),
                    deletions = o.optInt("deletions", 0),
                    status = o.optString("status", "modified"),
                )
            )
        }
        return out
    }

    fun permissions(): List<OcPermission> {
        val arr = JSONArray(request("GET", "/permission").body)
        val out = mutableListOf<OcPermission>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val pats = o.optJSONArray("patterns") ?: JSONArray()
            out.add(
                OcPermission(
                    id = o.optString("id"),
                    sessionId = o.optString("sessionID"),
                    permission = o.optString("permission", "izin"),
                    patterns = (0 until pats.length()).map { pats.optString(it) },
                )
            )
        }
        return out
    }

    /** reply: "once" (setujui sekali) atau "reject" (tolak). "always" sengaja tidak ditawarkan di app. */
    fun replyPermission(requestId: String, reply: String) {
        require(reply == "once" || reply == "reject") { "reply tidak dikenal" }
        request("POST", "/permission/${enc(requestId)}/reply", JSONObject().put("reply", reply))
    }

    fun abort(sessionId: String) {
        request("POST", "/session/${enc(sessionId)}/abort", JSONObject())
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
