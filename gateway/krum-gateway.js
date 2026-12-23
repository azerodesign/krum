// krum-gateway.js — gateway Krum di VPS bot (SUPERMUSEBOT).
// Satu pintu HTTPS (Caddy: https://supermuse.kisora.tech/krum/* ->
// 127.0.0.1:7643) buat app Krum di HP, token-gated, rate-limited.
//
// Lane:
// - Muse (ketua): item internal+krum ke muse-queue.jsonl -> pipa SSH ->
//   watcher Muse di VM -> muse-outbox.jsonl (bot TIDAK kirim ke WA).
// - jcode / opencode: agent-req.jsonl -> pipa SSH -> VM SSH ke VPS agent
//   (kunci SSH hanya di VM) -> agent-res.jsonl + agent-prog.jsonl.
// Gateway tidak pegang kunci SSH / API key agent apa pun.
//
// Env: KRUM_TOKEN (wajib, >=32 char), KRUM_PORT (7643),
// KRUM_BOT_DIR (~/muse2bot), KRUM_STATE (tasks.json), KRUM_TEAM_STATE
// (team.json: memori tim bersama + handoff + keputusan + file disentuh),
// KRUM_MOLI_BIN (~/tools/bin/moli), KRUM_DEV_STATE (devtasks.json:
// tugas pengembangan Krum dari panel Update Tim).
//
// Tool Moli (gateway v1.8.0, perintah owner "install buat krum"):
// Moli (lexmount/moli, browser headless Rust) terpasang di VPS gateway
// ini, BUKAN di APK. Tim/app memakainya lewat endpoint token-gated
// yang sama dengan auth gateway (tidak ada jalur tanpa auth):
//   GET  /moli                     -> info versi/mode
//   POST /moli {url, mode?, timeoutMs?}
//     mode: markdown (default) | screenshot | screenshot_full
//     -> {ok,url,mode,ms,content|image:{mime,bytes,data base64}}
// SSRF guard: http/https saja, port 80/443 saja, tanpa kredensial di
// URL, host localhost/.local/.internal + IP private/loopback/link-
// local/metadata ditolak, DNS hasil resolve ikut dicek, dan Moli
// sendiri dipanggil dengan --block-private-networks (lapis kedua).
// Rate limit 10/menit/IP, maks 2 proses Moli bersamaan, timeout
// readiness 5-30 dtk (default 18), output dipotong (markdown maks
// 20k char, PNG maks 4 MB). Login rapuh/SPA berat bukan jagonya.
//
// v1.6.0 pola OpenMausBot (Apache-2.0; pola, bukan salin kode): satu
// harness server memiliki semua lane, agent = kontak di satu thread,
// memori bersama persisten disuntik ke tiap tugas, handoff antar-agent
// tercatat + hasil diverifikasi ketua, presence siapa-kerja-apa.
//
// Attachment foto (v1.7.0): POST /task boleh membawa
// image:{mime,data(base64)} maks 6 MB ter-decode, hanya mode
// team/Muse. File divalidasi magic bytes (mime klien tidak
// dipercaya), disimpan nama acak aman di BOT_DIR/media-inbox/,
// lalu teks antrean Muse menyebut [GAMBAR: <path>] — pola yang
// sama dengan foto WA, jadi bridge-pipe/bridge-ssh meneruskan
// filenya ke media-inbox VM dan watcher Muse membacanya
// (muse.read). Lane jcode/opencode menolak foto jujur (agent di
// VPS lain tidak memegang file-nya; ketua bisa delegasikan
// deskripsi/temuan dari gambar).
//
// v1.8.4: sesi + antrean FIFO per lane terpisah, Stop per lane
// (POST /task/:id/cancel, POST /lane/:lane/stop), new session per
// lane (POST /sessions, GET /session/:id), delegasi WAJIB ketua
// Muse di konteks tim, checkpoint tugas persisten (tasks.json).
//
// Update Tim (v1.8.2): tim bisa mengembangkan Krum sendiri lewat
// tugas pengembangan terstruktur dari app:
//   POST /dev/tasks {kind: fitur|fix|update, title, detail}
//     -> tugas tim (mode team ke Muse ketua) + status jujur:
//        antre (pipa mati, belum dikirim) -> kerja -> verifikasi
//        (tugas verifikasi Muse terpisah, vonis LULUS/PERLU
//        PERBAIKAN) -> siap_rilis (menunggu persetujuan owner)
//        atau gagal (error/verdict apa adanya, tidak dikarang).
//   GET  /dev/tasks | /dev/tasks/:id | /dev/info (changelog +
//        status build/tugas pengembangan terakhir dari data nyata)
//   POST /dev/tasks/:id/approve {decision: approve|reject, note?}
//        HANYA dari siap_rilis. Approve = owner mengizinkan tim
//        menyiapkan branch/PR/release DRAFT (tugas lanjutan);
//        publikasi rilis/tag/merge/install final TETAP keputusan
//        owner manual (updater in-app), tidak ada endpoint publish.
//        Reject dicatat, tidak ada tugas yang jalan.
// Pairing (v1.3.0): owner TIDAK menempel token permanen di HP.
// `node krum-gateway.js pair-code [menit]` membuat kode 6 angka sekali
// pakai (hash sha256 di pair.json chmod 600, expiry default 10 menit,
// maks 5 percobaan salah lalu kode hangus). App menukar kode via
// POST /pair {code} -> {token}; token disimpan terenkripsi di HP.
// Kode baru membatalkan kode lama. Rate limit /pair 10/menit/IP.
'use strict'
const http = require('http')
const fs = require('fs')
const path = require('path')
const crypto = require('crypto')
const os = require('os')
const dns = require('dns').promises
const { execFile } = require('child_process')

const PORT = Number(process.env.KRUM_PORT) || 7643
const TOKEN = process.env.KRUM_TOKEN || ''
const BOT_DIR = process.env.KRUM_BOT_DIR || path.join(os.homedir(), 'muse2bot')
const STATE_FILE = process.env.KRUM_STATE || path.join(__dirname, 'tasks.json')
const TEAM_FILE = process.env.KRUM_TEAM_STATE || path.join(__dirname, 'team.json')
const PROPOSALS_FILE = process.env.KRUM_PROPOSALS_STATE || path.join(__dirname, 'proposals.json')
const DEV_FILE = process.env.KRUM_DEV_STATE || path.join(__dirname, 'devtasks.json')
const SESSIONS_FILE = process.env.KRUM_SESSIONS_STATE || path.join(__dirname, 'sessions.json')
if (process.argv[2] === 'pair-code') {
  const mins = Math.min(60, Math.max(1, Number(process.argv[3]) || 10))
  const code = String(crypto.randomInt(0, 1_000_000)).padStart(6, '0')
  const rec = { hash: crypto.createHash('sha256').update(code).digest('hex'), exp: Date.now() + mins * 60_000, attempts: 0 }
  fs.writeFileSync(path.join(__dirname, 'pair.json'), JSON.stringify(rec), { mode: 0o600 })
  console.log(code)
  console.error(`kode pairing Krum berlaku ${mins} menit, sekali pakai`)
  process.exit(0)
}
if (TOKEN.length < 32) { console.error('KRUM_TOKEN wajib >=32 char'); process.exit(1) }

const F = {
  queue: path.join(BOT_DIR, 'muse-queue.jsonl'),
  outbox: path.join(BOT_DIR, 'muse-outbox.jsonl'),
  agentReq: path.join(BOT_DIR, 'agent-req.jsonl'),
  agentRes: path.join(BOT_DIR, 'agent-res.jsonl'),
  agentProg: path.join(BOT_DIR, 'agent-prog.jsonl'),
  pipeAlive: path.join(BOT_DIR, '.bridge-pipe-alive'),
  pool: path.join(BOT_DIR, 'database', 'pool-summary.json'),
}
const LANES = ['Muse', 'jcode', 'opencode']
const VERSION = '1.8.9'
// Model picker (v1.5.0): daftar kurasi RawRouter, diverifikasi live
// 2026-12-22 dari `opencode models` di VPS agent (180 model; subset
// rawrouter di bawah) + config jcode (provider rawrouter, default
// gpt-6.2-sol, config hanya mendaftarkan default-nya). Model custom
// tetap boleh dikirim app selama lolos regex yang sama dengan
// agent-bridge VM. Muse TIDAK punya picker: modelnya mengikuti akun.
const RAWROUTER_IDS = [
  'gpt-6.2-sol', 'gpt-6.2-astra', 'gpt-6.1-sol', 'gpt-6.1-terra',
  'gpt-6-sol', 'gpt-6-luna', 'gpt-6-astra', 'gpt-5.6-sol',
  'gpt-5.6-terra', 'gpt-5.6-luna', 'deepseek-v4.1-flash',
  'deepseek-v4-pro', 'glm-5.2', 'glm-5.1', 'kimi-k2.7', 'kimi-k2.6',
  'minimax-m3', 'minimax-m2.7',
]
const MODELS = {
  Muse: { picker: false, note: 'Model Muse mengikuti akun Muse pemilik, tidak bisa diganti dari Krum.' },
  jcode: { picker: true, provider: 'rawrouter', default: 'gpt-6.2-sol', models: RAWROUTER_IDS },
  opencode: { picker: true, provider: 'rawrouter', default: 'rawrouter/gpt-6.2-sol', models: RAWROUTER_IDS.map((m) => 'rawrouter/' + m) },
}
const MODEL_RE = /^[A-Za-z0-9._\/:@#+-]{1,80}$/
const cleanModel = (v) => {
  const m = String(v || '').trim()
  return m && MODEL_RE.test(m) ? m : null
}
const TIMEOUT_MS = { Muse: 15 * 60_000, jcode: 300_000, opencode: 300_000 }

// --- Attachment foto (v1.7.0) ---
const MAX_IMAGE_BYTES = 6 * 1024 * 1024
// Tipe ditentukan magic bytes, bukan mime/nama dari klien.
function sniffImage(buf) {
  if (buf.length >= 3 && buf[0] === 0xff && buf[1] === 0xd8 && buf[2] === 0xff) return { mime: 'image/jpeg', ext: 'jpg' }
  if (buf.length >= 8 && buf.subarray(0, 8).equals(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]))) return { mime: 'image/png', ext: 'png' }
  if (buf.length >= 12 && buf.toString('ascii', 0, 4) === 'RIFF' && buf.toString('ascii', 8, 12) === 'WEBP') return { mime: 'image/webp', ext: 'webp' }
  if (buf.length >= 6 && ['GIF87a', 'GIF89a'].includes(buf.toString('ascii', 0, 6))) return { mime: 'image/gif', ext: 'gif' }
  return null
}
// {image} dari body -> {buf,mime,ext} atau {error}. Nama file klien
// diabaikan total (nama aman dibuat server saat menyimpan).
function decodeImage(image) {
  if (!image || typeof image !== 'object') return { error: 'image harus objek {mime,data base64}' }
  let data = String(image.data || '').trim()
  const m = data.match(/^data:([a-z0-9.+-]+\/[a-z0-9.+-]+);base64,(.*)$/i)
  if (m) data = m[2]
  data = data.replace(/\s+/g, '')
  if (!data || data.length % 4 !== 0 || !/^[A-Za-z0-9+/]+={0,2}$/.test(data)) return { error: 'data foto bukan base64 valid' }
  if (data.length > Math.ceil(MAX_IMAGE_BYTES / 3) * 4 + 4) return { error: 'foto terlalu besar (maks 6 MB)' }
  const buf = Buffer.from(data, 'base64')
  if (!buf.length || buf.length > MAX_IMAGE_BYTES) return { error: 'foto terlalu besar (maks 6 MB)' }
  const kind = sniffImage(buf)
  if (!kind) return { error: 'file bukan gambar JPEG/PNG/WebP/GIF yang valid' }
  const claimed = String(image.mime || '').toLowerCase()
  if (claimed && claimed !== kind.mime) return { error: 'mime foto tidak cocok dengan isi file (' + kind.mime + ')' }
  return { buf, mime: kind.mime, ext: kind.ext }
}
function saveImage(img) {
  const dir = path.join(BOT_DIR, 'media-inbox')
  fs.mkdirSync(dir, { recursive: true })
  const name = 'krum-' + Date.now().toString(36) + '-' + crypto.randomBytes(6).toString('hex') + '.' + img.ext
  const file = path.join(dir, name)
  fs.writeFileSync(file, img.buf, { mode: 0o600 })
  return { name, mime: img.mime, bytes: img.buf.length, path: file }
}

