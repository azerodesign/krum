# Krum

**Satu perintah, satu tim AI yang kerja bareng.**

Krum adalah aplikasi Android untuk mengendalikan tim coding agent dari HP.
Kamu kasih satu perintah, **Muse jadi ketua tim** yang memecah tugas,
membagi kerjaan, dan memverifikasi hasil — sementara **jcode** dan
**opencode** jadi anggota yang mengerjakan. Kamu tinggal pantau progres,
review diff, lalu approve atau reject.

Maskotnya **Kumi**, kucing hoodie ungu yang memimpin kru-nya.

> **Status v1.3.0: SEMUA lane TERHUBUNG ASLI** via **krum-gateway**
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

APK debug v1.3.0 (semua lane asli via gateway): **[krum-v1.3.0.apk](https://github.com/azerodesign/krum/releases/download/v1.3.0/krum-v1.3.0.apk)**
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
- **Pairing / Pengaturan** — hubungkan pakai **kode pairing 6 angka
  sekali pakai** (ditukar otomatis jadi token permanen oleh gateway);
  token tersimpan **terenkripsi** di HP (Android Keystore), tidak
  pernah ditampilkan. Error 401 ada penjelasan sebab + tombol aksi
  (tes ulang / hapus token lama / minta kode baru).
- Dark theme Material 3, aksen ungu, Bahasa Indonesia.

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
[`gateway/`](gateway/) repo ini. UI v1.3.0: Tugas jadi chat (bubble +
antre perintah + ulangi), Sesi ala daftar kontak yang bisa dibuka jadi
chat, status lane realtime, pairing kode 6 angka.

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

Dibuat oleh **AzeroStudio**. Kumi memimpin, kru mengerjakan. 🐱
