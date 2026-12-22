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
// KRUM_BOT_DIR (~/muse2bot), KRUM_STATE (tasks.json di samping file ini).
//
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

const PORT = Number(process.env.KRUM_PORT) || 7643
const TOKEN = process.env.KRUM_TOKEN || ''
const BOT_DIR = process.env.KRUM_BOT_DIR || path.join(os.homedir(), 'muse2bot')
const STATE_FILE = process.env.KRUM_STATE || path.join(__dirname, 'tasks.json')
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
const VERSION = '1.5.0'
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

let tasks = []
try { tasks = JSON.parse(fs.readFileSync(STATE_FILE, 'utf8')) } catch {}
// Tugas yang kepotong restart gateway: tandai jujur, jangan pura-pura jalan.
for (const t of tasks) if (t.status === 'running' || t.status === 'queued') {
  t.status = 'failed'; t.error = 'gateway restart saat tugas jalan — kirim ulang'; t.updatedAt = Date.now()
}
function save() {
  tasks = tasks.slice(-100)
  const tmp = STATE_FILE + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(tasks), { mode: 0o600 })
  fs.renameSync(tmp, STATE_FILE)
}
save()

const readJsonl = (f) => { try { return fs.readFileSync(f, 'utf8').split('\n').filter(Boolean).map((l) => { try { return JSON.parse(l) } catch { return null } }).filter(Boolean) } catch { return [] } }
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
  const busy = (lane) => tasks.some((t) => t.lane === lane && (t.status === 'running' || t.status === 'queued'))
  const mk = (lane, detail) => ({
    state: !alive ? 'offline' : busy(lane) ? 'working' : 'ready',
    detail: !alive ? 'pipa VM putus (bridge-ssh mati?)' : detail,
  })
  return {
    Muse: mk('Muse', 'watcher Muse via antrean SUPERMUSEBOT'),
    jcode: mk('jcode', agentLanes.jcode?.busy ? 'lagi kerja (bridge)' : 'jcode di VPS agent via bridge VM'),
    opencode: mk('opencode', agentLanes.opencode?.busy ? 'lagi kerja (bridge)' : 'opencode di VPS agent via bridge VM'),
    pipeAlive: alive,
  }
}

function step(task, who, text) {
  task.steps.push({ who, text: String(text).slice(0, 4000), ts: Date.now() })
  task.updatedAt = Date.now(); save()
}

function runClaude(task) {
  const item = {
    id: task.id, sessionId: 'krum', chatId: 'krum', sender: 'krum-owner',
    text: task.wrappedPrompt, ts: Date.now(), status: 'pending',
    isOwner: true, internal: true, krum: true,
  }
  appendJsonl(F.queue, item)
  step(task, 'Muse', 'Perintah masuk antrean Muse (ketua tim), nunggu watcher…')
  const seenProg = new Set()
  const deadline = Date.now() + TIMEOUT_MS.Muse
  const timer = setInterval(() => {
    for (const r of readJsonl(F.outbox)) {
      if (r.id === task.id && (r.answer || r.text)) {
        clearInterval(timer)
        task.status = 'done'; task.result = String(r.answer || r.text).slice(0, 20000)
        step(task, 'Muse', task.result); save(); return
      }
      if (String(r.id).startsWith(task.id + '-prog') && !seenProg.has(r.id) && (r.answer || r.text)) {
        seenProg.add(r.id); step(task, 'Muse', String(r.answer || r.text))
      }
    }
    if (Date.now() > deadline) {
      clearInterval(timer); task.status = 'failed'
      task.error = 'Muse tidak menjawab dalam 15 menit (watcher sibuk/mati?)'
      step(task, 'Muse', task.error); save()
    }
  }, 2000)
}

function runAgent(task) {
  const reqId = task.id
  appendJsonl(F.agentReq, {
    id: reqId, ts: Date.now(),
    payload: { lane: task.lane, task: task.prompt, purpose: 'command', timeoutSec: 240, ...(task.model ? { model: task.model } : {}) },
  })
  step(task, task.lane, `Perintah diteruskan ke ${task.lane} di VPS agent${task.model ? ' (model ' + task.model + ')' : ' (model default server)'}…`)
  let lastPreview = ''
  const deadline = Date.now() + TIMEOUT_MS[task.lane]
  const timer = setInterval(() => {
    const prog = readJsonl(F.agentProg).filter((r) => r.id === reqId).pop()
    if (prog?.preview && prog.preview !== lastPreview) {
      lastPreview = prog.preview
      step(task, task.lane, '… ' + prog.preview.replace(/__AGENT_EXIT__\d+/g, '').trim())
    }
    const hit = readJsonl(F.agentRes).find((r) => r.id === reqId)
    if (hit) {
      clearInterval(timer)
      if (hit.ok) {
        task.status = 'done'; task.result = String(hit.result?.text || '').slice(0, 20000)
        step(task, task.lane, task.result || '(selesai tanpa teks)')
      } else {
        task.status = 'failed'; task.error = String(hit.error || 'agent gagal').slice(0, 500)
        step(task, task.lane, 'Gagal: ' + task.error)
      }
      save(); return
    }
    if (Date.now() > deadline) {
      clearInterval(timer); task.status = 'failed'
      task.error = `${task.lane} tidak menjawab dalam 5 menit`
      step(task, task.lane, task.error); save()
    }
  }, 1500)
}

