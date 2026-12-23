package com.azerostudio.krum

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Klien HTTP asli untuk krum-gateway (v1.3.0) — satu pintu HTTPS
 * token-gated di VPS bot (Caddy -> 127.0.0.1:7643) buat semua lane:
 * - Muse (ketua): antrean watcher SUPERMUSEBOT
 * - jcode / opencode: bridge VM -> SSH -> VPS agent
 *
 * API gateway:
 * - GET  /health          -> {ok, service, version, pipeAlive}
 * - GET  /status          -> {lanes:{Muse|jcode|opencode:{state,detail}}}
 * - GET  /models          -> daftar model per lane (Muse: picker=false)
 * - POST /task {mode,prompt,model?,models?} -> 202 tugas {id,status,steps,...}
 * - GET  /task/{id}       -> tugas + langkah streaming (polling)
 * - GET  /sessions        -> riwayat tugas gateway per lane
 * - GET  /team            -> memori bersama + presence + handoff (v1.6.0)
 * - GET  /thread          -> satu utas kronologis semua lane (v1.6.0)
 * - POST /handoff         -> Muse delegasikan subtugas, hasil diverifikasi
 * - POST /task image (attachment foto, maks 6 MB, mode team/Muse)
 * - GET  /proposals       -> usulan update tim (v1.8.0)
 * - POST /proposals/request {currentVersion,models?} -> tim audit+usul
 * - POST /proposals/:id/approve|reject -> keputusan owner; approve =
 *   tugas nyata ke Muse ketua, hasil draft balik di usulan (done)
 * - GET  /dev/info, GET/POST /dev/tasks, POST /dev/tasks/{id}/approve
 *   (v1.9.0 Update Tim: owner minta tim mengembangkan Krum sendiri,
 *   status antre/kerja/verifikasi/siap rilis, gerbang approve owner)
 * - POST /sessions {mode} -> sesi baru per lane (v1.8.4); GET /sessions
 *   = daftar sesi per lane/mode, GET /session/{id} = tugas-tugasnya
 * - POST /task {sessionId} -> tugas masuk sesi lane itu; antrean FIFO
 *   per lane di gateway (lane lain jalan paralel)
 * - POST /task/{id}/cancel, POST /lane/{lane}/stop -> Stop per lane
 * - POST /pair {code}     -> {token} tukar kode sekali pakai
 * Auth: Authorization: Bearer <token permanen> (didapat otomatis via POST /pair {code} kode 6 angka sekali pakai). Token tidak pernah
 * di-log / masuk pesan error. Semua method blocking (background thread).
 */
