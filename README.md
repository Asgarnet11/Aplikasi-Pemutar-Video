# an

Pemutar musik dan video Android (`com.an.music`) bergaya modern dengan fokus *audio-first* dan tombol pindah ke mode video. Dibangun memakai Java dan Android SDK murni tanpa dependensi Gradle/Maven eksternal, sehingga ukuran APK rilis **v2.0.0** hanya **283 KB**.

Tidak perlu API key, file `.env`, atau konfigurasi server tambahan — langsung install dan pakai.

## Pasang Cepat (APK Siap Pakai)

- File: [`output/an-music-v2.0.0.apk`](output/an-music-v2.0.0.apk) (`283 KB`, `versionCode 2`, `versionName 2.0.0`)
- Minimum OS: Android 5.0 (`minSdk 21`), `targetSdk 35`
- SHA-256: `d619edfe16c64d5558cce0dad785c9ab2e6cf87f6b11b79776e574c2fe1f29fe`

Salin file `.apk` ke HP Android lalu install seperti biasa (aktifkan izin install dari sumber tidak dikenal jika diminta). Jika menggunakan emulator atau HP via USB debugging:

```bash
adb install -r output/an-music-v2.0.0.apk
adb shell am start -n com.an.music/.ui.HomeActivity
```

## Fitur Utama

- **Pemutar Audio & Video Sinkron**
  - Foreground `PlaybackService` dengan `MediaSession`, kontrol notifikasi, dan manajemen `AudioFocus`.
  - Switch **Audio ↔ Video** di layar *Now Playing* (mendukung file lokal, URL MP4, dan mode fullscreen landscape).
  - Antrean putar (*Queue*) dengan tombol naik/turun urutan (`↑`/`↓`), hapus item, *Play Next*, *Add to Queue*, *Shuffle*, dan *Repeat* (`Off` / `All` / `One`).
- **Katalog & Streaming Online**
  - Playlist bawaan #1: **For Revenge — *Perayaan Patah Hati - Babak 1*** (9 track, menggunakan URL preview resmi 30 detik).
  - **Audius Open API**: rak *Trending Online* di *Discover* dan pencarian langsung *full-length* legal via tab *Search* (`Audius Full`).
  - **Radio Live 24/7**: stasiun radio Indonesia & Lo-Fi nonstop dari *Radio Browser API* dengan penanda `LIVE`.
  - Tambah stream kustom lewat URL MP3/MP4 (`+`) dan pindai file media lokal dari perangkat (`Library → Scan HP`).
- **Simpan Offline (Cache)**
  - Lagu streaming non-live (termasuk track Audius) bisa diunduh lewat tombol **`↓ Offline`** di *Now Playing* atau menu titik tiga lagu.
  - File disimpan di penyimpanan privat aplikasi (`files/offline_tracks/`) tanpa izin storage tambahan dan otomatis tampil di tab **Library → Lokal**.
  - Menghapus salinan offline akan mengembalikan track ke mode streaming online.
- **Lirik Layar Penuh**
  - Tampilan lirik fullscreen dengan gradien mengikuti warna cover lagu, baris aktif membesar otomatis, dan *tap-to-seek*.
  - Pencarian lirik otomatis multi-tahap: cache lokal → `LRCLIB /api/get` → swap artis/judul → fuzzy `LRCLIB /api/search` → fallback `lyrics.ovh`.
  - Judul berantakan khas upload Audius/YouTube (seperti `X2Download.com -`, `(Official Video)`, `(Remix)`, trailing YouTube ID, atau slug bertanda hubung) dibersihkan otomatis sebelum pencarian.
  - Tersedia pencarian lirik manual inline (ikon cari) dan editor lirik offline (`Edit`).
- **Equalizer, Bass Boost & Sleep Timer**
  - Equalizer 5-band bawaan Android SDK dengan 5 preset (`Flat`, `Bass`, `Pop`, `Rock`, `Vocal`) dan slider *Bass Boost*.
  - *Sleep Timer* (`5 / 15 / 30 / 45 / 60` menit atau matikan) dengan hitung mundur langsung di *Now Playing*.
- **Tampilan & Interaksi**
  - Palet gelap hangat (*Warm Espresso*, `#150E12`) dengan aksen *Soft Peach* (`#F5D2BE`) dan *Dusty Rose* (`#E695AC`).
  - Material *translucent* dengan garis rim kaca, animasi tekan pegas (*spring*), cover art yang menyusut saat *Pause*, kilau halus pada hero carousel *Discover*, serta `RenderEffect` blur di belakang bottom sheet pada Android 12+.

