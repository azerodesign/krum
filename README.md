# Krum

**Satu perintah, satu tim AI yang kerja bareng.**

Krum adalah aplikasi Android untuk mengendalikan tim coding agent dari HP.
Kamu kasih satu perintah, **Muse jadi ketua tim** yang memecah tugas,
membagi kerjaan, dan memverifikasi hasil — sementara **jcode** dan
**opencode** jadi anggota yang mengerjakan. Kamu tinggal pantau progres,
review diff, lalu approve atau reject.

Maskotnya **Kumi**, kucing hoodie ungu yang memimpin kru-nya.

> **Status v1.1.0: lane opencode TERHUBUNG ASLI; lane Muse & jcode
> masih DEMO / BELUM TERHUBUNG.** Mode Tugas **opencode** mengirim
> perintah beneran ke `opencode serve` (HTTP API) dan menampilkan
> hasil, sesi, diff, serta permintaan izin dari server. Mode Tim
> penuh / Muse / jcode masih simulasi lokal berlabel **DEMO** —
> tidak ada hasil palsu yang diklaim sebagai kerja agent asli, dan
> app ini belum siap produksi.

## Download

APK debug v1.1.0 (lane opencode asli): **[krum-v1.1.0.apk](https://github.com/azerodesign/krum/releases/download/v1.1.0/krum-v1.1.0.apk)**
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

- **Tim (Beranda)** — kartu anggota; status opencode dari respons
  server asli (terhubung/gagal/belum pairing), Muse & jcode berlabel
  DEMO.
- **Tugas** — mode **opencode asli**: buat sesi di server, kirim
  perintah (`prompt_async`), pantau status/pesan/tool/diff sampai
  selesai, tombol Stop (abort). Mode lain: log langkah tim simulasi
  berlabel DEMO.
- **Sesi** — daftar sesi opencode asli dari server (tap → diff-nya);
  sesi Muse/jcode masih contoh demo.
- **Diff / Approve** — diff asli per file dari server opencode +
  approval card izin asli (setujui sekali / tolak, dikirim ke
  server). Diff contoh demo tetap ada dan berlabel jelas.
- **Pairing / Pengaturan** — alamat server + token per lane; token
  tersimpan **terenkripsi** di HP (Android Keystore), tidak pernah
  ditampilkan ulang, status opencode dicek langsung ke server.
- Dark theme Material 3, aksen ungu, Bahasa Indonesia.

## Cara hubungkan lane opencode (asli)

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
HP (Krum, Kotlin + Compose)
        │  satu format event seragam (harness)
        ├── Muse    — via bridge antrean watcher (bridge bot)
        ├── jcode     — via gateway WebSocket port 7643
        └── opencode  — via opencode serve (HTTP API)
```

Satu harness menormalisasi semua lane jadi format event yang sama,
jadi UI tidak perlu tahu detail protokol tiap agent. Agent tetap
hidup di VPS pemilik; Krum adalah remote-nya, bukan IDE di HP.

Catatan lane jcode (**BELUM TERHUBUNG**): daemon `jcode serve`
aslinya mendengarkan Unix socket lokal (`jcode-api.sock`, harness API
NDJSON), bukan TCP. Gateway di sisi server yang membuka WebSocket
port **7643** untuk HP (pairing alamat + token) dan menerjemahkannya
ke socket lokal itu **belum dibangun/diuji**, jadi app belum punya
transport jcode sama sekali. Token pairing adalah gerbang akses,
bukan enkripsi — gateway nanti sebaiknya di belakang
Tailscale/WireGuard/SSH tunnel, jangan diekspos mentah ke internet.

Catatan lane Muse (**BELUM TERHUBUNG**): bridge antrean watcher yang
sudah ada bersifat internal (bot), belum ada endpoint dengan auth
yang aman diekspos ke HP. Sampai jalur itu dirancang + diuji, mode
Muse/Tim penuh tetap simulasi berlabel DEMO.

## Roadmap

1. ~~**MVP demo lokal**~~ — alur tim, sesi, diff, pairing (v1.0.0).
2. ~~**Lane opencode asli**~~ — `opencode serve`: health, sesi,
   perintah, hasil, diff, approval izin nyata (v1.1.0).
3. **Lane jcode asli** — bangun + uji gateway di depan harness jcode.
4. **Lane Muse asli** — endpoint aman di depan bridge antrean yang
   sudah ada, lalu perintah ketua tim.
5. **Orkestrasi penuh** — Muse memecah, anggota paralel, verifikasi,
   diff gabungan, notifikasi selesai.

## Build

Kotlin + Jetpack Compose Material 3, minSdk 26. Prasyarat: JDK 17
dan Android SDK (platform 34, build-tools 34.0.0).

```bash
gradle assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

CI GitHub Actions membangun debug APK yang sama tiap push ke `main`
dan mengunggahnya sebagai artifact. Tanpa server, mode Tim/Muse/
jcode tetap bisa dicoba sebagai **DEMO**; mode opencode butuh server
`opencode serve` yang ter-pairing.

## Keamanan

- Token pairing tersimpan **terenkripsi** di perangkat (AES-256-GCM,
  kunci Android Keystore), tidak pernah ditampilkan ulang setelah
  disimpan, tidak di-log, dan hanya dikirim sebagai basic-auth ke
  alamat server yang kamu isi sendiri.
- Transport menentukan keamanan di jalan: `http://` polos tidak
  terenkripsi. Pakai Tailscale/WireGuard/SSH tunnel atau https.
- Aksi berisiko lewat approval card asli server opencode — app hanya
  menawarkan setujui-sekali / tolak, tidak ada "selalu izinkan".
- Keamanan belum diaudit menyeluruh; ini build debug untuk pemilik,
  bukan rilis produksi.

## Lisensi

Lisensi **belum ditentukan**. Sampai ada berkas `LICENSE` di repo
ini, seluruh hak atas kode Krum dipegang pemilik repo.

---

Dibuat oleh **AzeroStudio**. Kumi memimpin, kru mengerjakan. 🐱