class GatewayException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class GwQueuedTask(
    val id: String, val prompt: String, val mode: String,
    val position: Int, val createdAt: Long = 0,
)
data class GwLane(
    val state: String, val detail: String,
    val currentTask: String = "", val lastResult: String = "",
    // v1.8.6: antrean + tugas jalan ASLI dari GET /status gateway
    // (bukan tebakan lokal). Gateway lama: kosong/0, UI jujur.
    val queued: Int = 0, val queuedTasks: List<GwQueuedTask> = emptyList(),
    val currentTaskId: String = "", val currentStatus: String = "",
)
data class GwHandoff(
    val id: String, val from: String, val to: String, val prompt: String,
    val status: String, val childTaskId: String, val verdict: String = "",
    val result: String = "", val updatedAt: Long = 0,
)
data class GwTeam(
    val decisions: List<String>, val files: List<String>,
    val handoffs: List<GwHandoff>, val recent: List<String>,
)
data class GwThreadMsg(
    val id: String, val taskId: String, val lane: String, val kind: String,
    val status: String, val text: String, val ts: Long,
)
/** Meta /status v1.6.0: versi gateway + bukti konteks Krum disuntik ke semua lane. */
data class GwStatus(val lanes: Map<String, GwLane>, val version: String, val krumContext: Boolean, val sharedMemory: Boolean = false)
data class GwStep(val who: String, val text: String, val ts: Long)
data class GwCheckpoint(
    val phase: String = "", val updatedAt: Long = 0, val stepCount: Int = 0,
    val lastStep: String = "", val lastError: String? = null,
    val resumable: Boolean = false,
)
data class GwTask(
    val id: String, val lane: String, val mode: String, val status: String,
    val steps: List<GwStep>, val result: String?, val error: String?,
    val prompt: String = "", val createdAt: Long = 0, val updatedAt: Long = 0,
    val model: String? = null, val sessionId: String = "",
    val checkpoint: GwCheckpoint = GwCheckpoint(), val resumedFrom: String? = null,
    val clientMsgId: String = "",
)
data class GwSession(
    val id: String, val lane: String, val title: String, val status: String,
    val updatedAt: Long, val preview: String = "", val model: String? = null,
    val mode: String = "", val taskCount: Int = 0, val lastTaskId: String = "",
)
/** Lampiran foto siap kirim: base64 tanpa prefix data:. */
data class GwImage(val mime: String, val base64: String, val bytes: Int)
data class GwProposalStep(val who: String, val text: String, val ts: Long)
/** Usulan Update tim (v1.8.0): auditing|pending|working|done|rejected|failed. */
data class GwProposal(
    val id: String, val title: String, val reason: String, val plan: String,
    val risk: String, val status: String, val source: String,
    val auditTaskId: String?, val taskId: String?,
    val result: String?, val error: String?,
    val progress: List<GwProposalStep>,
    val createdAt: Long, val updatedAt: Long,
)
data class GwDevTask(
    val id: String, val kind: String, val title: String, val detail: String,
    val status: String, val phase: String, val result: String?, val error: String?,
    val verdict: String?, val approvalState: String, val approvalNote: String?,
    val createdAt: Long, val updatedAt: Long,
)
data class GwDevInfo(
    val version: String, val changelog: List<Pair<String, String>>,
    val lastBuildSummary: String, val rule: String,
)
data class GwDiffFile(val path: String, val status: String, val additions: Int, val deletions: Int, val patch: String)
data class GwDiff(
    val taskId: String, val lane: String, val prompt: String,
    val additions: Int, val deletions: Int, val decision: String?,
    val note: String?, val forwardedTaskId: String?, val files: List<GwDiffFile>,
    val createdAt: Long = 0,
)
data class GwLaneModels(val picker: Boolean, val default: String, val models: List<String>, val note: String = "")

class KrumGatewayClient(rawAddress: String, private val token: String) {

    val baseUrl: String = normalize(rawAddress)

    private fun normalize(raw: String): String {
        var a = raw.trim().trimEnd('/')
        if (a.isEmpty()) throw GatewayException("Alamat gateway kosong — isi dulu di tab Pairing.")
        if (!a.startsWith("http://") && !a.startsWith("https://")) a = "https://$a"
        return a
    }

    /**
     * Auto-retry error DNS/jaringan dengan backoff singkat
     * (0,4 -> 1,0 dtk, maks 3 percobaan; v1.8.3 dipangkas dari
     * 0,8/1,6/3,2 x4 supaya error tampil cepat, tidak menggantung).
     * GET aman diulang untuk semua error jaringan.
     * POST hanya diulang kalau request dipastikan BELUM terkirim
     * (DNS gagal / koneksi ditolak) — timeout setelah terkirim tidak
     * diulang supaya tugas tidak dobel di gateway. Error HTTP
     * (401/403/429/5xx) tidak di-retry: itu jawaban server, bukan jaringan.
     */
    private fun request(method: String, path: String, jsonBody: JSONObject? = null): JSONObject {
        var lastError: GatewayException? = null
        var delayMs = 400L
        for (attempt in 1..3) {
            try {
                return requestOnce(method, path, jsonBody)
            } catch (e: GatewayException) {
                val retryable = e.cause is UnknownHostException || e.cause is ConnectException ||
                    (method == "GET" && (e.cause is SocketTimeoutException || e.cause is SSLException ||
                        e.cause is java.io.IOException))
                if (!retryable || attempt == 3) {
                    if (attempt > 1 && retryable) throw GatewayException(
                        (e.message ?: "gagal menghubungi gateway") +
                            " Sudah dicoba $attempt kali otomatis (jeda bertambah) tetap gagal — " +
                            "cek internet/DNS HP, lalu coba lagi manual."
                    )
                    throw e
                }
                lastError = e
                Thread.sleep(delayMs)
                delayMs = 1000L
            }
        }
        throw lastError ?: GatewayException("gagal menghubungi gateway")
    }

