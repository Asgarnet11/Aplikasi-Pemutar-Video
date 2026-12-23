# `an` Music & Video Player Implementation Plan

> **For Antigravity:** REQUIRED WORKFLOW: Use `.agent/workflows/execute-plan.md` to execute this plan in single-flow mode.

**Goal:** Mengubah proyek `Aplikasi Pemutar Video` menjadi aplikasi pemutar musik & video bergaya Spotify bernama **`an`** (`com.an.music`) dengan arsitektur Multi-Activity + `PlaybackService`, sumber media hybrid (bundel offline, kurasi stream, manual URL, scan perangkat `MediaStore`), dan toggle **Audio ↔ Video** tersinkron tanpa reset detik.

**Architecture:** Multi-Activity (`HomeActivity`, `SearchActivity`, `LibraryActivity`, `PlaylistDetailActivity`, `NowPlayingActivity`) yang semuanya terhubung ke satu foreground `PlaybackService` (`MediaPlayer` + `MediaSession` + `Notification.MediaStyle` + `AudioFocus`). Data disimpan di SQLite (`an_music.db`), UI dibangun 100% dari XML & Java murni berdasarkan spesifikasi desain di `design/an-music-ui.figcraft`, dan APK dibangun via `build_apk.sh` (`aapt2` + `javac` + `d8` + `zipalign` + `apksigner`).

**Tech Stack:** Pure Android SDK (Java 8 compatible, `minSdk=21`, `targetSdk=35`, `compileSdk=37`), SQLiteOpenHelper, MediaPlayer, MediaSession, Notification.MediaStyle, SurfaceView, MediaStore, HttpURLConnection, build-tools `36.0.0`.

---

## Ringkasan Tugas

1. **Task 1 — Build Pipeline & Manifest Migration**: Update `build_apk.sh`, `run_emulator.sh`, `app/build.gradle`, `AndroidManifest.xml`, hapus package lama `com.kelompok.pemutarvideo`.
2. **Task 2 — Design System Resources & Vector Icons**: `colors.xml`, `strings.xml`, `styles.xml`, semua drawable shape/ripple/SeekBar/vector icons sesuai `design/an-music-ui.figcraft`.
3. **Task 3 — Models & Pure-Java Unit Tests (`QueueManager`)**: `Track`, `Playlist`, `PlaybackState`, `QueueManager`, `UrlValidator`, `TimeUtils` + unit test JVM (`tests/RunUnitTests.java`).
4. **Task 4 — SQLite Data Layer & Seed Catalog**: `MusicDbHelper`, `SeedCatalog` (3 bundel offline + kurasi stream terverifikasi + playlist sistem), `ArtworkLoader`, `LocalMediaScanner`.
5. **Task 5 — `PlaybackService` + `MediaSession` + `Notification.MediaStyle`**: Background audio, AudioFocus, queue control, sync **Audio ↔ Video** via `SurfaceView`/`setDisplay`, error handling & buffering callback.
6. **Task 6 — Shared Navigation, Mini Player & Adapters**: `view_mini_player.xml`, `view_bottom_nav.xml`, `MiniPlayerController`, `BaseNavActivity` (edge-to-edge insets), `TrackAdapter`, `PlaylistAdapter`, `Dialogs` (Add URL, Create/Rename Playlist, Pick Playlist, Queue Sheet, Track Menu).
7. **Task 7 — Core Tab Screens (`Home`, `Search`, `Library`)**: XML layouts + Java logic sesuai `01A`, `01B`, `01C` di FigCraft.
8. **Task 8 — Detail & Playback Screens (`PlaylistDetail`, `NowPlaying`)**: XML layouts + Java logic sesuai `02A`, `02B`, `02C` di FigCraft (termasuk `SurfaceView` toggle Audio ↔ Video & rotate fullscreen).
9. **Task 9 — Build, Verification & Emulator Visual Audit**: Jalankan unit test, `./build_apk.sh`, `apksigner verify`, install ke emulator, smoke test semua fitur + screenshot audit tiap layar utama.

---

### Task 1: Build Pipeline, Manifest & Package Migration

**Files:**
- Modify: `build_apk.sh`
- Modify: `run_emulator.sh`
- Modify: `app/build.gradle`
- Modify: `settings.gradle`
- Modify: `app/src/main/AndroidManifest.xml`
- Delete: `app/src/main/java/com/kelompok/pemutarvideo/MainActivity.java` (and old unused `activity_main.xml` replaced later)

