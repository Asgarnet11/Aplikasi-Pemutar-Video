# Design Doc: `an` — Spotify-Inspired Audio & Video Player (Android)

- **Tanggal**: 2026-12-24
- **Brand / App Name**: `an`
- **Package Name**: `com.an.music`
- **Status**: Disetujui
- **Referensi Desain UI**: [`design/an-music-ui.figcraft`](../../design/an-music-ui.figcraft) (juga terbuka di `/home/serv/Documents/ArtCraft/Agents/FigCraft/an-music-ui.figcraft`)

---

## 1. Tujuan & Keputusan Produk

Mengembangkan proyek awal pemutar video UTS menjadi aplikasi musik bergaya **Spotify** bernama **`an`** dengan kemampuan pemutaran audio dan video terpadu:

- **Pengalaman Spotify Penuh**: Tidak lagi dibatasi syarat UTS lama (identitas kelompok dihapus dari layar utama; kontrol pemutar mengikuti pola Spotify dengan opsi *Stop / Reset ke 00:00* di *Queue Bottom Sheet*).
- **Audio-First + Switch to Video**: Fokus utama pada pengalaman musik dengan toggle segmented **`Audio | Video`** di layar *Now Playing* (mirip fitur *Switch to Video* Spotify modern).
- **Sumber Media Hybrid**:
  1. Bundel offline bawaan di APK (`res/raw/video1..3.mp4`).
  2. Scan file audio & video lokal dari penyimpanan perangkat (`MediaStore`).
  3. Kurasi URL stream bebas royalti bawaan.
  4. Form **Tambah Stream dari URL** (URL audio wajib, URL video opsional, tersimpan di SQLite).
- **Stack Ringan (Pure Android SDK Java)**: Tanpa Gradle wrapper/AndroidX/library eksternal agar build tetap instan (< 5 detik) via `build_apk.sh` (`aapt2` + `javac` + `d8` + `zipalign` + `apksigner`) dan ringan di perangkat/emulator RAM 8 GB.

---

## 2. Arsitektur & Struktur Paket (Multi-Activity + `PlaybackService`)

Dipilih pendekatan **Multi-Activity + `PlaybackService`** (Pendekatan C):

- Transisi antar tab utama (`HomeActivity`, `SearchActivity`, `LibraryActivity`) memakai `overridePendingTransition(0, 0)` agar Mini Player dan Bottom Nav tidak berkedip.
- `NowPlayingActivity` dibuka dengan animasi *slide-up*.
- Komponen `MiniPlayerController` mengikat `<include layout="@layout/view_mini_player" />` secara seragam di tiap Activity ke `PlaybackService` yang sama.

```text
app/src/main/java/com/an/music/
├── model/
│   ├── Track.java                // id, title, artist, album, audioUri, videoUri, coverUrl, sourceType, durationMs, accentColor, isLiked, playCount, lastPlayedAt
│   ├── Playlist.java             // id, name, description, accentColor, systemKey, trackCount
│   └── PlaybackState.java        // currentTrack, queue, queueIndex, isPlaying, isBuffering, isVideoMode, shuffle, repeatMode, pos, duration
├── data/
│   ├── MusicDbHelper.java        // SQLiteOpenHelper (an_music.db): tracks, playlists, playlist_tracks
│   ├── SeedCatalog.java          // Data awal: 3 track bundel offline + kurasi URL stream bebas royalti + playlist sistem
│   ├── LocalMediaScanner.java    // Scanner MediaStore Audio & Video dengan permission adaptif API 33+ vs <= 32
│   └── ArtworkLoader.java        // Cache LRU in-memory + HTTP image loader + generator cover art Canvas prosedural
├── playback/
│   ├── PlaybackService.java      // Foreground Service + MediaPlayer + MediaSession + Notification.MediaStyle + AudioFocus
│   ├── QueueManager.java         // Antrean aktif, Shuffle (Fisher-Yates), Repeat (OFF/ALL/ONE), Play Next, Add to Queue
│   └── PlaybackListener.java     // Callback state, progress, buffering, error, video size/ready ke Activity
├── ui/
│   ├── BaseNavActivity.java      // Insets edge-to-edge, Bottom Nav 3 tab, binding PlaybackService & MiniPlayerController
│   ├── MiniPlayerController.java // Reusable controller bar mini player + progress line 2dp + Like & Play/Pause
│   ├── HomeActivity.java         // Launcher: greeting waktu, wordmark an., quick-pick 2x3, Baru Diputar, Koleksi Video
│   ├── SearchActivity.java       // Search bar real-time, filter chip, grid kategori 2x3
│   ├── LibraryActivity.java      // Liked Songs, filter chip, Scan HP, Buat Playlist, Tambah dari URL
│   ├── PlaylistDetailActivity.java // Header gradien dinamis, Play All / Shuffle, daftar lagu + menu aksi
│   ├── NowPlayingActivity.java   // Full player slide-up: Audio|Video toggle (SurfaceView sync), SeekBar, Queue sheet
│   └── Dialogs.java              // Modal: Tambah URL, Buat/Rename Playlist, Pilih Playlist, Queue Bottom Sheet, Menu Track
└── adapter/
    ├── TrackAdapter.java         // Baris lagu/video (cover, judul, artis, badge VIDEO/STREAM/OFFLINE, EQ aktif, menu)
    └── PlaylistAdapter.java      // Baris/kartu playlist
```

---

## 3. Sistem Visual & Desain Layar (Ref: FigCraft)

