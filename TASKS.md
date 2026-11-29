# TASKS - Pembagian Kerja dan Rincian Tugas

Tenggat: Selasa, 10 November 2026.

## Pembagian Peran (isi sesuai anggota kelompok)

| Peran | Penanggung Jawab | Tanggung Jawab |
|---|---|---|
| Ketua / Koordinator | (nama) | Koordinasi, memastikan pengumpulan tepat waktu |
| Developer Utama | (nama) | Menyusun logika kontrol di Sketchware Pro |
| UI Designer | (nama) | Layout, warna, tampilan nama anggota |
| Penyedia Konten | (nama) | Menyiapkan 3 video uji, ukuran kecil, format MP4 |
| Tester / Dokumentasi | (nama) | Menjalankan skenario uji, tangkapan layar, laporan singkat |

Jika anggota sedikit, satu orang boleh merangkap peran.

## Daftar Task

### T1 - Persiapan
| ID | Task | Penanggung Jawab | Estimasi | Dependensi |
|---|---|---|---|---|
| T1.1 | Sepakati tool (Sketchware Pro) dan pasang di ponsel | Semua | 15 menit | - |
| T1.2 | Siapkan 3 video MP4 (H.264/AAC, ukuran kecil) | Penyedia Konten | 20 menit | - |
| T1.3 | Kumpulkan nama (dan NIM) seluruh anggota | Ketua | 5 menit | - |
| T1.4 | Buat proyek baru di Sketchware Pro | Developer Utama | 5 menit | T1.1 |

### T2 - Antarmuka (UI)
| ID | Task | Penanggung Jawab | Estimasi | Dependensi |
|---|---|---|---|---|
| T2.1 | Tambah VideoView di bagian atas layout | UI Designer | 10 menit | T1.4 |
| T2.2 | Tambah TextView judul video | UI Designer | 5 menit | T2.1 |
| T2.3 | Tambah baris 5 tombol (Prev, Play, Pause, Stop, Next) | UI Designer | 15 menit | T2.1 |
| T2.4 | Tambah TextView nama anggota kelompok | UI Designer | 10 menit | T1.3 |
| T2.5 | Rapikan warna, ukuran, jarak | UI Designer | 15 menit | T2.1 - T2.4 |

### T3 - Logika
| ID | Task | Penanggung Jawab | Estimasi | Dependensi |
|---|---|---|---|---|
| T3.1 | Buat variabel playlist (judul, sumber) dan currentIndex | Developer Utama | 10 menit | T1.2 |
| T3.2 | Buat fungsi (more block) muatVideo(index) | Developer Utama | 15 menit | T3.1 |
| T3.3 | Logika tombol Play | Developer Utama | 5 menit | T3.2 |
| T3.4 | Logika tombol Pause | Developer Utama | 5 menit | T3.2 |
| T3.5 | Logika tombol Stop (pause + seekTo 0) | Developer Utama | 10 menit | T3.2 |
| T3.6 | Logika tombol Next (wrap-around) | Developer Utama | 15 menit | T3.2 |
| T3.7 | Logika tombol Previous (wrap-around) | Developer Utama | 15 menit | T3.2 |
| T3.8 | Isi teks nama anggota di onCreate | Developer Utama | 5 menit | T2.4 |
| T3.9 | (Opsional) onCompletion lanjut ke Next | Developer Utama | 10 menit | T3.6 |
| T3.10 | (Opsional) onError tampilkan Toast | Developer Utama | 10 menit | T3.2 |

### T4 - Pengujian
| ID | Task | Penanggung Jawab | Estimasi | Dependensi |
|---|---|---|---|---|
| T4.1 | Jalankan skenario T-01 sampai T-08 di SYSTEM_DESIGN.md | Tester | 20 menit | T3.1 - T3.8 |
| T4.2 | Catat bug dan perbaiki | Tester + Developer | 30 menit | T4.1 |
| T4.3 | Uji ulang di ponsel anggota lain | Tester | 15 menit | T4.2 |

### T5 - Pengumpulan
| ID | Task | Penanggung Jawab | Estimasi | Dependensi |
|---|---|---|---|---|
| T5.1 | Build/export APK | Developer Utama | 10 menit | T4.3 |
| T5.2 | Ambil tangkapan layar atau rekam layar demo | Tester | 10 menit | T5.1 |
| T5.3 | Ikuti format pengumpulan dosen (APK / proyek / laporan) | Ketua | 10 menit | T5.1 |
| T5.4 | Kumpulkan sebelum tenggat | Ketua | 5 menit | T5.3 |

## Urutan Kritis (Critical Path)

T1.1 -> T1.4 -> T2.1 -> T3.1 -> T3.2 -> T3.3 sampai T3.7 -> T4.1 -> T5.1 -> T5.4

## Jadwal Ringkas (karena tenggat dekat)

| Blok Waktu | Fokus |
|---|---|
| Blok 1 | T1 dan T2 (persiapan dan UI) |
| Blok 2 | T3.1 sampai T3.8 (logika wajib) |
| Blok 3 | T4 (uji dan perbaikan) |
| Blok 4 | T5 (build dan kumpul); opsional T3.9, T3.10 hanya bila waktu tersisa |
