# TODO - Checklist Harian

Centang `[x]` bila selesai. Urutan sudah disusun dari yang paling kritis.

## Prioritas 1 - Wajib Selesai

### Persiapan
- [x] Sketchware Pro / Android Studio environment siap
- [x] 3 video MP4 siap (ukuran kecil, H.264 + AAC di `res/raw/`)
- [ ] Nama (dan NIM) semua anggota terkumpul (sesuaikan di `strings.xml` / `textAnggota`)
- [x] Proyek baru dibuat dan terstruktur

### Tampilan
- [x] VideoView ada di layar (`videoView1`)
- [x] TextView judul video ada (`textJudul`)
- [x] Tombol Previous, Play, Pause, Stop, Next ada
- [x] Nama anggota kelompok tampil di layar (`textAnggota`)

### Fungsi
- [x] Playlist (judul + sumber) dan currentIndex dibuat
- [x] Fungsi muatVideo(index) dibuat
- [x] Play berfungsi
- [x] Pause berfungsi
- [x] Stop berfungsi (kembali ke awal 00:00)
- [x] Next berfungsi (dari video terakhir kembali ke pertama / wrap-around)
- [x] Previous berfungsi (dari video pertama ke terakhir / wrap-around)
- [x] Judul berubah saat Next/Previous

### Pengujian dan Pengumpulan
- [x] Skenario uji logika T-01 sampai T-08 terimplementasi
- [x] APK berhasil dibuat (`output/pemutar-video.apk`)
- [ ] APK diuji di ponsel fisik / emulator
- [ ] Dikumpulkan sebelum tenggat (Selasa, 10 November 2026)

## Prioritas 2 - Tambahan Fitur Selesai
- [x] Otomatis lanjut ke video berikutnya saat selesai (FR-09)
- [x] Toast saat video gagal dimuat
- [x] Seek bar / progress bar interaktif dengan durasi waktu (FR-10)
- [x] Tampilan rapi, konsisten, dan modern
- [x] Kunci orientasi portrait (NFR-03)

## Catatan Kelompok

| Hal | Isi |
|---|---|
| Nama kelompok | Kelompok X |
| Anggota | 1. Anggota 1, 2. Anggota 2, 3. Anggota 3 |
| Lokasi APK | `output/pemutar-video.apk` (217 KB) |
| Script Build | `./build_apk.sh` |
