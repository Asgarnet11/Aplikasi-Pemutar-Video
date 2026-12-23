package com.an.music.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.adapter.TrackAdapter;
import com.an.music.data.ArtworkLoader;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;
import com.an.music.util.TimeUtils;

import java.util.List;

public class PlaylistDetailActivity extends BaseNavActivity {
    public static final String EXTRA_PLAYLIST_ID = "extra_playlist_id";

    private MusicDbHelper db;
    private Playlist playlist;
    private ListView listView;
    private TextView emptyView;
    private TrackAdapter adapter;
    private View headerView;
    private TextView headerMeta;
    private TextView headerTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist_detail);

        db = MusicDbHelper.getInstance(this);
        long id = getIntent().getLongExtra(EXTRA_PLAYLIST_ID, -1);
        playlist = db.getPlaylistById(id);
        if (playlist == null) {
            Toast.makeText(this, "Playlist tidak ditemukan", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        View root = findViewById(R.id.playlistRoot);
        GradientDrawable grad = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ArtworkLoader.darken(playlist.accentColor, 0.85f),
                        ArtworkLoader.darken(playlist.accentColor, 0.25f),
                        0xFF121212, 0xFF121212});
        root.setBackground(grad);

        applyEdgeToEdgeInsets(findViewById(R.id.playlistTopBar), findViewById(R.id.playlistBottomWrap));
        miniPlayer = new MiniPlayerController(this);

        findViewById(R.id.playlistBtnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });

        ImageButton btnMore = findViewById(R.id.playlistBtnMore);
        if (playlist.isSystem()) {
            btnMore.setVisibility(View.INVISIBLE);
        } else {
            btnMore.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { showPlaylistOptions(); }
            });
        }

        listView = findViewById(R.id.playlistTrackList);
        emptyView = findViewById(R.id.playlistEmptyView);

        headerView = buildHeaderView();
        listView.addHeaderView(headerView, null, false);

        adapter = new TrackAdapter(this, new TrackAdapter.OnTrackActionListener() {
            @Override
            public void onTrackClick(Track track, int position) {
                if (playbackService != null) {
                    playbackService.playQueue(adapter.getItems(), position, playlist.name,
                            Playlist.SYS_VIDEO.equals(playlist.systemKey));
                    startActivity(new Intent(PlaylistDetailActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }

            @Override
            public void onTrackMenuClick(Track track, int position) {
                Dialogs.showTrackMenu(PlaylistDetailActivity.this, track, playbackService, playlist,
                        new Dialogs.SimpleCallback() {
                            @Override
                            public void onDone() { reloadTracks(); }
                        });
            }
        });
        listView.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (playlist != null) {
            Playlist refreshed = db.getPlaylistById(playlist.id);
            if (refreshed != null) playlist = refreshed;
            reloadTracks();
        }
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        super.onPlaybackStateChanged(state);
        if (adapter != null) {
            adapter.setActiveTrackId(state != null && state.currentTrack != null ? state.currentTrack.id : -1);
        }
    }

    private View buildHeaderView() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(6), dp(16), dp(14));

        ImageView cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundResource(R.drawable.bg_card_elevated);
        cover.setClipToOutline(true);
        cover.setElevation(dp(10));
        ArtworkLoader.loadPlaylistCover(cover, playlist, 320);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(180), dp(180));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.bottomMargin = dp(18);
        box.addView(cover, clp);

        headerTitle = new TextView(this);
        headerTitle.setText(playlist.name);
        headerTitle.setTextColor(Color.WHITE);
        headerTitle.setTextSize(24);
        headerTitle.setTypeface(null, Typeface.BOLD);
        box.addView(headerTitle);

        if (playlist.description != null && !playlist.description.isEmpty()) {
            TextView desc = new TextView(this);
            desc.setText(playlist.description);
            desc.setTextColor(0xCCFFFFFF);
            desc.setTextSize(12);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(4);
            box.addView(desc, dlp);
        }

        headerMeta = new TextView(this);
        headerMeta.setTextColor(Color.parseColor("#B3B3B3"));
        headerMeta.setTextSize(12);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(6);
        mlp.bottomMargin = dp(14);
        box.addView(headerMeta, mlp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        View spacer = new View(this);
        actions.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        ImageButton btnShuffle = new ImageButton(this);
        btnShuffle.setImageResource(R.drawable.ic_shuffle);
        btnShuffle.setColorFilter(Color.parseColor("#1DB954"));
        btnShuffle.setBackgroundResource(android.R.color.transparent);
        btnShuffle.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(dp(44), dp(44));
        shlp.rightMargin = dp(12);
        btnShuffle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Track> tracks = adapter.getItems();
                if (!tracks.isEmpty() && playbackService != null) {
                    if (!playbackService.getPlaybackState().shuffleEnabled) {
                        playbackService.toggleShuffle();
                    }
                    playbackService.playQueue(tracks, 0, playlist.name,
                            Playlist.SYS_VIDEO.equals(playlist.systemKey));
                    startActivity(new Intent(PlaylistDetailActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }
        });
        actions.addView(btnShuffle, shlp);

        ImageButton btnPlayAll = new ImageButton(this);
        btnPlayAll.setImageResource(R.drawable.ic_play);
        btnPlayAll.setColorFilter(Color.BLACK);
        btnPlayAll.setBackgroundResource(R.drawable.bg_circle_green);
        btnPlayAll.setPadding(dp(15), dp(14), dp(12), dp(14));
        btnPlayAll.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btnPlayAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                List<Track> tracks = adapter.getItems();
                if (!tracks.isEmpty() && playbackService != null) {
                    playbackService.playQueue(tracks, 0, playlist.name,
                            Playlist.SYS_VIDEO.equals(playlist.systemKey));
                    startActivity(new Intent(PlaylistDetailActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }
        });
        actions.addView(btnPlayAll, new LinearLayout.LayoutParams(dp(52), dp(52)));

        box.addView(actions);
        return box;
    }

    private void reloadTracks() {
        List<Track> tracks = db.getTracksForPlaylist(playlist);
        adapter.setItems(tracks);
        int totalMs = 0;
        for (Track t : tracks) totalMs += Math.max(0, t.durationMs);
        headerTitle.setText(playlist.name);
        headerMeta.setText("an  ·  " + tracks.size() + " item" + (totalMs > 0 ? "  ·  " + TimeUtils.format(totalMs) : ""));
        emptyView.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showPlaylistOptions() {
        String[] opts = {"Ubah Nama Playlist", "Hapus Playlist"};
        new AlertDialog.Builder(this)
                .setTitle(playlist.name)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            Dialogs.showCreatePlaylistDialog(PlaylistDetailActivity.this, playlist,
                                    new Dialogs.SimpleCallback() {
                                        @Override
                                        public void onDone() {
                                            playlist = db.getPlaylistById(playlist.id);
                                            reloadTracks();
                                        }
                                    });
                        } else {
                            db.deletePlaylist(playlist.id);
                            Toast.makeText(PlaylistDetailActivity.this, "Playlist dihapus", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }
                })
                .show();
    }
}
