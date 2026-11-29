package com.kelompok.pemutarvideo;

import android.app.Activity;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    // Komponen UI
    private VideoView videoView1;
    private TextView textJudul;
    private TextView textStatus;
    private TextView textPosition;
    private TextView textDuration;
    private TextView textTrackCount;
    private TextView videoBadge;
    private TextView textAnggota;
    private SeekBar seekBar1;

    // Tombol Kontrol (ImageButton dengan ikon modern)
    private ImageButton btnPrev;
    private ImageButton btnPlay;
    private ImageButton btnPause;
    private ImageButton btnStop;
    private ImageButton btnNext;

    // Model Data Playlist
    private final List<String> listJudul = new ArrayList<>();
    private final List<Uri> listSumber = new ArrayList<>();
    private int currentIndex = 0;
    private String state = "STOPPED"; // STOPPED, PLAYING, PAUSED

    // Handler untuk Sinkronisasi SeekBar
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean isUserSeeking = false;

    private final Runnable updateSeekBarRunnable = new Runnable() {
        @Override
        public void run() {
            if (videoView1 != null && !isUserSeeking) {
                try {
                    if (videoView1.isPlaying()) {
                        int currentPos = videoView1.getCurrentPosition();
                        int duration = videoView1.getDuration();

                        if (duration > 0) {
                            seekBar1.setMax(duration);
                            seekBar1.setProgress(currentPos);
                            textPosition.setText(formatTime(currentPos));
                            textDuration.setText(formatTime(duration));
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            mHandler.postDelayed(this, 300);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 1. Inisialisasi Komponen UI
        initViews();

        // 2. Siapkan Playlist Video Lokal
        initPlaylist();

        // 3. Konfigurasi Event Listener VideoView
        setupVideoViewListeners();

        // 4. Konfigurasi Event Listener Tombol Kontrol
        setupButtonListeners();

        // 5. Muat video awal (indeks 0)
        if (!listSumber.isEmpty()) {
            currentIndex = 0;
            muatVideo(currentIndex);
        }
    }

    private void initViews() {
        videoView1 = findViewById(R.id.videoView1);
        textJudul = findViewById(R.id.textJudul);
        textStatus = findViewById(R.id.textStatus);
        textPosition = findViewById(R.id.textPosition);
        textDuration = findViewById(R.id.textDuration);
        textTrackCount = findViewById(R.id.textTrackCount);
        videoBadge = findViewById(R.id.videoBadge);
        textAnggota = findViewById(R.id.textAnggota);
        seekBar1 = findViewById(R.id.seekBar1);

        btnPrev = findViewById(R.id.btnPrev);
        btnPlay = findViewById(R.id.btnPlay);
        btnPause = findViewById(R.id.btnPause);
        btnStop = findViewById(R.id.btnStop);
        btnNext = findViewById(R.id.btnNext);
    }

    private void initPlaylist() {
        // Video 1
        listJudul.add("Video 1: Pengantar UTS");
        listSumber.add(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.video1));

        // Video 2
        listJudul.add("Video 2: Kontrol Playback");
        listSumber.add(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.video2));

        // Video 3
        listJudul.add("Video 3: Sesi Penutup");
        listSumber.add(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.video3));
    }

    private void setupVideoViewListeners() {
        videoView1.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                int duration = videoView1.getDuration();
                if (duration > 0) {
                    seekBar1.setMax(duration);
                    textDuration.setText(formatTime(duration));
                }
            }
        });

        // FR-09: Otomatis lanjut ke video berikutnya saat video selesai
        videoView1.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                putarNext();
            }
        });

        // Error handling
        videoView1.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                Toast.makeText(MainActivity.this, getString(R.string.error_load_video), Toast.LENGTH_SHORT).show();
                state = "STOPPED";
                updateStatusBadge();
                return true;
            }
        });

        // Listener SeekBar
        seekBar1.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    textPosition.setText(formatTime(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isUserSeeking = false;
                videoView1.seekTo(seekBar.getProgress());
            }
        });
    }

    private void setupButtonListeners() {
        // Tombol PLAY
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                putarPlay();
            }
        });

        // Tombol PAUSE
        btnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                putarPause();
            }
        });

        // Tombol STOP
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                putarStop();
            }
        });

        // Tombol NEXT (wrap-around)
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                putarNext();
            }
        });

        // Tombol PREVIOUS (wrap-around)
        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                putarPrevious();
            }
        });
    }

    /**
     * Memuat video berdasarkan indeks tanpa langsung start otomatis
     */
    private void muatVideo(int index) {
        if (index < 0 || index >= listSumber.size()) return;

        videoView1.setVideoURI(listSumber.get(index));
        textJudul.setText("Judul: " + listJudul.get(index));

        if (textTrackCount != null) {
            textTrackCount.setText(String.format(Locale.getDefault(), "%02d / %02d", (index + 1), listSumber.size()));
        }
        if (videoBadge != null) {
            videoBadge.setText("HD • VIDEO " + (index + 1));
        }

        seekBar1.setProgress(0);
        textPosition.setText("00:00");
        updateStatusBadge();
    }

    /**
     * FR-02: Play video
     */
    private void putarPlay() {
        if (!videoView1.isPlaying()) {
            videoView1.start();
            state = "PLAYING";
            updateStatusBadge();
        }
    }

    /**
     * FR-03: Pause video
     */
    private void putarPause() {
        if (videoView1.isPlaying()) {
            videoView1.pause();
            state = "PAUSED";
            updateStatusBadge();
        }
    }

    /**
     * FR-04: Stop video (pause dan kembali ke 00:00)
     */
    private void putarStop() {
        videoView1.pause();
        videoView1.seekTo(0);
        seekBar1.setProgress(0);
        textPosition.setText("00:00");
        state = "STOPPED";
        updateStatusBadge();
    }

    /**
     * FR-05: Next video dengan wrap-around
     */
    private void putarNext() {
        int total = listSumber.size();
        if (total == 0) return;

        currentIndex = (currentIndex + 1) % total;
        muatVideo(currentIndex);
        videoView1.start();
        state = "PLAYING";
        updateStatusBadge();
    }

    /**
     * FR-06: Previous video dengan wrap-around
     */
    private void putarPrevious() {
        int total = listSumber.size();
        if (total == 0) return;

        currentIndex = (currentIndex - 1 + total) % total;
        muatVideo(currentIndex);
        videoView1.start();
        state = "PLAYING";
        updateStatusBadge();
    }

    private void updateStatusBadge() {
        if ("PLAYING".equals(state)) {
            textStatus.setText("● MEMUTAR");
            textStatus.setTextColor(Color.parseColor("#10B981")); // Emerald
        } else if ("PAUSED".equals(state)) {
            textStatus.setText("❚❚ JEDA");
            textStatus.setTextColor(Color.parseColor("#F59E0B")); // Amber
        } else {
            textStatus.setText("■ BERHENTI");
            textStatus.setTextColor(Color.parseColor("#94A3B8")); // Muted Silver
        }
    }

    private String formatTime(int millis) {
        int seconds = (millis / 1000) % 60;
        int minutes = (millis / (1000 * 60)) % 60;
        return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mHandler.post(updateSeekBarRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        mHandler.removeCallbacks(updateSeekBarRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mHandler.removeCallbacks(updateSeekBarRunnable);
        try {
            videoView1.stopPlayback();
        } catch (Exception ignored) {
        }
    }
}