    private fun requestOnce(method: String, path: String, jsonBody: JSONObject? = null): JSONObject {
        val conn = try {
            (URL(baseUrl + path).openConnection() as HttpURLConnection)
        } catch (e: Exception) {
            throw GatewayException("Alamat gateway tidak valid: ${e.message}")
        }
        try {
            conn.requestMethod = method
            // v1.8.3 timeout jujur & cepat: gateway semua endpoint
            // in-memory (POST /task balas 202 langsung), jadi GET
            // 8 dtk / POST kecil 15 dtk sudah longgar; jaringan mati
            // ketahuan dalam hitungan detik, bukan 30-120 dtk.
            // Upload foto (body JSON bisa beberapa MB) tetap 60 dtk.
            conn.connectTimeout = 6_000
            conn.readTimeout = when {
                (jsonBody?.toString()?.length ?: 0) > 100_000 -> 60_000
                method == "GET" -> 8_000
                else -> 15_000
            }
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
                    "Solusi paling gampang: hapus token lama di bawah, ketik .kodekrum ke bot WA buat kode pairing baru, lalu hubungkan pakai kode itu — token baru dibuatkan otomatis."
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
        } catch (e: UnknownHostException) {
            throw GatewayException("DNS gagal menemukan alamat gateway (${e.message ?: baseUrl}). Internet HP mungkin belum nyambung / DNS bermasalah.", e)
        } catch (e: ConnectException) {
            throw GatewayException("Koneksi ke gateway ditolak/gagal (${e.message ?: "connect gagal"}). Server atau jaringan lagi bermasalah.", e)
        } catch (e: SocketTimeoutException) {
            throw GatewayException("Gateway tidak menjawab tepat waktu (timeout). Jaringan lambat atau server sibuk.", e)
        } catch (e: Exception) {
            throw GatewayException("Tidak bisa menghubungi gateway (${e.javaClass.simpleName}: ${e.message ?: "tanpa detail"}). Cek alamat + koneksi internet HP.", e)
        } finally {
            conn.disconnect()
        }
    }

    /** Bukti koneksi + token asli: status semua lane dari gateway. */
    fun status(): GwStatus {
        val root = request("GET", "/status")
        val lanes = root.optJSONObject("lanes")
            ?: throw GatewayException("Respons gateway tidak punya lanes.")
        val out = mutableMapOf<String, GwLane>()
        for (id in listOf("Muse", "jcode", "opencode")) {
            val o = lanes.optJSONObject(id) ?: continue
            val cur = o.optJSONObject("currentTask")
            val last = o.optJSONObject("lastResult")
            val qa = o.optJSONArray("queuedTasks")
            val queuedTasks = if (qa == null) emptyList() else (0 until qa.length()).mapNotNull { i ->
                qa.optJSONObject(i)?.let { q ->
                    GwQueuedTask(q.optString("id"), q.optString("prompt"),
                        q.optString("mode"), q.optInt("position", i + 1), q.optLong("createdAt"))
                }
            }
            out[id] = GwLane(
                o.optString("state", "?"), o.optString("detail", ""),
                currentTask = cur?.optString("prompt") ?: "",
                lastResult = if (last != null) last.optString("status") + ": " + last.optString("result") else "",
                queued = o.optInt("queued", queuedTasks.size),
                queuedTasks = queuedTasks,
                currentTaskId = cur?.optString("id") ?: "",
                currentStatus = cur?.optString("status") ?: "",
            )
        }
        if (out.isEmpty()) throw GatewayException("Gateway tidak melaporkan lane apa pun.")
        return GwStatus(out, root.optString("version", ""), root.optBoolean("krumContext", false), root.optBoolean("sharedMemory", false))
    }

