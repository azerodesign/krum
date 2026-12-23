// Test simulasi Krum gateway v1.8.6 (panel checkpoint buka-tutup di
// app; gateway: antrean per lane jelas + Stop per lane + dedupe ack
// lokal clientMsgId). Gateway dijalankan sebagai child process di
// port acak dengan state + BOT_DIR sementara — TIDAK menyentuh
// gateway live/data live. Agent asli tidak ada: tugas pertama lane
// tetap "running" menunggu agent-res yang tidak pernah datang
// (timeout lane 300 dtk, test selesai jauh sebelum itu), tugas
// berikutnya antre — persis kondisi antrean yang diuji.
// Jalankan: node gateway/test-v186.js
'use strict'
const { spawn } = require('child_process')
const fs = require('fs')
const os = require('os')
const path = require('path')

const TOKEN = 'test-token-v186-' + 'x'.repeat(24)
const PORT = 18000 + Math.floor(Math.random() * 2000)
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'krum-v186-test-'))
const botDir = path.join(tmp, 'bot')
fs.mkdirSync(path.join(botDir, 'database'), { recursive: true })
fs.writeFileSync(path.join(botDir, '.bridge-pipe-alive'), String(Date.now()))

let pass = 0, fail = 0
const check = (name, cond, extra) => {
  console.log((cond ? 'PASS' : 'FAIL') + ' ' + name + (extra ? ' — ' + extra : ''))
  cond ? pass++ : fail++
}
const api = async (method, p, body) => {
  const r = await fetch(`http://127.0.0.1:${PORT}${p}`, {
    method,
    headers: { Authorization: 'Bearer ' + TOKEN, 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  })
  return { status: r.status, json: await r.json().catch(() => ({})) }
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function main() {
  const gw = spawn(process.execPath, [path.join(__dirname, 'krum-gateway.js')], {
    env: {
      ...process.env,
      KRUM_PORT: String(PORT), KRUM_TOKEN: TOKEN, KRUM_BOT_DIR: botDir,
      KRUM_STATE: path.join(tmp, 'tasks.json'),
      KRUM_TEAM_STATE: path.join(tmp, 'team.json'),
      KRUM_PROPOSALS_STATE: path.join(tmp, 'proposals.json'),
      KRUM_DEV_STATE: path.join(tmp, 'devtasks.json'),
      KRUM_SESSIONS_STATE: path.join(tmp, 'sessions.json'),
    },
    stdio: ['ignore', 'pipe', 'pipe'],
  })
  let gwLog = ''
  gw.stdout.on('data', (d) => { gwLog += d })
  gw.stderr.on('data', (d) => { gwLog += d })
  try {
    for (let i = 0; i < 50; i++) {
      try { const h = await api('GET', '/health'); if (h.json.ok) break } catch {}
      await sleep(200)
    }
    const st0 = await api('GET', '/status')
    check('status v1.8.6 + localAck/laneQueueDetail',
      st0.json.version === '1.8.6' && st0.json.localAck === true && st0.json.laneQueueDetail === true,
      'version=' + st0.json.version)

    // (a) Antrean per lane: jcode sibuk (tugas 1 running), tugas 2-3
    // antre posisi 1-2; opencode tidak ikut antre.
    const j1 = await api('POST', '/task', { mode: 'jcode', prompt: 'tugas jcode satu', clientMsgId: 'cm-test-j1-0001' })
    const j2 = await api('POST', '/task', { mode: 'jcode', prompt: 'tugas jcode dua', clientMsgId: 'cm-test-j2-0002' })
    const j3 = await api('POST', '/task', { mode: 'jcode', prompt: 'tugas jcode tiga', clientMsgId: 'cm-test-j3-0003' })
    const o1 = await api('POST', '/task', { mode: 'opencode', prompt: 'tugas opencode satu', clientMsgId: 'cm-test-o1-0004' })
    check('POST /task jcode pertama diterima', j1.status === 202 && !!j1.json.id, 'status=' + j1.status)
    check('tugas jcode berikutnya antre (queued)',
      j2.json.status === 'queued' && j3.json.status === 'queued',
      `j2=${j2.json.status} j3=${j3.json.status}`)
    check('lane opencode jalan sendiri, tidak ikut antre jcode',
      o1.json.status === 'running', 'o1=' + o1.json.status)
    const st1 = await api('GET', '/status')
    const qj = st1.json.lanes.jcode.queuedTasks || []
    check('/status queuedTasks jcode posisi 1,2 urut FIFO',
      st1.json.lanes.jcode.queued === 2 && qj.length === 2 &&
      qj[0].id === j2.json.id && qj[0].position === 1 &&
      qj[1].id === j3.json.id && qj[1].position === 2,
      JSON.stringify(qj.map((q) => q.position)))
    check('/status opencode antre 0, currentTask = tugasnya',
      st1.json.lanes.opencode.queued === 0 &&
      st1.json.lanes.opencode.currentTask?.id === o1.json.id &&
      st1.json.lanes.opencode.currentTask?.status === 'running')
    check('/status Muse siap antre 0',
      st1.json.lanes.Muse.queued === 0 && (st1.json.lanes.Muse.queuedTasks || []).length === 0)

    // (b) Dedupe ack: clientMsgId sama -> tugas sama, deduped true.
    const dup = await api('POST', '/task', { mode: 'jcode', prompt: 'tugas jcode dua', clientMsgId: 'cm-test-j2-0002' })
    check('dedupe clientMsgId: id sama + deduped true',
      dup.status === 200 && dup.json.id === j2.json.id && dup.json.deduped === true,
      `status=${dup.status} id=${dup.json.id}`)
    const st2 = await api('GET', '/status')
    check('dedupe tidak menambah antrean', st2.json.lanes.jcode.queued === 2)
    const dupLane = await api('POST', '/task', { mode: 'opencode', prompt: 'salah lane', clientMsgId: 'cm-test-j2-0002' })
    check('clientMsgId sama beda lane ditolak 409', dupLane.status === 409, 'status=' + dupLane.status)

    // (d) Checkpoint v1.8.5 tidak regresi: GET /task/:id bawa
    // checkpoint terstruktur; resume tugas antre/jalan ditolak 409.
    const got = await api('GET', '/task/' + j2.json.id)
    check('GET /task/:id checkpoint{phase:antre,resumable:false}',
      got.json.checkpoint?.phase === 'antre' && got.json.checkpoint?.resumable === false,
      JSON.stringify(got.json.checkpoint))
    const res = await api('POST', '/task/' + j2.json.id + '/resume', { action: 'continue' })
    check('resume tugas masih antre ditolak 409 (anti dobel v1.8.5)',
      res.status === 409, 'status=' + res.status)

    // (c) Stop per lane: Stop jcode hanya membatalkan lane jcode;
    // opencode tetap jalan.
    const stop = await api('POST', '/lane/jcode/stop', {})
    check('POST /lane/jcode/stop ok', stop.status === 200, 'status=' + stop.status + ' ' + JSON.stringify(stop.json).slice(0, 120))
    await sleep(300)
    const st3 = await api('GET', '/status')
    check('sesudah Stop jcode: antrean jcode 0',
      st3.json.lanes.jcode.queued === 0 && (st3.json.lanes.jcode.queuedTasks || []).length === 0)
    const j2After = await api('GET', '/task/' + j2.json.id)
    const o1After = await api('GET', '/task/' + o1.json.id)
    check('tugas jcode antre jadi cancelled', j2After.json.status === 'cancelled', 'j2=' + j2After.json.status)
    check('tugas opencode TIDAK ikut berhenti', o1After.json.status === 'running', 'o1=' + o1After.json.status)
    check('checkpoint tugas cancelled resumable (aksi Lanjutkan/Ulangi/Batalkan app)',
      j2After.json.checkpoint?.resumable === true && j2After.json.checkpoint?.phase === 'dibatalkan',
      JSON.stringify(j2After.json.checkpoint))
  } finally {
    gw.kill('SIGKILL')
    fs.rmSync(tmp, { recursive: true, force: true })
  }
  console.log(`\n${pass} PASS, ${fail} FAIL`)
  if (fail) { console.log('gateway log:\n' + gwLog.slice(-2000)); process.exit(1) }
}
main().catch((e) => { console.error('test error:', e); process.exit(1) })