**Step 1: Update `build_apk.sh` untuk kompilasi rekursif & APK `output/an-music.apk`**
- Cari seluruh `*.java` dengan `find app/src/main/java -name "*.java" > build/sources.txt`.
- Pass `-encoding UTF-8 --release 8 -cp "$PLATFORM/android.jar" -d build/obj @build/sources.txt build/gen/com/an/music/R.java`.
- Gunakan `d8 --lib "$PLATFORM/android.jar" --output build/dex $(find build/obj -name "*.class")` (penting untuk inner class & sub-package!).
- Sign ke `output/an-music.apk` (bersihkan `build/obj` & `build/dex` & `build/gen` di awal build agar tidak ada sisa `.class` lama).
- Pastikan script menguji keberadaan `output/an-music.apk` dan `apksigner verify`.

**Step 2: Update `run_emulator.sh`, `app/build.gradle`, `settings.gradle`**
- `run_emulator.sh` memasang `output/an-music.apk` dan menjalankan `com.an.music/.ui.HomeActivity`.
- `app/build.gradle` memakai `namespace 'com.an.music'` & `applicationId "com.an.music"`.
- `settings.gradle` memakai `rootProject.name = "an"`.

**Step 3: Update `AndroidManifest.xml`**
- `package="com.an.music"`
- Permissions:
  - `INTERNET`, `WAKE_LOCK`
  - `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
  - `POST_NOTIFICATIONS`
  - `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`
  - `READ_EXTERNAL_STORAGE` (`android:maxSdkVersion="32"`)
- `<application>` dengan `android:label="@string/app_name"`, `android:usesCleartextTraffic="true"` (agar stream HTTP publik/lokal juga bisa diuji bila user input URL `http://`), `android:theme="@style/AppTheme"`.
- Activities:
  - `.ui.HomeActivity` (`MAIN`/`LAUNCHER`, `launchMode="singleTop"`, `screenOrientation="portrait"`)
  - `.ui.SearchActivity` (`launchMode="singleTop"`, `screenOrientation="portrait"`)
  - `.ui.LibraryActivity` (`launchMode="singleTop"`, `screenOrientation="portrait"`)
  - `.ui.PlaylistDetailActivity` (`screenOrientation="portrait"`)
  - `.ui.NowPlayingActivity` (`configChanges="orientation|screenSize|keyboardHidden"`, supports fullscreen video toggle!)
- Service:
  - `.playback.PlaybackService` (`android:exported="false"`, `android:foregroundServiceType="mediaPlayback"`).

**Step 4: Hapus `app/src/main/java/com/kelompok/pemutarvideo/MainActivity.java`**

**Step 5: Commit**
```bash
git add -A && git commit -m "chore: migrate build pipeline and manifest to com.an.music"
```

---

### Task 2: Design System Resources & Vector Icons

**Files:**
- Modify: `app/src/main/res/values/colors.xml`
- Modify: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values/styles.xml`
- Create: `app/src/main/res/anim/slide_in_up.xml`, `app/src/main/res/anim/slide_out_down.xml`
- Create / Update drawables matching FigCraft:
  - Backgrounds/cards/chips/toggles: `bg_card.xml`, `bg_card_elevated.xml`, `bg_chip_active.xml`, `bg_chip_inactive.xml`, `bg_search_bar.xml`, `bg_mini_player.xml`, `bg_pill_toggle.xml`, `bg_pill_toggle_active.xml`, `bg_badge_video.xml`, `bg_badge_stream.xml`, `bg_badge_offline.xml`, `bg_circle_green.xml`, `bg_circle_white.xml`, `bg_circle_dark.xml`, `bg_bottom_sheet.xml`, `bg_dialog_dark.xml`, `bg_input_dark.xml`, `bg_stop_pill.xml`, `bg_btn_green_pill.xml`, `bg_btn_dark_pill.xml`, `bg_an_badge.xml`, `bg_overlay_tag.xml`
  - SeekBar & Mini Progress: `seekbar_spotify.xml`, `seekbar_thumb_spotify.xml`, `mini_progress_bar.xml`
  - Vector icons (24dp viewport): `ic_home_filled.xml`, `ic_home_outline.xml`, `ic_search.xml`, `ic_library_filled.xml`, `ic_library_outline.xml`, `ic_play.xml`, `ic_pause.xml`, `ic_skip_prev.xml`, `ic_skip_next.xml`, `ic_stop.xml`, `ic_shuffle.xml`, `ic_repeat.xml`, `ic_repeat_one.xml`, `ic_heart_filled.xml`, `ic_heart_outline.xml`, `ic_plus.xml`, `ic_plus_circle.xml`, `ic_more_vert.xml`, `ic_chevron_down.xml`, `ic_chevron_left.xml`, `ic_queue.xml`, `ic_fullscreen.xml`, `ic_fullscreen_exit.xml`, `ic_scan.xml`, `ic_video.xml`, `ic_close.xml`, `ic_launcher_foreground.xml`

**Step 1: Tulis `colors.xml`, `strings.xml`, `styles.xml`**
- `colors.xml`: `#121212`, `#181818`, `#242424`, `#282828`, `#333333`, `#1DB954`, `#1ED760`, `#FFFFFF`, `#B3B3B3`, `#727272`, `#3D2B56`, `#1D3B34`, `#4A2A1C`, `#E91429`, `#0B0B0B`.
- `styles.xml`: `AppTheme` berbasis `android:Theme.Material.NoActionBar` dengan statusBarColor/navigationBarColor transparan (`#00000000`) dan `windowBackground` `#121212`.
- `strings.xml`: `app_name = "an"` dan label Bahasa Indonesia yang natural.