// --- Tool Moli (gateway v1.8.0): fetch/scrape/screenshot URL publik ---
// Pola SSRF guard sama dengan .ssweb SUPERMUSEBOT (aaa-ssweb.js),
// diperketat buat endpoint: port 80/443 saja + tanpa kredensial URL.
const MOLI_BIN = process.env.KRUM_MOLI_BIN || path.join(os.homedir(), 'tools/bin/moli')
const MOLI_MODES = ['markdown', 'screenshot', 'screenshot_full']
let moliVersion = null
execFile(MOLI_BIN, ['--version'], { timeout: 5000 }, (err, out) => {
  if (!err) moliVersion = String(out || '').trim() || null
})
let moliActive = 0
function isPrivateIp(ip) {
  if (!ip) return true
  const s = String(ip).toLowerCase().replace(/^\[|\]$/g, '')
  if (s === '::1' || s === '::' || s.startsWith('fe8') || s.startsWith('fe9')
    || s.startsWith('fea') || s.startsWith('feb') // fe80::/10 link-local
    || s.startsWith('fc') || s.startsWith('fd')) return true // fc00::/7 ULA
  // IPv4-mapped IPv6 (::ffff:a.b.c.d atau bentuk hex ::ffff:7f00:1)
  const mapped = s.match(/^::ffff:(.+)$/)
  if (mapped) {
    const tail = mapped[1]
    if (/^\d+\.\d+\.\d+\.\d+$/.test(tail)) return isPrivateIp(tail)
    const hex = tail.split(':')
    if (hex.length === 2) {
      const n = hex.map((h) => parseInt(h, 16))
      if (n.every((v) => Number.isFinite(v) && v >= 0 && v <= 0xffff)) {
        return isPrivateIp([n[0] >> 8, n[0] & 255, n[1] >> 8, n[1] & 255].join('.'))
      }
    }
    return true
  }
  const p = s.split('.').map(Number)
  if (p.length !== 4 || p.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return false
  const [a, b] = p
  return a === 10 || a === 127 || a === 0
    || (a === 172 && b >= 16 && b <= 31)
    || (a === 192 && b === 168)
    || (a === 169 && b === 254) // link-local + metadata cloud
    || (a === 100 && b >= 64 && b <= 127) // CGNAT
    || (a === 192 && b === 0) || (a === 198 && (b === 18 || b === 19))
    || a >= 240 // reserved + broadcast
}
async function validatePublicUrl(raw) {
  let u
  let s = String(raw || '').trim()
  if (s && !/^https?:\/\//i.test(s)) s = 'https://' + s
  try { u = new URL(s) } catch { return { error: 'URL tidak valid' } }
  if (!/^https?:$/.test(u.protocol)) return { error: 'cuma URL http/https yang boleh' }
  if (u.username || u.password) return { error: 'URL berkredensial ditolak' }
  if (u.port && u.port !== '80' && u.port !== '443') return { error: 'cuma port 80/443 yang boleh' }
  const host = u.hostname.toLowerCase()
  if (!host || host === 'localhost' || host.endsWith('.local') || host.endsWith('.internal') || !host.includes('.')) {
    // Host IPv6 publik tidak mengandung titik; loloskan ke cek IP di bawah.
    if (!host.includes(':')) return { error: 'host internal/localhost ditolak' }
  }
  if (/^\d+\.\d+\.\d+\.\d+$/.test(host) || host.includes(':')) {
    if (isPrivateIp(host)) return { error: 'IP private/loopback/metadata ditolak' }
    return { url: u.toString() }
  }
  try {
    const addrs = await dns.lookup(host, { all: true })
    if (!addrs.length || addrs.some((a) => isPrivateIp(a.address))) {
      return { error: 'host mengarah ke jaringan internal, ditolak' }
    }
  } catch { return { error: 'host tidak ketemu (DNS gagal)' } }
  return { url: u.toString() }
}
// -> {status, body} siap send(). Tidak pernah melempar.
async function runMoli(rawUrl, mode, timeoutMs) {
  const v = await validatePublicUrl(rawUrl)
  if (v.error) return { status: 400, body: { error: v.error } }
  if (!fs.existsSync(MOLI_BIN)) return { status: 503, body: { error: 'Moli belum terpasang di VPS gateway (' + MOLI_BIN + ')' } }
  if (moliActive >= 2) return { status: 429, body: { error: 'lagi ada 2 proses Moli jalan, coba sebentar lagi' } }
  const t = Math.min(30_000, Math.max(5_000, Number(timeoutMs) || 18_000))
  const started = Date.now()
  moliActive++
  try {
    const buf = await new Promise((resolve, reject) => {
      execFile(MOLI_BIN, [
        'fetch', '-d', mode, '--lazy', '--viewport', '1280x800',
        '--block-private-networks', '-t', String(t), v.url,
      ], { timeout: t + 10_000, maxBuffer: 8 * 1024 * 1024, encoding: 'buffer' }, (err, stdout, stderr) => {
        if (err) {
          const detail = String(stderr || '').replace(/\s+/g, ' ').trim().slice(0, 300)
          return reject(new Error(detail || (err.killed ? 'Moli timeout' : 'Moli gagal: ' + err.message)))
        }
        resolve(Buffer.isBuffer(stdout) ? stdout : Buffer.from(stdout || ''))
      })
    })
    const ms = Date.now() - started
    if (mode === 'markdown') {
      const text = buf.toString('utf8')
      return { status: 200, body: { ok: true, url: v.url, mode, ms, truncated: text.length > 20_000, content: text.slice(0, 20_000) } }
    }
    const isPng = buf.length > 1000 && buf[0] === 0x89 && buf[1] === 0x50 && buf[2] === 0x4e && buf[3] === 0x47
    if (!isPng) return { status: 502, body: { error: 'Moli tidak menghasilkan PNG valid (' + buf.length + ' byte)' } }
    if (buf.length > 4 * 1024 * 1024) return { status: 502, body: { error: 'screenshot terlalu besar (' + buf.length + ' byte, maks 4 MB) — coba mode screenshot (bukan full)' } }
    return { status: 200, body: { ok: true, url: v.url, mode, ms, image: { mime: 'image/png', bytes: buf.length, data: buf.toString('base64') } } }
  } catch (e) {
    return { status: 502, body: { error: String(e.message || e).slice(0, 400) } }
  } finally {
    moliActive--
  }
}

let tasks = []
try { tasks = JSON.parse(fs.readFileSync(STATE_FILE, 'utf8')) } catch {}
// Tugas kepotong restart gateway (checkpoint v1.8.4): yang masih
// segar (<45 menit) dilanjutkan di resumeTasks() bawah — pantau
// di-arm ulang TANPA kirim ulang ke agent. Yang basi ditandai gagal
// jujur, jangan pura-pura jalan.
for (const t of tasks) if ((t.status === 'running' || t.status === 'queued') &&
    Date.now() - (t.updatedAt || t.createdAt || 0) > 45 * 60_000) {
  t.status = 'failed'; t.error = 'gateway restart dan tugas sudah basi (>45 menit) — kirim ulang'; t.updatedAt = Date.now()
}
function save() {
  tasks = tasks.slice(-100)
  const tmp = STATE_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(tasks.map(({ _timer, ...t }) => t)), { mode: 0o600 })
  fs.renameSync(tmp, STATE_FILE)
  syncTeam()
}

// --- Sesi per lane + antrean per lane + Stop (v1.8.4) ---
// Keluhan owner: chat jcode ikut antre saat Muse kerja (saklar global
// di app) dan tidak ada Stop/new-session per lane. Sekarang gateway
// yang menegakkan: tiap lane (Muse incl. mode team, jcode, opencode)
// punya antrean FIFO SENDIRI — tugas lane lain jalan paralel, tugas
// lane yang sama antre jujur status 'queued'. Sesi = percakapan per
// lane/mode persisten (sessions.json); sesi lama tetap di GET /sessions.
// Stop: POST /task/:id/cancel atau POST /lane/:lane/stop membatalkan
// tugas jalan/antre lane itu, lane langsung bebas buat antrean berikut.
// Jujur soal batas: item antrean Muse ditandai cancelled di
// muse-queue.jsonl (hasil watcher ditolak/dibuang); proses agent
// jcode/opencode di VPS agent tidak punya kanal kill dari gateway,
// jadi hasil yang tetap selesai di belakang DIABAIKAN, bukan diklaim mati.
let convSessions = []
try { const cs = JSON.parse(fs.readFileSync(SESSIONS_FILE, 'utf8')); if (Array.isArray(cs)) convSessions = cs } catch {}
function saveSessions() {
  convSessions = convSessions.slice(-200)
  const tmp = SESSIONS_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(convSessions), { mode: 0o600 })
  fs.renameSync(tmp, SESSIONS_FILE)
}
const newSessionId = () => 'ses' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex')
function ensureSession(sessionId, lane, mode, title) {
  let rec = sessionId ? convSessions.find((x) => x.id === sessionId) : null
  if (!rec) {
    rec = { id: sessionId || newSessionId(), lane, mode: mode || lane, title: snip(title, 80) || 'Sesi baru', createdAt: Date.now(), updatedAt: Date.now() }
    convSessions.push(rec)
  }
  rec.updatedAt = Date.now()
  if (title && (!rec.title || rec.title === 'Sesi baru')) rec.title = snip(title, 80)
  saveSessions()
  return rec
}
// Tugas internal verifikasi boleh menyalip antrean lane-nya (koordinasi
// ketua; kalau ikut antre di belakang tugas tim yang menunggu hasil
// delegasi, bisa saling tunggu). Tugas owner/anggota selalu antre FIFO.
const bypassQueue = (task) => task.mode === 'verify'
const laneBusy = (lane, exceptId) => tasks.some((t) => t.lane === lane && t.status === 'running' && t.id !== exceptId)
function dispatchTask(task) {
  task.status = 'running'; task.updatedAt = Date.now(); save()
  try { task.lane === 'Muse' ? runClaude(task) : runAgent(task) }
  catch (e) { finishTask(task, 'failed', null, String(e.message || e)) }
}
function pumpLane(lane) {
  if (laneBusy(lane)) return
  const next = tasks.find((t) => t.lane === lane && t.status === 'queued')
  if (next) {
    step(next, next.lane, 'Giliran lane ' + lane + ' tiba (antrean per lane), mulai kerja…')
    dispatchTask(next)
  }
}

// --- Diff terstruktur (v1.8.8): hasil tugas yang mengubah file wajib
// menyertakan blok ```diff (unified diff asli dari git diff agent).
// Gateway mem-parse jadi {files:[{path,status,additions,deletions,patch}]}
// persisten di task.diff; tab Diff app menampilkan + approve/reject.
// Tanpa blok diff = tidak ada diff (jujur, tidak dikarang dari teks).
const MAX_DIFF_CHARS = 120000
function parseDiff(text) {
  const src = String(text || '')
  const blocks = []
  for (const m of src.matchAll(/```diff\n([\s\S]*?)```/g)) blocks.push(m[1])
  if (!blocks.length && /^diff --git /m.test(src)) blocks.push(src.slice(src.search(/^diff --git /m)))
  if (!blocks.length) return null
  const raw = blocks.join('\n').slice(0, MAX_DIFF_CHARS)
  const files = []
  let cur = null
  for (const line of raw.split('\n')) {
    const g = line.match(/^diff --git a\/(.+?) b\/(.+)$/)
    const plus = line.match(/^\+\+\+ (?:b\/)?(.+)$/)
    if (g || (plus && (!cur || cur.patch.includes('\n@@')))) {
      const path = (g ? g[2] : plus[1]).trim().replace(/^"|"$/g, '')
      if (path === '/dev/null' || path.includes('..')) { cur = null; continue }
      cur = { path: path.slice(0, 300), status: 'modified', additions: 0, deletions: 0, patch: '' }
      files.push(cur)
    }
    if (!cur) continue
    if (line.startsWith('new file')) cur.status = 'added'
    if (line.startsWith('deleted file')) cur.status = 'deleted'
    if (line.startsWith('+') && !line.startsWith('+++')) cur.additions++
    if (line.startsWith('-') && !line.startsWith('---')) cur.deletions++
    if (cur.patch.length < 30000) cur.patch += line + '\n'
    if (files.length >= 50) break
  }
  const real = files.filter((f) => f.patch.includes('@@') || f.additions || f.deletions)
  if (!real.length) return null
  return {
    files: real,
    additions: real.reduce((a, f) => a + f.additions, 0),
    deletions: real.reduce((a, f) => a + f.deletions, 0),
    decision: null, decidedAt: null, note: null, forwardedTaskId: null,
    createdAt: Date.now(), truncated: raw.length >= MAX_DIFF_CHARS,
  }
}
function attachDiff(task) {
  if (task.status === 'done' && task.result && !task.diff) {
    const d = parseDiff(task.result)
    if (d) task.diff = d
  }
}

function finishTask(task, status, result, error) {
  if (task.status === 'cancelled' || task.status === 'done' || task.status === 'failed') return
  if (task._timer) { clearInterval(task._timer); task._timer = null }
  task.status = status
  if (result != null) task.result = result
  if (error != null) task.error = error
  attachDiff(task)
  task.updatedAt = Date.now(); save()
  pumpLane(task.lane)
}
function cancelTask(task, by) {
  if (!task || (task.status !== 'running' && task.status !== 'queued')) return false
  if (task._timer) { clearInterval(task._timer); task._timer = null }
  const wasQueued = task.status === 'queued'
  task.status = 'cancelled'
  task.error = 'dibatalkan owner (Stop ' + task.lane + ')'
  task.updatedAt = Date.now()
  if (task.lane === 'Muse' && !wasQueued) {
    // Tandai item antrean Muse cancelled supaya hasil watcher
    // ditolak/dibuang di sisi bot (pola cancelItem muse-queue).
    try {
      const rows = readJsonl(F.queue)
      let changed = false
      for (const r of rows) if (r.id === task.id && ['pending', 'processing'].includes(r.status)) {
        r.status = 'cancelled'; r.cancelled_at = Date.now(); delete r.claimed_at; changed = true
      }
      if (changed) {
        const write = () => fs.writeFileSync(F.queue, rows.map((r) => JSON.stringify(r)).join('\n') + '\n')
        if (withLock) withLock(F.queue + '.lock', write); else write()
      }
    } catch {}
  }
  step(task, 'Krum', wasQueued
    ? 'Dibatalkan owner dari antrean lane ' + task.lane + ' (belum sempat jalan).'
    : 'Stop ditekan owner: tugas lane ' + task.lane + ' dibatalkan, lane bebas sekarang. ' +
      'Kalau agent di belakang tetap menyelesaikan prosesnya, hasilnya diabaikan gateway.')
  save(); pumpLane(task.lane)
  return true
}

