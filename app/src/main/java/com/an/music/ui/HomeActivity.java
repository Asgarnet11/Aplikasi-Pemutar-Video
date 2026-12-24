package com.an.music.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.an.music.R;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.AudiusClient;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;
import com.an.music.util.TimeUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class HomeActivity extends BaseNavActivity {
    private LinearLayout quickPickContainer;
    private LinearLayout recentShelf;
    private LinearLayout audiusShelf;
    private LinearLayout radioShelf;
    private LinearLayout videoShelf;
    private LinearLayout streamList;
    private boolean audiusLoaded = false;
    private boolean radioLoaded = false;
    private int heroIndex = 0;
    private List<Track> cachedAudiusTracks = new ArrayList<>();
    private TextView greetingView;
    private MusicDbHelper db;
    private long activeTrackId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        db = MusicDbHelper.getInstance(this);
        View topContent = findViewById(R.id.homeTopContent);
        View nav = findViewById(R.id.bottomNavContainer);
        setupChrome(TAB_HOME, topContent, nav);

        // Warm espresso-plum top wash matching Sunset Reference
        View scroll = findViewById(R.id.homeScroll);
        GradientDrawable wash = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF331D28, 0xFF1A1116, 0xFF150E12});
        scroll.setBackground(wash);

        // Top status bar scrim for clean legibility when scrolling
        View statusScrim = findViewById(R.id.homeStatusScrim);
        if (statusScrim != null) {
            GradientDrawable scrimBg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xEE150E12, 0xBB150E12, 0x00150E12});
            statusScrim.setBackground(scrimBg);
        }

        // Interactive Hero Carousel (3 slides) with Liquid Glass sheen sweep
        renderHeroSlide(false);
        GlassMotion.startSheenSweep(findViewById(R.id.homeHeroSheen), 1800, 3200);
        View.OnClickListener dotCycle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                heroIndex = (heroIndex + 1) % 3;
                renderHeroSlide(true);
            }
        };
        findViewById(R.id.homeHeroDots).setOnClickListener(dotCycle);
        findViewById(R.id.heroDot0).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (heroIndex != 0) { heroIndex = 0; renderHeroSlide(true); } } });
        findViewById(R.id.heroDot1).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (heroIndex != 1) { heroIndex = 1; renderHeroSlide(true); } } });
        findViewById(R.id.heroDot2).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (heroIndex != 2) { heroIndex = 2; renderHeroSlide(true); } } });

        View heroScrim = findViewById(R.id.homeHeroScrim);
        GradientDrawable scrim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x18150E12, 0x60150E12, 0xE6150E12});
        heroScrim.setBackground(scrim);
        View.OnClickListener heroClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (heroIndex == 0) {
                    List<Playlist> allPl = db.getAllPlaylists();
                    if (!allPl.isEmpty()) {
                        Playlist first = allPl.get(0);
                        List<Track> albumTracks = db.getTracksForPlaylist(first);
                        if (!albumTracks.isEmpty() && playbackService != null) {
                            playbackService.playQueue(albumTracks, 0, first.name, false);
                            openNowPlaying();
                        }
                    }
                } else if (heroIndex == 1 && !cachedAudiusTracks.isEmpty() && playbackService != null) {
                    for (Track t : cachedAudiusTracks) if (t.id <= 0) db.insertTrack(t);
                    playbackService.playQueue(cachedAudiusTracks, 0, "Audius Trending", false);
                    openNowPlaying();
                } else {
                    switchTab(SearchActivity.class);
                }
            }
        };
        View heroCard = findViewById(R.id.homeHeroCard);
        View heroPlayBtn = findViewById(R.id.homeHeroPlayBtn);
        heroCard.setOnClickListener(heroClick);
        heroPlayBtn.setOnClickListener(heroClick);
        GlassMotion.applyPressSpring(heroCard);
        GlassMotion.applyPressSpring(heroPlayBtn);

        greetingView = findViewById(R.id.homeGreeting);
        quickPickContainer = findViewById(R.id.homeQuickPickContainer);
        recentShelf = findViewById(R.id.homeRecentShelf);
        audiusShelf = findViewById(R.id.homeAudiusShelf);
        radioShelf = findViewById(R.id.homeRadioShelf);
        videoShelf = findViewById(R.id.homeVideoShelf);
        streamList = findViewById(R.id.homeStreamList);

        ImageButton btnAddUrl = findViewById(R.id.homeBtnAddUrl);
        GlassMotion.applyPressSpring(btnAddUrl);
        btnAddUrl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showAddUrlDialog(HomeActivity.this, new Dialogs.TrackSavedCallback() {
                    @Override
                    public void onSaved(Track track) {
                        loadContent();
                    }
                });
            }
        });

        updateGreeting();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateGreeting();
        loadContent();
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        super.onPlaybackStateChanged(state);
        long newId = (state != null && state.currentTrack != null) ? state.currentTrack.id : -1;
        if (newId != activeTrackId) {
            activeTrackId = newId;
            loadStreamSection();
        }
    }

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 11) greetingView.setText("an · Selamat pagi");
        else if (hour < 15) greetingView.setText("an · Selamat siang");
        else if (hour < 18) greetingView.setText("an · Selamat sore");
        else greetingView.setText("an · Selamat malam");
    }

    private void renderHeroSlide(boolean animate) {
        final ImageView heroImg = findViewById(R.id.homeHeroImage);
        final TextView heroTitle = findViewById(R.id.homeHeroTitle);
        final TextView heroSub = findViewById(R.id.homeHeroSub);
        View textRow = findViewById(R.id.homeHeroTextRow);
        Runnable swap = new Runnable() {
            @Override
            public void run() {
                if (heroIndex == 0) {
                    ArtworkLoader.loadRemoteUrl(heroImg, com.an.music.data.SeedCatalog.FOR_REVENGE_COVER, R.drawable.cover_sunset_city, 512);
                    heroTitle.setText("Perayaan Patah Hati");
                    heroSub.setText("For Revenge · Babak 1 · 9 lagu (Preview 30 dtk)");
                } else if (heroIndex == 1) {
                    ArtworkLoader.loadDrawable(heroImg, R.drawable.cover_evening_vibes, 512);
                    heroTitle.setText("Trending Full Track");
                    heroSub.setText("Streaming gratis & legal via Audius Open API");
                } else {
                    ArtworkLoader.loadDrawable(heroImg, R.drawable.cover_midnight_drive, 512);
                    heroTitle.setText("Explore & Switch Video");
                    heroSub.setText("Cari lagu, lirik LRCLIB, atau putar klip MP4");
                }
            }
        };
        if (animate) {
            GlassMotion.animateHeroTransition(heroImg, textRow, swap);
        } else {
            swap.run();
        }
        int[] dotIds = {R.id.heroDot0, R.id.heroDot1, R.id.heroDot2};
        for (int i = 0; i < dotIds.length; i++) {
            View dot = findViewById(dotIds[i]);
            if (dot != null) {
                dot.setBackgroundResource(i == heroIndex ? R.drawable.bg_chip_active : R.drawable.bg_badge_offline);
                android.view.ViewGroup.LayoutParams lp = dot.getLayoutParams();
                lp.width = dp(i == heroIndex ? 16 : 6);
                dot.setLayoutParams(lp);
            }
        }
    }

    private void loadContent() {
        buildQuickPicks();
        buildRecentShelf();
        if (!audiusLoaded) loadAudiusTrending();
        if (!radioLoaded) loadRadioStations();
        buildVideoShelf();
        loadStreamSection();
    }

    private void loadRadioStations() {
        if (radioShelf == null) return;
        radioShelf.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("Memuat stasiun radio live 24/7...");
        loading.setTextColor(Color.parseColor("#BFA8AE"));
        loading.setTextSize(12);
        loading.setPadding(dp(12), dp(14), dp(12), dp(14));
        loading.setBackgroundResource(R.drawable.bg_card);
        radioShelf.addView(loading);

        com.an.music.data.RadioBrowserClient.getFeaturedStationsAsync(8, new AudiusClient.TracksCallback() {
            @Override
            public void onSuccess(final List<Track> stations) {
                radioLoaded = true;
                radioShelf.removeAllViews();
                if (stations == null || stations.isEmpty()) {
                    TextView empty = new TextView(HomeActivity.this);
                    empty.setText("Tidak ada stasiun radio tersedia.");
                    empty.setTextColor(Color.parseColor("#BFA8AE"));
                    empty.setTextSize(12);
                    empty.setPadding(dp(12), dp(14), dp(12), dp(14));
                    empty.setBackgroundResource(R.drawable.bg_card);
                    radioShelf.addView(empty);
                    return;
                }
                for (int i = 0; i < stations.size(); i++) {
                    final Track st = stations.get(i);
                    final int idx = i;
                    LinearLayout card = new LinearLayout(HomeActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(148), LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = dp(12);
                    card.setLayoutParams(lp);

                    android.widget.FrameLayout coverWrap = new android.widget.FrameLayout(HomeActivity.this);
                    coverWrap.setBackgroundResource(R.drawable.bg_card_elevated);
                    coverWrap.setClipToOutline(true);
                    coverWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(148), dp(104)));

                    ImageView cover = new ImageView(HomeActivity.this);
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    ArtworkLoader.loadTrackCover(cover, st, 240);
                    coverWrap.addView(cover, new android.widget.FrameLayout.LayoutParams(
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                            android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

                    TextView liveBadge = new TextView(HomeActivity.this);
                    liveBadge.setText("● LIVE");
                    liveBadge.setTextColor(Color.parseColor("#E695AC"));
                    liveBadge.setTextSize(9);
                    liveBadge.setTypeface(null, Typeface.BOLD);
                    liveBadge.setBackgroundResource(R.drawable.bg_overlay_tag);
                    liveBadge.setPadding(dp(7), dp(3), dp(7), dp(3));
                    android.widget.FrameLayout.LayoutParams blp = new android.widget.FrameLayout.LayoutParams(
                            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
                    blp.setMargins(dp(8), dp(8), 0, 0);
                    coverWrap.addView(liveBadge, blp);

                    card.addView(coverWrap);

                    TextView title = new TextView(HomeActivity.this);
                    title.setText(st.title);
                    title.setTextColor(Color.parseColor("#FBF3EF"));
                    title.setTextSize(13);
                    title.setTypeface(null, Typeface.BOLD);
                    title.setSingleLine(true);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    tlp.topMargin = dp(6);
                    card.addView(title, tlp);

                    TextView sub = new TextView(HomeActivity.this);
                    sub.setText(st.artist);
                    sub.setTextColor(Color.parseColor("#BFA8AE"));
                    sub.setTextSize(11);
                    sub.setSingleLine(true);
                    sub.setEllipsize(TextUtils.TruncateAt.END);
                    card.addView(sub);

                    card.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            for (Track item : stations) {
                                if (item.id <= 0) db.insertTrack(item);
                            }
                            if (playbackService != null) {
                                playbackService.playQueue(stations, idx, "Radio Live 24/7", false);
                                openNowPlaying();
                            }
                        }
                    });
                    radioShelf.addView(card);
                }
            }

            @Override
            public void onError(String message) {
                radioShelf.removeAllViews();
                TextView err = new TextView(HomeActivity.this);
                err.setText("Offline — sambungkan internet untuk Radio Live.");
                err.setTextColor(Color.parseColor("#BFA8AE"));
                err.setTextSize(12);
                err.setPadding(dp(12), dp(14), dp(12), dp(14));
                err.setBackgroundResource(R.drawable.bg_card);
                radioShelf.addView(err);
            }
        });
    }

    private void loadAudiusTrending() {
        if (audiusShelf == null) return;
        audiusShelf.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("Memuat lagu full-length dari Audius...");
        loading.setTextColor(Color.parseColor("#BFA8AE"));
        loading.setTextSize(12);
        loading.setPadding(dp(12), dp(14), dp(12), dp(14));
        loading.setBackgroundResource(R.drawable.bg_card);
        audiusShelf.addView(loading);

        AudiusClient.getTrendingAsync(10, new AudiusClient.TracksCallback() {
            @Override
            public void onSuccess(final List<Track> tracks) {
                audiusLoaded = true;
                cachedAudiusTracks = tracks != null ? new ArrayList<>(tracks) : new ArrayList<Track>();
                audiusShelf.removeAllViews();
                if (tracks == null || tracks.isEmpty()) {
                    TextView empty = new TextView(HomeActivity.this);
                    empty.setText("Tidak ada lagu trending tersedia.");
                    empty.setTextColor(Color.parseColor("#BFA8AE"));
                    empty.setTextSize(12);
                    empty.setPadding(dp(12), dp(14), dp(12), dp(14));
                    empty.setBackgroundResource(R.drawable.bg_card);
                    audiusShelf.addView(empty);
                    return;
                }
                for (int i = 0; i < tracks.size(); i++) {
                    final Track t = tracks.get(i);
                    final int idx = i;
                    LinearLayout card = new LinearLayout(HomeActivity.this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(136), LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.rightMargin = dp(12);
                    card.setLayoutParams(lp);

                    ImageView cover = new ImageView(HomeActivity.this);
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cover.setBackgroundResource(R.drawable.bg_card);
                    cover.setClipToOutline(true);
                    ArtworkLoader.loadTrackCover(cover, t, 280);
                    card.addView(cover, new LinearLayout.LayoutParams(dp(136), dp(136)));

                    TextView title = new TextView(HomeActivity.this);
                    title.setText(t.title);
                    title.setTextColor(Color.parseColor("#FBF3EF"));
                    title.setTextSize(13);
                    title.setTypeface(null, Typeface.BOLD);
                    title.setSingleLine(true);
                    title.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    tlp.topMargin = dp(6);
                    card.addView(title, tlp);

                    TextView sub = new TextView(HomeActivity.this);
                    sub.setText(t.artist + " · " + TimeUtils.format(t.durationMs));
                    sub.setTextColor(Color.parseColor("#BFA8AE"));
                    sub.setTextSize(11);
                    sub.setSingleLine(true);
                    sub.setEllipsize(TextUtils.TruncateAt.END);
                    card.addView(sub);

                    card.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            // Simpan track online yang dipilih ke SQLite agar Like/Queue/History berfungsi
                            for (Track item : tracks) {
                                if (item.id <= 0) db.insertTrack(item);
                            }
                            if (playbackService != null) {
                                playbackService.playQueue(tracks, idx, "Audius Trending", false);
                                openNowPlaying();
                            }
                        }
                    });
                    audiusShelf.addView(card);
                }
            }

            @Override
            public void onError(String message) {
                audiusShelf.removeAllViews();
                TextView err = new TextView(HomeActivity.this);
                err.setText("Offline — sambungkan internet untuk streaming Audius.");
                err.setTextColor(Color.parseColor("#BFA8AE"));
                err.setTextSize(12);
                err.setPadding(dp(12), dp(14), dp(12), dp(14));
                err.setBackgroundResource(R.drawable.bg_card);
                audiusShelf.addView(err);
            }
        });
    }

    private void buildQuickPicks() {
        quickPickContainer.removeAllViews();
        List<Playlist> playlists = db.getAllPlaylists();
        int count = Math.min(6, playlists.size());
        for (int i = 0; i < count; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(8);
            row.setLayoutParams(rlp);

            row.addView(makeQuickPickCard(playlists.get(i), true));
            if (i + 1 < count) {
                row.addView(makeQuickPickCard(playlists.get(i + 1), false));
            } else {
                View spacer = new View(this);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, 1, 1f);
                slp.leftMargin = dp(4);
                row.addView(spacer, slp);
            }
            quickPickContainer.addView(row);
        }
    }

    private View makeQuickPickCard(final Playlist p, boolean isLeft) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1f);
        if (isLeft) lp.rightMargin = dp(4);
        else lp.leftMargin = dp(4);
        card.setLayoutParams(lp);

        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ArtworkLoader.loadPlaylistCover(thumb, p, 140);
        card.addView(thumb, new LinearLayout.LayoutParams(dp(54), dp(54)));

        TextView title = new TextView(this);
        title.setText(p.name);
        title.setTextColor(Color.WHITE);
        title.setTextSize(12);
        title.setTypeface(null, Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPadding(dp(8), 0, dp(8), 0);
        card.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(HomeActivity.this, PlaylistDetailActivity.class);
                i.putExtra(PlaylistDetailActivity.EXTRA_PLAYLIST_ID, p.id);
                startActivity(i);
            }
        });
        GlassMotion.applyPressSpring(card);
        return card;
    }

    private void buildRecentShelf() {
        recentShelf.removeAllViews();
        final List<Track> recents = db.getRecentlyPlayed(6);
        for (int i = 0; i < recents.size(); i++) {
            final Track t = recents.get(i);
            final int idx = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(132), LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(12);
            card.setLayoutParams(lp);

            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundResource(R.drawable.bg_card);
            cover.setClipToOutline(true);
            ArtworkLoader.loadTrackCover(cover, t, 260);
            card.addView(cover, new LinearLayout.LayoutParams(dp(132), dp(132)));

            TextView title = new TextView(this);
            title.setText(t.title);
            title.setTextColor(Color.WHITE);
            title.setTextSize(13);
            title.setTypeface(null, Typeface.BOLD);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(6);
            card.addView(title, tlp);

            TextView sub = new TextView(this);
            sub.setText(t.artist + (t.hasVideo() ? " · Video" : ""));
            sub.setTextColor(Color.parseColor("#B3B3B3"));
            sub.setTextSize(11);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(sub);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (playbackService != null) {
                        playbackService.playQueue(recents, idx, "Baru diputar", false);
                        openNowPlaying();
                    }
                }
            });
            recentShelf.addView(card);
        }
    }

    private void buildVideoShelf() {
        View videoSection = findViewById(R.id.homeVideoSection);
        videoShelf.removeAllViews();
        final List<Track> videos = db.getVideoTracks();
        if (videos.isEmpty()) {
            // Sembunyikan bagian kosong agar Discover tetap bersih dan ringkas
            if (videoSection != null) videoSection.setVisibility(View.GONE);
            return;
        }
        if (videoSection != null) videoSection.setVisibility(View.VISIBLE);
        for (int i = 0; i < videos.size(); i++) {
            final Track t = videos.get(i);
            final int idx = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(206), LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(12);
            card.setLayoutParams(lp);

            android.widget.FrameLayout stage = new android.widget.FrameLayout(this);
            stage.setBackgroundResource(R.drawable.bg_card_elevated);
            stage.setClipToOutline(true);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(206), dp(112));
            stage.setLayoutParams(slp);

            ImageView bg = new ImageView(this);
            bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ArtworkLoader.loadTrackCover(bg, t, 360);
            stage.addView(bg, new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT));

            TextView badge = new TextView(this);
            badge.setText(t.isStreamSource() ? "STREAM · VIDEO" : "VIDEO · HD");
            badge.setTextColor(Color.WHITE);
            badge.setTextSize(9);
            badge.setTypeface(null, Typeface.BOLD);
            badge.setBackgroundResource(R.drawable.bg_overlay_tag);
            badge.setPadding(dp(7), dp(3), dp(7), dp(3));
            android.widget.FrameLayout.LayoutParams blp = new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
            blp.setMargins(dp(10), dp(10), 0, 0);
            stage.addView(badge, blp);

            ImageView playDot = new ImageView(this);
            playDot.setImageResource(R.drawable.ic_play);
            playDot.setColorFilter(0xFF1A1015);
            playDot.setBackgroundResource(R.drawable.bg_circle_white);
            playDot.setPadding(dp(9), dp(9), dp(8), dp(9));
            android.widget.FrameLayout.LayoutParams plp = new android.widget.FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM | Gravity.END);
            plp.setMargins(0, 0, dp(10), dp(10));
            stage.addView(playDot, plp);

            card.addView(stage);

            TextView title = new TextView(this);
            title.setText(t.title);
            title.setTextColor(Color.WHITE);
            title.setTextSize(13);
            title.setTypeface(null, Typeface.BOLD);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = dp(6);
            card.addView(title, tlp);

            TextView sub = new TextView(this);
            sub.setText(t.artist + (t.durationMs > 0 ? " · " + TimeUtils.format(t.durationMs) : ""));
            sub.setTextColor(Color.parseColor("#B3B3B3"));
            sub.setTextSize(11);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(sub);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (playbackService != null) {
                        playbackService.playQueue(videos, idx, "Koleksi Video Musik", true);
                        openNowPlaying();
                    }
                }
            });
            videoShelf.addView(card);
        }
    }

    private void loadStreamSection() {
        streamList.removeAllViews();
        List<Track> tracks = new ArrayList<>();
        String contextName = "Stream Pilihan";
        Playlist targetPlaylist = null;
        List<Playlist> allPl = db.getAllPlaylists();
        if (!allPl.isEmpty()) {
            targetPlaylist = allPl.get(0);
            tracks = db.getTracksForPlaylist(targetPlaylist);
            contextName = targetPlaylist.name;
        }
        if (tracks.isEmpty()) {
            tracks = db.getStreamTracks();
            contextName = "Stream Pilihan";
        }
        final List<Track> streams = tracks;
        final String playContext = contextName;
        final Playlist openPl = targetPlaylist;

        TextView seeAllTop = findViewById(R.id.homeAlbumSeeAll);
        View.OnClickListener openAlbumClick = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (openPl != null) {
                    Intent intent = new Intent(HomeActivity.this, PlaylistDetailActivity.class);
                    intent.putExtra(PlaylistDetailActivity.EXTRA_PLAYLIST_ID, openPl.id);
                    startActivity(intent);
                } else {
                    switchTab(LibraryActivity.class);
                }
            }
        };
        if (seeAllTop != null) {
            seeAllTop.setVisibility(streams.size() > 3 ? View.VISIBLE : View.GONE);
            seeAllTop.setOnClickListener(openAlbumClick);
        }

        // Tampilkan 3 lagu pilihan saja agar Discover tetap rapi & scannable
        int previewCount = Math.min(3, streams.size());
        LayoutInflater inf = LayoutInflater.from(this);
        for (int i = 0; i < previewCount; i++) {
            final Track t = streams.get(i);
            final int idx = i;
            View row = inf.inflate(R.layout.item_track, streamList, false);
            row.setPadding(0, dp(8), 0, dp(8));
            ImageView cover = row.findViewById(R.id.trackCover);
            TextView title = row.findViewById(R.id.trackTitle);
            TextView vBadge = row.findViewById(R.id.trackVideoBadge);
            TextView sBadge = row.findViewById(R.id.trackStreamBadge);
            TextView sub = row.findViewById(R.id.trackSubtitle);
            TextView eq = row.findViewById(R.id.trackEqIndicator);
            ImageButton menu = row.findViewById(R.id.trackMenuBtn);

            boolean active = (t.id == activeTrackId);
            ArtworkLoader.loadTrackCover(cover, t, 140);
            title.setText(t.title);
            title.setTextColor(active ? Color.parseColor("#F5D2BE") : Color.parseColor("#FBF3EF"));
            title.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            vBadge.setVisibility(t.hasVideo() ? View.VISIBLE : View.GONE);
            // Sembunyikan badge STREAM berulang di dalam kartu album yang sama
            sBadge.setVisibility(View.GONE);
            eq.setVisibility(active ? View.VISIBLE : View.GONE);
            sub.setText(t.artist + (t.durationMs > 0 ? " · " + TimeUtils.format(t.durationMs) + " preview" : ""));

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (playbackService != null) {
                        playbackService.playQueue(streams, idx, playContext, false);
                        openNowPlaying();
                    }
                }
            });
            menu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Dialogs.showTrackMenu(HomeActivity.this, t, playbackService, null, new Dialogs.SimpleCallback() {
                        @Override
                        public void onDone() { loadContent(); }
                    });
                }
            });
            streamList.addView(row);

            if (i < previewCount - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(0x18FFFFFF);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
                dlp.leftMargin = dp(56);
                dlp.rightMargin = dp(10);
                streamList.addView(divider, dlp);
            }
        }

        if (streams.size() > previewCount && openPl != null) {
            View footerDivider = new View(this);
            footerDivider.setBackgroundColor(0x18FFFFFF);
            streamList.addView(footerDivider, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

            TextView moreRow = new TextView(this);
            moreRow.setText("Lihat " + (streams.size() - previewCount) + " lagu lainnya di album →");
            moreRow.setTextColor(Color.parseColor("#F5D2BE"));
            moreRow.setTextSize(12);
            moreRow.setTypeface(null, Typeface.BOLD);
            moreRow.setGravity(Gravity.CENTER);
            moreRow.setPadding(dp(8), dp(12), dp(8), dp(8));
            moreRow.setOnClickListener(openAlbumClick);
            streamList.addView(moreRow);
        }
    }

    private void openNowPlaying() {
        startActivity(new Intent(this, NowPlayingActivity.class));
        overridePendingTransition(R.anim.slide_in_up, 0);
    }
}