**Step 2: Buat seluruh drawable shape, animations & vector icon**

**Step 3: Commit**
```bash
git add app/src/main/res && git commit -m "feat: add Spotify-dark design system resources and vector icons"
```

---

### Task 3: Models, Utilities & Pure-Java Unit Tests

**Files:**
- Create: `app/src/main/java/com/an/music/model/Track.java`
- Create: `app/src/main/java/com/an/music/model/Playlist.java`
- Create: `app/src/main/java/com/an/music/model/PlaybackState.java`
- Create: `app/src/main/java/com/an/music/playback/QueueManager.java`
- Create: `app/src/main/java/com/an/music/util/TimeUtils.java`
- Create: `app/src/main/java/com/an/music/util/UrlValidator.java`
- Create: `tests/RunUnitTests.java`

**Step 1: Tulis failing unit test di `tests/RunUnitTests.java`**
Menguji:
- `QueueManager`: `setQueue`, `next` wrap-around (`REPEAT_ALL` vs `REPEAT_OFF` vs `REPEAT_ONE`), `previous` wrap-around, `shuffle` toggle (mempertahankan track aktif di indeks 0 / posisi aktif & restore urutan asli saat shuffle dimatikan), `playNext`, `addToQueue`, `removeAt`.
- `UrlValidator`: valid `https://...`, `http://...`, menolak string kosong, menolak `ftp://`, `javascript:`, URL tanpa host.
- `TimeUtils`: `format(0) == "00:00"`, `format(84000) == "01:24"`, `format(3723000) == "62:03"`, nilai negatif → `"00:00"`.
- `Track.hasVideo()`: true bila `videoUri` non-null & non-empty.

**Step 2: Jalankan test untuk memastikan gagal**
Run: `javac -d /tmp/an_tests tests/RunUnitTests.java` (expected: FAIL — class belum ada).

**Step 3: Implementasikan model, `QueueManager`, `TimeUtils`, `UrlValidator`**

**Step 4: Kompilasi & jalankan unit test dengan `-ea`**
Run:
```bash
rm -rf /tmp/an_tests && mkdir -p /tmp/an_tests && \
javac --release 8 -d /tmp/an_tests \
  app/src/main/java/com/an/music/model/Track.java \
  app/src/main/java/com/an/music/model/Playlist.java \
  app/src/main/java/com/an/music/playback/QueueManager.java \
  app/src/main/java/com/an/music/util/TimeUtils.java \
  app/src/main/java/com/an/music/util/UrlValidator.java \
  tests/RunUnitTests.java && \
java -ea -cp /tmp/an_tests RunUnitTests
```
Expected: `ALL UNIT TESTS PASSED`

**Step 5: Commit**
```bash
git add app/src/main/java/com/an/music/model app/src/main/java/com/an/music/playback/QueueManager.java app/src/main/java/com/an/music/util tests/RunUnitTests.java
git commit -m "feat: add Track/Playlist models, QueueManager, utils and unit tests"
```

---