// --- Memori tim bersama (v1.6.0): persisten team.json (600), atomik ---
// Isi: decisions (keputusan), files (file disentuh), handoffs
// (delegasi antar-agent + status verifikasi), events (jejak tugas).
// Tugas/hasil/status agent sendiri tetap di tasks.json; team.json
// adalah lapisan kesadaran bersama yang disuntik ke SEMUA lane.
let team = { decisions: [], files: [], handoffs: [], events: [] }
try {
  const t = JSON.parse(fs.readFileSync(TEAM_FILE, 'utf8'))
  for (const k of Object.keys(team)) if (Array.isArray(t[k])) team[k] = t[k]
} catch {}
function saveTeam() {
  team.decisions = team.decisions.slice(-50)
  team.files = team.files.slice(-80)
  team.handoffs = team.handoffs.slice(-50)
  team.events = team.events.slice(-200)
  const tmp = TEAM_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(team), { mode: 0o600 })
  fs.renameSync(tmp, TEAM_FILE)
}
const snip = (v, n) => String(v || '').replace(/\s+/g, ' ').trim().slice(0, n)
function extractFiles(text) {
  const out = new Set()
  const re = /(?:[\w.@-]+\/)+[\w.@-]+\.(?:kt|kts|js|ts|tsx|json|md|yml|yaml|xml|gradle|properties|sh|py|html|css|toml)\b|[\w-]+\.(?:kt|kts|js|ts|tsx|json|md|yml|yaml|xml|sh|py)\b/g
  for (const m of String(text || '').matchAll(re)) { out.add(m[0]); if (out.size >= 12) break }
  return [...out]
}
function noteFiles(files, lane, taskId) {
  for (const f of files) {
    const hit = team.files.find((x) => x.path === f)
    if (hit) { hit.lane = lane; hit.taskId = taskId; hit.ts = Date.now() }
    else team.files.push({ path: f, lane, taskId, ts: Date.now() })
  }
}
function noteDecision(text, by, taskId) {
  const d = snip(text, 300)
  if (!d || team.decisions.some((x) => x.text === d)) return
  team.decisions.push({ text: d, by: by || 'Muse', taskId: taskId || null, ts: Date.now() })
}
// Sinkronkan team.json dari tasks: file disentuh, keputusan eksplisit
// ("Keputusan: ..." di hasil), event terminal sekali per tugas, dan
// status handoff mengikuti tugas anak + tugas verifikasinya.
function syncTeam() {
  let dirty = false
  for (const t of tasks) {
    if ((t.status === 'done' || t.status === 'failed' || t.status === 'cancelled') && !t.teamRecorded) {
      t.teamRecorded = true; dirty = true
      noteFiles(extractFiles(t.prompt + '\n' + (t.result || '')), t.lane, t.id)
      for (const line of String(t.result || '').split('\n')) {
        const m = line.match(/^\s*(?:[-*]\s*)?Keputusan\s*:\s*(.+)$/i)
        if (m) noteDecision(m[1], t.lane, t.id)
      }
      team.events.push({
        kind: 'task_' + t.status, lane: t.lane, mode: t.mode, taskId: t.id,
        text: snip(t.prompt, 120), result: snip(t.result || t.error, 200), ts: t.updatedAt || Date.now(),
      })
    }
  }
  for (const h of team.handoffs) {
    const child = tasks.find((t) => t.id === h.childTaskId)
    if (child && h.status === 'running' && child.status !== 'running' && child.status !== 'queued' && child.status !== 'cancelled') {
      h.result = snip(child.result || child.error, 500); h.updatedAt = Date.now(); dirty = true
      if (child.status === 'failed') h.status = 'failed'
      else if (h.verify && !h.verifyTaskId) {
        h.status = 'verifying'
        const vt = createTask('Muse',
          'VERIFIKASI HANDOFF KRUM: kamu ketua, ' + h.to + ' baru menyelesaikan subtugas ' +
          'delegasi darimu. Periksa hasil ini terhadap subtugasnya, nyatakan LULUS atau ' +
          'PERLU PERBAIKAN + alasannya ringkas. Jangan delegasikan ulang.\nSubtugas: ' +
          h.prompt + '\nHasil ' + h.to + ': ' + String(child.result || '').slice(0, 3000),
          'verify', null, null, { handoffId: h.id })
        h.verifyTaskId = vt.id
      } else h.status = 'done'
    }
    if (child && h.status === 'running' && child.status === 'cancelled') {
      h.status = 'cancelled'; h.result = 'dibatalkan owner (Stop)'; h.updatedAt = Date.now(); dirty = true
    }
    if (h.status === 'verifying' && h.verifyTaskId) {
      const vt = tasks.find((t) => t.id === h.verifyTaskId)
      if (vt && vt.status !== 'running' && vt.status !== 'queued') {
        h.status = vt.status === 'done' ? 'verified' : 'verify_failed'
        h.verdict = snip(vt.result || vt.error, 500); h.updatedAt = Date.now(); dirty = true
      }
    }
  }
  if (dirty) saveTeam()
}
for (const t of tasks) attachDiff(t)
save(); saveTeam()

// Cache baca jsonl per mtime+size (v1.8.3): poll hasil tiap 600ms
// tanpa parse ulang file utuh kalau belum berubah.
const jsonlCache = new Map()
const readJsonl = (f) => {
  try {
    const st = fs.statSync(f)
    const hit = jsonlCache.get(f)
    if (hit && hit.mtimeMs === st.mtimeMs && hit.size === st.size) return hit.rows
    const rows = fs.readFileSync(f, 'utf8').split('\n').filter(Boolean)
      .map((l) => { try { return JSON.parse(l) } catch { return null } }).filter(Boolean)
    jsonlCache.set(f, { mtimeMs: st.mtimeMs, size: st.size, rows })
    return rows
  } catch { return [] }
}
// Append di bawah lock file yang sama dengan bot (file-lock.js bot),
// fallback append biasa kalau modulnya tidak ketemu.
let withLock = null
try { withLock = require(path.join(BOT_DIR, 'file-lock')).withLock } catch {}
function appendJsonl(file, row) {
  const line = JSON.stringify(row) + '\n'
  if (withLock) withLock(file + '.lock', () => fs.appendFileSync(file, line))
  else fs.appendFileSync(file, line)
}

function pipeAlive() {
  try { return Date.now() - Number(fs.readFileSync(F.pipeAlive, 'utf8')) < 20_000 } catch { return false }
}
function laneStatus() {
  const alive = pipeAlive()
  let pool = {}
  try { pool = JSON.parse(fs.readFileSync(F.pool, 'utf8')) } catch {}
  const agentLanes = pool.agentLanes || {}
  // v1.8.6: tugas jalan = yang running (bukan antrean terbaru);
  // antrean gateway diekspos apa adanya biar app tidak menebak.
  const busyTask = (lane) => tasks.find((t) => t.lane === lane && t.status === 'running')
    || tasks.find((t) => t.lane === lane && t.status === 'queued')
  const queuedTasks = (lane) => tasks.filter((t) => t.lane === lane && t.status === 'queued')
  const lastTask = (lane) => tasks.filter((t) => t.lane === lane).at(-1)
  const mk = (lane, detail) => {
    const cur = busyTask(lane); const last = lastTask(lane)
    return {
      state: !alive ? 'offline' : cur ? 'working' : 'ready',
      detail: !alive ? 'pipa VM putus (bridge-ssh mati?)'
        : cur ? 'kerja: ' + snip(cur.prompt, 90) : detail,
      // Presence (v1.6.0): siapa lagi kerja apa, sejak kapan, hasil terakhir.
      currentTask: cur ? { id: cur.id, prompt: snip(cur.prompt, 160), mode: cur.mode, model: cur.model || null, since: cur.createdAt, sessionId: cur.sessionId || null, status: cur.status } : null,
      queued: queuedTasks(lane).length,
      queuedTasks: queuedTasks(lane).slice(0, 10).map((t, i) => ({
        id: t.id, prompt: snip(t.prompt, 120), mode: t.mode,
        position: i + 1, createdAt: t.createdAt, sessionId: t.sessionId || null,
      })),
      lastResult: last && last !== cur ? { id: last.id, status: last.status, prompt: snip(last.prompt, 100), result: snip(last.result || last.error, 160), ts: last.updatedAt } : null,
    }
  }
  return {
    Muse: mk('Muse', 'watcher Muse via antrean SUPERMUSEBOT'),
    jcode: mk('jcode', agentLanes.jcode?.busy ? 'lagi kerja (bridge)' : 'jcode di VPS agent via bridge VM'),
    opencode: mk('opencode', agentLanes.opencode?.busy ? 'lagi kerja (bridge)' : 'opencode di VPS agent via bridge VM'),
    pipeAlive: alive,
  }
}

// Checkpoint terstruktur (v1.8.5, melengkapi checkpoint v1.8.4):
// tiap fase/langkah memperbarui checkpoint {phase, updatedAt,
// stepCount, lastStep, lastError} persisten di tasks.json. App
// menampilkan kartu progres + error terakhir + ringkasan sebelum
// owner memilih Lanjutkan dari checkpoint / Ulangi / Batalkan
// (POST /task/:id/resume). Continue = tugas baru berisi ringkasan
// checkpoint, agent wajib verifikasi keadaan nyata dulu; tanpa
// auto-merge/rilis publik. Resume yang masih jalan / lanjutannya
// masih jalan = 409 anti dobel.
function checkpointPhase(status) {
  return { queued: 'antre', running: 'kerja', done: 'selesai', failed: 'gagal',
    interrupted: 'terputus', cancelled: 'dibatalkan' }[status] || status || 'kerja'
}
function touchCheckpoint(task) {
  task.checkpoint = {
    phase: checkpointPhase(task.status), updatedAt: Date.now(),
    stepCount: (task.steps || []).length,
    lastStep: snip(task.steps?.at(-1)?.text, 300),
    lastError: task.error ? snip(task.error, 300) : null,
  }
  return task.checkpoint
}
function checkpointOf(t) {
  const cp = t.checkpoint || {}
  return {
    phase: cp.phase || checkpointPhase(t.status),
    updatedAt: cp.updatedAt || t.updatedAt || t.createdAt || 0,
    stepCount: cp.stepCount ?? (t.steps || []).length,
    lastStep: cp.lastStep || snip(t.steps?.at(-1)?.text, 300),
    lastError: cp.lastError || (t.error ? snip(t.error, 300) : null),
    resumable: ['failed', 'interrupted', 'cancelled'].includes(t.status),
  }
}
function step(task, who, text) {
  task.steps.push({ who, text: String(text).slice(0, 4000), ts: Date.now() })
  task.updatedAt = Date.now(); touchCheckpoint(task); save()
}

// Konteks Krum (v1.6.0): SETIAP lane menerima preamble ini di jalur
// gateway yang sebenarnya (bukan dokumen) — Muse lewat muse-queue,
// jcode/opencode lewat agent-req. Sebelumnya cuma Muse yang tahu;
// jcode menjawab "Krum yang mana?" (screenshot owner 2026-12-22).
// Delegasi ketua ke anggota: queue-tool agent-ask --krum menyuntik
// teks yang sama di sisi VM. Jaga teks ini sinkron dengan queue-tool.
// Aturan delegasi WAJIB ketua (v1.8.4, keluhan owner "ketua maruk"):
// mode team/dev/usulan, Muse tidak boleh mengerjakan semua sendiri.
const KRUM_DELEGATION_RULE =
  'ATURAN DELEGASI WAJIB: Muse adalah KETUA, bukan pekerja tunggal. Untuk tugas ' +
  'non-trivial (implementasi, riset, pengecekan, audit, build) Muse WAJIB memecah ' +
  'tugas dan mendelegasikan bagian implementasi/pengecekan ke jcode dan/atau opencode ' +
  "(queue-tool agent-ask <lane> --krum '<subtugas>'), lalu Muse mengoordinasi, " +
  'memverifikasi hasil anggota, dan menyusun laporan akhir menyebut siapa mengerjakan ' +
  'apa. Muse hanya boleh mengerjakan sendiri: sapaan/pertanyaan ringan, keputusan/' +
  'koordinasi, verifikasi, dan bagian yang memang tidak bisa didelegasikan (sebut ' +
  'alasannya di laporan). Kalau lane anggota gagal/timeout, Muse boleh mengambil alih ' +
  'dan wajib bilang jujur di laporan. Anggota: subtugas dari ketua wajib dikerjakan ' +
  'dan dilaporkan hasilnya ke ketua buat diverifikasi.'
const KRUM_UPDATE_RULE =
  'Update Krum: kamu BOLEH mengusulkan/menyiapkan update (audit, rencana, ' +
  'branch/PR/release DRAFT), tapi DILARANG push rilis publik/tag/merge ke main ' +
  'tanpa persetujuan eksplisit owner Wildan di app Krum. Rilis final + install ' +
  'selalu keputusan owner (updater in-app).'
