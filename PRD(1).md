# PRD - Aplikasi Pemutar Video (UTS Kelompok)

| Item | Keterangan |
|---|---|
| Nama Proyek | Aplikasi Pemutar Video Sederhana |
| Jenis Tugas | UTS Kelompok |
| Platform | Android |
| Tool Utama | Sketchware Pro (alternatif diperbolehkan: Android Studio, MIT App Inventor, dsb.) |
| Batas Pengumpulan | Selasa, 10 November 2026 |
| Status Dokumen | Draft v1.0 |

## 1. Latar Belakang

Pada mata kuliah ini sebelumnya sudah dibuat aplikasi pemutar musik. Untuk UTS, setiap kelompok diminta membuat aplikasi pemutar video dengan memakai logika yang sama dengan pemutar musik (daftar putar, indeks lagu aktif, kontrol Play/Pause/Stop/Next/Previous), tetapi media yang diputar berupa video. Setelah UTS, kelas akan melanjutkan dengan praktik pembuatan aplikasi bersama, sehingga proyek ini berfungsi sebagai latihan dasar.

## 2. Tujuan

1. Menghasilkan aplikasi Android yang dapat memutar video dengan kontrol dasar.
2. Menerapkan logika playlist (indeks aktif, next, previous) yang sama dengan pemutar musik.
3. Menampilkan identitas kelompok (nama seluruh anggota) di dalam aplikasi.
4. Dikumpulkan tepat waktu sesuai tenggat.

## 3. Ruang Lingkup

### 3.1 Termasuk (In Scope)
- Satu layar utama (single activity) berisi area video, judul video, tombol kontrol, dan nama anggota kelompok.
- Playlist minimal 3 video.
- Lima kontrol wajib: Play, Pause, Stop, Next, Previous.

### 3.2 Tidak Termasuk (Out of Scope)
- Login, akun pengguna, atau penyimpanan data ke server.
- Unduh video, picture-in-picture, subtitle, casting.
- Pengaturan lanjutan (kecepatan putar, kualitas video).
- Publikasi ke Play Store.

## 4. Pengguna Sasaran

- Dosen penguji (menilai kelengkapan fitur dan identitas kelompok).
- Mahasiswa anggota kelompok (pengembang sekaligus pengguna uji).

## 5. Kebutuhan Fungsional

| ID | Kebutuhan | Prioritas | Kriteria Penerimaan |
|---|---|---|---|
| FR-01 | Aplikasi menampilkan video pada area pemutar | Wajib | Video tampil saat aplikasi dibuka dan Play ditekan |
| FR-02 | Tombol Play memulai atau melanjutkan video | Wajib | Video berjalan dari awal (setelah Stop) atau dari posisi terakhir (setelah Pause) |
| FR-03 | Tombol Pause menjeda video | Wajib | Video berhenti pada posisi saat ini, posisi tidak hilang |
| FR-04 | Tombol Stop menghentikan video dan kembali ke awal | Wajib | Video berhenti dan posisi kembali ke 00:00 |
| FR-05 | Tombol Next memutar video berikutnya | Wajib | Pindah ke video indeks+1; dari video terakhir kembali ke video pertama |
| FR-06 | Tombol Previous memutar video sebelumnya | Wajib | Pindah ke video indeks-1; dari video pertama menuju video terakhir |
| FR-07 | Menampilkan nama anggota kelompok | Wajib | Nama dan (opsional) NIM semua anggota terlihat jelas di layar utama |
| FR-08 | Menampilkan judul video yang sedang aktif | Disarankan | Judul berubah sesuai video yang dipilih |
| FR-09 | Otomatis lanjut ke video berikutnya saat video selesai | Opsional | Event selesai memicu logika Next |
| FR-10 | Progress bar / seek bar | Opsional | Pengguna dapat menggeser posisi putar |

## 6. Kebutuhan Non-Fungsional

| ID | Kebutuhan |
|---|---|
| NFR-01 | Berjalan di Android minimal API yang didukung Sketchware Pro (disarankan Android 8 ke atas) |
| NFR-02 | Tombol responsif, tidak crash saat ditekan berulang atau berurutan cepat |
| NFR-03 | Tata letak terbaca di layar ponsel orientasi portrait |
| NFR-04 | Ukuran APK ringan; video contoh berukuran kecil atau memakai tautan daring |
| NFR-05 | Tampilan rapi dan konsisten (ukuran tombol seragam, teks terbaca) |

## 7. Alur Pengguna Utama

1. Pengguna membuka aplikasi, melihat judul video pertama, area video, tombol kontrol, dan nama anggota kelompok.
2. Pengguna menekan Play, video berjalan.
3. Pengguna menekan Pause, video berhenti sementara; Play melanjutkan.
4. Pengguna menekan Stop, video berhenti dan kembali ke awal.
5. Pengguna menekan Next atau Previous, video berganti dan judul diperbarui.

## 8. Sketsa Tata Letak (Wireframe Teks)

```
+--------------------------------+
|        PEMUTAR VIDEO           |
|--------------------------------|
|                                |
|          [ VideoView ]         |
|                                |
|--------------------------------|
|   Judul: Video 1               |
|--------------------------------|
|  [Prev] [Play] [Pause] [Stop] [Next] |
|--------------------------------|
|  Kelompok X                    |
|  1. Nama Anggota 1 (NIM)       |
|  2. Nama Anggota 2 (NIM)       |
|  3. Nama Anggota 3 (NIM)       |
+--------------------------------+
```

## 9. Asumsi dan Kendala

- Tutorial pemutar musik dari dosen belum diterima; logika disusun berdasarkan konsep umum pemutar musik berbasis playlist dan akan disesuaikan setelah tutorial diterima.
- Sumber video: file lokal (assets / penyimpanan perangkat) atau tautan MP4 daring. Tautan daring membutuhkan izin internet dan koneksi stabil saat demo.
- Waktu pengerjaan sangat singkat mendekati tenggat, sehingga fitur opsional dikerjakan hanya bila fitur wajib selesai.

## 10. Risiko

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Video tidak mau diputar (format/codec) | Tinggi | Gunakan MP4 H.264 + AAC, ukuran kecil |
| Stop membuat video tidak bisa diputar ulang | Sedang | Gunakan pause + seekTo(0), atau muat ulang sumber video setelah stop |
| Tautan daring mati saat demo | Sedang | Siapkan cadangan video lokal |
| Tenggat terlalu dekat | Tinggi | Kerjakan fitur wajib dulu, bagi tugas jelas |

## 11. Kriteria Keberhasilan (Definition of Done)

- Kelima tombol berfungsi sesuai tabel FR-02 sampai FR-06.
- Nama seluruh anggota kelompok tampil di aplikasi.
- Playlist minimal 3 video dapat berputar tanpa crash.
- APK dan (bila diminta) file proyek dikumpulkan sebelum tenggat.