### Task 4: SQLite Data Layer, Seed Catalog, ArtworkLoader & LocalMediaScanner

**Files:**
- Create: `app/src/main/java/com/an/music/data/MusicDbHelper.java`
- Create: `app/src/main/java/com/an/music/data/SeedCatalog.java`
- Create: `app/src/main/java/com/an/music/data/ArtworkLoader.java`
- Create: `app/src/main/java/com/an/music/data/LocalMediaScanner.java`

**Step 1: Implement `MusicDbHelper`**
- Tabel `tracks`, `playlists`, `playlist_tracks` (dengan `ON DELETE CASCADE` atau cleanup eksplisit).
- Query helper lengkap:
  - `getAllTracks()`, `getTrackById(id)`, `getVideoTracks()`, `getTracksBySource(sourceType)`, `getLikedTracks()`, `getRecentlyPlayed(limit)`
  - `searchTracks(query, filter)` (`ALL` | `VIDEO` | `AUDIO` | `OFFLINE` | `STREAM`)
  - `insertTrack(track)` (dedup berdasarkan `audio_uri`), `setLiked(trackId, liked)`, `recordPlay(trackId)`, `deleteTrack(trackId)`
  - `getAllPlaylists()`, `getPlaylistBySystemKey(key)`, `getPlaylistTracks(playlistId)`, `createPlaylist(name, desc, color)`, `renamePlaylist(id, name)`, `deletePlaylist(id)`, `addTrackToPlaylist(playlistId, trackId)`, `removeTrackFromPlaylist(playlistId, trackId)`.

**Step 2: Implement `SeedCatalog`**
- Verifikasi cepat URL stream publik bebas royalti (mis. SoundHelix / archive / wikimedia) via `curl -sI` sebelum ditulis, atau fallback aman bila jaringan bermasalah.
- Seed 3 track bundel offline (`res/raw/video1..3.mp4`) + 3–4 track kurasi stream online + playlist sistem (`LIKED`, `VIDEO`, `STREAM`, `LOCAL`) + 2 playlist editorial awal (`Kopi & Kode`, `Malam Tenang`).
- Idempotent: hanya dijalankan jika tabel `tracks` / `playlists` kosong.

**Step 3: Implement `ArtworkLoader`**
- Cache `LruCache<String, Bitmap>` in-memory.
- Jika `coverUrl` berupa `http://`/`https://`, fetch asynchronous via `ExecutorService` + `HttpURLConnection` dan kirim balik ke main thread.
- Jika offline / `coverUrl` kosong, generate cover art geometris bergradien halus menggunakan `Canvas` dari `track.accentColor` + judul inisial / ikon halus (sehingga setiap track punya tampilan album art autentik tanpa kotak hitam kosong!).

**Step 4: Implement `LocalMediaScanner`**
- Scan `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` dan `MediaStore.Video.Media.EXTERNAL_CONTENT_URI` di background thread.
- Helper `hasMediaPermission(Context)` & `getRequiredPermissions()` adaptif API 33+ vs <= 32.
- Masukkan hasil ke `tracks` (`source_type = LOCAL`) dan kaitkan ke playlist sistem `LOCAL` (tanpa duplikat).

**Step 5: Commit**
```bash
git add app/src/main/java/com/an/music/data && git commit -m "feat: add SQLite database, seed catalog, artwork loader and local scanner"
```

---

### Task 5: `PlaybackService` + `MediaSession` + `Notification.MediaStyle`

**Files:**
- Create: `app/src/main/java/com/an/music/playback/PlaybackListener.java`
- Create: `app/src/main/java/com/an/music/playback/PlaybackService.java`

**Step 1: Define `PlaybackListener`**
- `onPlaybackStateChanged(PlaybackState state)`
- `onProgressChanged(int positionMs, int durationMs)`
- `onError(String message)`
- `onVideoSizeChanged(int width, int height)`

**Step 2: Implement `PlaybackService`**
- `LocalBinder` untuk binding dari `BaseNavActivity`, `PlaylistDetailActivity`, `NowPlayingActivity`.
- Mengelola satu `MediaPlayer`, `QueueManager`, `MediaSession`, `NotificationChannel` (`an_playback`), `Notification.MediaStyle` dengan aksi `ACTION_PREV`, `ACTION_PLAY_PAUSE`, `ACTION_NEXT`, dan `AudioFocus` (API 26+ `AudioFocusRequest` & fallback legacy).
- **`setVideoSurface(SurfaceHolder holder)` & `setVideoMode(boolean videoMode)`**:
  - Jika `audioUri.equals(videoUri)`: langsung `mediaPlayer.setDisplay(holder)` (atau `null` untuk mode Audio) — 0 ms jeda, posisi detik identik!
  - Jika berbeda: simpan `savedPos` + `wasPlaying`, `reset()` + `setDataSource()` + `prepareAsync()`, lalu `seekTo(savedPos)` dan `start()` bila `wasPlaying`.