    /** Tukar kode pairing sekali pakai jadi token gateway. */
    fun pair(code: String): String {
        val body = JSONObject().put("code", code)
        val token = request("POST", "/pair", body).optString("token")
        if (token.isBlank()) throw GatewayException("Gateway tidak mengembalikan token pairing.")
        return token
    }

    /** Daftar model per lane dari gateway (GET /models). Muse picker=false. */
    fun models(): Map<String, GwLaneModels> {
        val lanes = request("GET", "/models").optJSONObject("lanes") ?: return emptyMap()
        val out = mutableMapOf<String, GwLaneModels>()
        for (id in listOf("Muse", "jcode", "opencode")) {
            val o = lanes.optJSONObject(id) ?: continue
            val arr = o.optJSONArray("models")
            val list = mutableListOf<String>()
            if (arr != null) for (i in 0 until arr.length()) list.add(arr.optString(i))
            out[id] = GwLaneModels(
                picker = o.optBoolean("picker", false),
                default = o.optString("default", ""),
                models = list.filter { it.isNotBlank() },
                note = o.optString("note", ""),
            )
        }
        return out
    }

    fun createTask(
        mode: String, prompt: String,
        model: String? = null, models: Map<String, String>? = null,
        image: GwImage? = null, sessionId: String? = null,
        clientMsgId: String? = null,
    ): GwTask {
        val body = JSONObject().put("mode", mode).put("prompt", prompt)
        // Ack lokal v1.8.6: gateway dedupe POST ulang id yang sama.
        if (!clientMsgId.isNullOrBlank()) body.put("clientMsgId", clientMsgId)
        if (!sessionId.isNullOrBlank()) body.put("sessionId", sessionId)
        if (image != null) {
            body.put("image", JSONObject().put("mime", image.mime).put("data", image.base64))
        }
        if (!model.isNullOrBlank()) body.put("model", model)
        if (!models.isNullOrEmpty()) {
            val mo = JSONObject()
            for ((k, v) in models) if (v.isNotBlank()) mo.put(k, v)
            if (mo.length() > 0) body.put("models", mo)
        }
        return parseTask(request("POST", "/task", body))
    }

    fun task(id: String): GwTask = parseTask(request("GET", "/task/$id"))

    /** Checkpoint v1.8.5: continue (lanjut dari ringkasan checkpoint,
     *  agent verifikasi dulu) / retry (dari awal) / cancel (batalkan).
     *  Gateway menolak dobel 409 kalau masih ada yang jalan. */
    fun resumeTask(id: String, action: String): GwTask =
        parseTask(request("POST", "/task/$id/resume", JSONObject().put("action", action)))

    /** Sesi baru per lane/mode (v1.8.4); sesi lama tetap di daftar. */
    fun newSession(mode: String): GwSession {
        val o = request("POST", "/sessions", JSONObject().put("mode", mode))
            .optJSONObject("session") ?: throw GatewayException("Gateway tidak mengembalikan sesi baru.")
        return GwSession(o.optString("id"), o.optString("lane"), o.optString("title", "Sesi baru"),
            o.optString("status", "new"), o.optLong("updatedAt"), mode = o.optString("mode", mode))
    }

