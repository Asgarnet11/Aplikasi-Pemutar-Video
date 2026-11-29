# Panduan Implementasi Sketchware Pro - Pemutar Video

Dokumen ini adalah panduan teknis jika kelompok ingin menyusun ulang atau mendemokan aplikasi menggunakan **Sketchware Pro** di ponsel Android. Logika di bawah ini 100% identik dengan implementasi Android Studio yang telah dibuat.

---

## 1. Rancangan Layout (View)

Buka `main.xml` di Sketchware Pro dan susun komponen secara vertikal:

| ID Komponen | Tipe Widget | Properti / Keterangan |
|---|---|---|
| `textHeader` | TextView | Text: "Aplikasi Pemutar Video", TextSize: 20sp, TextStyle: Bold, Gravity: Center |
| `videoView1` | VideoView | Width: `match_parent`, Height: `220dp` (bungkus dalam LinearLayout atau FrameLayout hitam) |
| `textJudul` | TextView | Text: "Judul: Memuat video...", TextSize: 16sp, TextStyle: Bold |
| `linearControls` | LinearLayout (Horizontal) | Width: `match_parent`, Height: `wrap_content`, Padding: `8dp` |
| `btnPrev` | Button (di dalam linearControls) | Text: "Prev", Weight: `1` |
| `btnPlay` | Button (di dalam linearControls) | Text: "Play", Weight: `1` |
| `btnPause` | Button (di dalam linearControls) | Text: "Pause", Weight: `1` |
| `btnStop` | Button (di dalam linearControls) | Text: "Stop", Weight: `1` |
| `btnNext` | Button (di dalam linearControls) | Text: "Next", Weight: `1` |
| `textAnggota` | TextView | Text: "TUGAS UTS - PEMUTAR VIDEO\nKelompok X\n1. Anggota 1 (NIM)\n2. Anggota 2 (NIM)\n3. Anggota 3 (NIM)", TextSize: 13sp |

---

## 2. Variabel & List (Variable Manager)

Tambahkan variabel berikut:
* **Number**: `currentIndex`
* **String**: `state`
* **List String**: `listJudul`
* **List String**: `listSumber`

---

## 3. Event `onCreate`

Pada event `Activity` -> `onCreate`, susun blok berikut:

```text
// 1. Tambah Data Judul ke List
listJudul add "Video 1 - Pengantar UTS"
listJudul add "Video 2 - Kontrol Playback"
listJudul add "Video 3 - Sesi Penutup"

// 2. Tambah Data Sumber Video (bisa path lokal raw/assets atau URL daring)
// Contoh link daring / resource lokal:
listSumber add "android.resource://" + getPackageName() + "/" + R.raw.video1
listSumber add "android.resource://" + getPackageName() + "/" + R.raw.video2
listSumber add "android.resource://" + getPackageName() + "/" + R.raw.video3

// 3. Set Indeks Awal
currentIndex = 0
state = "STOPPED"

// 4. Panggil More Block muatVideo
muatVideo(currentIndex)

// 5. Set Nama Anggota
textAnggota.setText("TUGAS UTS - PEMUTAR VIDEO\nKelompok X\n1. Nama Anggota 1 (NIM: ...)\n2. Nama Anggota 2 (NIM: ...)\n3. Nama Anggota 3 (NIM: ...)")
```

---

## 4. More Block: `muatVideo(index)`

Buat More Block baru bernama `muatVideo` dengan parameter `index` (tipe `Number`):

```text
// Blok Logika:
videoView1 set video URI: Uri.parse(listSumber get at (index))
textJudul set text: "Judul: " + (listJudul get at (index))
```

*Kode Langsung (Add Source Directly)*:
```java
videoView1.setVideoURI(Uri.parse(listSumber.get((int)index)));
textJudul.setText("Judul: " + listJudul.get((int)index));
```

---

## 5. Logika Event Tombol (View Events)

### A. `btnPlay.onClick`
```java
videoView1.start();
state = "PLAYING";
```

### B. `btnPause.onClick`
```java
if (videoView1.isPlaying()) {
    videoView1.pause();
    state = "PAUSED";
}
```

### C. `btnStop.onClick` (Sesuai FR-04 & System Design)
```java
videoView1.pause();
videoView1.seekTo(0);
state = "STOPPED";
```

### D. `btnNext.onClick` (Wrap-around Sesuai FR-05)
```java
currentIndex = (currentIndex + 1) % listSumber.size();
muatVideo(currentIndex);
videoView1.start();
state = "PLAYING";
```

### E. `btnPrev.onClick` (Wrap-around Sesuai FR-06)
```java
currentIndex = (currentIndex - 1 + listSumber.size()) % listSumber.size();
muatVideo(currentIndex);
videoView1.start();
state = "PLAYING";
```

---

## 6. Event Video (OnCompletion & OnError)

Di event komponen `videoView1` (atau melalui blok `Add Source Directly` di `onCreate`):

```java
// Otomatis pindah ke video berikutnya saat video selesai (FR-09)
videoView1.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
    @Override
    public void onCompletion(MediaPlayer mp) {
        currentIndex = (currentIndex + 1) % listSumber.size();
        muatVideo(currentIndex);
        videoView1.start();
        state = "PLAYING";
    }
});

// Toast jika video gagal dimuat
videoView1.setOnErrorListener(new MediaPlayer.OnErrorListener() {
    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        SketchwareUtil.showMessage(getApplicationContext(), "Video tidak dapat diputar");
        return true;
    }
});
```