- Progress ticker (`Handler` 300ms) saat `isPlaying()`.
- Simpan `last_track_id`, `last_position_ms`, `shuffle`, `repeat_mode`, `video_mode` ke `SharedPreferences("an_prefs")` dan catat `recordPlay(trackId)` di SQLite.
- `stopAndReset()`: pause + `seekTo(0)` + update state + notification.

**Step 3: Commit**
```bash
git add app/src/main/java/com/an/music/playback && git commit -m "feat: add PlaybackService with MediaSession, notification and Audio/Video sync"
```

---

### Task 6: Shared Navigation, Mini Player, Adapters & Dialogs

**Files:**
- Create: `app/src/main/res/layout/view_mini_player.xml`
- Create: `app/src/main/res/layout/view_bottom_nav.xml`
- Create: `app/src/main/res/layout/item_track.xml`
- Create: `app/src/main/res/layout/item_playlist.xml`
- Create: `app/src/main/res/layout/item_queue.xml`
- Create: `app/src/main/res/layout/dialog_add_url.xml`
- Create: `app/src/main/res/layout/dialog_queue.xml`
- Create: `app/src/main/res/layout/dialog_create_playlist.xml`
- Create: `app/src/main/java/com/an/music/ui/MiniPlayerController.java`
- Create: `app/src/main/java/com/an/music/ui/BaseNavActivity.java`
- Create: `app/src/main/java/com/an/music/adapter/TrackAdapter.java`
- Create: `app/src/main/java/com/an/music/adapter/PlaylistAdapter.java`
- Create: `app/src/main/java/com/an/music/ui/Dialogs.java`

**Step 1: Layout XML reusable** (persis mengikuti proporsi di `design/an-music-ui.figcraft`).
**Step 2: `MiniPlayerController` & `BaseNavActivity`** (insets edge-to-edge agar status bar / gesture bar tidak pernah tumpang tindih, binding `PlaybackService`, tab switching tanpa kedip via `overridePendingTransition(0, 0)`).
**Step 3: `TrackAdapter` & `PlaylistAdapter`** (highlight track aktif hijau `#1DB954`, badge `VIDEO` / `STREAM`, cover via `ArtworkLoader`, tombol menu `⋮`).
**Step 4: `Dialogs`** (Tambah Stream URL + validasi + dropdown playlist, Buat/Rename Playlist, Pilih Playlist, Track Action Menu, Queue Bottom Sheet dengan tombol **Hentikan & Kembali ke 00:00 (Stop)**).

**Step 5: Commit**
```bash
git add app/src/main/res/layout app/src/main/java/com/an/music/ui app/src/main/java/com/an/music/adapter && git commit -m "feat: add MiniPlayer, BaseNavActivity, adapters and dialogs"
```

---

### Task 7: Core Tab Screens (`Home`, `Search`, `Library`)

**Files:**
- Create: `app/src/main/res/layout/activity_home.xml`
- Create: `app/src/main/res/layout/activity_search.xml`
- Create: `app/src/main/res/layout/activity_library.xml`
- Create: `app/src/main/java/com/an/music/ui/HomeActivity.java`
- Create: `app/src/main/java/com/an/music/ui/SearchActivity.java`
- Create: `app/src/main/java/com/an/music/ui/LibraryActivity.java`

**Step 1: `HomeActivity`** (sesuai `01A · HomeActivity` di FigCraft): greeting dinamis sesuai jam, logo `an.`, tombol `+` Tambah URL, quick-pick grid 2×3, horizontal scroll *Baru diputar* & *Koleksi Video Musik*, Mini Player, Bottom Nav.
**Step 2: `SearchActivity`** (sesuai `01B · SearchActivity`): search bar putih kontras, filter chips real-time (`Semua`, `Ada Video`, `Audio`, `Stream`, `Offline`), grid kategori 2×3 saat query kosong & `ListView` hasil saat mengetik / memilih filter.
**Step 3: `LibraryActivity`** (sesuai `01C · LibraryActivity`): header *Koleksi Kamu*, tombol `+` (menu Buat Playlist / Tambah URL), chip filter (`Playlist`, `Lokal`, `Stream`, `Video`), tombol *Scan HP* dengan runtime permission check, daftar playlist & baris *Tambah dari URL*.