- **Palet (Spotify Authentic Dark)**:
  - Base background: `#121212`
  - Surface card / sheet: `#181818`, elevated `#242424` / `#282828`
  - Brand accent: `#1DB954` (hover/bright `#1ED760`)
  - Typography: Primary `#FFFFFF`, Secondary `#B3B3B3`, Muted `#727272`
  - Dynamic album tints: `#3D2B56` (Plum), `#1D3B34` (Pine), `#4A2A1C` (Amber), dan tint per track
  - Error / destructive: `#E91429`
- **Halaman di FigCraft (`design/an-music-ui.figcraft`)**:
  - `00 · Design System & Tokens`
  - `01 · Core Tabs (Home, Search, Library)` — `01A HomeActivity`, `01B SearchActivity`, `01C LibraryActivity`
  - `02 · Playback & Detail (Playlist, Now Playing, Queue)` — `02A PlaylistDetailActivity`, `02B NowPlaying (Audio)`, `02C NowPlaying (Video)`, `02D Queue Bottom Sheet`, `02E Tambah dari URL Modal`
- **Perbaikan bug visual versi lama**:
  - Terapkan `OnApplyWindowInsetsListener` di semua Activity agar header dan bottom nav tidak bertabrakan dengan status bar / gesture bar Android 15–17.
  - SeekBar tipis `3dp` dengan `thumb` lingkaran `12dp` dan padding horizontal agar tidak terpotong di `00:00` atau akhir durasi.
  - Cover art prosedural / thumbnail selalu tampil sehingga tidak ada kotak hitam kosong sebelum pemutaran.

---

## 4. Model Data & Alur Media Hybrid

### 4.1 Skema SQLite (`an_music.db`)
- **`tracks`**: `id` PK, `title`, `artist`, `album`, `audio_uri`, `video_uri` (nullable), `cover_url` (nullable), `source_type` (`BUNDLED` | `LOCAL` | `STREAM` | `CUSTOM_URL`), `duration_ms`, `accent_color`, `is_liked`, `play_count`, `last_played_at`, `created_at`.
- **`playlists`**: `id` PK, `name`, `description`, `accent_color`, `system_key` (nullable: `LIKED`, `VIDEO`, `STREAM`, `LOCAL`, `FEATURED`), `created_at`.
- **`playlist_tracks`**: `playlist_id`, `track_id`, `position` (PK komposit / index).
- **`SharedPreferences` (`an_prefs`)**: `last_track_id`, `last_position_ms`, `shuffle`, `repeat_mode`, `video_mode`.

### 4.2 Sinkronisasi Audio ↔ Video
`PlaybackService` memegang satu `MediaPlayer`:
- **Satu URI (`audio_uri.equals(video_uri)`)**: Beralih Audio ↔ Video cukup via `setDisplay(surfaceHolder)` / `setDisplay(null)` — instan tanpa reload dan tanpa memutus suara.
- **Dua URI berbeda**: Simpan `savedPos` & `wasPlaying`, lakukan `reset()` → `setDataSource(targetUri)` → `prepareAsync()`, lalu di `onPrepared()` langsung `seekTo(savedPos)` dan `start()` bila `wasPlaying`.
- Saat `SurfaceView` dihancurkan (pindah layar / kunci layar), `setDisplay(null)` dipanggil aman agar audio tetap berjalan di latar belakang.

### 4.3 Izin & Foreground Service
- `INTERNET`, `WAKE_LOCK`
- `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (`android:foregroundServiceType="mediaPlayback"` pada `<service>`)
- `POST_NOTIFICATIONS` (diminta runtime di API 33+ untuk notifikasi media `Notification.MediaStyle`)
- `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO` (API 33+) dan `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) untuk scan perangkat.

### 4.4 Penanganan Error
- Gagal memuat stream / timeout / codec tidak didukung → hentikan spinner buffering, tampilkan Toast/pesan jelas (*"Stream tidak dapat dimuat — periksa koneksi atau URL"*), antrean tetap utuh.
- Izin ditolak → aplikasi tetap berfungsi normal untuk katalog bundel & stream URL.
- Playlist / hasil pencarian kosong → *empty state* rapi dengan tombol aksi cepat (*Scan HP* / *Tambah URL*).
- Audio focus loss → pause otomatis; transient ducking menurunkan volume sementara.

---

## 5. Build Pipeline & Pengujian

- **`build_apk.sh`**: Mengompilasi semua `.java` secara rekursif di `app/src/main/java/`, generate `R.java` untuk `com.an.music`, output APK `output/an-music.apk`.
- **`app/build.gradle`**: Diperbarui ke `namespace` / `applicationId` `com.an.music`.
- **`run_emulator.sh`**: Memasang `output/an-music.apk` dan meluncurkan `com.an.music/.ui.HomeActivity`.
- **Migrasi paket**: Menghapus package lama `com.kelompok.pemutarvideo` agar tidak ada launcher ganda.
- **Verifikasi**:
  - Build bersih & `apksigner verify output/an-music.apk`.
  - Uji fungsional di emulator (`emulator-5554`): launch & insets, playback + Mini Player lintas tab, Audio ↔ Video position sync, Queue sheet (Play Next / Hapus / Stop), Search + filter chip, Tambah URL (valid & invalid), Buat Playlist & persistensi SQLite setelah `force-stop`, notifikasi media.
  - Verifikasi visual via screenshot setiap layar utama dibandingkan dengan FigCraft.
