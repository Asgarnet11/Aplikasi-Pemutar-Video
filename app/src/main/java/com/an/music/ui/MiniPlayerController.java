package com.an.music.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Track;
import com.an.music.playback.PlaybackService;

public class MiniPlayerController {
    private final Activity activity;
    private final View root;
    private final View card;
    private final ImageView cover;
    private final TextView title;
    private final TextView artist;
    private final TextView videoTag;
    private final ImageButton btnLike;
    private final ImageButton btnPlayPause;
    private final ProgressBar progress;

    private PlaybackService service;
    private Track currentTrack;

    public MiniPlayerController(final Activity activity) {
        this.activity = activity;
        this.root = activity.findViewById(R.id.miniPlayerRoot);
        this.card = activity.findViewById(R.id.miniPlayerCard);
        this.cover = activity.findViewById(R.id.miniCover);
        this.title = activity.findViewById(R.id.miniTitle);
        this.artist = activity.findViewById(R.id.miniArtist);
        this.videoTag = activity.findViewById(R.id.miniVideoTag);
        this.btnLike = activity.findViewById(R.id.miniBtnLike);
        this.btnPlayPause = activity.findViewById(R.id.miniBtnPlayPause);
        this.progress = activity.findViewById(R.id.miniProgress);

        if (card != null) {
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(activity, NowPlayingActivity.class);
                    activity.startActivity(i);
                    activity.overridePendingTransition(R.anim.slide_in_up, 0);
                }
            });
        }
        if (btnPlayPause != null) {
            btnPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (service != null) service.togglePlayPause();
                }
            });
        }
        if (btnLike != null) {
            btnLike.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (currentTrack == null) return;
                    boolean newLike = !currentTrack.isLiked;
                    currentTrack.isLiked = newLike;
                    MusicDbHelper.getInstance(activity).setLiked(currentTrack.id, newLike);
                    if (service != null) service.refreshTrackLike(currentTrack.id, newLike);
                    btnLike.setImageResource(newLike ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
                }
            });
        }
    }

    public void attachService(PlaybackService service) {
        this.service = service;
    }

    public void render(PlaybackState state) {
        if (root == null) return;
        if (state == null || state.currentTrack == null) {
            root.setVisibility(View.GONE);
            return;
        }
        currentTrack = state.currentTrack;
        root.setVisibility(View.VISIBLE);

        title.setText(currentTrack.title);
        artist.setText(currentTrack.artist);
        videoTag.setVisibility(currentTrack.hasVideo() ? View.VISIBLE : View.GONE);
        ArtworkLoader.loadTrackCover(cover, currentTrack, 128);
        btnLike.setImageResource(currentTrack.isLiked ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        btnPlayPause.setImageResource(state.isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);

        // Subtle dynamic tint matching FigCraft
        int tinted = ArtworkLoader.darken(currentTrack.accentColor, 0.42f);
        int stroke = ArtworkLoader.darken(currentTrack.accentColor, 0.62f);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(Color.rgb(Math.max(24, Color.red(tinted)), Math.max(24, Color.green(tinted)), Math.max(28, Color.blue(tinted))));
        bg.setStroke(dp(1), stroke);
        card.setBackground(bg);

        updateProgress(state.positionMs, state.durationMs);
    }

    public void updateProgress(int posMs, int durMs) {
        if (progress == null) return;
        if (durMs > 0) {
            int pct = (int) Math.min(1000L, Math.max(0L, (posMs * 1000L) / durMs));
            progress.setProgress(pct);
        } else {
            progress.setProgress(0);
        }
    }

    private int dp(int val) {
        return Math.round(val * activity.getResources().getDisplayMetrics().density);
    }
}
