# Krum

**Satu perintah, satu tim AI yang kerja bareng.**

Krum adalah aplikasi Android untuk mengendalikan tim coding agent dari HP.
Kamu kasih satu perintah, **Muse jadi ketua tim** yang memecah tugas,
membagi kerjaan, dan memverifikasi hasil — sementara **jcode** dan
**opencode** jadi anggota yang mengerjakan. Kamu tinggal pantau progres,
review diff, lalu approve atau reject.

Identitasnya **monogram K** elegan (stem + leg ivory, arm ember-orange)
di atas hitam obsidian. Maskot pendukungnya **Kumi** yang memimpin kru-nya.

![Brand preview Krum v1.7.0](docs/branding/krum-v1.7.0-brand-preview.png)

"> **Status v1.9.0: dirilis** (versionCode 19, atas perintah owner —
> markdown pesan belum ada + tool UI jelek) — dua upgrade:
> (1) **markdown asli di pesan agent**: heading, bold/italic/coret,
> list + checkbox, quote, tabel (scroll horizontal), link tappable
> (http/https/mailto), code block monospace berlabel bahasa +
> tombol **Salin**, inline code, mention @ tetap ter-highlight.
> Parser native tanpa library baru, aman teks partial/streaming
> (fence belum tertutup tetap code block, delimiter belum lengkap
> tampil literal, HTML tidak dieksekusi).
> (2) **tool-use UI baru**: langkah aktivitas jadi kartu tool per
> jenis (Terminal/Baca file/Edit file/Cari di kode/Web/Diff/
> Delegasi/Rencana/Minta izin/Antrean) dengan ikon + nama
> manusiawi, status **Jalan/Sukses/Gagal** beranimasi halus,
> argumen monospace yang bisa di-expand, durasi dari timestamp
> langkah asli, rel timeline, grup tugas jalan auto-expand
> (bisa ditutup manual), kartu Diff nyambung tombol ke tab Diff.
> Dark obsidian + ember hemat, tanpa gradient ngejreng. Basis
> v1.8.9 utuh, signing stabil. Belum dites di HP fisik.
>
> **Status v1.8.9: dirilis** (versionCode 18, atas perintah owner
> "gas update"; slot v1.8.8 terpakai rilis Diff/Approve asli) —
> tiga upgrade owner:
> (1) **animasi smooth + interaktif**: transisi layar/tab spring+fade
> searah urutan tab, item chat masuk stagger ringan sekali per item,
> tombol/chip/pill press scale, blob agent interaktif (tap = squash
> spring + label nama/peran sebentar), panel checkpoint + trace
> expand/collapse animasi dengan chevron berputar, ikon tab terpilih
> membesar halus. Reduce-motion sistem (animator scale 0) dihormati;
> tidak ada loop animasi baru — napas blob hanya saat lane kerja.
> (2) **mention @** di composer: ketik `@` muncul daftar Muse
> (ketua), jcode, opencode, Kumi, tim/semua; pilih menyisip `@nama`
> dengan highlight di draft + chip mention aktif (tap chip = cabut);
> bubble terkirim men-highlight mention. Routing **nyata** lewat
> jalur mode/lane existing: `@jcode`/`@opencode`/`@Muse`
> mengarahkan tugas ke lane itu (mode UI ikut pindah, ada catatan
> lane), `@tim`/`@semua` atau beberapa lane sekaligus ke Tim penuh,
> `@kumi` penanda visual saja (maskot, mode aktif tetap). Teks
> `@nama` ikut terkirim apa adanya dan konteks gateway menjelaskan
> semantiknya ke agent. Foto + mention lane anggota ditolak jujur
> (foto tetap hanya Tim/Muse).
> (3) **logo upgrade**: launcher squircle glossy orange-obsidian
> (glow ember berlapis, panel hairline, gloss diagonal, underline
> ember), monogram K stem+leg ivory arm ember dua nada + knob blob
> Kumi bermata putih di ujung arm; monochrome siluet sama buat
> themed icon; `ic_krum_logo`/`ic_krum_mark` diselaraskan; legacy
> `mipmap-xxxhdpi/ic_launcher.png` digenerate ulang. Semua pure
> vector (selain legacy PNG), preview
> `docs/branding/krum-v1.8.8-logo-preview.png` (sumber SVG di
> sebelahnya) sudah dirender sharp dan dilihat, termasuk 48/24/16px.
> Basis v1.8.8 (avatar blob v1.8.7 + diff terstruktur gateway)
> dipertahankan; identitas orange/obsidian, signing stabil,
> attachment foto tidak berubah. Belum dites di HP fisik.
>
> **Status v1.8.7: dirilis** (tag v1.8.7, versionCode 16, atas
> perintah owner — avatar blob per agent yang sempat belum jadi
> update) — tiap agent punya blob lembut glowing sendiri, beda
> bentuk+warna+ekspresi, mata putih simpel: **Muse** kubah
> ember-orange knob ketua mata tenang, **jcode** lebar-ceper kuning
> emas jambul runcing wink+grin, **opencode** kotak-membulat
> sage-green mata pipih fokus, **Kumi** bulat rose-pink kuping nub
> mata bahagia, mode **Tim** trio blob Muse di depan. Terpasang di
> daftar tim, header chat + pill mode, bubble agent, indikator kerja
> (blob bernapas halus saat lane-nya kerja, diam saat idle), status
> lane Rencana & antrean, daftar sesi + thread tim, model picker,
> dan pairing. Digambar native Compose Canvas (tanpa aset gambar).
> Fungsionalitas v1.8.6 utuh; signing stabil tidak berubah; belum
> dites di HP fisik.
>
> **Status v1.8.6: dirilis** (tag v1.8.6, versionCode 15, atas
> perintah owner) — panel checkpoint riwayat buka-tutup default
> ringkas (aksi Lanjutkan/Ulangi/Batalkan tetap selalu tampil);
> antrean dikelompokkan per lane dengan Stop per lane yang hanya
> menghentikan lane itu (Tim/Muse satu lane Muse); ack lokal
> instan juga saat perintah antre (bubble tampil sekarang, task
> yang sama lanjut saat dispatch, chip ANTRE LOKAL/MENGIRIM/
> TERKIRIM) + rekonsiliasi dedupe langkah/task saat ack & steps
> gateway balik. Identitas orange/obsidian + attachment foto
> tidak berubah. Gateway v1.8.6 (dedupe `clientMsgId` + detail
> antrean per lane di `/status` + posisi antre per tugas +
> tolak usulan versi sama yang masih pending/kerja/audit)
> sudah di-deploy ke VPS bot atas approve owner, health OK;
> app tetap jalan lawan gateway lama (field baru kosong =
> jujur, dedupe lokal tetap berlaku). Dirilis di GitHub Releases
> (tag v1.8.6) atas perintah owner; belum dites di HP fisik.