function krumContext(lane, mode, models) {
  const role = lane === 'Muse'
    ? (mode === 'team'
      ? 'Kamu Muse, KETUA TIM: pecah tugas, delegasikan implementasi ke jcode/opencode ' +
        "lewat `node queue-tool.js agent-ask <jcode|opencode> --krum " +
        (models?.jcode || models?.opencode
          ? '--model <model pilihan owner: jcode=' + (models.jcode || 'default') + ', opencode=' + (models.opencode || 'default') + '> '
          : '') +
        "'<subtugas>'` (flag --krum WAJIB supaya anggota tahu konteks Krum; " +
        'pakai --model sesuai lane kalau owner memilih, jangan ganti). ' +
        KRUM_DELEGATION_RULE + ' Verifikasi hasil mereka, lalu satu laporan rapi.'
      : 'Kamu Muse, ketua tim Krum, kali ini owner bicara langsung ke kamu. Tugas ringan jawab langsung; tugas besar/non-trivial tetap pecah + delegasikan ke jcode/opencode lalu verifikasi. ' + KRUM_DELEGATION_RULE)
    : `Kamu ${lane}, ANGGOTA tim Krum (lane implementasi). Ketua tim adalah Muse; ` +
      'owner bisa juga memerintahmu langsung dari app seperti sekarang. ' + KRUM_DELEGATION_RULE
  return '[KONTEKS KRUM — baca dulu, ini identitasmu di tugas ini]\n' +
    'Krum = app Android owner Wildan buat mengendalikan tim coding agent dari HP. ' +
    'Perintah ini dari Wildan lewat app Krum (BUKAN WhatsApp); jawabanmu tampil di app. ' +
    'Tim: Muse ketua (mecah tugas, delegasi, verifikasi, laporan), jcode + opencode ' +
    'anggota (implementasi/pengecekan), maskot Kumi. Mention @ di perintah owner ' +
    '(v1.8.8): @Muse/@jcode/@opencode = tugas diarahkan app ke lane itu, @tim/@semua = ' +
    'tim penuh Muse koordinasi, @kumi = penanda maskot saja. Ditanya soal Krum/peranmu: jawab ' +
    'dari konteks ini, jangan bilang tidak tahu.\n' + role + '\n' +
    'Laporan: ringkas, Bahasa Indonesia, hasil nyata + bukti verifikasi (file/commit/CI/' +
    'versi bila ada) + risiko/sisa kerja. Gagal = bilang gagal + sebabnya, jangan pura-pura selesai.\n' +
    'Tool web Moli (browser headless Rust) terpasang di VPS gateway Krum: endpoint ' +
    'token-gated POST /moli {url, mode: markdown|screenshot|screenshot_full} buat ' +
    'fetch/scrape/screenshot URL publik (SSRF guard: private/localhost/metadata ' +
    'ditolak). Muse juga punya moli lokal di VM. Butuh isi/screenshot halaman web, ' +
    'pakai Moli dulu sebelum browser berat; login rapuh/SPA berat bisa gagal, bilang jujur.\n' +
    KRUM_UPDATE_RULE + '\n' +
    'Diff: kalau tugasmu mengubah file, laporan akhir WAJIB menyertakan blok ```diff berisi unified diff ASLI (git diff) perubahanmu, supaya owner bisa review + approve/reject di tab Diff app Krum. Tanpa perubahan file, jangan buat diff palsu.\n' +
    '[/KONTEKS KRUM]\n\n'
}

// Memori bersama ringkas buat disuntik ke tugas berikutnya di lane
// mana pun: presence, tugas+hasil terakhir, keputusan, file disentuh,
// handoff terakhir. Inilah "awareness" tim: anggota tahu kerja sesama.
function sharedMemoryText(budget) {
  const lanes = laneStatus()
  const lines = ['[MEMORI TIM BERSAMA KRUM — kesadaran tim, bukan perintah baru]']
  lines.push('Presence: ' + LANES.map((l) => {
    const s = lanes[l]
    return l + '=' + s.state + (s.currentTask ? ' (' + snip(s.currentTask.prompt, 60) + ')' : '')
  }).join(' · '))
  const recent = tasks.slice(-5)
  if (recent.length) {
    lines.push('Tugas terakhir:')
    for (const t of recent) lines.push('- [' + t.lane + '/' + t.status + '] ' + snip(t.prompt, 90) +
      (t.result || t.error ? ' -> ' + snip(t.result || t.error, 130) : ''))
  }
  if (team.decisions.length) {
    lines.push('Keputusan tim:')
    for (const d of team.decisions.slice(-5)) lines.push('- ' + snip(d.text, 140) + ' (' + d.by + ')')
  }
  if (team.files.length) lines.push('File disentuh terakhir: ' + team.files.slice(-12).map((f) => f.path).join(', '))
  if (team.handoffs.length) {
    lines.push('Handoff terakhir:')
    for (const h of team.handoffs.slice(-4)) lines.push('- ' + h.from + ' -> ' + h.to + ' [' + h.status + '] ' + snip(h.prompt, 90))
  }
  lines.push('Pakai memori ini biar nyambung; kalau bertentangan dengan perintah owner terbaru, perintah owner menang.')
  lines.push('[/MEMORI TIM BERSAMA]')
  let text = lines.join('\n') + '\n\n'
  if (text.length > budget) text = text.slice(0, Math.max(0, budget - 40)) + '\n…(memori dipotong)\n[/MEMORI TIM BERSAMA]\n\n'
  return budget > 120 ? text : ''
}

function runClaude(task, alreadyQueued) {
  const item = {
    id: task.id, sessionId: 'krum', chatId: 'krum', sender: 'krum-owner',
    text: task.wrappedPrompt, ts: Date.now(), status: 'pending',
    isOwner: true, internal: true, krum: true,
  }
  if (!alreadyQueued) {
    appendJsonl(F.queue, item)
    step(task, 'Muse', 'Perintah masuk antrean Muse (ketua tim, prioritas owner Krum), nunggu watcher…')
  }
  const seenProg = new Set()
  const waitMs = (task.mode === 'dev' || task.mode === 'dev-release') ? 45 * 60_000 : TIMEOUT_MS.Muse
  const deadline = Date.now() + waitMs
  const timer = setInterval(() => {
    if (task.status === 'cancelled') { clearInterval(timer); return }
    for (const r of readJsonl(F.outbox)) {
      if (r.id === task.id && (r.answer || r.text)) {
        clearInterval(timer)
        const result = String(r.answer || r.text).slice(0, 20000)
        step(task, 'Muse', result); finishTask(task, 'done', result, null); return
      }
      if (String(r.id).startsWith(task.id + '-prog') && !seenProg.has(r.id) && (r.answer || r.text)) {
        seenProg.add(r.id); step(task, 'Muse', String(r.answer || r.text))
      }
    }
    if (Date.now() > deadline) {
      clearInterval(timer)
      const err = 'Muse tidak menjawab dalam ' + Math.round(waitMs / 60000) + ' menit (watcher sibuk/mati?)'
      step(task, 'Muse', err); finishTask(task, 'failed', null, err)
    }
  }, 600)
  task._timer = timer
}

function runAgent(task, alreadyQueued) {
  const reqId = task.id
  if (!alreadyQueued) appendJsonl(F.agentReq, {
    id: reqId, ts: Date.now(),
    payload: { lane: task.lane, task: task.wrappedPrompt, purpose: 'command', krum: true, timeoutSec: 240, ...(task.model ? { model: task.model } : {}) },
  })
  if (!alreadyQueued) step(task, task.lane, `Perintah diteruskan ke ${task.lane} di VPS agent${task.model ? ' (model ' + task.model + ')' : ' (model default server)'}…`)
  let lastPreview = ''
  const deadline = Date.now() + TIMEOUT_MS[task.lane]
  const timer = setInterval(() => {
    if (task.status === 'cancelled') { clearInterval(timer); return }
    const prog = readJsonl(F.agentProg).filter((r) => r.id === reqId).pop()
    if (prog?.preview && prog.preview !== lastPreview) {
      lastPreview = prog.preview
      step(task, task.lane, '… ' + prog.preview.replace(/__AGENT_EXIT__\d+/g, '').trim())
    }
    const hit = readJsonl(F.agentRes).find((r) => r.id === reqId)
    if (hit) {
      clearInterval(timer)
      if (hit.ok) {
        const result = String(hit.result?.text || '').slice(0, 20000)
        step(task, task.lane, result || '(selesai tanpa teks)')
        finishTask(task, 'done', result, null)
      } else {
        const err = String(hit.error || 'agent gagal').slice(0, 500)
        step(task, task.lane, 'Gagal: ' + err)
        finishTask(task, 'failed', null, err)
      }
      return
    }
    if (Date.now() > deadline) {
      clearInterval(timer)
      const err = `${task.lane} tidak menjawab dalam 5 menit`
      step(task, task.lane, err); finishTask(task, 'failed', null, err)
    }
  }, 600)
  task._timer = timer
}

function fastGreeting(prompt) {
  const t = String(prompt || '').toLowerCase().replace(/[^a-z\s]/g, ' ').replace(/\s+/g, ' ').trim()
  const alive = pipeAlive()
  const tail = alive
    ? ' Tim siap — lempar aja perintahnya, langsung dikerjakan (balasan cepat gateway, bukan Muse).'
    : ' Tapi pipa ke VM lagi putus, tim belum bisa dihubungi — coba lagi sebentar (balasan cepat gateway, bukan Muse).'
  if (/^(hi|hai|halo+|hello+|hey+|woy|wey|pagi|siang|sore|malam|selamat pagi|selamat siang|selamat sore|selamat malam)$/.test(t))
    return 'Halo Wildan!' + tail
  if (/^(p|ping|tes|test|testing|cek|online|hidup|aktif)$/.test(t))
    return (alive ? 'Hidup, gateway + pipa VM nyambung.' : 'Gateway hidup.') + tail
  if (/^(makasih|terima kasih|thanks|thank you|thx|mantap|keren)$/.test(t))
    return 'Sama-sama!' + tail
  return null
}
function createTask(lane, prompt, mode, model, models, meta, attachment) {
  const id = 'krum' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex')
  // Sesi per lane (v1.8.4): tugas owner membawa sessionId percakapan
  // lane/mode-nya; tanpa sessionId = sesi baru. Tugas internal
  // (handoff/verify) mewarisi sesi induk bila ada.
  const parent = meta?.parentTaskId ? tasks.find((t) => t.id === meta.parentTaskId) : null
  const conv = ensureSession(meta?.sessionId || parent?.sessionId || null, lane, mode, prompt)
  const task = {
    id, lane, mode, prompt, model: model || null, models: models || null, status: 'queued',
    sessionId: conv.id,
    parentTaskId: meta?.parentTaskId || null, handoffId: meta?.handoffId || null,
    from: meta?.from || null, devTaskId: meta?.devTaskId || null,
    resumedFrom: meta?.resumedFrom || null, checkpointAction: meta?.checkpointAction || null,
    // v1.8.6 ack lokal + dedupe: id pesan dari app, POST /task yang
    // diulang dengan id sama mengembalikan tugas yang sama.
    clientMsgId: meta?.clientMsgId || null,
    checkpoint: null,
    // Meta lampiran buat app (tanpa path server); path hanya di
    // wrappedPrompt antrean Muse buat bridge-media + muse.read.
    attachment: attachment ? { name: attachment.name, mime: attachment.mime, bytes: attachment.bytes } : null,
    steps: [], result: null, error: null,
    createdAt: Date.now(), updatedAt: Date.now(),
  }
  // Semua lane dibungkus konteks Krum; task.prompt tetap perintah asli
  // owner (yang ditampilkan app), wrappedPrompt yang dikirim ke agent.
  // Budget memori: lane anggota dibatasi agent-bridge 4000 char total.
  const ctx = krumContext(lane, mode, models)
  const budget = lane === 'Muse' ? 1700 : Math.max(0, 3900 - ctx.length - prompt.length - 80)
  const imageNote = attachment
    ? '[GAMBAR: ' + attachment.path + '] User melampirkan gambar ini dari app Krum. ' +
      'Lihat gambarnya (muse.read) lalu jawab pertanyaan/perintah berikut berdasarkan gambar: '
    : ''
  task.wrappedPrompt = ctx + sharedMemoryText(budget) +
    (lane === 'Muse'
      ? '[Perintah owner dari app Krum — jawab lewat outbox item ini seperti biasa; ' +
        'jawaban dibaca app Krum, tidak dikirim ke WA.]\n\n'
      : '[Perintah owner dari app Krum:]\n\n') + imageNote + prompt
  touchCheckpoint(task); tasks.push(task); save()
  // Checkpoint (usulan tim): progres + error terakhir persisten di
  // tasks.json per tugas; app yang dibuka lagi lanjut memantau tugas
  // running/queued per lane dari checkpoint ini, bukan mulai nol.
  // Fast-path sapaan (v1.8.3): sapaan/ping/terima-kasih persis dijawab
  // instan gateway tanpa antre watcher — jujur berlabel balasan cepat
  // gateway, bukan Muse. Perintah beneran tetap antre prioritas owner.
  const fast = (!attachment && lane === 'Muse' && !meta?.parentTaskId &&
    !meta?.handoffId && !meta?.devTaskId) ? fastGreeting(prompt) : null
  if (fast) {
    task.status = 'done'; task.result = fast
    step(task, 'Krum', fast); save()
    return task
  }
  // Antrean per lane: lane sibuk = antre FIFO di lane itu saja,
  // lane lain tidak ikut ketahan.
  if (bypassQueue(task) || !laneBusy(lane, task.id)) dispatchTask(task)
  else {
    const pos = tasks.filter((t) => t.lane === lane && t.status === 'queued').length
    step(task, lane, 'Antre di lane ' + lane + ' (posisi ' + pos + ') — lane lain tetap jalan paralel.')
    save()
  }
  return task
}