    /** Semua tugas dalam satu sesi (buat membuka sesi jadi chat). */
    fun sessionTasks(sessionId: String): List<GwTask> {
        val arr = request("GET", "/session/$sessionId").optJSONArray("tasks") ?: return emptyList()
        return (0 until arr.length()).map { parseTask(arr.getJSONObject(it)) }
    }

    /** Stop satu tugas (jalan/antre) di lane-nya. */
    fun cancelTask(id: String): GwTask {
        val o = request("POST", "/task/$id/cancel", JSONObject()).optJSONObject("task")
            ?: throw GatewayException("Gateway tidak mengembalikan tugas yang dibatalkan.")
        return parseTask(o)
    }

    /** Stop per lane: batalkan tugas jalan + antrean lane itu saja. */
    fun stopLane(lane: String): Int {
        val arr = request("POST", "/lane/$lane/stop", JSONObject()).optJSONArray("cancelled")
        return arr?.length() ?: 0
    }

    /** Memori tim bersama + presence + handoff dari gateway (v1.6.0). */
    fun team(): GwTeam {
        val root = request("GET", "/team")
        fun strs(key: String, field: String): List<String> {
            val arr = root.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull {
                val o = arr.optJSONObject(it) ?: return@mapNotNull null
                val v = o.optString(field)
                if (v.isBlank()) null else if (field == "text" && o.has("by")) "$v (${o.optString("by")})" else v
            }
        }
        val handoffs = mutableListOf<GwHandoff>()
        val ha = root.optJSONArray("handoffs")
        if (ha != null) for (i in 0 until ha.length()) {
            val o = ha.getJSONObject(i)
            handoffs.add(GwHandoff(
                o.optString("id"), o.optString("from"), o.optString("to"),
                o.optString("prompt"), o.optString("status"),
                o.optString("childTaskId"),
                verdict = o.optString("verdict").takeIf { it != "null" } ?: "",
                result = o.optString("result").takeIf { it != "null" } ?: "",
                updatedAt = o.optLong("updatedAt"),
            ))
        }
        val recent = mutableListOf<String>()
        val ra = root.optJSONArray("recentTasks")
        if (ra != null) for (i in 0 until ra.length()) {
            val o = ra.getJSONObject(i)
            recent.add("[${o.optString("lane")}/${o.optString("status")}] ${o.optString("prompt")}" +
                o.optString("result").takeIf { it.isNotBlank() && it != "null" }?.let { " -> $it" }.orEmpty())
        }
        return GwTeam(strs("decisions", "text"), strs("files", "path"), handoffs, recent)
    }