> **Status v1.8.5: Checkpoint & pemulihan otomatis sesi agent** —
> usulan tim (spec jcode) yang diapprove owner ("approve gas"),
> melengkapi checkpoint v1.8.4: tiap fase tugas jadi checkpoint
> terstruktur persisten (gateway + app: fase, stempel, langkah +
> error terakhir). Kartu checkpoint di chat menampilkan progres +
> error terakhir + ringkasan langkah terakhir buat dinilai sebelum
> lanjut, dengan aksi **Lanjutkan dari checkpoint** (agent wajib
> verifikasi ringkasan perubahan terhadap keadaan nyata dulu),
> **Ulangi**, dan **Batalkan** (`POST /task/:id/resume`, anti dobel
> 409 kalau tugas/lanjutannya masih jalan, sesi per lane
> dipertahankan). Checkpoint aman saja: tanpa auto-merge/rilis
> publik. Signing stabil, updater, attachment foto tidak berubah.
>
> **Status v1.8.4: dirilis** — sesi + antrean **per lane** terpisah
> (keluhan owner: chat jcode ikut antre saat Muse kerja): status
> kerja, antrean lokal, dan sesi percakapan per lane/mode (Tim/Muse
> = lane Muse; jcode & opencode jalan paralel), tombol **Stop per
> lane** membatalkan tugas jalan + antrean lane itu saja, tombol
> **Sesi baru** per lane (sesi lama tetap di tab Sesi), **delegasi
> wajib ketua Muse** di konteks gateway (pecah + delegasi ke
> jcode/opencode, Muse koordinasi/verifikasi), dan checkpoint:
> tugas yang masih jalan lanjut dipantau saat app dibuka lagi +
> gateway restart tidak membunuh tugas segar. Basisnya termasuk
> draft kecepatan lokal di atas v1.8.3 (ack instan, cache presence,
> polling adaptif foreground-only, timeout/retry dipangkas).
> Dirilis di GitHub Releases (tag v1.8.4, versionCode 13) atas
> persetujuan owner; belum dites di HP fisik.
>
> **Status v1.8.3: dirilis** — polling adaptif
> biar respons kerasa lebih cepat: pantau tugas gateway di dalam app
> 1 detik untuk 10 putaran pertama, lalu 2 detik, dan 3 detik setelah
> tugas jalan >2 menit (total pantau tetap ~16 menit; retry error
> jaringan tetap 6 detik). Notifikasi kerja tim polling 8 detik saat
> ada sesi running/queued, 20 detik saat standby. Dirilis di GitHub Releases (tag v1.8.3) atas persetujuan owner;
> belum dites di HP fisik.
>
> **Draft lokal lanjutan (belum dirilis, di atas basis v1.8.3):**
> ack instan saat kirim prompt (pesan + status mengirim/terkirim
> tampil optimistis), cache presence/sesi terakhir tampil instan
> saat app dibuka lalu refresh di belakang, polling presence
> adaptif foreground-only (5 detik saat tugas aktif, 20 detik idle,
> berhenti saat background, lanjut+refresh saat foreground) tanpa
> request tumpang tindih, check gateway paralel + data berat
> (models/team/thread) maks 1x/menit, timeout/retry dipangkas
> (connect 6 detik, GET 8 detik, POST kecil 15 detik, retry maks
> 3x jeda 0,4/1,0 detik; upload foto tetap 60 detik), retry pantau
> tugas 2/4/6 detik. APK lokal `krum-v1.8.3.apk` (versionCode 12)
> hasil draft ini BEDA isi dari rilis v1.8.3 — rilis ulang butuh
> keputusan owner (kemungkinan bump versi), belum dites HP fisik.
>
> **Status v1.8.2: notifikasi kerja tim + polling tahan putus** —
> foreground service polling status tugas gateway tiap 15 detik
> (setelah pairing): notifikasi ongoing menunjukkan siapa yang lagi
> kerja (Muse ketua / jcode / opencode / tim) + tahap terakhirnya,
> dan notifikasi terpisah muncul sekali saat tugas selesai/gagal
> (tap membuka tab Sesi). Izin notifikasi Android 13+ diminta lagi
> sekali buat fitur ini. Kode pairing sekarang bisa diminta dari bot
> WA: owner ketik `.kodekrum` (owner-only; di grup kode dikirim via
> DM, tidak tampil di grup). Polling tugas di dalam app juga tahan
> putus jaringan sesaat: error jaringan tidak lagi menandai tugas
> gagal, app menyambung lagi otomatis (tugas tetap jalan di gateway).
> Sekalian gabung panel **Update Tim** dari jalur dev (kartu Pembaruan,
> di bawah Usulan Update tim): owner minta tim mengembangkan Krum
> sendiri (fitur/fix/update terstruktur via gateway `/dev/tasks`),
> status antre/kerja/verifikasi/siap rilis/gagal, riwayat versi +
> status build terakhir, approve/reject owner (approve hanya
> menyiapkan branch/PR + release draft). Gateway kini melayani
> `/proposals` + `/dev/*` sekaligus.
>
> **Status v1.8.1: fix crash v1.8.0 (app tidak bisa dibuka)** —
> library (`META-INF/services` coroutines `MainDispatcherFactory`
> + `kotlin_builtins`) yang biasanya ikutkan Gradle; Compose
> butuh `Dispatchers.Main` saat startup jadi langsung crash.
> `build-manual.sh` sekarang mengemas resource itu, menggabungkan
> meta-data provider `androidx.startup` (ProcessLifecycle +
> ProfileInstaller yang sebelumnya hilang dari manifest), dan
> menyalin `appComponentFactory`. Pengguna v1.8.0 yang crash:
> download APK v1.8.1 lalu install menimpa (tanpa uninstall,
> data tetap); updater dalam app tidak bisa dipakai dari versi
> yang crash. Fitur sama dengan v1.8.0 di bawah.
>
> **Status v1.8.0: tim bisa update + mengembangkan Krum sendiri,
> mulus dari dalam app** — kartu **Usulan Update tim** (tab Pairing):
> tim audit + mengajukan usulan terstruktur (judul/alasan/rencana/
> risiko) yang muncul di app, owner tap **Approve/Reject**; approve =
> tugas gateway nyata ke Muse ketua (delegasi jcode/opencode),
> progress tampil, hasil (ringkasan diff/CI/versi draft) balik ke
> app buat owner nilai. **Guardrail keras: tidak ada rilis publik/
> tag/merge main otomatis** — hasil akhir selalu draft/usulan, rilis
> + install keputusan owner via updater in-app, signing stabil
> v1.5.0+ tidak diganti. Attachment foto kini gabung di basis
> orange/obsidian (sebelumnya jalur terpisah). Gateway v1.8.0:
> `GET/POST /proposals`, `POST /proposals/request`,
> `POST /proposals/:id/approve|reject` (store `proposals.json`).
>
> **Status v1.7.0 (BIG UPDATE rebranding + redesign): SEMUA lane TERHUBUNG ASLI** via **krum-gateway**
> (satu pintu HTTPS token-gated di VPS bot): **Muse** ketua via
> antrean watcher SUPERMUSEBOT, **jcode** + **opencode** anggota via
> bridge VM ke VPS agent. Mode Tim penuh / Muse / jcode / opencode
> semua mengirim perintah beneran dan menampilkan langkah + hasil
> agent. Terverifikasi E2E 2026-12-22 (health, auth ditolak tanpa
> token, prompt opencode OK, jcode OK, Muse OK). Tanpa pairing
> gateway, mode opencode direct (v1.1.0) tetap bisa dan mode lain
> simulasi berlabel **DEMO**. Build debug buat pemilik, belum
> produksi.