## API Terbuka & Batasan

| Layanan | Kegunaan | Catatan |
|---|---|---|
| [Audius API](https://api.audius.co) | Streaming *full-length* & pencarian | Tanpa API key; track yang tidak `is_streamable` atau dibatasi otomatis disaring. Kualitas metadata tergantung pengunggah. |
| [Radio Browser API](https://de1.api.radio-browser.info) | Radio live Indonesia & Lo-Fi 24/7 | Tanpa API key; memfilter stream `lastcheckok=1` dan melewati `.m3u8`/`.pls`. |
| [LRCLIB](https://lrclib.net) | Lirik synced (LRC) & teks | Tanpa API key; di-cache lokal agar tetap terbaca offline. |
| [lyrics.ovh](https://api.lyrics.ovh) | Fallback lirik teks | Dipakai jika LRCLIB tidak menemukan hasil cocok. |

Catatan:
- Track **For Revenge** bawaan hanya preview resmi 30 detik (tidak menyertakan file audio penuh berhak cipta di dalam repo/APK).
- Tidak semua audio di dunia punya lirik di katalog publik (misalnya jingle iklan atau instrumen langka). Untuk kasus tersebut, aplikasi menyediakan tombol cari manual dan input lirik sendiri.

## Struktur Proyek

```text
app/src/main/
  AndroidManifest.xml              # Konfigurasi paket, izin, dan versi (2.0.0)
  java/com/an/music/
    adapter/                       # TrackAdapter, PlaylistAdapter
    data/                          # MusicDbHelper (SQLite), SeedCatalog, ArtworkLoader,
                                   # LocalMediaScanner, AudiusClient, RadioBrowserClient,
                                   # LyricsClient, OfflineCacheManager
    model/                         # Track, Playlist, PlaybackState
    playback/                      # PlaybackService, QueueManager, PlaybackListener
    ui/                            # HomeActivity, SearchActivity, LibraryActivity,
                                   # PlaylistDetailActivity, NowPlayingActivity,
                                   # BaseNavActivity, MiniPlayerController, Dialogs, GlassMotion
    util/                          # LrcParser, LyricsQueryCleaner, TimeUtils, UrlValidator
  res/                             # Layout XML, drawable vektor/glass, warna, animasi, cover
design/an-music-ui.figcraft        # Sumber desain UI FigCraft (disinkron ke tema terbaru)
docs/plans/                        # Dokumen desain & catatan rencana pengembangan
output/an-music-v2.0.0.apk         # APK siap pakai terbaru
tests/RunUnitTests.java            # Unit test JVM murni (queue, validator, parser lirik)
build_apk.sh                       # Script build APK tanpa Gradle (aapt2 + javac + d8 + apksigner)
run_emulator.sh                    # Helper jalankan emulator Android ringan
```

Dokumen lama di root (`PRD(1).md`, `SYSTEM_DESIGN.md`, `TASKS.md`, `TODO.md`, `PANDUAN_SKETCHWARE.md`) merupakan arsip awal sebelum proyek berkembang dari pemutar video menjadi **`an`**.

## Build & Uji Lokal

Kebutuhan minimal di mesin Linux:
- JDK 8+ (sudah diuji dengan OpenJDK 27, target bytecode `--release 8`)
- Android SDK (`build-tools/36.0.0`, `platforms/android-37.0`)
- `zip` dan `keytool`

Jalankan unit test JVM murni:

```bash
mkdir -p /tmp/an_test
javac --release 8 -d /tmp/an_test \
  app/src/main/java/com/an/music/model/Track.java \
  app/src/main/java/com/an/music/model/Playlist.java \
  app/src/main/java/com/an/music/model/PlaybackState.java \
  app/src/main/java/com/an/music/playback/QueueManager.java \
  app/src/main/java/com/an/music/util/TimeUtils.java \
  app/src/main/java/com/an/music/util/UrlValidator.java \
  app/src/main/java/com/an/music/util/LrcParser.java \
  app/src/main/java/com/an/music/util/LyricsQueryCleaner.java \
  tests/RunUnitTests.java
java -cp /tmp/an_test RunUnitTests
rm -rf /tmp/an_test
```

Build APK dari kode sumber:

```bash
./build_apk.sh
```

Script ini menghasilkan `output/an-music.apk` yang sudah di-*zipalign* dan ditandatangani (skema v1, v2, dan v3 menggunakan keystore debug lokal di `build/debug.keystore`, tidak masuk Git). Untuk memverifikasi tanda tangan:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --verbose output/an-music.apk
```