    /** Satu thread tim: semua lane + handoff, kronologis (v1.6.0). */
    fun thread(): List<GwThreadMsg> {
        val arr = request("GET", "/thread?limit=80").optJSONArray("messages") ?: return emptyList()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            GwThreadMsg(o.optString("id"), o.optString("taskId"), o.optString("lane"),
                o.optString("kind"), o.optString("status"), o.optString("text"), o.optLong("ts"))
        }
    }

    /** Handoff asli: Muse delegasikan ke jcode/opencode, gateway
     *  menyuntik memori bersama + memverifikasi hasil via Muse. */
    fun handoff(to: String, prompt: String, model: String? = null): GwHandoff {
        val body = JSONObject().put("from", "Muse").put("to", to).put("prompt", prompt).put("verify", true)
        if (!model.isNullOrBlank()) body.put("model", model)
        val o = request("POST", "/handoff", body).optJSONObject("handoff")
            ?: throw GatewayException("Gateway tidak mengembalikan handoff.")
        return GwHandoff(o.optString("id"), o.optString("from"), o.optString("to"),
            o.optString("prompt"), o.optString("status"), o.optString("childTaskId"),
            updatedAt = o.optLong("updatedAt"))
    }

    /** Usulan Update tim dari gateway (GET /proposals, v1.8.0). */
    fun proposals(): List<GwProposal> {
        val arr = request("GET", "/proposals").optJSONArray("proposals") ?: return emptyList()
        return (0 until arr.length()).map { parseProposal(arr.getJSONObject(it)) }
    }

    /** Minta tim audit + usulkan update terstruktur (bukan rilis). */
    fun requestProposal(currentVersion: String, models: Map<String, String>? = null): GwProposal {
        val body = JSONObject().put("currentVersion", currentVersion)
        if (!models.isNullOrEmpty()) {
            val mo = JSONObject()
            for ((k, v) in models) if (v.isNotBlank()) mo.put(k, v)
            if (mo.length() > 0) body.put("models", mo)
        }
        val o = request("POST", "/proposals/request", body).optJSONObject("proposal")
            ?: throw GatewayException("Gateway tidak mengembalikan usulan.")
        return parseProposal(o)
    }

    /** Owner approve: gateway menjalankan tugas nyata ke Muse ketua. */
    fun approveProposal(id: String, models: Map<String, String>? = null): GwProposal {
        val body = JSONObject()
        if (!models.isNullOrEmpty()) {
            val mo = JSONObject()
            for ((k, v) in models) if (v.isNotBlank()) mo.put(k, v)
            if (mo.length() > 0) body.put("models", mo)
        }
        val o = request("POST", "/proposals/$id/approve", body).optJSONObject("proposal")
            ?: throw GatewayException("Gateway tidak mengembalikan usulan.")
        return parseProposal(o)
    }

    fun rejectProposal(id: String): GwProposal {
        val o = request("POST", "/proposals/$id/reject", JSONObject()).optJSONObject("proposal")
            ?: throw GatewayException("Gateway tidak mengembalikan usulan.")
        return parseProposal(o)
    }

    private fun parseProposal(o: JSONObject): GwProposal {
        fun optStr(k: String): String? = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
        val steps = mutableListOf<GwProposalStep>()
        val arr = o.optJSONArray("progress")
        if (arr != null) for (i in 0 until arr.length()) {
            val st = arr.getJSONObject(i)
            steps.add(GwProposalStep(st.optString("who"), st.optString("text"), st.optLong("ts")))
        }
        return GwProposal(
            id = o.optString("id"), title = o.optString("title"),
            reason = o.optString("reason"), plan = o.optString("plan"),
            risk = o.optString("risk"), status = o.optString("status"),
            source = o.optString("source", "team"),
            auditTaskId = optStr("auditTaskId"), taskId = optStr("taskId"),
            result = optStr("result"), error = optStr("error"),
            progress = steps,
            createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt"),
        )
    }

    fun sessions(): List<GwSession> {
        val arr = request("GET", "/sessions").optJSONArray("sessions") ?: return emptyList()
        val out = mutableListOf<GwSession>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(GwSession(o.optString("id"), o.optString("lane"), o.optString("title"),
                o.optString("status"), o.optLong("updatedAt"),
                preview = o.optString("preview"),
                model = o.optString("model").takeIf { it.isNotBlank() && it != "null" },
                mode = o.optString("mode"),
                taskCount = o.optInt("taskCount", 0),
                lastTaskId = o.optString("lastTaskId").takeIf { it != "null" } ?: ""))
        }
        return out
    }

    /** Panel Update Tim (v1.9.0): info changelog + build terakhir. */
    fun devInfo(): GwDevInfo {
        val root = request("GET", "/dev/info")
        val arr = root.optJSONArray("changelog")
        val log = mutableListOf<Pair<String, String>>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            log.add(o.optString("version") to o.optString("notes"))
        }
        val last = root.optJSONObject("lastBuild")
        val summary = if (last == null) "Belum ada tugas pengembangan."
            else last.optString("kind") + " · " + last.optString("title") + " · " +
                last.optString("status") + " · persetujuan: " + last.optString("approval") +
                last.optString("summary").takeIf { it.isNotBlank() && it != "null" }?.let { "\n$it" }.orEmpty()
        return GwDevInfo(root.optString("version", ""), log, summary, root.optString("rule", ""))
    }

    fun devTasks(): List<GwDevTask> {
        val arr = request("GET", "/dev/tasks").optJSONArray("tasks") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::parseDev) }
    }

    fun createDevTask(kind: String, title: String, detail: String): GwDevTask {
        val body = JSONObject().put("kind", kind).put("title", title).put("detail", detail)
        val o = request("POST", "/dev/tasks", body).optJSONObject("task")
            ?: throw GatewayException("Gateway tidak mengembalikan tugas pengembangan.")
        return parseDev(o)
    }

    /** Gerbang owner: approve hanya menyiapkan draft rilis, bukan publish. */
    fun approveDevTask(id: String, decision: String, note: String = ""): GwDevTask {
        val body = JSONObject().put("decision", decision).put("note", note)
        val o = request("POST", "/dev/tasks/$id/approve", body).optJSONObject("task")
            ?: throw GatewayException("Gateway tidak mengembalikan tugas pengembangan.")
        return parseDev(o)
    }

    private fun parseDev(o: JSONObject): GwDevTask {
        fun str(k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
        val ap = o.optJSONObject("approval")
        return GwDevTask(
            id = o.optString("id"), kind = o.optString("kind"), title = o.optString("title"),
            detail = o.optString("detail"), status = o.optString("status"),
            phase = o.optString("phase", "kerja"), result = str("result"), error = str("error"),
            verdict = str("verdict"),
            approvalState = ap?.optString("state", "menunggu") ?: "menunggu",
            approvalNote = ap?.optString("note")?.takeIf { it.isNotBlank() && it != "null" },
            createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt"),
        )
    }

    /** Diff terstruktur asli dari gateway (v1.8.8). */
    fun diffs(): List<GwDiff> {
        val arr = request("GET", "/diffs").optJSONArray("diffs") ?: return emptyList()
        val out = mutableListOf<GwDiff>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val files = mutableListOf<GwDiffFile>()
            val fa = o.optJSONArray("files")
            if (fa != null) for (j in 0 until fa.length()) {
                val f = fa.optJSONObject(j) ?: continue
                files.add(GwDiffFile(f.optString("path"), f.optString("status", "modified"),
                    f.optInt("additions"), f.optInt("deletions"), f.optString("patch")))
            }
            fun str(k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
            out.add(GwDiff(o.optString("taskId"), o.optString("lane"), o.optString("prompt"),
                o.optInt("additions"), o.optInt("deletions"), str("decision"), str("note"),
                str("forwardedTaskId"), files, o.optLong("createdAt")))
        }
        return out
    }

    /** Approve/reject diff: keputusan tercatat + diteruskan gateway ke Muse ketua. */
    fun decideDiff(taskId: String, decision: String, note: String = "") {
        val body = JSONObject().put("decision", decision).put("note", note)
        request("POST", "/diffs/$taskId/decision", body)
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
            model = o.optString("model").takeIf { it.isNotBlank() && it != "null" },
            sessionId = o.optString("sessionId").takeIf { it != "null" } ?: "",
            checkpoint = o.optJSONObject("checkpoint")?.let { cp ->
                GwCheckpoint(
                    phase = cp.optString("phase"), updatedAt = cp.optLong("updatedAt"),
                    stepCount = cp.optInt("stepCount"), lastStep = cp.optString("lastStep"),
                    lastError = cp.optString("lastError").takeIf { it.isNotBlank() && it != "null" },
                    resumable = cp.optBoolean("resumable", false),
                )
            } ?: GwCheckpoint(),
            resumedFrom = o.optString("resumedFrom").takeIf { it.isNotBlank() && it != "null" },
            clientMsgId = o.optString("clientMsgId").takeIf { it != "null" } ?: "",
        )
    }
}
