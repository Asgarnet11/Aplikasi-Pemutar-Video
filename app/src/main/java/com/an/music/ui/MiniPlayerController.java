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
            GlassMotion.applyPressSpring(card);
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
            GlassMotion.applyPressSpring(btnPlayPause);
            btnPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (service != null) service.togglePlayPause();
                }
            });
        }
        if (btnLike != null) {
            GlassMotion.applyPressSpring(btnLike);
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
        GlassMotion.animateMiniPlayerAppear(root);

        title.setText(currentTrack.title);
        artist.setText(currentTrack.artist);
        videoTag.setVisibility(currentTrack.hasVideo() ? View.VISIBLE : View.GONE);
        ArtworkLoader.loadTrackCover(cover, currentTrack, 128);
        btnLike.setImageResource(currentTrack.isLiked ? R.drawable.ic_heart_filled : R.drawable.ic_heart_outline);
        btnPlayPause.setImageResource(state.isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);

        // Warm translucent Liquid Glass card tinted by active artwork
        int baseTint = ArtworkLoader.blendWarm(currentTrack.accentColor, 0xFF2B1D24, 0.30f);
        int topGlass = (baseTint & 0x00FFFFFF) | 0xD8000000;
        int bottomGlass = (baseTint & 0x00FFFFFF) | 0xBF000000;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topGlass, bottomGlass});
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x38F5D2BE);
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