function createTask(lane, prompt, mode, model, models) {
  const id = 'krum' + Date.now().toString(36) + crypto.randomBytes(3).toString('hex')
  const task = {
    id, lane, mode, prompt, model: model || null, models: models || null, status: 'running',
    steps: [], result: null, error: null,
    createdAt: Date.now(), updatedAt: Date.now(),
  }
  if (lane === 'Muse') {
    task.wrappedPrompt =
      '[KRUM — perintah owner Wildan dari app Krum di HP, BUKAN WhatsApp. ' +
      'Jawab lewat outbox item ini seperti biasa; jawaban dibaca app Krum, ' +
      'tidak dikirim ke WA. ' +
      (mode === 'team'
        ? 'Kamu KETUA TIM: pecah tugas, delegasikan bagian implementasi ke jcode/opencode ' +
          'lewat `node queue-tool.js agent-ask <jcode|opencode> ' +
          (models?.jcode || models?.opencode
            ? '--model <model pilihan owner: jcode=' + (models.jcode || 'default') + ', opencode=' + (models.opencode || 'default') + '> '
            : '') +
          '\'<subtugas>\'` bila cocok (pakai --model sesuai lane kalau owner memilih model di atas, jangan ganti), ' +
          'verifikasi hasil mereka, lalu satu laporan rapi menyebut siapa mengerjakan apa. ' +
          'Kalau lane anggota gagal, kerjakan sendiri dan bilang jujur.'
        : 'Kerjakan sendiri sebagai Muse.') +
      ']\n\n' + prompt
  }
  tasks.push(task); save()
  try { lane === 'Muse' ? runClaude(task) : runAgent(task) }
  catch (e) { task.status = 'failed'; task.error = String(e.message || e); save() }
  return task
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
const pubTask = (t) => ({
  id: t.id, lane: t.lane, mode: t.mode, prompt: t.prompt, model: t.model || null,
  models: t.models || null, status: t.status,
  steps: t.steps, result: t.result, error: t.error,
  createdAt: t.createdAt, updatedAt: t.updatedAt,
})

const server = http.createServer((req, res) => {
  const ip = req.headers['x-forwarded-for']?.split(',')[0]?.trim() || req.socket.remoteAddress || '?'
  const url = new URL(req.url, 'http://x')
  const route = url.pathname.replace(/^\/krum(?=\/|$)/, '') || '/'
  if (rateLimited(ip, 'all', 120)) return send(res, 429, { error: 'rate limit' })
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
    return send(res, 200, { ok: true, lanes: laneStatus(), ts: Date.now() })
  }
  if (route === '/sessions' && req.method === 'GET') {
    return send(res, 200, {
      sessions: [...tasks].reverse().slice(0, 50).map((t) => ({
        id: t.id, lane: t.lane, mode: t.mode, title: t.prompt.slice(0, 80),
        model: t.model || null, status: t.status, updatedAt: t.updatedAt,
        preview: String(t.result || t.error || t.steps?.at(-1)?.text || '').replace(/\s+/g, ' ').slice(0, 140),
      })),
    })
  }
  const m = route.match(/^\/task\/([A-Za-z0-9_-]+)$/)
  if (m && req.method === 'GET') {
    const t = tasks.find((x) => x.id === m[1])
    return t ? send(res, 200, pubTask(t)) : send(res, 404, { error: 'tugas tidak ketemu' })
  }
  if (route === '/task' && req.method === 'POST') {
    if (rateLimited(ip, 'task', 10)) return send(res, 429, { error: 'rate limit tugas (10/menit)' })
    let body = ''
    req.on('data', (d) => { body += d; if (body.length > 16384) req.destroy() })
    req.on('end', () => {
      let o; try { o = JSON.parse(body) } catch { return send(res, 400, { error: 'JSON tidak valid' }) }
      const mode = ['team', 'Muse', 'jcode', 'opencode'].includes(o.mode) ? o.mode : null
      const prompt = String(o.prompt || '').trim().slice(0, 4000)
      if (!mode || !prompt) return send(res, 400, { error: 'mode (team|Muse|jcode|opencode) + prompt wajib' })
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
      const task = createTask(lane, prompt, mode, model, models)
      send(res, 202, pubTask(task))
    })
    return
  }
  send(res, 404, { error: 'route tidak ada' })
})
server.listen(PORT, '127.0.0.1', () => console.log(`krum-gateway 127.0.0.1:${PORT} bot=${BOT_DIR}`))
