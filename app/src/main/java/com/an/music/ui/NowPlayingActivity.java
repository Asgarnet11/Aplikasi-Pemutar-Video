package com.an.music.ui;

import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Track;
import com.an.music.playback.PlaybackService;
import com.an.music.playback.QueueManager;
import com.an.music.util.TimeUtils;

public class NowPlayingActivity extends BaseNavActivity implements SurfaceHolder.Callback {
    private View root;
    private View topBar;
    private View toggleRow;
    private View controlsContainer;
    private View videoWrap;
    private FrameLayout videoFrame;
    private SurfaceView surfaceView;
    private ImageView coverArt;
    private ProgressBar buffering;

    private TextView contextLabel;
    private TextView contextName;
    private TextView tabAudio;
    private TextView tabVideo;
    private TextView videoBadge;
    private TextView titleView;
    private TextView artistView;
    private TextView sourceBadge;
    private TextView timePos;
    private TextView timeDur;
    private TextView modeHint;
    private TextView btnOffline;
    private TextView btnEq;
    private TextView btnTimer;

    private ImageButton btnLike;
    private ImageButton btnShuffle;
    private ImageButton btnPlayPause;
    private ImageButton btnRepeat;
    private ImageButton btnFullscreen;
    private SeekBar seekBar;

    private boolean isUserSeeking = false;
    private boolean isFullscreen = false;
    private Track activeTrack;
    private long lastRenderedTrackId = -1;
    private boolean currentVideoMode = false;
    private boolean surfaceReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_now_playing);

        root = findViewById(R.id.npRoot);
        topBar = findViewById(R.id.npTopBar);
        toggleRow = findViewById(R.id.npToggleRow);
        controlsContainer = findViewById(R.id.npControlsContainer);
        videoWrap = findViewById(R.id.npVideoWrap);
        videoFrame = findViewById(R.id.npVideoFrame);
        surfaceView = findViewById(R.id.npSurfaceView);
        coverArt = findViewById(R.id.npCoverArt);
        buffering = findViewById(R.id.npBuffering);

        contextLabel = findViewById(R.id.npContextLabel);
        contextName = findViewById(R.id.npContextName);
        tabAudio = findViewById(R.id.npTabAudio);
        tabVideo = findViewById(R.id.npTabVideo);
        videoBadge = findViewById(R.id.npVideoBadge);
        titleView = findViewById(R.id.npTitle);
        artistView = findViewById(R.id.npArtist);
        sourceBadge = findViewById(R.id.npSourceBadge);
        timePos = findViewById(R.id.npTimePos);
        timeDur = findViewById(R.id.npTimeDur);
        modeHint = findViewById(R.id.npModeHint);
        btnOffline = findViewById(R.id.npBtnOffline);
        btnEq = findViewById(R.id.npBtnEq);
        btnTimer = findViewById(R.id.npBtnTimer);

        btnLike = findViewById(R.id.npBtnLike);
        btnShuffle = findViewById(R.id.npBtnShuffle);
        btnPlayPause = findViewById(R.id.npBtnPlayPause);
        btnRepeat = findViewById(R.id.npBtnRepeat);
        btnFullscreen = findViewById(R.id.npBtnFullscreen);
        seekBar = findViewById(R.id.npSeekBar);

        applyEdgeToEdgeInsets(topBar, controlsContainer);
        surfaceView.getHolder().addCallback(this);

        // Tactile iOS Liquid Glass spring feedback on player controls
        GlassMotion.applyPressSpring(btnPlayPause);
        GlassMotion.applyPressSpring(findViewById(R.id.npBtnPrev));
        GlassMotion.applyPressSpring(findViewById(R.id.npBtnNext));
        GlassMotion.applyPressSpring(btnLike);
        GlassMotion.applyPressSpring(btnShuffle);
        GlassMotion.applyPressSpring(btnRepeat);
        GlassMotion.applyPressSpring(tabAudio);
        GlassMotion.applyPressSpring(tabVideo);
        GlassMotion.applyPressSpring(findViewById(R.id.npBtnLyrics));
        GlassMotion.applyPressSpring(btnEq);
        GlassMotion.applyPressSpring(btnTimer);
        GlassMotion.applyPressSpring(findViewById(R.id.npBtnQueue));
        GlassMotion.applyPressSpring(btnOffline);

        setupClicks();
    }

    private void setupClicks() {
        findViewById(R.id.npBtnClose).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { closeOrExitFullscreen(); }
        });

        findViewById(R.id.npBtnMore).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showTrackMenu(NowPlayingActivity.this, activeTrack, playbackService, null, null);
            }
        });

        tabAudio.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.setVideoMode(false);
            }
        });

        tabVideo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeTrack == null || !activeTrack.hasVideo()) {
                    Toast.makeText(NowPlayingActivity.this, "Track ini hanya tersedia dalam mode Audio", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (playbackService != null) playbackService.setVideoMode(true);
            }
        });

        btnFullscreen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleFullscreen();
            }
        });

        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.togglePlayPause();
            }
        });

        findViewById(R.id.npBtnPrev).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.previous();
            }
        });

        findViewById(R.id.npBtnNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.next(false);
            }
        });

        btnShuffle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.toggleShuffle();
            }
        });

        btnRepeat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (playbackService != null) playbackService.cycleRepeat();
            }
        });

        btnLike.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeTrack == null) return;
                boolean newLike = !activeTrack.isLiked;
                activeTrack.isLiked = newLike;
                MusicDbHelper.getInstance(NowPlayingActivity.this).setLiked(activeTrack.id, newLike);
                if (playbackService != null) playbackService.refreshTrackLike(activeTrack.id, newLike);
                btnLike.setImageResource(newLike ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
            }
        });

        findViewById(R.id.npBtnAddPlaylist).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showPickPlaylistDialog(NowPlayingActivity.this, activeTrack);
            }
        });

        btnOffline.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeTrack == null) return;
                if (com.an.music.data.OfflineCacheManager.isCachedOffline(NowPlayingActivity.this, activeTrack)) {
                    new android.app.AlertDialog.Builder(NowPlayingActivity.this)
                            .setTitle("Hapus File Offline?")
                            .setMessage("Lagu akan kembali ke mode streaming online dan ruang penyimpanan dibebaskan.")
                            .setNegativeButton("Batal", null)
                            .setPositiveButton("Hapus", new android.content.DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(android.content.DialogInterface d, int w) {
                                    if (com.an.music.data.OfflineCacheManager.removeOfflineCopy(NowPlayingActivity.this, activeTrack)) {
                                        if (playbackService != null) {
                                            playbackService.refreshTrackSource(activeTrack.id, activeTrack.audioUri, activeTrack.sourceType);
                                        }
                                        Toast.makeText(NowPlayingActivity.this, "File offline dihapus", Toast.LENGTH_SHORT).show();
                                        updateOfflineButton(activeTrack);
                                    }
                                }
                            }).show();
                } else if (com.an.music.data.OfflineCacheManager.canDownload(activeTrack)) {
                    btnOffline.setEnabled(false);
                    btnOffline.setText("↓ 0%");
                    com.an.music.data.OfflineCacheManager.downloadAsync(NowPlayingActivity.this, activeTrack,
                            new com.an.music.data.OfflineCacheManager.DownloadCallback() {
                                @Override
                                public void onProgress(int percent) {
                                    if (btnOffline != null) btnOffline.setText("↓ " + percent + "%");
                                }

                                @Override
                                public void onComplete(Track updated, java.io.File file) {
                                    btnOffline.setEnabled(true);
                                    if (playbackService != null) {
                                        playbackService.refreshTrackSource(updated.id, updated.audioUri, updated.sourceType);
                                    }
                                    Toast.makeText(NowPlayingActivity.this, "Tersimpan offline (Library → Lokal)", Toast.LENGTH_SHORT).show();
                                    updateOfflineButton(updated);
                                }

                                @Override
                                public void onError(String message) {
                                    btnOffline.setEnabled(true);
                                    updateOfflineButton(activeTrack);
                                    Toast.makeText(NowPlayingActivity.this, message, Toast.LENGTH_SHORT).show();
                                }
                            });
                }
            }
        });

        findViewById(R.id.npBtnQueue).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showQueueSheet(NowPlayingActivity.this, playbackService);
            }
        });

        findViewById(R.id.npBtnLyrics).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showLyricsDialog(NowPlayingActivity.this, activeTrack, playbackService);
            }
        });

        btnEq.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showAudioFxDialog(NowPlayingActivity.this, playbackService);
            }
        });

        btnTimer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showSleepTimerDialog(NowPlayingActivity.this, playbackService);
            }
        });

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) timePos.setText(TimeUtils.format(progress));
            }
            @Override
            public void onStartTrackingTouch(SeekBar sb) { isUserSeeking = true; }
            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                isUserSeeking = false;
                if (playbackService != null) playbackService.seekTo(sb.getProgress());
            }
        });
    }

    @Override
    protected void onServiceReady(PlaybackService service) {
        if (surfaceReady && currentVideoMode) {
            service.setVideoSurface(surfaceView.getHolder());
        }
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        if (state == null || state.currentTrack == null) {
            return;
        }
        activeTrack = state.currentTrack;
        currentVideoMode = state.isVideoMode && activeTrack.hasVideo();

        contextLabel.setText(currentVideoMode ? "MODE VIDEO · SINKRON" : "MEMUTAR DARI PLAYLIST");
        contextName.setText(state.contextTitle);

        titleView.setText(activeTrack.title);
        artistView.setText(activeTrack.artist);
        btnLike.setImageResource(activeTrack.isLiked ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        btnPlayPause.setImageResource(state.isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
        buffering.setVisibility(state.isBuffering ? View.VISIBLE : View.GONE);

        // Source / mode badge
        boolean isRadio = com.an.music.data.RadioBrowserClient.isRadioTrack(activeTrack);
        if (currentVideoMode) {
            sourceBadge.setText("VIDEO ON");
            sourceBadge.setTextColor(Color.parseColor("#E695AC"));
            sourceBadge.setBackgroundResource(R.drawable.bg_badge_stream);
        } else if (isRadio) {
            sourceBadge.setText("LIVE");
            sourceBadge.setTextColor(Color.parseColor("#E695AC"));
            sourceBadge.setBackgroundResource(R.drawable.bg_badge_stream);
        } else {
            sourceBadge.setText(activeTrack.getSourceBadgeLabel());
            sourceBadge.setTextColor(Color.parseColor("#FBF3EF"));
            sourceBadge.setBackgroundResource(R.drawable.bg_badge_offline);
        }
        seekBar.setEnabled(!isRadio);
        updateOfflineButton(activeTrack);

        // Shuffle / Repeat states
        btnShuffle.setColorFilter(state.shuffleEnabled ? Color.parseColor("#F5D2BE") : Color.parseColor("#BFA8AE"));
        if (state.repeatMode == QueueManager.REPEAT_ONE) {
            btnRepeat.setImageResource(R.drawable.ic_repeat_one);
            btnRepeat.setColorFilter(Color.parseColor("#F5D2BE"));
        } else if (state.repeatMode == QueueManager.REPEAT_ALL) {
            btnRepeat.setImageResource(R.drawable.ic_repeat);
            btnRepeat.setColorFilter(Color.parseColor("#F5D2BE"));
        } else {
            btnRepeat.setImageResource(R.drawable.ic_repeat);
            btnRepeat.setColorFilter(Color.parseColor("#BFA8AE"));
        }

        // Audio / Video toggle pills (warm peach active matching reference)
        boolean hasVid = activeTrack.hasVideo();
        tabVideo.setAlpha(hasVid ? 1f : 0.45f);
        if (currentVideoMode) {
            tabAudio.setBackground(null);
            tabAudio.setTextColor(Color.parseColor("#BFA8AE"));
            tabAudio.setTypeface(null, Typeface.NORMAL);
            tabVideo.setBackgroundResource(R.drawable.bg_pill_toggle_rose);
            tabVideo.setTextColor(Color.parseColor("#1A1015"));
            tabVideo.setTypeface(null, Typeface.BOLD);

            coverArt.setVisibility(View.GONE);
            videoWrap.setVisibility(View.VISIBLE);
            videoBadge.setText(activeTrack.isStreamSource() ? "●  STREAM · VIDEO" : "●  VIDEO · HD");
            modeHint.setText("⊡  Layar penuh");
            modeHint.setTextColor(Color.parseColor("#E695AC"));
            if (playbackService != null && surfaceReady) {
                playbackService.setVideoSurface(surfaceView.getHolder());
            }
        } else {
            tabAudio.setBackgroundResource(R.drawable.bg_pill_toggle_active);
            tabAudio.setTextColor(Color.parseColor("#1A1015"));
            tabAudio.setTypeface(null, Typeface.BOLD);
            tabVideo.setBackground(null);
            tabVideo.setTextColor(Color.parseColor("#BFA8AE"));
            tabVideo.setTypeface(null, Typeface.NORMAL);

            coverArt.setVisibility(View.VISIBLE);
            videoWrap.setVisibility(View.GONE);
            modeHint.setText(hasVid ? getString(R.string.np_video_available) : getString(R.string.np_audio_only));
            modeHint.setTextColor(hasVid ? Color.parseColor("#F5D2BE") : Color.parseColor("#8A7379"));
            if (playbackService != null) {
                playbackService.setVideoSurface(null);
            }
        }

        // Warm espresso-plum dynamic background gradient
        int tint = currentVideoMode ? 0xFF3A1E2B : ArtworkLoader.blendWarm(activeTrack.accentColor, 0xFF3D222D, 0.35f);
        GradientDrawable grad = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{tint, 0xFF1F1319, 0xFF120C10});
        root.setBackground(grad);

        if (activeTrack.id != lastRenderedTrackId) {
            lastRenderedTrackId = activeTrack.id;
            ArtworkLoader.loadTrackCover(coverArt, activeTrack, 512);
        }
        if (!currentVideoMode) {
            GlassMotion.animateCoverArtPlayState(coverArt, state.isPlaying);
        }

        if (btnEq != null) {
            btnEq.setTextColor(state.eqEnabled ? Color.parseColor("#F5D2BE") : Color.parseColor("#BFA8AE"));
        }
        updateTimerLabel(state.sleepRemainingMs);
        onProgressChanged(state.positionMs, state.durationMs);
    }

    private void updateOfflineButton(Track t) {
        if (btnOffline == null) return;
        if (com.an.music.data.OfflineCacheManager.isCachedOffline(this, t)) {
            btnOffline.setVisibility(View.VISIBLE);
            btnOffline.setText("✓ Offline");
            btnOffline.setTextColor(Color.parseColor("#F5D2BE"));
            btnOffline.setBackgroundResource(R.drawable.bg_badge_stream);
        } else if (com.an.music.data.OfflineCacheManager.canDownload(t)) {
            btnOffline.setVisibility(View.VISIBLE);
            if (btnOffline.isEnabled()) btnOffline.setText("↓ Offline");
            btnOffline.setTextColor(Color.parseColor("#FBF3EF"));
            btnOffline.setBackgroundResource(R.drawable.bg_badge_offline);
        } else {
            btnOffline.setVisibility(View.GONE);
        }
    }

    private void updateTimerLabel(long remainingMs) {
        if (btnTimer == null) return;
        if (remainingMs > 0L) {
            btnTimer.setText("☾ " + TimeUtils.format((int) Math.min(remainingMs, Integer.MAX_VALUE)));
            btnTimer.setTextColor(Color.parseColor("#F5D2BE"));
        } else {
            btnTimer.setText("☾  Timer");
            btnTimer.setTextColor(Color.parseColor("#BFA8AE"));
        }
    }

    @Override
    public void onProgressChanged(int positionMs, int durationMs) {
        if (!isUserSeeking) {
            boolean isRadio = com.an.music.data.RadioBrowserClient.isRadioTrack(activeTrack);
            if (isRadio) {
                seekBar.setMax(100);
                seekBar.setProgress(100);
                timePos.setText("● LIVE");
                timeDur.setText("24/7");
            } else {
                if (durationMs > 0) {
                    seekBar.setMax(durationMs);
                    seekBar.setProgress(Math.min(positionMs, durationMs));
                    timeDur.setText(TimeUtils.format(durationMs));
                }
                timePos.setText(TimeUtils.format(positionMs));
            }
        }
        if (playbackService != null) {
            updateTimerLabel(playbackService.getSleepRemainingMs());
        }
    }

    @Override
    public void onVideoSizeChanged(int width, int height) {
        if (width <= 0 || height <= 0 || videoFrame == null || isFullscreen) return;
        int frameW = videoFrame.getWidth();
        if (frameW <= 0) frameW = getResources().getDisplayMetrics().widthPixels - dp(40);
        int targetH = Math.round((frameW * (float) height) / width);
        targetH = Math.max(dp(160), Math.min(targetH, dp(280)));
        ViewGroup.LayoutParams lp = videoFrame.getLayoutParams();
        lp.height = targetH;
        videoFrame.setLayoutParams(lp);
    }

    private void toggleFullscreen() {
        isFullscreen = !isFullscreen;
        if (isFullscreen) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            topBar.setVisibility(View.GONE);
            toggleRow.setVisibility(View.GONE);
            controlsContainer.setVisibility(View.GONE);
            root.setPadding(0, 0, 0, 0);
            ViewGroup.LayoutParams lp = videoFrame.getLayoutParams();
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            videoFrame.setLayoutParams(lp);
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen_exit);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            topBar.setVisibility(View.VISIBLE);
            toggleRow.setVisibility(View.VISIBLE);
            controlsContainer.setVisibility(View.VISIBLE);
            root.setPadding(dp(20), 0, dp(20), 0);
            ViewGroup.LayoutParams lp = videoFrame.getLayoutParams();
            lp.height = dp(202);
            videoFrame.setLayoutParams(lp);
            btnFullscreen.setImageResource(R.drawable.ic_fullscreen);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
    }

    private void closeOrExitFullscreen() {
        if (isFullscreen) {
            toggleFullscreen();
        } else {
            finish();
            overridePendingTransition(0, R.anim.slide_out_down);
        }
    }

    @Override
    public void onBackPressed() {
        closeOrExitFullscreen();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        if (playbackService != null && currentVideoMode) {
            playbackService.setVideoSurface(holder);
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        surfaceReady = true;
        if (playbackService != null && currentVideoMode) {
            playbackService.setVideoSurface(holder);
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        if (playbackService != null) {
            playbackService.setVideoSurface(null);
        }
    }

    @Override
    protected void onStop() {
        if (playbackService != null) {
            playbackService.setVideoSurface(null);
        }
        super.onStop();
    }
}