// --- Usulan Update tim (v1.8.0): proposals.json persisten (600, atomik) ---
let proposals = []
try { const pr = JSON.parse(fs.readFileSync(PROPOSALS_FILE, 'utf8')); if (Array.isArray(pr)) proposals = pr } catch {}
function saveProposals() {
  proposals = proposals.slice(-50)
  const tmp = PROPOSALS_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(proposals), { mode: 0o600 })
  fs.renameSync(tmp, PROPOSALS_FILE)
}
const newProposalId = () => 'up' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex')
// Parse balasan ketua jadi usulan terstruktur. Format per usulan:
// JUDUL: ... / ALASAN: ... / RENCANA: ... / RISIKO: ... pisah baris ---.
// Gagal parse = satu usulan jujur dari teks utuh (tidak dibuang).
function parseProposals(text) {
  const blocks = String(text || '').split(/\n\s*-{3,}\s*\n/)
  const out = []
  for (const b of blocks) {
    const get = (k) => {
      const m = b.match(new RegExp('^\\s*(?:[-*]\\s*)?' + k + '\\s*:\\s*([\\s\\S]*?)(?=\\n\\s*(?:[-*]\\s*)?(?:JUDUL|ALASAN|RENCANA|RISIKO)\\s*:|$)', 'im'))
      return m ? m[1].trim().slice(0, 1500) : ''
    }
    const title = get('JUDUL').split('\n')[0].slice(0, 140)
    if (title) out.push({ title, reason: get('ALASAN'), plan: get('RENCANA'), risk: get('RISIKO') })
    if (out.length >= 5) break
  }
  if (!out.length && String(text || '').trim()) {
    const t = String(text).trim()
    out.push({ title: snip(t.split('\n').find((l) => l.trim()) || 'Usulan update tim', 140), reason: t.slice(0, 3000), plan: '', risk: '' })
  }
  return out
}
// Dedupe usulan (v1.8.6): usulan versi sama yang masih
// pending/working/auditing tidak boleh masuk dua kali — owner
// pernah dapat usulan dobel buat versi yang sama. Kunci dedupe:
// token versi (v1.8.6 / 1.8.6) di judul+rencana, fallback judul
// ternormalisasi. Usulan selesai/ditolak/gagal tidak menghalangi.
const proposalVersion = (pr) => {
  const m = ((pr.title || '') + ' ' + (pr.plan || '')).match(/\bv?(\d+\.\d+\.\d+)\b/)
  return m ? m[1] : null
}
const normTitle = (t) => String(t || '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim()
function duplicateProposal(candidate, exceptId) {
  const ver = proposalVersion(candidate)
  const title = normTitle(candidate.title)
  return proposals.find((pr) => pr.id !== exceptId &&
    ['pending', 'working', 'auditing'].includes(pr.status) &&
    ((ver && proposalVersion(pr) === ver) ||
      (title && normTitle(pr.title) === title))) || null
}
// Sinkronkan status usulan dari tugas gateway-nya (audit / pengerjaan).
function syncProposals() {
  let dirty = false
  for (const pr of proposals) {
    if (pr.status === 'auditing' && pr.auditTaskId) {
      const t = tasks.find((x) => x.id === pr.auditTaskId)
      if (t && t.status === 'done') {
        const parsed = parseProposals(t.result)
        const first = parsed.shift()
        const dupFirst = first ? duplicateProposal(first, pr.id) : null
        if (dupFirst) {
          Object.assign(pr, first, { status: 'rejected', updatedAt: Date.now(),
            error: 'Duplikat: usulan versi/judul sama sudah ' + dupFirst.status +
              ' (id ' + dupFirst.id + '), tidak dibuatkan kartu kedua.' })
        } else Object.assign(pr, first, { status: 'pending', updatedAt: Date.now() })
        for (const extra of parsed) if (!duplicateProposal(extra, null)) proposals.push({
          id: newProposalId(), ...extra, status: 'pending', source: 'team-audit',
          auditTaskId: pr.auditTaskId, taskId: null, result: null, error: null,
          createdAt: Date.now(), updatedAt: Date.now(), decidedAt: null,
        })
        dirty = true
      } else if (t && (t.status === 'failed' || t.status === 'cancelled')) {
        pr.status = 'failed'; pr.error = 'Audit usulan gagal: ' + (t.error || 'tugas gagal'); pr.updatedAt = Date.now(); dirty = true
      }
    }
    if (pr.status === 'working' && pr.taskId) {
      const t = tasks.find((x) => x.id === pr.taskId)
      if (t && t.status === 'done') {
        pr.status = 'done'; pr.result = String(t.result || '').slice(0, 12000); pr.updatedAt = Date.now(); dirty = true
        noteDecision('Usulan update selesai disiapkan (draft, belum rilis): ' + pr.title, 'Muse', t.id); saveTeam()
      } else if (t && (t.status === 'failed' || t.status === 'cancelled')) {
        pr.status = 'failed'; pr.error = t.error || 'pengerjaan gagal'; pr.updatedAt = Date.now(); dirty = true
      }
    }
  }
  if (dirty) saveProposals()
}
const pubProposal = (pr) => {
  const t = tasks.find((x) => x.id === (pr.status === 'auditing' ? pr.auditTaskId : pr.taskId))
  return {
    id: pr.id, title: pr.title, reason: pr.reason || '', plan: pr.plan || '', risk: pr.risk || '',
    status: pr.status, source: pr.source || 'team', auditTaskId: pr.auditTaskId || null,
    taskId: pr.taskId || null, result: pr.result || null, error: pr.error || null,
    // Progress nyata dari tugas gateway (langkah terakhir ketua/anggota).
    progress: t ? (t.steps || []).slice(-6).map((st) => ({ who: st.who, text: snip(st.text, 400), ts: st.ts })) : [],
    createdAt: pr.createdAt, updatedAt: pr.updatedAt, decidedAt: pr.decidedAt || null,
  }
}
saveProposals()

// --- Update Tim (v1.8.2): tugas pengembangan terstruktur ---
// Status HANYA bergerak dari keadaan nyata tugas tim di bawahnya
// (tasks.json) + tugas verifikasi Muse; tidak ada status karangan.
const DEV_KINDS = ['fitur', 'fix', 'update']
const DEV_CHANGELOG = [
  { version: '1.8.9', notes: 'Rilis atas perintah owner: animasi smooth+interaktif, mention @ routing lane, logo squircle glossy (tiga upgrade yang slot v1.8.8-nya terpakai rilis Diff/Approve).' },
  { version: '1.8.8', notes: 'Diff/Approve asli + draft tiga upgrade (animasi/mention/logo, dirilis sebagai v1.8.9): animasi smooth+interaktif (transisi spring, stagger chat, press scale, blob tap squash+label, panel expand animasi, reduce-motion dihormati), mention @ di composer (daftar Muse/jcode/opencode/Kumi/tim, highlight draft+bubble, routing nyata ke lane tujuan via mode existing, @tim/@semua ke tim penuh, @kumi visual), logo launcher squircle glossy orange-obsidian monogram K + knob Kumi + monochrome, diff terstruktur gateway di tab Diff.' },
  { version: '1.8.6', notes: 'DRAFT (belum rilis publik): panel checkpoint riwayat buka-tutup default ringkas + label perlu tindakan, antrean per lane jelas (lokal + gateway, posisi antre) dengan Stop per lane, ack lokal instan + dedupe clientMsgId, gateway menolak usulan versi sama yang masih pending/kerja.' },
  { version: '1.8.5', notes: 'Checkpoint & pemulihan sesi lengkap (usulan tim diapprove owner): kartu checkpoint progres + error terakhir + ringkasan sebelum lanjut, aksi Lanjutkan dari checkpoint (agent verifikasi ringkasan dulu) / Ulangi / Batalkan via POST /task/:id/resume anti dobel 409, fase checkpoint terstruktur persisten di gateway.' },
  { version: '1.8.4', notes: 'Sesi + antrean per lane terpisah (chat jcode tidak lagi antre ke Muse), tombol Stop per lane, new session per lane (sesi lama tetap di tab Sesi), delegasi wajib ketua Muse, checkpoint tugas persisten lanjut dipantau saat app dibuka lagi.' },
  { version: '1.8.3', notes: 'Kecepatan: polling app adaptif (1 dtk di awal tugas), notifikasi 8/20 dtk, gateway fast-path sapaan instan + poll hasil 600ms cache mtime, panel Update Tim aktif di gateway live.' },
  { version: '1.8.2', notes: 'Panel Update Tim gabung Usulan Update tim: minta tim mengembangkan Krum (fitur/fix/update), status antre/kerja/verifikasi/siap rilis, approve/reject owner, riwayat versi + status build terakhir. Notifikasi kerja tim + polling tahan putus.' },
  { version: '1.8.1', notes: 'Fix crash v1.8.0: resource coroutines/kotlin_builtins + meta-data startup di build manual, photo picker di root.' },
  { version: '1.8.0', notes: 'Usulan Update tim approve/reject di app + attachment foto di basis orange/obsidian; panel Update Tim: versi + cek update, riwayat versi, status build terakhir, minta tim mengembangkan Krum (fitur/fix/update) sebagai tugas terstruktur, status antre/kerja/verifikasi/siap rilis/gagal, persetujuan owner sebelum rilis draft. Tool Moli di gateway buat tim.' },
  { version: '1.7.0', notes: 'Attachment foto dari composer Tugas ke Tim/Muse (photo picker, resize di HP, validasi magic bytes di gateway).' },
  { version: '1.6.0', notes: 'Memori tim bersama, handoff + verifikasi otomatis, presence, satu thread tim, konteks Krum ke semua lane, usulan update oleh tim.' },
  { version: '1.5.0', notes: 'Updater dalam app (cek GitHub Releases, verifikasi tanda tangan stabil, install via installer sistem) + model picker per agent.' },
  { version: '1.4.0', notes: 'Layar Tugas jadi chat, Sesi ala daftar kontak, antre perintah lokal.' },
  { version: '1.3.0', notes: 'Semua lane asli via krum-gateway (HTTPS token-gated), pairing kode 6 angka.' },
]
let devTasks = []
try { const d = JSON.parse(fs.readFileSync(DEV_FILE, 'utf8')); if (Array.isArray(d)) devTasks = d } catch {}
function saveDev() {
  devTasks = devTasks.slice(-50)
  const tmp = DEV_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(devTasks), { mode: 0o600 })
  fs.renameSync(tmp, DEV_FILE)
}
const pubDev = (d) => ({
  id: d.id, kind: d.kind, title: d.title, detail: d.detail, status: d.status,
  phase: d.phase || 'kerja', taskId: d.taskId || null, verifyTaskId: d.verifyTaskId || null,
  result: d.result || null, error: d.error || null, verdict: d.verdict || null,
  approval: d.approval || { state: 'menunggu', note: null, ts: null },
  createdAt: d.createdAt, updatedAt: d.updatedAt,
})
function devPrompt(d) {
  return '[TUGAS PENGEMBANGAN KRUM id=' + d.id + ' jenis=' + d.kind + ']\n' +
    'Owner Wildan minta tim mengembangkan aplikasi Krum sendiri dari panel Update Tim.\n' +
    'Judul: ' + d.title + '\nDetail: ' + (d.detail || '(tanpa detail tambahan)') + '\n' +
    'Kamu ketua: ' + KRUM_DELEGATION_RULE + ' Pecah tugas, delegasikan implementasi ke jcode/opencode ' +
    '(queue-tool agent-ask --krum), verifikasi hasil mereka, lalu satu laporan rapi: ' +
    'perubahan nyata (file), bukti verifikasi (build/CI/test + versi draft bila ada), ' +
    'risiko/sisa kerja. Gagal = bilang gagal + sebabnya.\n' +
    'ATURAN RILIS: kamu BOLEH menyiapkan branch/PR/release DRAFT + APK lokal. DILARANG ' +
    'publish rilis publik, push tag rilis, merge ke main, atau install final tanpa ' +
    'persetujuan owner di panel Update Tim. Setelah laporanmu, gateway menjalankan ' +
    'verifikasi terpisah dan owner yang memutuskan approve/reject di app.'
}
function dispatchDev(d) {
  const t = createTask('Muse', devPrompt(d), 'dev', null, null, { devTaskId: d.id })
  d.taskId = t.id; d.status = 'kerja'; d.updatedAt = Date.now(); saveDev()
  return d
}
function syncDev() {
  let dirty = false
  for (const d of devTasks) {
    if (d.status === 'antre' && pipeAlive()) { dispatchDev(d); dirty = true; continue }
    if (d.status === 'kerja') {
      const t = tasks.find((x) => x.id === d.taskId)
      if (!t) { d.status = 'gagal'; d.error = 'tugas tim di bawahnya tidak ketemu di gateway (state hilang?)'; d.updatedAt = Date.now(); dirty = true }
      else if (t.status === 'failed' || t.status === 'cancelled') { d.status = 'gagal'; d.error = t.error || 'tugas tim gagal/dibatalkan'; d.updatedAt = Date.now(); dirty = true }
      else if (t.status === 'done') {
        d.result = String(t.result || '').slice(0, 8000)
        const vt = createTask('Muse',
          'VERIFIKASI TUGAS PENGEMBANGAN KRUM id=' + d.id + ' (jenis=' + d.kind + ', judul: ' + d.title + '). ' +
          'Periksa laporan tim di bawah terhadap permintaan owner. Baris PERTAMA jawabanmu wajib persis ' +
          '"LULUS" atau "PERLU PERBAIKAN", lalu alasan ringkas + bukti yang kamu cek sendiri (file/build/CI bila bisa). ' +
          'Jangan delegasikan ulang, jangan publish apa pun.\nPermintaan: ' + (d.detail || d.title) +
          '\nLaporan tim: ' + String(t.result || '').slice(0, 4000),
          'verify', null, null, { devTaskId: d.id })
        d.verifyTaskId = vt.id; d.status = 'verifikasi'; d.updatedAt = Date.now(); dirty = true
      }
    } else if (d.status === 'verifikasi') {
      const vt = tasks.find((x) => x.id === d.verifyTaskId)
      if (!vt) { d.status = 'gagal'; d.error = 'tugas verifikasi tidak ketemu di gateway (state hilang?)'; d.updatedAt = Date.now(); dirty = true }
      else if (vt.status === 'failed') { d.status = 'gagal'; d.error = 'verifikasi gagal jalan: ' + (vt.error || ''); d.updatedAt = Date.now(); dirty = true }
      else if (vt.status === 'done') {
        d.verdict = String(vt.result || '').slice(0, 4000)
        const first = d.verdict.split('\n').map((l) => l.trim()).find(Boolean) || ''
        if (/^LULUS\b/i.test(first)) d.status = 'siap_rilis'
        else { d.status = 'gagal'; d.error = 'verifikasi: ' + snip(d.verdict, 400) }
        d.updatedAt = Date.now(); dirty = true
      }
    }
  }
  if (dirty) saveDev()
}
setInterval(() => { try { syncDev() } catch (e) { console.error('syncDev', e.message) } }, 3000)
function devInfo() {
  syncDev()
  const last = [...devTasks].reverse().find((d) => d.status === 'siap_rilis' || d.status === 'gagal') || devTasks.at(-1) || null
  const counts = {}
  for (const d of devTasks) counts[d.status] = (counts[d.status] || 0) + 1
  return {
    ok: true, version: VERSION, devTasks: true, kinds: DEV_KINDS,
    statuses: ['antre', 'kerja', 'verifikasi', 'siap_rilis', 'gagal'],
    changelog: DEV_CHANGELOG, counts,
    lastBuild: last ? {
      devTaskId: last.id, kind: last.kind, title: last.title, status: last.status,
      phase: last.phase || 'kerja', approval: last.approval?.state || 'menunggu',
      summary: snip(last.verdict || last.result || last.error, 300), updatedAt: last.updatedAt,
    } : null,
    rule: 'Tim boleh usulkan/siapkan build draft; rilis publik/tag/merge/install final tetap persetujuan owner. Tidak ada endpoint publish di gateway.',
  }
}


