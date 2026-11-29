# System Design - Aplikasi Pemutar Video

## 1. Gambaran Arsitektur

Aplikasi berupa satu Activity (MainActivity) tanpa backend. Seluruh logika berjalan lokal di perangkat.

```
+---------------------------------------------+
|                MainActivity                 |
|                                             |
|  UI Layer        : VideoView, TextView,     |
|                    5 Button, TextView anggota|
|  Logic Layer     : playlist, currentIndex,  |
|                    state, fungsi kontrol    |
|  Media Source    : assets / storage / URL   |
+---------------------------------------------+
```

## 2. Komponen UI

| ID Komponen | Tipe | Fungsi |
|---|---|---|
| videoView1 | VideoView | Menampilkan video |
| textJudul | TextView | Judul video aktif |
| btnPrev | Button | Previous |
| btnPlay | Button | Play |
| btnPause | Button | Pause |
| btnStop | Button | Stop |
| btnNext | Button | Next |
| textAnggota | TextView | Nama anggota kelompok (statis) |
| seekBar1 (opsional) | SeekBar | Posisi putar |

Struktur layout: LinearLayout vertikal; baris tombol berupa LinearLayout horizontal dengan bobot (weight) sama agar lebar tombol seragam.

## 3. Model Data

Playlist disimpan sebagai dua list paralel (atau satu ListMap):

| Variabel | Tipe | Contoh |
|---|---|---|
| listJudul | List String | "Video 1", "Video 2", "Video 3" |
| listSumber | List String | path/URL video sesuai urutan judul |
| currentIndex | Number | 0 |
| state | String | "STOPPED" / "PLAYING" / "PAUSED" |

Di Sketchware Pro dapat memakai List String (listJudul, listSumber) atau satu ListMap dengan key `judul` dan `sumber`.

## 4. Diagram Status (State Machine)

```
            Play                Pause
 STOPPED ----------> PLAYING ----------> PAUSED
    ^                   |  ^                |
    |        Stop       |  |      Play      |
    +-------------------+  +----------------+
    ^                                       |
    +------------------ Stop ---------------+

 Next / Previous dari status apa pun:
   ubah currentIndex -> muat video baru -> PLAYING (atau STOPPED, sesuai keputusan tim)
```

Keputusan desain: setelah Next/Previous video langsung diputar (perilaku umum pemutar media).

## 5. Logika Kontrol (Pseudocode)

Logika ini setara dengan pemutar musik: ganti objek MediaPlayer/SoundPool dengan VideoView.

```
onCreate:
    isi listJudul dan listSumber
    currentIndex = 0
    muatVideo(currentIndex)          // set sumber, TIDAK start
    state = "STOPPED"
    textAnggota.setText("Kelompok X\n1. ...\n2. ...")

fungsi muatVideo(i):
    videoView.setVideoURI / setVideoPath(listSumber[i])
    textJudul.setText(listJudul[i])

btnPlay.onClick:
    videoView.start()
    state = "PLAYING"

btnPause.onClick:
    if videoView.isPlaying():
        videoView.pause()
        state = "PAUSED"

btnStop.onClick:
    videoView.pause()
    videoView.seekTo(0)
    state = "STOPPED"

btnNext.onClick:
    currentIndex = (currentIndex + 1) mod jumlahList
    muatVideo(currentIndex)
    videoView.start()
    state = "PLAYING"

btnPrev.onClick:
    currentIndex = (currentIndex - 1 + jumlahList) mod jumlahList
    muatVideo(currentIndex)
    videoView.start()
    state = "PLAYING"

videoView.onCompletion:              // opsional FR-09
    jalankan logika btnNext
```

Catatan teknis penting:
- Pada VideoView Android, memanggil `stopPlayback()` melepas media sehingga video harus dimuat ulang (`muatVideo`) sebelum bisa diputar lagi. Cara paling sederhana dan aman untuk Stop adalah `pause` lalu `seekTo(0)`. Bila tim ingin memakai `stopPlayback()`, panggil `muatVideo(currentIndex)` sesudahnya.
- Operator modulo menjaga indeks tetap di rentang playlist (wrap-around).

## 6. Sumber Video

| Opsi | Cara | Catatan |
|---|---|---|
| A. URL daring | Alamat MP4 langsung | Perlu izin INTERNET dan koneksi saat demo |
| B. Penyimpanan perangkat | Path file video di ponsel | Perlu izin baca penyimpanan; path berbeda tiap perangkat |
| C. Dibundel di aplikasi | Salin video ke folder assets/raw proyek | APK lebih besar; paling stabil untuk demo |

Rekomendasi: gunakan opsi C untuk keandalan demo, dan opsi A sebagai cadangan atau variasi. Detail cara menambah file ke proyek mengikuti menu Sketchware Pro yang dipakai (dicek langsung di aplikasi).

## 7. Izin (Permission)

| Izin | Kapan diperlukan |
|---|---|
| INTERNET | Jika memakai URL daring |
| READ_EXTERNAL_STORAGE / izin media | Jika memakai file dari penyimpanan perangkat |

## 8. Penanganan Kesalahan

| Situasi | Penanganan |
|---|---|
| Video gagal dimuat | Tampilkan Toast "Video tidak dapat diputar" lewat event onError |
| Tombol ditekan berulang cepat | Logika idempotent: Play saat PLAYING tidak berefek; cek isPlaying sebelum pause |
| Playlist kosong | Nonaktifkan tombol atau tampilkan pesan (kasus tidak diharapkan karena playlist diisi saat onCreate) |

## 9. Desain Visual

- Skema warna sederhana: latar gelap atau terang konsisten, tombol warna sama.
- Tombol bisa memakai teks (Play, Pause, Stop, Next, Previous) atau ikon; teks lebih aman di Sketchware.
- Nama anggota di bagian bawah dengan ukuran teks cukup besar agar terlihat saat dinilai.

## 10. Strategi Pengujian

| ID | Skenario | Hasil yang diharapkan |
|---|---|---|
| T-01 | Buka aplikasi | Judul video 1 dan nama anggota tampil |
| T-02 | Play | Video berjalan |
| T-03 | Pause lalu Play | Lanjut dari posisi terakhir |
| T-04 | Stop lalu Play | Mulai dari awal |
| T-05 | Next dari video 1 | Video 2 diputar, judul berubah |
| T-06 | Next dari video terakhir | Kembali ke video 1 |
| T-07 | Previous dari video 1 | Pindah ke video terakhir |
| T-08 | Tekan tombol berulang cepat | Tidak crash |
| T-09 | Putar sampai habis (jika FR-09) | Lanjut otomatis ke berikutnya |
| T-10 | Putar balik layar (jika didukung) | Tidak crash; boleh dikunci portrait |

## 11. Keterkaitan dengan Pemutar Musik

| Pemutar Musik | Pemutar Video |
|---|---|
| MediaPlayer / SoundPool | VideoView |
| Daftar lagu | Daftar video (playlist) |
| Indeks lagu aktif | currentIndex |
| Play / Pause / Stop | start / pause / pause + seekTo(0) |
| Next / Previous | currentIndex +1 / -1 dengan wrap-around |
| Judul lagu | Judul video |

Setelah tutorial pemutar musik dari dosen diterima, cocokkan nama variabel dan urutan blok agar sejalan.
