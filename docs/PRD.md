# Krum — PRD

## 1. Ringkasan
Krum adalah aplikasi companion mobile untuk coding agent yang berjalan di VPS pemilik.
Maskot: **Kumi** (pemimpin) + **Kru** (tim agent). Bukan IDE di HP — remote control agent:
kirim tugas, pantau agent bekerja, review diff, approve/reject, terima notifikasi selesai.

## 2. Masalah
Coding agent (jcode/opencode/Hermes) hidup di VPS, tapi kontrolnya dari terminal.
Dari HP tidak ada cara nyaman untuk: memberi tugas, melihat progres, menyetujui perubahan,
atau tahu tugas selesai tanpa membuka SSH.

## 3. Tujuan MVP
1. Pairing ke agent di VPS (alamat + token), status online/offline jujur.
2. Chat tugas: kirim prompt, pilih model/provider, streaming jawaban.
3. Status agent realtime: sedang membaca/mengedit/menjalankan apa.
4. Diff viewer: lihat perubahan file, approve/reject.
5. Sesi: daftar, resume, riwayat, notifikasi selesai.

## 4. Non-goals MVP
Editor kode, terminal penuh, git UI, multi-user, pembayaran.

## 5. Stack
- Client: Kotlin native (Android), Material 3, dark theme, aksen ungu.
- Agent: jcode (Rust) mode serve di VPS opencode; lane lain (opencode/Hermes) menyusul.
- Rust di client hanya jika terbukti perlu (parsing stream/diff berat), via UniFFI.

## 6. Pengguna
Pemilik tunggal (Aztor). Token pairing tidak pernah ditampilkan ulang setelah disimpan;
disimpan terenkripsi di perangkat.

## 7. Alur utama
Buka app → status koneksi → pilih/buat sesi → kirim tugas → streaming + status →
diff muncul → approve/reject → notif selesai.

## 8. Kriteria selesai MVP
- Pairing asli ke jcode serve berhasil dari HP (bukan demo lokal).
- Satu tugas nyata selesai end-to-end dengan diff yang bisa di-approve.
- Notifikasi selesai muncul saat app di background.

## 9. Risiko
- Protokol serve jcode belum terverifikasi dari README/help binary — verifikasi sebelum client final.
- VPS Hermes disk penuh; agent dipasang di VPS opencode (paling lega).


> Catatan rename: PRD awal bernama Kumikru, kini Krum (maskot tetap Kumi). Status v1.0.0: MVP demo lokal. Status v1.1.0: lane opencode terhubung asli via opencode serve (health/sesi/perintah/hasil/diff/approval izin); lane Muse & jcode masih DEMO/BELUM TERHUBUNG (gateway jcode + endpoint aman bridge Muse belum dibangun). Kriteria §8 belum terpenuhi penuh: pairing asli yang terbukti baru opencode, bukan jcode; notifikasi selesai belum ada.
