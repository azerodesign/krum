# Krum

**Satu perintah, satu tim AI yang kerja bareng.**

Krum adalah aplikasi Android untuk mengendalikan tim coding agent dari HP.
Kamu kasih satu perintah, **Muse jadi ketua tim** yang memecah tugas,
membagi kerjaan, dan memverifikasi hasil — sementara **jcode** dan
**opencode** jadi anggota yang mengerjakan. Kamu tinggal pantau progres,
review diff, lalu approve atau reject.

Maskotnya **Kumi**, kucing hoodie ungu yang memimpin kru-nya.

> **Status v1.2.0: SEMUA lane TERHUBUNG ASLI** via **krum-gateway**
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

APK debug v1.2.0 (semua lane asli via gateway): **[krum-v1.2.0.apk](https://github.com/azerodesign/krum/releases/download/v1.2.0/krum-v1.2.0.apk)**
— semua rilis di [halaman Releases](https://github.com/azerodesign/krum/releases).
MinSdk 26 (Android 8.0+). Ini build debug untuk dicoba, bukan rilis produksi.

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

- **Tim (Beranda)** — kartu anggota; status ketiga lane dari gateway
  asli (siap/kerja/offline).
- **Tugas** — semua mode **asli via gateway**: Tim penuh (Muse
  ketua, delegasi ke jcode/opencode, verifikasi), Muse, jcode,
  opencode. Langkah streaming (preview + hasil) dipantau dari
  gateway. Mode opencode direct (tanpa gateway) tetap ada.
- **Sesi** — riwayat tugas gateway per lane + sesi opencode direct.
- **Diff / Approve** — diff + approval izin asli dari opencode
  direct. Tugas via gateway hasilnya teks (belum diff terstruktur).
- **Pairing / Pengaturan** — satu pairing gateway (alamat + token)
  buat semua lane; token tersimpan **terenkripsi** di HP (Android
  Keystore), tidak pernah ditampilkan ulang.
- Dark theme Material 3, aksen ungu, Bahasa Indonesia.

## Cara hubungkan (gateway, semua lane)

Gateway sudah jalan di VPS bot sebagai systemd `krum-gateway`
(bind `127.0.0.1:7643`), diekspos Caddy HTTPS di
**`https://supermuse.kisora.tech/krum`** (token-gated, rate limit
120 req/menit/IP, maks 10 tugas/menit/IP).

1. Ambil token dari VPS bot (jangan lewat chat):
   `ssh ubuntu@<VPS-bot> 'sed -n "s/^KRUM_TOKEN=//p" ~/krum-gateway/.env'`
   Token cuma ada di file itu (chmod 600) + HP kamu setelah pairing.
2. Di Krum tab **Pairing** → kartu **Gateway Krum**: alamat sudah
   terisi `https://supermuse.kisora.tech/krum`, tempel token,
   **Simpan + tes koneksi gateway**. Status TERHUBUNG hanya muncul
   kalau gateway menjawab `/status` dengan token itu.
3. Tab **Tugas**: pilih Tim penuh / Muse / jcode / opencode, kirim.

Token = akses penuh ke tim agent. Kalau bocor: ganti di VPS
(`openssl rand -hex 32` ke `~/krum-gateway/.env`, lalu
`sudo systemctl restart krum-gateway`) dan pairing ulang di HP.
Kode gateway ada di [`gateway/`](gateway/) repo ini.

## Cara hubungkan lane opencode direct (alternatif tanpa gateway)

Di mesin yang menjalankan opencode (VPS/PC kamu):

```bash
OPENCODE_SERVER_PASSWORD='<password-kuat>' opencode serve --port 4096 --hostname <host>
```

Lalu di Krum tab **Pairing**: alamat `http://<host>:4096`, token =
password di atas (username default `opencode`; kalau server memakai
`OPENCODE_SERVER_USERNAME` khusus, isi token `username:password`),
**Simpan + tes koneksi**. Status TERHUBUNG hanya muncul kalau server
menjawab `GET /global/health` dengan auth itu.

API yang dipakai app (spec OpenAPI server itu sendiri di `/doc`):
`GET /global/health`, `GET/POST /session`, `GET /session/status`,
`POST /session/{id}/prompt_async`, `GET /session/{id}/message`,
`GET /session/{id}/diff`, `GET /permission`,
`POST /permission/{id}/reply` (`once`/`reject`),
`POST /session/{id}/abort`.

**Transport:** basic-auth lewat `http://` polos bisa disadap di
jaringan. Jangan ekspos port opencode ke internet tanpa password;
sebaiknya lewat Tailscale/WireGuard/SSH tunnel, atau https reverse
proxy di depan `opencode serve`.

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
Krum ditandai internal+krum — menyeberang pipa ke gateway, **tidak**
dikirim ke WhatsApp. Agent tetap hidup di VPS pemilik; Krum remote-nya.

## Roadmap

1. ~~**MVP demo lokal**~~ — alur tim, sesi, diff, pairing (v1.0.0).
2. ~~**Lane opencode asli**~~ — `opencode serve`: health, sesi,
   perintah, hasil, diff, approval izin nyata (v1.1.0).
3. ~~**Lane jcode + Muse asli**~~ — krum-gateway HTTPS token-gated,
   semua mode asli, E2E terverifikasi (v1.2.0).
4. **Orkestrasi penuh** — diff gabungan terstruktur dari gateway,
   approve/reject per perubahan, notifikasi selesai, sesi resume
   per lane (sekarang tiap tugas fresh).

## Build

Kotlin + Jetpack Compose Material 3, minSdk 26. Prasyarat: JDK 17
dan Android SDK (platform 34, build-tools 34.0.0).

```bash
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

CI GitHub Actions membangun debug APK yang sama tiap push ke `main`
dan mengunggahnya sebagai artifact. Tanpa pairing gateway, mode
Tim/Muse/jcode tetap bisa dicoba sebagai **DEMO**.

## Keamanan

- Token gateway tersimpan **terenkripsi** di perangkat (AES-256-GCM,
  kunci Android Keystore), tidak pernah ditampilkan ulang, tidak
  di-log, hanya dikirim sebagai Bearer ke alamat gateway (HTTPS).
- Di server token cuma di `~/krum-gateway/.env` (600). Gateway bind
  localhost, publiknya cuma lewat Caddy HTTPS; auth timing-safe +
  rate limit. Token bocor = akses penuh tim agent, rotasi seperti
  di atas.
- Transport opencode direct `http://` polos tidak terenkripsi —
  pakai Tailscale/WireGuard/SSH tunnel atau https.
- Aksi berisiko lewat approval card asli server opencode — app hanya
  menawarkan setujui-sekali / tolak, tidak ada "selalu izinkan".
- Keamanan belum diaudit menyeluruh; ini build debug untuk pemilik,
  bukan rilis produksi.

## Lisensi

Lisensi **belum ditentukan**. Sampai ada berkas `LICENSE` di repo
ini, seluruh hak atas kode Krum dipegang pemilik repo.

---

Dibuat oleh **AzeroStudio**. Kumi memimpin, kru mengerjakan. 🐱