**Step 4: Commit**
```bash
git add app/src/main/res/layout/activity_home.xml app/src/main/res/layout/activity_search.xml app/src/main/res/layout/activity_library.xml app/src/main/java/com/an/music/ui/HomeActivity.java app/src/main/java/com/an/music/ui/SearchActivity.java app/src/main/java/com/an/music/ui/LibraryActivity.java
git commit -m "feat: implement Home, Search and Library screens"
```

---

### Task 8: Detail & Playback Screens (`PlaylistDetail`, `NowPlaying`)

**Files:**
- Create: `app/src/main/res/layout/activity_playlist_detail.xml`
- Create: `app/src/main/res/layout/activity_now_playing.xml`
- Create: `app/src/main/java/com/an/music/ui/PlaylistDetailActivity.java`
- Create: `app/src/main/java/com/an/music/ui/NowPlayingActivity.java`
- Remove: `app/src/main/res/layout/activity_main.xml` (legacy UTS layout)

**Step 1: `PlaylistDetailActivity`** (sesuai `02A`): gradien dinamis dari `playlist.accentColor`, cover besar ber-shadow, tombol Play All hijau & Shuffle, daftar lagu lengkap dengan menu `⋮`, Mini Player.
**Step 2: `NowPlayingActivity`** (sesuai `02B` & `02C`):
- Gradien dinamis dari `currentTrack.accentColor`.
- Segmented toggle **`Audio | Video`** (otomatis disabled/label *"Audio saja"* jika track tidak punya `videoUri`).
- Cover art besar (mode Audio) & `SurfaceView` rasio 16:9 dengan penyesuaian aspect ratio otomatis + tombol fullscreen rotate landscape (mode Video).
- Buffering spinner di atas media stage saat loading URL stream.
- SeekBar tipis `3dp` + `thumb` bulat `12dp` tanpa terpotong + timestamp monospace `mm:ss`.
- Kontrol: `Shuffle`, `Prev`, `Play/Pause` putih besar 64dp, `Next`, `Repeat` (Off/All/One).
- Utility row: `+ Playlist`, hint mode / Fullscreen, `Antrean (Queue)`.
- Slide-down dismiss saat tekan `⌄` atau Back (jika sedang fullscreen landscape, kembali ke portrait dulu!).

**Step 3: Commit**
```bash
git add -A && git commit -m "feat: implement PlaylistDetail and NowPlaying (Audio/Video switch)"
```

---

### Task 9: Build, Unit Tests & Emulator Visual Verification

**Step 1: Jalankan unit tests**
Run: `java -ea -cp /tmp/an_tests RunUnitTests` → Expected: PASS.

**Step 2: Build APK dengan `./build_apk.sh` dan verifikasi signature + manifest**
Run:
```bash
./build_apk.sh && \
/home/serv/Android/Sdk/build-tools/36.0.0/apksigner verify output/an-music.apk && \
/home/serv/Android/Sdk/build-tools/36.0.0/aapt dump badging output/an-music.apk | head -n 15
```
Expected: `BUILD BERHASIL!`, `application-label:'an'`, `launchable-activity: com.an.music.ui.HomeActivity`.

**Step 3: Jalankan emulator ringan (jika belum aktif), install APK, dan lakukan smoke test + screenshot audit**
- Tangkap screenshot untuk:
  - `output/an_01_home.png`
  - `output/an_02_search.png`
  - `output/an_03_library.png`
  - `output/an_04_playlist.png`
  - `output/an_05_now_playing_audio.png`
  - `output/an_06_now_playing_video.png`
  - `output/an_07_queue.png`
  - `output/an_08_add_url.png`
- Verifikasi visual tiap screenshot (insets, alignment, SeekBar thumb, Audio↔Video toggle, tidak ada crash di `logcat`).
- Perbaiki jika ada bug visual atau crash, rebuild & verifikasi ulang.

**Step 4: Commit akhir**
```bash
git add -A && git commit -m "feat: complete an music & video player v1.0"
```