// --- HTTP: token auth timing-safe + rate limit per IP ---
const hits = new Map()
function rateLimited(ip, bucket, max) {
  const now = Date.now(); const key = ip + ':' + bucket
  const arr = (hits.get(key) || []).filter((t) => now - t < 60_000)
  arr.push(now); hits.set(key, arr)
  return arr.length > max
}
function authed(req) {
  const h = req.headers.authorization || ''
  const tok = h.startsWith('Bearer ') ? h.slice(7) : (req.headers['x-krum-token'] || '')
  const a = Buffer.from(String(tok)); const b = Buffer.from(TOKEN)
  return a.length === b.length && crypto.timingSafeEqual(a, b)
}
function send(res, code, obj) {
  const body = JSON.stringify(obj)
  res.writeHead(code, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store' })
  res.end(body)
}
// Posisi antre gateway di lane-nya (v1.8.6): 0 = jalan,
// >=1 = posisi antre FIFO lane itu, -1 = sudah tidak antre/jalan.
function queuePositionOf(t) {
  if (t.status === 'running') return 0
  if (t.status !== 'queued') return -1
  return tasks.filter((x) => x.lane === t.lane && x.status === 'queued')
    .findIndex((x) => x.id === t.id) + 1
}
const pubTask = (t) => ({
  id: t.id, lane: t.lane, mode: t.mode, prompt: t.prompt, model: t.model || null,
  models: t.models || null, status: t.status,
  steps: t.steps, result: t.result, error: t.error,
  parentTaskId: t.parentTaskId || null, handoffId: t.handoffId || null, from: t.from || null, sessionId: t.sessionId || null,
  devTaskId: t.devTaskId || null,
  resumedFrom: t.resumedFrom || null, checkpointAction: t.checkpointAction || null,
  clientMsgId: t.clientMsgId || null, queuePosition: queuePositionOf(t),
  checkpoint: checkpointOf(t),
  attachment: t.attachment || null,
  diff: t.diff ? { files: t.diff.files.length, additions: t.diff.additions, deletions: t.diff.deletions, decision: t.diff.decision } : null,
  createdAt: t.createdAt, updatedAt: t.updatedAt,
})
// Satu thread tim (v1.6.0): semua lane + handoff dalam satu utas kronologis.
function threadMessages(limit) {
  const msgs = []
  for (const t of tasks) {
    msgs.push({ id: t.id + ':user', taskId: t.id, lane: t.lane, role: t.from || 'owner', kind: 'prompt', mode: t.mode, status: t.status, text: t.prompt, ts: t.createdAt })
    for (const [i, st] of (t.steps || []).entries()) {
      if (t.result && st.text === t.result) continue
      msgs.push({ id: t.id + ':s' + i, taskId: t.id, lane: st.who, role: st.who, kind: 'step', mode: t.mode, status: t.status, text: st.text, ts: st.ts })
    }
    if (t.result || t.error) msgs.push({ id: t.id + ':result', taskId: t.id, lane: t.lane, role: t.lane, kind: 'result', mode: t.mode, status: t.status, text: t.result || t.error, ts: t.updatedAt })
  }
  for (const h of team.handoffs) msgs.push({
    id: h.id + ':handoff', taskId: h.childTaskId, lane: h.to, role: h.from, kind: 'handoff',
    mode: 'handoff', status: h.status, text: 'Handoff ' + h.from + ' -> ' + h.to + ': ' + h.prompt, ts: h.createdAt,
  })
  return msgs.sort((a, b) => a.ts - b.ts).slice(-(limit || 120))
}
const pubTeam = () => ({
  ok: true, version: VERSION, sharedMemory: true, handoff: true, presence: laneStatus(),
  decisions: team.decisions.slice(-20), files: team.files.slice(-30),
  handoffs: [...team.handoffs].reverse().slice(0, 20), events: [...team.events].reverse().slice(0, 30),
  recentTasks: [...tasks].reverse().slice(0, 10).map((t) => ({
    id: t.id, lane: t.lane, mode: t.mode, status: t.status, prompt: snip(t.prompt, 140),
    result: snip(t.result || t.error, 200), model: t.model || null, updatedAt: t.updatedAt,
  })),
})

const server = http.createServer((req, res) => {
  const ip = req.headers['x-forwarded-for']?.split(',')[0]?.trim() || req.socket.remoteAddress || '?'
  const url = new URL(req.url, 'http://x')
  const route = url.pathname.replace(/^\/krum(?=\/|$)/, '') || '/'
  if (rateLimited(ip, 'all', 360)) return send(res, 429, { error: 'rate limit' })
  if (route === '/health' && req.method === 'GET') {
    return send(res, 200, { ok: true, service: 'krum-gateway', version: VERSION, pipeAlive: pipeAlive() })
  }
  if (route === '/pair' && req.method === 'POST') {
    if (rateLimited(ip, 'pair', 10)) return send(res, 429, { error: 'terlalu banyak percobaan pairing' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 4096) req.destroy() })
    req.on('end', () => {
      let o; try { o = JSON.parse(body) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const code = String(o.code || '').replace(/\D/g, '')
      const pairFile = path.join(__dirname, 'pair.json')
      let rec; try { rec = JSON.parse(fs.readFileSync(pairFile, 'utf8')) } catch { return send(res, 403, { error: 'tidak ada kode pairing aktif, minta kode baru' }) }
      if (Date.now() > rec.exp) { try { fs.unlinkSync(pairFile) } catch {} return send(res, 403, { error: 'kode pairing kedaluwarsa, minta kode baru' }) }
      rec.attempts = (rec.attempts || 0) + 1
      const hash = crypto.createHash('sha256').update(code).digest('hex')
      const ok = code.length === 6 && crypto.timingSafeEqual(Buffer.from(hash), Buffer.from(rec.hash))
      if (!ok) {
        if (rec.attempts >= 5) { try { fs.unlinkSync(pairFile) } catch {} return send(res, 403, { error: 'kode salah 5x, kode dibatalkan, minta kode baru' }) }
        fs.writeFileSync(pairFile, JSON.stringify(rec), { mode: 0o600 })
        return send(res, 403, { error: 'kode pairing salah' })
      }
      try { fs.unlinkSync(pairFile) } catch {}
      send(res, 200, { ok: true, token: TOKEN })
    })
    return
  }
  if (!authed(req)) return send(res, 401, { error: 'token salah / belum pairing' })
  if (route === '/models' && req.method === 'GET') {
    return send(res, 200, { ok: true, version: VERSION, source: 'kurasi RawRouter gateway (diverifikasi dari opencode models + config jcode di VPS agent 2026-12-22); model custom boleh', lanes: MODELS })
  }
  if (route === '/status' && req.method === 'GET') {
    return send(res, 200, { ok: true, version: VERSION, krumContext: true, sharedMemory: true, handoff: true, unifiedThread: true, attachment: true, maxImageBytes: MAX_IMAGE_BYTES, updateProposals: true, devTasks: true, laneQueues: true, laneSessions: true, stopTask: true, delegationRule: true, checkpoint: true, localAck: true, laneQueueDetail: true, moli: { available: !!moliVersion, version: moliVersion, endpoint: 'POST /moli', modes: MOLI_MODES }, lanes: laneStatus(), ts: Date.now() })
  }
  if (route === '/moli' && req.method === 'GET') {
    return send(res, 200, {
      ok: true, available: !!moliVersion, version: moliVersion, modes: MOLI_MODES,
      usage: 'POST /moli {url, mode?: markdown|screenshot|screenshot_full, timeoutMs?: 5000-30000} (Bearer token gateway)',
      limits: 'URL publik http/https port 80/443 saja; private/localhost/metadata ditolak; 10/menit/IP; maks 2 proses bersamaan; markdown maks 20k char; PNG maks 4 MB base64',
    })
  }
  if (route === '/moli' && req.method === 'POST') {
    if (rateLimited(ip, 'moli', 10)) return send(res, 429, { error: 'rate limit Moli (10/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 8192) req.destroy() })
    req.on('end', async () => {
      let o; try { o = JSON.parse(body) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const mode = o.mode == null ? 'markdown' : String(o.mode)
      if (!MOLI_MODES.includes(mode)) return send(res, 400, { error: 'mode harus markdown|screenshot|screenshot_full' })
      if (!o.url) return send(res, 400, { error: 'url wajib' })
      const r = await runMoli(o.url, mode, o.timeoutMs)
      send(res, r.status, r.body)
    })
    return
  }
  if (route === '/dev/info' && req.method === 'GET') return send(res, 200, devInfo())
  if (route === '/dev/tasks' && req.method === 'GET') {
    syncDev()
    return send(res, 200, { ok: true, version: VERSION, tasks: [...devTasks].reverse().slice(0, 30).map(pubDev) })
  }
  const dm = route.match(/^\/dev\/tasks\/([A-Za-z0-9_-]+)$/)
  if (dm && req.method === 'GET') {
    syncDev()
    const d = devTasks.find((x) => x.id === dm[1])
    return d ? send(res, 200, { ok: true, task: pubDev(d) }) : send(res, 404, { error: 'tugas pengembangan tidak ketemu' })
  }
  const am = route.match(/^\/dev\/tasks\/([A-Za-z0-9_-]+)\/approve$/)
  if ((route === '/dev/tasks' || am) && req.method === 'POST') {
    if (rateLimited(ip, 'task', 10)) return send(res, 429, { error: 'rate limit tugas (10/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 16384) req.destroy() })
    req.on('end', () => {
      let o; try { o = JSON.parse(body) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      if (am) {
        // Gerbang owner: hanya dari siap_rilis, hanya dua keputusan.
        syncDev()
        const d = devTasks.find((x) => x.id === am[1])
        if (!d) return send(res, 404, { error: 'tugas pengembangan tidak ketemu' })
        if (!['approve', 'reject'].includes(o.decision)) return send(res, 400, { error: 'decision harus approve|reject' })
        if (d.status !== 'siap_rilis') return send(res, 409, { error: 'belum siap rilis (status sekarang: ' + d.status + '), persetujuan hanya dari siap_rilis' })
        if (d.approval?.state === 'disetujui' && d.phase === 'rilis') return send(res, 409, { error: 'sudah disetujui owner dan draft rilis sudah disiapkan; publikasi/install tetap manual oleh owner' })
        const note = String(o.note || '').trim().slice(0, 500) || null
        if (o.decision === 'reject') {
          d.approval = { state: 'ditolak', note, ts: Date.now() }; d.updatedAt = Date.now(); saveDev()
          return send(res, 200, { ok: true, task: pubDev(d) })
        }
        if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, persetujuan belum dicatat — coba lagi saat tim online' })
        d.approval = { state: 'disetujui', note, ts: Date.now() }
        d.phase = 'rilis'; d.verdict = null; d.error = null
        const t = createTask('Muse',
          '[OWNER APPROVE RILIS DRAFT KRUM id=' + d.id + ' jenis=' + d.kind + '] Owner Wildan menyetujui di panel ' +
          'Update Tim: siapkan branch/PR + release DRAFT + APK lokal buat "' + d.title + '" (detail: ' +
          (d.detail || '-') + (note ? '; catatan owner: ' + note : '') + '). Verifikasi build/CI hijau, laporkan ' +
          'versi + commit + link draft + bukti. DILARANG publish rilis publik/tag/merge ke main/install final — ' +
          'itu tetap keputusan owner berikutnya lewat updater in-app.',
          'dev-release', null, null, { devTaskId: d.id })
        d.taskId = t.id; d.verifyTaskId = null; d.status = 'kerja'; d.updatedAt = Date.now(); saveDev()
        return send(res, 202, { ok: true, task: pubDev(d) })
      }
      const kind = DEV_KINDS.includes(o.kind) ? o.kind : null
      const title = String(o.title || '').trim().slice(0, 160)
      const detail = String(o.detail || '').trim().slice(0, 2000)
      if (!kind || !title) return send(res, 400, { error: 'kind (fitur|fix|update) + title wajib' })
      const d = {
        id: 'dev' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex'),
        kind, title, detail, status: 'antre', phase: 'kerja',
        taskId: null, verifyTaskId: null, result: null, error: null, verdict: null,
        approval: { state: 'menunggu', note: null, ts: null },
        createdAt: Date.now(), updatedAt: Date.now(),
      }
      devTasks.push(d); saveDev()
      // Pipa hidup = langsung kerja; pipa mati = tetap antre jujur,
      // syncDev mengirimnya begitu pipa balik (tidak pura-pura jalan).
      if (pipeAlive()) dispatchDev(d)
      send(res, 202, { ok: true, task: pubDev(d) })
    })
    return
  }

  if (route === '/diffs' && req.method === 'GET') {
    const items = tasks.filter((t) => t.diff).slice(-30).reverse().map((t) => ({
      taskId: t.id, lane: t.lane, mode: t.mode, prompt: snip(t.prompt, 160),
      status: t.status, createdAt: t.diff.createdAt, updatedAt: t.updatedAt,
      additions: t.diff.additions, deletions: t.diff.deletions,
      decision: t.diff.decision, decidedAt: t.diff.decidedAt, note: t.diff.note,
      forwardedTaskId: t.diff.forwardedTaskId, truncated: !!t.diff.truncated,
      files: t.diff.files,
    }))
    return send(res, 200, { ok: true, version: VERSION, diffs: items })
  }
  const dfm = route.match(/^\/diffs\/([A-Za-z0-9_-]+)\/decision$/)
  if (dfm && req.method === 'POST') {
    if (rateLimited(ip, 'diff-decision', 20)) return send(res, 429, { error: 'rate limit keputusan diff' })
    const chunks = []; let n = 0
    req.on('data', (d) => { n += d.length; if (n > 8192) req.destroy(); else chunks.push(d) })
    req.on('end', () => {
      let o; try { o = JSON.parse(Buffer.concat(chunks).toString('utf8') || '{}') } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      if (!['approve', 'reject'].includes(o.decision)) return send(res, 400, { error: 'decision harus approve|reject' })
      const t = tasks.find((x) => x.id === dfm[1])
      if (!t || !t.diff) return send(res, 404, { error: 'diff tugas tidak ketemu' })
      if (t.diff.decision) return send(res, 409, { error: 'diff sudah diputuskan: ' + t.diff.decision })
      t.diff.decision = o.decision; t.diff.decidedAt = Date.now()
      t.diff.note = snip(o.note, 300) || null
      noteDecision('Owner ' + o.decision + ' diff tugas: ' + snip(t.prompt, 120), 'owner', t.id)
      // Keputusan diteruskan NYATA sebagai tugas ke Muse ketua.
      const fwd = createTask('Muse',
        'KEPUTUSAN DIFF KRUM: owner Wildan ' + (o.decision === 'approve' ? 'APPROVE' : 'REJECT') +
        ' diff dari tugas "' + snip(t.prompt, 200) + '" (' + t.diff.files.length + ' file, +' +
        t.diff.additions + '/-' + t.diff.deletions + ').' +
        (t.diff.note ? ' Catatan owner: ' + t.diff.note : '') +
        (o.decision === 'approve'
          ? ' Perubahan diterima owner; lanjutkan langkah berikutnya yang memang diminta tugas asal (tanpa rilis publik/merge tanpa izin terpisah), laporkan hasilnya.'
          : ' Perubahan DITOLAK owner; jangan terapkan/pertahankan perubahan itu, revisi sesuai catatan atau laporkan rencana revisinya.'),
        'team', null, null, { parentTaskId: t.id, from: 'owner' })
      t.diff.forwardedTaskId = fwd.id
      save(); saveTeam()
      send(res, 200, { ok: true, taskId: t.id, decision: t.diff.decision, forwardedTaskId: fwd.id })
    })
    return
  }
  if (route === '/team' && req.method === 'GET') return send(res, 200, pubTeam())
  if (route === '/thread' && req.method === 'GET') {
    const limit = Math.min(200, Math.max(1, Number(url.searchParams.get('limit')) || 120))
    return send(res, 200, { ok: true, version: VERSION, presence: laneStatus(), messages: threadMessages(limit) })
  }
  if (route === '/handoffs' && req.method === 'GET') {
    return send(res, 200, { ok: true, handoffs: [...team.handoffs].reverse().slice(0, 30) })
  }
  if ((route === '/handoff' || route === '/team/decision') && req.method === 'POST') {
    if (rateLimited(ip, 'task', 10)) return send(res, 429, { error: 'rate limit tugas (10/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 16384) req.destroy() })
    req.on('end', () => {
      let o; try { o = JSON.parse(body) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      if (route === '/team/decision') {
        const text = String(o.text || '').trim().slice(0, 300)
        if (!text) return send(res, 400, { error: 'text keputusan wajib' })
        noteDecision(text, LANES.includes(o.by) ? o.by : 'owner', null); saveTeam()
        return send(res, 201, { ok: true, decisions: team.decisions.slice(-20) })
      }
      // Handoff: ketua (default Muse) delegasikan subtugas ke anggota
      // dengan konteks memori bersama; hasil balik diverifikasi Muse
      // otomatis (verify default true) sebagai tugas mode=verify.
      const from = LANES.includes(o.from) ? o.from : 'Muse'
      const to = LANES.includes(o.to) && o.to !== from ? o.to : null
      const prompt = String(o.prompt || '').trim().slice(0, 2000)
      if (!to || !prompt) return send(res, 400, { error: 'to (lane lain) + prompt wajib' })
      let model = null
      if (o.model) {
        if (to === 'Muse') return send(res, 400, { error: 'Muse tidak punya pilihan model' })
        model = cleanModel(o.model); if (!model) return send(res, 400, { error: 'nama model tidak valid' })
      }
      if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, agent tidak bisa dihubungi sekarang' })
      const parent = o.parentTaskId ? tasks.find((t) => t.id === o.parentTaskId) : null
      const handoff = {
        id: 'ho' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex'),
        from, to, prompt, model, parentTaskId: parent?.id || null,
        verify: o.verify !== false, status: 'running', childTaskId: null,
        verifyTaskId: null, result: null, verdict: null,
        createdAt: Date.now(), updatedAt: Date.now(),
      }
      team.handoffs.push(handoff); saveTeam()
      const childPrompt = '[HANDOFF dari ' + from + ' (ketua tim Krum) ke ' + to + ']' +
        (parent ? '\nKonteks tugas induk: ' + snip(parent.prompt, 300) : '') +
        '\nSubtugas: ' + prompt +
        '\nHasilmu balik ke ' + from + ' buat diverifikasi sebelum dilaporkan ke owner.'
      const child = createTask(to, childPrompt, 'handoff', model, null,
        { parentTaskId: parent?.id || null, handoffId: handoff.id, from })
      handoff.childTaskId = child.id; handoff.updatedAt = Date.now(); saveTeam()
      team.events.push({ kind: 'handoff', lane: to, mode: 'handoff', taskId: child.id, text: snip(prompt, 120), ts: Date.now() })
      saveTeam()
      send(res, 202, { ok: true, handoff, task: pubTask(child) })
    })
    return
  }
  if (route === '/proposals' && req.method === 'GET') {
    syncProposals()
    return send(res, 200, { ok: true, version: VERSION, proposals: [...proposals].reverse().slice(0, 30).map(pubProposal) })
  }
  const pm = route.match(/^\/proposals\/([A-Za-z0-9_-]+)\/(approve|reject)$/)
  if ((route === '/proposals' || route === '/proposals/request' || pm) && req.method === 'POST') {
    if (rateLimited(ip, 'task', 10)) return send(res, 429, { error: 'rate limit tugas (10/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 16384) req.destroy() })
    req.on('end', () => {
      let o = {}; try { o = body ? JSON.parse(body) : {} } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      syncProposals()
      if (route === '/proposals/request') {
        const auditing = proposals.find((x) => x.status === 'auditing')
        if (auditing) return send(res, 409, {
          error: 'tim lagi audit usulan (id ' + auditing.id + '), tunggu hasilnya dulu — tidak dibuatkan audit dobel',
          proposal: pubProposal(auditing),
        })
        if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, tim tidak bisa dihubungi sekarang' })
        const focus = snip(o.focus, 300)
        const ver = snip(o.currentVersion, 20)
        const pr = {
          id: newProposalId(), title: 'Tim lagi audit + nyusun usulan…', reason: '', plan: '', risk: '',
          status: 'auditing', source: 'owner-request', auditTaskId: null, taskId: null,
          result: null, error: null, createdAt: Date.now(), updatedAt: Date.now(), decidedAt: null,
        }
        proposals.push(pr); saveProposals()
        const prompt = 'USULAN UPDATE KRUM (audit + usulan, BUKAN rilis): owner minta tim ' +
          'mengusulkan update Krum' + (ver ? ' (versi terpasang owner v' + ver + ')' : '') +
          (focus ? '. Fokus owner: ' + focus : '') + '. Kamu Muse KETUA: audit repo azerodesign/krum ' +
          '(cek latest/head dulu) + UI/UX/bug/peluang. ' + KRUM_DELEGATION_RULE + ' Delegasikan pengecekan ke jcode/opencode (agent-ask --krum), verifikasi temuan mereka. Balas HANYA usulan ' +
          'terstruktur maks 3, tiap usulan format persis:\nJUDUL: <singkat>\nALASAN: <kenapa + bukti>\n' +
          'RENCANA: <langkah + perkiraan versi draft berikutnya>\nRISIKO: <risiko + mitigasi>\n' +
          'Pisahkan antar-usulan dengan baris ---. JANGAN mengubah kode, push, tag, merge, ' +
          'atau rilis apa pun di tahap usulan ini — owner yang approve/reject di app Krum.'
        const t = createTask('Muse', prompt, 'team', null,
          (o.models && typeof o.models === 'object') ? Object.fromEntries(
            ['jcode', 'opencode'].filter((l) => cleanModel(o.models[l])).map((l) => [l, cleanModel(o.models[l])])) : null,
          null, null)
        pr.auditTaskId = t.id; pr.updatedAt = Date.now(); saveProposals()
        return send(res, 202, { ok: true, proposal: pubProposal(pr) })
      }
      if (route === '/proposals') {
        // Tim mengajukan usulan langsung (judul/alasan/rencana/risiko).
        const title = snip(o.title, 140)
        if (!title) return send(res, 400, { error: 'title usulan wajib' })
        const dup = duplicateProposal({ title, plan: String(o.plan || '') }, null)
        if (dup) return send(res, 409, {
          error: 'usulan versi/judul sama sudah ' + dup.status + ' (id ' + dup.id +
            '), ditolak biar tidak dobel',
          proposal: pubProposal(dup),
        })
        const pr = {
          id: newProposalId(), title, reason: String(o.reason || '').slice(0, 3000),
          plan: String(o.plan || '').slice(0, 3000), risk: String(o.risk || '').slice(0, 3000),
          status: 'pending', source: 'team', auditTaskId: null, taskId: null,
          result: null, error: null, createdAt: Date.now(), updatedAt: Date.now(), decidedAt: null,
        }
        proposals.push(pr); saveProposals()
        return send(res, 201, { ok: true, proposal: pubProposal(pr) })
      }
      const pr = proposals.find((x) => x.id === pm[1])
      if (!pr) return send(res, 404, { error: 'usulan tidak ketemu' })
      if (pm[2] === 'reject') {
        if (pr.status !== 'pending') return send(res, 409, { error: 'usulan status ' + pr.status + ', hanya pending yang bisa di-reject' })
        pr.status = 'rejected'; pr.decidedAt = Date.now(); pr.updatedAt = Date.now()
        if (o.note) pr.error = 'Catatan owner: ' + snip(o.note, 300)
        saveProposals()
        return send(res, 200, { ok: true, proposal: pubProposal(pr) })
      }
      // approve: owner menyetujui di app -> tugas NYATA ke Muse ketua.
      if (pr.status !== 'pending') return send(res, 409, { error: 'usulan status ' + pr.status + ', hanya pending yang bisa di-approve' })
      if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, tim tidak bisa dihubungi sekarang' })
      const prompt = 'OWNER APPROVE USULAN UPDATE KRUM di app Krum — kerjakan sekarang.\n' +
        'JUDUL: ' + pr.title + '\nALASAN: ' + (pr.reason || '-') + '\nRENCANA: ' + (pr.plan || '-') +
        '\nRISIKO: ' + (pr.risk || '-') + '\nKamu Muse KETUA: cek latest/head repo azerodesign/krum dulu ' +
        '(watcher lain bisa bergerak). ' + KRUM_DELEGATION_RULE + ' Delegasikan implementasi/pengecekan ke jcode/opencode (agent-ask --krum), verifikasi hasil mereka, jaga identitas orange/obsidian + ' +
        'attachment foto tetap jalan + signing stabil jangan diganti. Siapkan hasil sebagai ' +
        'branch/PR dan/atau release DRAFT dengan CI hijau.\n' +
        'GUARDRAIL KERAS: DILARANG rilis publik, tag publik, atau merge ke main otomatis. ' +
        'Hasil akhir SELALU draft/usulan buat owner nilai di app; rilis + install keputusan ' +
        'owner berikutnya lewat updater in-app.\n' +
        'Laporan akhir wajib: ringkasan diff (file berubah), hasil CI, versi draft yang ' +
        'disiapkan, link branch/PR/draft bila ada, risiko/sisa kerja. Gagal = bilang gagal + sebabnya.'
      const t = createTask('Muse', prompt, 'team', null,
        (o.models && typeof o.models === 'object') ? Object.fromEntries(
          ['jcode', 'opencode'].filter((l) => cleanModel(o.models[l])).map((l) => [l, cleanModel(o.models[l])])) : null,
        null, null)
      pr.status = 'working'; pr.taskId = t.id; pr.decidedAt = Date.now(); pr.updatedAt = Date.now()
      saveProposals()
      noteDecision('Owner approve usulan update Krum: ' + pr.title, 'owner', t.id); saveTeam()
      return send(res, 202, { ok: true, proposal: pubProposal(pr) })
    })
    return
  }
  if (route === '/sessions' && req.method === 'GET') {
    // Sesi = percakapan per lane/mode (v1.8.4), bukan per tugas.
    // Tugas lama tanpa sessionId tampil sebagai sesinya sendiri.
    const byId = new Map()
    for (const rec of convSessions) byId.set(rec.id, { rec, list: [] })
    for (const t of tasks) {
      const sid = t.sessionId || t.id
      if (!byId.has(sid)) byId.set(sid, {
        rec: { id: sid, lane: t.lane, mode: t.mode, title: t.prompt.slice(0, 80), createdAt: t.createdAt, updatedAt: t.updatedAt },
        list: [],
      })
      byId.get(sid).list.push(t)
    }
    const sessions = [...byId.values()].map(({ rec, list }) => {
      const last = list.at(-1)
      const active = list.find((t) => t.status === 'running') || list.find((t) => t.status === 'queued')
      return {
        id: rec.id, lane: rec.lane, mode: rec.mode,
        title: (list[0]?.prompt || rec.title || 'Sesi baru').slice(0, 80),
        model: last?.model || null,
        status: active ? active.status : (last ? last.status : 'new'),
        taskCount: list.length, lastTaskId: last?.id || null,
        createdAt: rec.createdAt, updatedAt: last?.updatedAt || rec.updatedAt,
        preview: last ? String(last.result || last.error || last.steps?.at(-1)?.text || '').replace(/\s+/g, ' ').slice(0, 140)
          : 'Sesi baru — belum ada pesan',
      }
    }).sort((a, b) => b.updatedAt - a.updatedAt).slice(0, 50)
    return send(res, 200, { ok: true, version: VERSION, sessions })
  }
  if (route === '/sessions' && req.method === 'POST') {
    // New session per lane: sesi lama tetap tersimpan di daftar.
    if (rateLimited(ip, 'task', 20)) return send(res, 429, { error: 'rate limit (20/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 4096) req.destroy() })
    req.on('end', () => {
      let o = {}; try { o = body ? JSON.parse(body) : {} } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const mode = ['team', 'Muse', 'jcode', 'opencode'].includes(o.mode) ? o.mode : null
      if (!mode) return send(res, 400, { error: 'mode (team|Muse|jcode|opencode) wajib' })
      const lane = mode === 'team' ? 'Muse' : mode
      const rec = ensureSession(null, lane, mode, null)
      send(res, 201, { ok: true, session: { id: rec.id, lane: rec.lane, mode: rec.mode, title: rec.title, status: 'new', taskCount: 0, createdAt: rec.createdAt, updatedAt: rec.updatedAt } })
    })
    return
  }
  const sm = route.match(/^\/session\/([A-Za-z0-9_-]+)$/)
  if (sm && req.method === 'GET') {
    const rec = convSessions.find((x) => x.id === sm[1])
    let list = tasks.filter((t) => t.sessionId === sm[1])
    if (!list.length) list = tasks.filter((t) => t.id === sm[1]) // sesi lama = id tugas
    if (!rec && !list.length) return send(res, 404, { error: 'sesi tidak ketemu' })
    return send(res, 200, {
      ok: true,
      session: rec ? { id: rec.id, lane: rec.lane, mode: rec.mode, title: rec.title, createdAt: rec.createdAt, updatedAt: rec.updatedAt }
        : { id: sm[1], lane: list[0].lane, mode: list[0].mode, title: list[0].prompt.slice(0, 80) },
      tasks: list.map(pubTask),
    })
  }
  const rm = route.match(/^\/task\/([A-Za-z0-9_-]+)\/resume$/)
  if (rm && req.method === 'POST') {
    if (rateLimited(ip, 'task', 20)) return send(res, 429, { error: 'rate limit (20/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 4096) req.destroy() })
    req.on('end', () => {
      let o = {}; try { o = body ? JSON.parse(body) : {} } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const action = ['continue', 'retry', 'cancel'].includes(o.action) ? o.action : null
      if (!action) return send(res, 400, { error: 'action harus continue|retry|cancel' })
      const orig = tasks.find((x) => x.id === rm[1])
      if (!orig) return send(res, 404, { error: 'tugas tidak ketemu' })
      if (action === 'cancel') {
        if (orig.status === 'cancelled') return send(res, 200, pubTask(orig))
        if (!cancelTask(orig, 'owner'))
          return send(res, 409, { error: 'tugas sudah ' + orig.status + ', tidak bisa dibatalkan (checkpoint tetap bisa dilanjutkan/diulangi)' })
        return send(res, 200, pubTask(orig))
      }
      if (['running', 'queued'].includes(orig.status))
        return send(res, 409, { error: 'tugas masih jalan/antre di lane ' + orig.lane + ' — checkpoint-nya hidup, tunggu selesai atau Stop dulu' })
      if (!['failed', 'interrupted', 'cancelled'].includes(orig.status))
        return send(res, 409, { error: 'tugas status ' + orig.status + ' tidak perlu dilanjutkan' })
      const liveChild = tasks.find((x) => x.resumedFrom === orig.id && ['running', 'queued'].includes(x.status))
      if (liveChild) return send(res, 409, { error: 'checkpoint ini sudah dilanjutkan dan masih jalan (id ' + liveChild.id + ')' })
      if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, agent tidak bisa dihubungi sekarang' })
      const cp = checkpointOf(orig)
      const mode = ['team', 'Muse', 'jcode', 'opencode'].includes(orig.mode) ? orig.mode : orig.lane
      let prompt
      if (action === 'retry') prompt = orig.prompt
      else {
        const lastSteps = (orig.steps || []).slice(-6)
          .map((st, i) => (i + 1) + '. [' + st.who + '] ' + snip(st.text, 220)).join('\n')
        prompt = '[LANJUTKAN DARI CHECKPOINT KRUM id=' + orig.id + '] Owner memilih ' +
          '"Lanjutkan dari checkpoint" di app setelah tugas sebelumnya ' + cp.phase + '.\n' +
          'Perintah asli owner: ' + snip(orig.prompt, 1200) + '\n' +
          'Ringkasan checkpoint (fase ' + cp.phase + ', ' + cp.stepCount + ' langkah):\n' +
          (lastSteps || '(belum ada langkah tercatat)') + '\n' +
          'Error terakhir: ' + (cp.lastError || '-') + '\n' +
          'Instruksi: VERIFIKASI dulu ringkasan di atas terhadap keadaan nyata ' +
          '(file/status/versi) sebelum melanjutkan — jangan percaya checkpoint mentah, ' +
          'jangan ulang bagian yang sudah beres, jangan auto-merge/rilis publik. ' +
          'Lanjutkan sisa pekerjaannya, lalu laporkan ringkasan perubahan + bukti verifikasi.'
      }
      const child = createTask(orig.lane, prompt.slice(0, orig.lane === 'Muse' ? 3000 : 1800),
        mode, orig.model || null, orig.models || null,
        { sessionId: orig.sessionId || null, resumedFrom: orig.id, checkpointAction: action })
      orig.resumedBy = child.id; orig.updatedAt = Date.now(); save()
      send(res, 202, pubTask(child))
    })
    return
  }
  const cm = route.match(/^\/task\/([A-Za-z0-9_-]+)\/cancel$/)
  const lm = route.match(/^\/lane\/(Muse|jcode|opencode)\/stop$/)
  if ((cm || lm) && req.method === 'POST') {
    if (rateLimited(ip, 'task', 20)) return send(res, 429, { error: 'rate limit (20/menit)' })
    req.resume()
    req.on('end', () => {
      if (cm) {
        const t = tasks.find((x) => x.id === cm[1])
        if (!t) return send(res, 404, { error: 'tugas tidak ketemu' })
        const did = cancelTask(t, 'owner')
        return send(res, 200, { ok: true, cancelled: did, task: pubTask(t) })
      }
      const lane = lm[1]
      const targets = tasks.filter((t) => t.lane === lane && (t.status === 'running' || t.status === 'queued'))
      // Stop per lane: batalkan yang jalan + antreannya di lane itu saja.
      const cancelled = targets.filter((t) => cancelTask(t, 'owner')).map((t) => t.id)
      send(res, 200, { ok: true, lane, cancelled, presence: laneStatus() })
    })
    return
  }
  const m = route.match(/^\/task\/([A-Za-z0-9_-]+)$/)
  if (m && req.method === 'GET') {
    const t = tasks.find((x) => x.id === m[1])
    return t ? send(res, 200, pubTask(t)) : send(res, 404, { error: 'tugas tidak ketemu' })
  }
  if (route === '/task' && req.method === 'POST') {
    if (rateLimited(ip, 'task', 10)) return send(res, 429, { error: 'rate limit tugas (10/menit)' })
    // Body teks kecil; dengan foto base64 maks ~8 MB + overhead JSON.
    const chunks = []; let bodyBytes = 0; let tooBig = false
    req.on('data', (d) => {
      bodyBytes += d.length
      if (bodyBytes > 9 * 1024 * 1024) { if (!tooBig) { tooBig = true; send(res, 413, { error: 'body terlalu besar (foto maks 6 MB)' }) } req.destroy(); return }
      chunks.push(d)
    })
    req.on('end', () => {
      if (tooBig) return send(res, 413, { error: 'body terlalu besar (foto maks 6 MB)' })
      let o; try { o = JSON.parse(Buffer.concat(chunks).toString('utf8')) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const mode = ['team', 'Muse', 'jcode', 'opencode'].includes(o.mode) ? o.mode : null
      // Cap 3000: konteks Krum (~900 char) + prompt harus muat batas 4000 agent-bridge.
      let prompt = String(o.prompt || '').trim().slice(0, 3000)
      const hasImage = o.image != null
      if (!mode || (!prompt && !hasImage)) return send(res, 400, { error: 'mode (team|Muse|jcode|opencode) + prompt (atau foto) wajib' })
      if (hasImage && mode !== 'team' && mode !== 'Muse') {
        return send(res, 400, { error: 'foto hanya bisa ke mode Tim penuh / Muse (ketua yang melihat gambar; jcode/opencode di VPS agent tidak memegang file-nya)' })
      }
      let image = null
      if (hasImage) {
        image = decodeImage(o.image)
        if (image.error) return send(res, 400, { error: image.error })
        if (!prompt) prompt = '(foto tanpa caption — lihat gambarnya dan jelaskan / tanggapi)'
      }
      // Model per agent: mode jcode/opencode pakai `model`; mode team
      // pakai `models:{jcode,opencode}` buat delegasi ketua. Muse
      // tidak punya picker (model ikut akun) — model buat Muse ditolak
      // jujur, bukan diam-diam diabaikan.
      let model = null; let models = null
      if (mode === 'jcode' || mode === 'opencode') {
        if (o.model) { model = cleanModel(o.model); if (!model) return send(res, 400, { error: 'nama model tidak valid' }) }
      } else if (mode === 'team') {
        models = {}
        for (const l of ['jcode', 'opencode']) {
          if (o.models?.[l]) { const m = cleanModel(o.models[l]); if (!m) return send(res, 400, { error: 'nama model ' + l + ' tidak valid' }); models[l] = m }
        }
        if (!Object.keys(models).length) models = null
      } else if (o.model || o.models) {
        return send(res, 400, { error: 'Muse tidak punya pilihan model, modelnya mengikuti akun Muse' })
      }
      if (!pipeAlive()) return send(res, 503, { error: 'pipa ke VM putus, agent tidak bisa dihubungi sekarang' })
      const lane = mode === 'team' ? 'Muse' : mode
      let sessionId = null
      if (o.sessionId) {
        sessionId = String(o.sessionId).slice(0, 64)
        const rec = convSessions.find((x) => x.id === sessionId)
        if (rec && (rec.lane !== lane || rec.mode !== mode)) {
          return send(res, 400, { error: 'sessionId itu sesi lane/mode lain (' + rec.mode + '), sesi per lane tidak bisa dicampur' })
        }
      }
      // Dedupe ack lokal (v1.8.6): kirim ulang / retry jaringan
      // dengan clientMsgId sama = tugas yang sama, bukan tugas baru.
      let clientMsgId = null
      if (o.clientMsgId != null) {
        clientMsgId = String(o.clientMsgId)
        if (!/^[A-Za-z0-9_-]{8,64}$/.test(clientMsgId))
          return send(res, 400, { error: 'clientMsgId tidak valid' })
        const dup = tasks.find((t) => t.clientMsgId === clientMsgId)
        if (dup) {
          if (dup.lane !== lane || dup.mode !== mode)
            return send(res, 409, { error: 'clientMsgId sudah dipakai tugas lane/mode lain' })
          return send(res, 200, { ...pubTask(dup), deduped: true })
        }
      }
      let attachment = null
      if (image) {
        try { attachment = saveImage(image) } catch (e) { return send(res, 500, { error: 'gagal menyimpan foto di gateway: ' + e.message }) }
      }
      const task = createTask(lane, prompt, mode, model, models,
        { ...(sessionId ? { sessionId } : {}), ...(clientMsgId ? { clientMsgId } : {}) }, attachment)
      send(res, 202, pubTask(task))
    })
    return
  }
  send(res, 404, { error: 'route tidak ada' })
})
// Checkpoint resume: arm ulang pantau tugas running + dispatch
// antrean per lane sesudah restart gateway (tanpa kirim ulang).
for (const t of tasks) if (t.status === 'running') {
  step(t, 'Krum', 'Gateway restart — lanjut mantau tugas ini dari checkpoint (tidak dikirim ulang).')
  try { t.lane === 'Muse' ? runClaude(t, true) : runAgent(t, true) }
  catch (e) { finishTask(t, 'failed', null, String(e.message || e)) }
}
for (const lane of LANES) pumpLane(lane)
server.listen(PORT, '127.0.0.1', () => console.log(`krum-gateway 127.0.0.1:${PORT} bot=${BOT_DIR}`))
