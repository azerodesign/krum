# Krum

**Satu perintah, satu tim AI yang kerja bareng.**

Krum adalah aplikasi Android untuk mengendalikan tim coding agent dari HP.
Kamu kasih satu perintah, **Muse jadi ketua tim** yang memecah tugas,
membagi kerjaan, dan memverifikasi hasil — sementara **jcode** dan
**opencode** jadi anggota yang mengerjakan. Kamu tinggal pantau progres,
review diff, lalu approve atau reject.

Maskotnya **Kumi**, kucing hoodie ungu yang memimpin kru-nya.

> **Status: MVP demo — belum terhubung ke agent asli.** Fondasi app +
> demo lokal alur tim lebih dulu; lane agent asli (jcode gateway,
> opencode server, bridge Muse) dihubungkan bertahap. Bagian yang
> masih simulasi selalu berlabel **DEMO / BELUM TERHUBUNG** — tidak
> ada hasil palsu yang diklaim sebagai kerja agent asli, dan app ini
> belum siap produksi.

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

## Fitur MVP

- **Tim (Beranda)** — kartu anggota dengan status live
  (siap / kerja / offline), tugas aktif tim.
- **Tugas** — input perintah, pilih mode, log langkah tim
  (mecah tugas → assign → hasil → verifikasi).
- **Sesi** — daftar sesi per lane, resume, riwayat.
- **Diff / Approve** — diff viewer berwarna, approval card
  setuju/tolak di dalam app.
- **Pairing / Pengaturan** — alamat server + token per lane,
  disimpan lokal di HP, status koneksi jujur.
- Dark theme Material 3, aksen ungu, Bahasa Indonesia.

## Arsitektur

```
HP (Krum, Kotlin + Compose)
        │  satu format event seragam (harness)
        ├── Muse    — via bridge antrean watcher
        ├── jcode     — via jcode gateway
        └── opencode  — via opencode serve (HTTP API)
```

Satu harness menormalisasi semua lane jadi format event yang sama,
jadi UI tidak perlu tahu detail protokol tiap agent. Agent tetap
hidup di VPS pemilik; Krum adalah remote-nya, bukan IDE di HP.

## Roadmap

1. **MVP demo lokal** — alur tim, sesi, diff, pairing (simulasi
   berlabel jelas).
2. **Lane opencode asli** — `opencode serve`, sesi + diff nyata.
3. **Lane jcode asli** — gateway di depan harness jcode.
4. **Lane Muse asli** — perintah ketua tim via bridge yang sudah ada.
5. **Orkestrasi penuh** — Muse memecah, anggota paralel, verifikasi,
   diff gabungan, notifikasi selesai.

## Build

Kotlin + Jetpack Compose Material 3, minSdk 26. CI GitHub Actions
membangun debug APK tiap push ke `main`.

## Keamanan

- Token pairing disimpan lokal di perangkat, tidak pernah ditampilkan
  ulang setelah disimpan.
- Jangan isi secret produksi sebelum transport + penyimpanan aman
  lane terkait jelas.
- Aksi berisiko selalu lewat approval card — agent tidak jalan sendiri
  tanpa persetujuanmu.
- Keamanan belum diaudit; jangan pakai token produksi di versi demo.

---

Dibuat oleh **AzeroStudio**. Kumi memimpin, kru mengerjakan. 🐱