## Download

APK v1.8.7 (avatar blob per agent): **[krum-v1.8.7.apk](https://github.com/azerodesign/krum/releases/download/v1.8.7/krum-v1.8.7.apk)** — pengguna v1.5.0+ bisa update dari dalam app (kecuali v1.8.0 yang crash: install manual menimpa APK ini)
— semua rilis di [halaman Releases](https://github.com/azerodesign/krum/releases).
MinSdk 26 (Android 8.0+). Ini build debug untuk dicoba, bukan rilis produksi.

> **Naik ke v1.5.0 dari versi lama = manual, kemungkinan uninstall
> dulu.** Rilis ≤ v1.4.0 tanda tangannya beda-beda tiap build dan
> belum punya updater. Mulai v1.5.0 tanda tangan stabil (keystore
> yang sama terus) dan update berikutnya bisa dari dalam app.

## Konsep tim

| Anggota | Peran |
|---|---|
| **Muse** | Ketua tim — menerima perintah, memecah jadi tugas, assign ke anggota, verifikasi hasil, laporan akhir |
| **jcode** | Anggota — implementasi cepat |
| **opencode** | Anggota — implementasi / pengecekan |

Dua mode perintah:

- **Tim penuh** — perintah ke Muse, tim kerja paralel di lane
  masing-masing, hasil diverifikasi Muse, kamu terima satu laporan
  rapi + diff gabungan untuk approve/reject.
- **Langsung per anggota** — chat ke Muse, jcode, atau opencode
  satu-satu, kayak kontak biasa.

## Fitur

- **Notifikasi kerja tim (v1.8.2, polling adaptif draft v1.8.3)** —
  setelah pairing, foreground service memantau `GET /sessions`
  gateway tiap 8 detik saat ada yang kerja / 20 detik saat standby
  (v1.8.2: tetap 15 detik): notifikasi
  ongoing (prioritas rendah) berisi anggota yang lagi kerja + tahap
  terakhirnya (standby kalau tidak ada), notifikasi selesai/gagal
  sekali per tugas (termasuk yang selesai saat service sempat mati;
  riwayat lama tidak di-spam), tap membuka app/tab Sesi. Service
  berhenti sendiri kalau pairing dicabut; membuka app menghidupkan
  lagi pemantauan. Kode pairing: owner ketik `.kodekrum [menit]` ke
  bot WA (owner-only, kode 6 angka berlaku default 10 menit sekali
  pakai; di grup kode dikirim DM ke owner).
- **Usulan Update tim (v1.8.0)** — alur self-update tim di dalam
  app: **Minta usulan update** mengirim tugas audit ke Muse ketua
  (delegasi pengecekan jcode/opencode), ketua balas format
  terstruktur `JUDUL/ALASAN/RENCANA/RISIKO` yang di-parse gateway
  jadi kartu usulan `pending` di tab Pairing (tim juga bisa
  mengajukan langsung via `POST /proposals`). Owner **Approve**
  (dialog konfirmasi) = gateway membuat tugas nyata ke ketua
  mengerjakan usulan itu; kartu menampilkan progress langkah +
  status `working`, lalu hasil akhir `done` (ringkasan diff/CI/
  versi draft) buat dinilai owner, plus tombol **Lihat di Tugas**.
  **Reject** menutup usulan tanpa pengerjaan. Double-approve/reject
  usulan non-pending ditolak gateway (409). Guardrail: prompt
  approve + konteks gateway melarang rilis publik/tag/merge main
  otomatis; gateway tidak pegang kredensial GitHub; hasil selalu
  branch/PR/release **draft**, publikasi + install tetap owner.
- **Attachment foto (v1.8.0, gabung basis orange)** — lampirkan satu
  foto dari composer Tugas (photo picker Android, tanpa izin
  galeri), preview thumbnail + batal, caption opsional. Hanya mode
  **Tim penuh / Muse aja**: foto di-resize maks 2048px +
  re-encode di HP (EXIF/GPS terbuang), gateway memvalidasi magic
  bytes + maks 6 MB, menyimpan ke media-inbox, antrean Muse
  menyebut `[GAMBAR: path]` sehingga watcher membacanya di VM.
  Mode jcode/opencode langsung menolak jujur, foto tetap terlampir.

- **Rebranding + redesign (v1.7.0, big update)** — identitas utama
  **monogram K** vektor (stem + leg ivory hangat, arm ember-orange;
  terbaca di ukuran kecil, ada varian monochrome buat themed icon +
  mark kecil buat notifikasi) menggantikan logo maskot sebagai ikon
  app/splash/header; Kumi tetap maskot pendukung. Palet baru: hitam
  **obsidian** `#0B0908` + satu aksen **ember-orange elegant**
  `#E07A2F`/`#C75B12`, teks ivory/sand hangat, status semantik diredam
  (sage/merah bata/madu) — tanpa ungu/cyan, tanpa gradient/glow
  dekoratif, konsisten di Tim/Tugas/Sesi/Diff/Pairing, splash, dan
  notifikasi. Ikon UI digambar ulang satu family (24-grid, stroke
  1.8, round cap/join, outline — panduan skill icon-design), bukan
  emoji/campuran filled. Pola interface agent ala **shadcn AI
  Elements** diadaptasi native Compose: langkah agent jadi **Trace**
  seragam bisa dilipat (Reasoning/Tool/Plan/Subagent/Confirmation
  dengan timeline), **subagent card** per lane, **confirmation**
  approve/deny seragam (izin opencode, diff, approve update),
  **queue/plan** checklist (kartu Rencana & antrean di Tim + antrean
  bernomor di Tugas), **prompt input** rapi + **suggestion chips**,
  **model selector** chip netral. Fungsionalitas v1.6.0 utuh
  (gateway pairing, lane asli, updater, picker model). Sekalian
  blok thread tim yang nyasar di dialog model picker dipindah ke
  tab Sesi. Preview brand: `docs/branding/`.

- **Konteks Krum ke semua agent (v1.6.0)** — gateway menyuntikkan
  preamble konteks ke SETIAP lane di jalur aslinya (Muse via antrean
  watcher, jcode/opencode via agent-req, delegasi ketua via
  `queue-tool agent-ask --krum`): apa itu Krum, peran agent, Muse
  ketua, perintah dari owner Wildan lewat app (bukan WA), format
  laporan, dan aturan update. `GET /status` melaporkan
  `krumContext: true` + versi gateway; app menampilkannya di Tim &
  Pairing. Sebelumnya cuma Muse yang tahu — jcode menjawab
  "Krum yang mana?".
- **Update oleh tim, aman (v1.6.0)** — di kartu Pembaruan (tab
  Pairing): **Minta usulan update** mengirim tugas tim (audit +
  usulan terprioritas, bukan rilis); **Approve & siapkan** (dengan
  dialog konfirmasi) memerintahkan Muse menyiapkan branch/PR +
  release **draft** dengan CI hijau. Agent dilarang (di konteks
  gateway semua lane) push rilis publik/tag/merge main tanpa
  persetujuan eksplisit owner; publikasi final + install selalu
  keputusan owner lewat updater in-app. Batas jujur: ini gerbang
  persetujuan + aturan konteks, bukan sandbox teknis buat ketua
  (Muse memegang tooling owner di VM) — jcode/opencode di VPS agent
  tidak memegang kredensial GitHub Krum.
- **UX dirapikan (v1.6.0)** — chat Tugas per-mode (riwayat mode lain
  tidak nyampur), langkah aktivitas dilipat jadi satu baris
  expandable, header/composer ringkas (tombol lampiran mati
  dihapus), kartu anggota di Tim bisa ditap buat chat lane-nya,
  sesi demo disembunyikan setelah pairing, contoh diff dilipat,
  form pairing terlipat saat sudah terhubung, banner error gateway
  dengan Tes ulang di Tugas, ikon Tugas jadi bubble chat.

- **Tim (Beranda)** — kartu anggota; status ketiga lane dari gateway
  asli (siap/kerja/offline, diperbarui tiap 15 detik).
- **Model picker per agent (v1.5.0)** — jcode & opencode bisa dipilih
  modelnya (chip di kartu Tim + di atas composer Tugas; mode Tim =
  dua chip anggota). Daftar diambil dari gateway `GET /models`
  (kurasi RawRouter, diverifikasi dari `opencode models` + config
  jcode di VPS agent 2026-12-22; default `gpt-6.2-sol`), ada cari +
  model custom. Pilihan tersimpan di HP dan dikirim per tugas
  (`model` / `models{jcode,opencode}` mode tim → agent-bridge `-m`).
  **Muse tidak ada picker** — modelnya mengikuti akun Muse, di app
  cuma info. Terverifikasi E2E 2026-12-22: jcode `gpt-6-luna` OK,
  opencode `rawrouter/gpt-6-luna` OK, Muse OK.
- **Tugas (chat)** — layar chat beneran ala aplikasi pesan (pola UI
  OpenMausBot, Apache-2.0; kode ditulis sendiri, identitas Krum/Kumi
  dipertahankan): header kontak + status agent, pilihan lane pill,
  bubble perintah kanan, jawaban agent kiri ber-avatar, langkah
  tool/status jadi chip aktivitas yang bisa dibuka, indikator kerja
  berdenyut + timer, lompat ke pesan terbaru, salin hasil, ulangi
  perintah. Composer floating membulat yang tumbuh multiline, tombol
  kirim bundar panah-atas; saat agent kerja tombolnya jadi antre
  (perintah antre lokal, jalan otomatis setelah selesai — gateway
  belum punya steer/stop, jadi tidak dipalsukan; stop asli hanya di
  mode opencode direct yang memang punya abort). Semua mode **asli
  via gateway**; mode opencode direct tetap ada. Tombol lampiran (+) ada tapi jujur: backend gateway belum mendukung upload, jadi ditekan menampilkan penjelasan, bukan pura-pura bisa. Error DNS/jaringan di-retry otomatis dengan backoff (maks 4x; POST tugas hanya diulang kalau dipastikan belum terkirim) lalu error jujur.
- **Sesi** — daftar ala kontak: avatar lane + titik status, preview
  pesan terakhir asli dari gateway, model yang dipakai, waktu
  relatif, badge **unread** buat sesi selesai/gagal yang belum
  dibuka, cari + filter lane. Tap sesi gateway membuka
  chat-nya beneran (`GET /task/{id}`, lanjut polling kalau masih
  jalan); sesi opencode direct membuka diff asli.
- **Diff / Approve** — diff + approval izin asli dari opencode
  direct. Tugas via gateway hasilnya teks (belum diff terstruktur).
- **Updater dalam app (v1.5.0)** — cek GitHub Releases
  `azerodesign/krum` otomatis maks 1x/24 jam saat app dibuka +
  tombol **Cek update** manual di Pairing / Pengaturan. Kalau ada
  versi baru: banner + badge tab Pairing + notifikasi (kalau izin
  notifikasi diberikan), catatan rilis ditampilkan, **Download &
  install** mengunduh APK dengan progress, memverifikasi package
  `com.azerostudio.krum` + versionCode lebih tinggi + pin tanda
  tangan stabil, lalu membuka installer sistem (minta izin
  "install aplikasi tidak dikenal" bila belum ada). Error jaringan /
  asset tidak ada / versi sama ditampilkan jujur. Batas: updater
  baru bekerja mulai v1.5.0; versi lama naik manual.
- **Pairing / Pengaturan** — hubungkan pakai **kode pairing 6 angka
  sekali pakai** (ditukar otomatis jadi token permanen oleh gateway);
  token tersimpan **terenkripsi** di HP (Android Keystore), tidak
  pernah ditampilkan. Error 401 ada penjelasan sebab + tombol aksi
  (tes ulang / hapus token lama / minta kode baru).
- Dark theme Material 3 obsidian + ember-orange, Bahasa Indonesia.

## Cara hubungkan (gateway, semua lane)

Gateway sudah jalan di VPS bot sebagai systemd `krum-gateway`
(bind `127.0.0.1:7643`), diekspos Caddy HTTPS di
**`https://supermuse.kisora.tech/krum`** (token-gated, rate limit
120 req/menit/IP, maks 10 tugas/menit/IP).

1. Minta **kode pairing 6 angka** ke Muse/bot (atau buat sendiri di
   VPS bot: `cd ~/krum-gateway && node krum-gateway.js pair-code 10`
   — kode berlaku 10 menit, sekali pakai, maks 5x salah lalu hangus;
   kode baru membatalkan kode lama). **Kode ini bukan token.**
2. Di Krum tab **Pairing**: masukkan 6 angka itu, tap **Hubungkan
   dengan kode ini**. App menukar kode ke gateway (`POST /pair`),
   token permanen dibuatkan otomatis + tersimpan **terenkripsi** di
   HP. Kamu tidak perlu melihat/menempel token sama sekali.
3. Status **TERHUBUNG** + status 3 lane muncul kalau gateway menjawab
   `/status`; status diperbarui otomatis tiap 30 detik. Tab **Tugas**:
   pilih Tim penuh / Muse / jcode / opencode, kirim.

Error 401 = token tersimpan ditolak (mis. yang tersimpan kode 6 angka
dari versi lama, atau token sudah dirotasi). Di kartu error ada tombol
**Tes ulang** dan **Hapus token lama** — hapus, minta kode baru,
hubungkan lagi. Jalur token manual masih ada di *Pengaturan lanjutan*
di tab Pairing, tapi bukan jalur normal.


Token gateway bisa dirotasi: token baru (`openssl rand -hex 32` ke
`~/krum-gateway/.env`, lalu `sudo systemctl restart krum-gateway`),
lalu pairing ulang di HP pakai kode baru. Kode gateway ada di
[`gateway/`](gateway/) repo ini. UI v1.4.0: Tugas jadi chat interaktif (bubble, chip aktivitas,
composer floating + antre perintah + ulangi + salin), Sesi ala daftar
kontak yang bisa dibuka jadi chat, status lane realtime, pairing
kode 6 angka (v1.3.0).

## Cara hubungkan lane opencode direct (alternatif tanpa gateway)

Di mesin yang menjalankan opencode (VPS/PC kamu):
`OPENCODE_SERVER_PASSWORD=<password> opencode serve --port 4096 --hostname <host>`.
Lalu di Krum tab Pairing → Pengaturan lanjutan: alamat
`http://<host>:4096`, token = password itu (username default
`opencode`; username khusus: `username:password`), Simpan + tes
koneksi. Status TERHUBUNG hanya kalau server menjawab
`GET /global/health` dengan auth itu. Jangan ekspos port opencode ke
internet tanpa password; http polos bisa disadap — pakai
Tailscale/WireGuard/SSH tunnel atau https reverse proxy.

## Arsitektur

```
HP (Krum) --HTTPS+Bearer--> Caddy supermuse.kisora.tech/krum
        -> krum-gateway (127.0.0.1:7643, systemd, VPS bot)
             |-- Muse   -> muse-queue.jsonl -> pipa SSH -> watcher Muse (VM)
             |-- jcode    -> agent-req.jsonl  -> pipa SSH -> VM SSH -> VPS agent: jcode run
             `-- opencode -> agent-req.jsonl  -> pipa SSH -> VM SSH -> VPS agent: opencode run
```

Gateway tidak pegang kunci SSH/API key agent: kunci SSH hanya di VM,
key provider jcode/opencode hanya di VPS agent. Jawaban Muse dari
Krum ditandai internal+krum — menyeberang pipa ke gateway, tidak
dikirim ke WhatsApp.

## Build

Kotlin + Jetpack Compose Material 3, minSdk 26, JDK 17, Android SDK
34. `gradle assembleDebug`. CI GitHub Actions membangun debug APK
tiap push ke `main`.

**Signing stabil mulai v1.5.0** (pola Kadan): keystore permanen
alias `krum`, cert SHA-256
`86da1351c62d7a82afe47f1d2b737685ec43a6ed0bed14ef011fbef95cc1bbec`
(di-pin juga di `Updater.kt`). CI mengambilnya dari GitHub Secrets
`KRUM_KEYSTORE_B64` + `KRUM_KEYSTORE_PASSWORD`; build lokal pakai
env `KRUM_KEYSTORE_PATH` + `KRUM_KEYSTORE_PASSWORD` yang sama
(keystore + `keystore.properties` lokal, gitignored — jangan
commit, jangan ganti, kalau hilang update in-app putus dan harus
uninstall manual). Tanpa env, build fallback debug biasa dan
**tidak boleh** jadi asset rilis.

## Keamanan

- Token gateway tersimpan terenkripsi di HP (AES-256-GCM, kunci
  Android Keystore), tidak ditampilkan ulang, tidak di-log.
- Kode pairing 6 angka: hash sha256 di server (pair.json 600), expiry
  pendek, sekali pakai, maks 5 percobaan salah, rate limit /pair.
- Di server token cuma di `~/krum-gateway/.env` (600), gateway bind
  localhost, publik cuma lewat Caddy HTTPS, auth timing-safe.
- Token bocor = akses penuh tim agent; rotasi seperti di atas.
- Build debug untuk pemilik, belum produksi, belum diaudit penuh.

## Lisensi

Belum ditentukan; hak atas kode dipegang pemilik repo.

---

Dibuat oleh **AzeroStudio**. Satu perintah, tim AI yang kerja.
