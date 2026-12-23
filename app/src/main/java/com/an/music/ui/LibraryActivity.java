package com.an.music.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.adapter.PlaylistAdapter;
import com.an.music.adapter.TrackAdapter;
import com.an.music.data.LocalMediaScanner;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;

import java.util.List;

public class LibraryActivity extends BaseNavActivity {
    private static final int REQ_MEDIA_PERM = 2001;
    private static final String[][] CHIPS = {
            {"Playlist", "PLAYLIST"},
            {"Lokal", "LOCAL"},
            {"Stream", "STREAM"},
            {"Video", "VIDEO"}
    };

    private LinearLayout chipsRow;
    private ListView listView;
    private TextView countLabel;
    private MusicDbHelper db;
    private PlaylistAdapter playlistAdapter;
    private TrackAdapter trackAdapter;
    private String activeChip = "PLAYLIST";
    private View addUrlFooter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_library);

        db = MusicDbHelper.getInstance(this);
        setupChrome(TAB_LIBRARY, findViewById(R.id.libraryTopContent), findViewById(R.id.bottomNavContainer));

        chipsRow = findViewById(R.id.libraryChipsRow);
        listView = findViewById(R.id.libraryListView);
        countLabel = findViewById(R.id.libraryCountLabel);

        ImageButton btnAdd = findViewById(R.id.libraryBtnAdd);
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddMenu();
            }
        });

        TextView btnScan = findViewById(R.id.libraryBtnScan);
        btnScan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerLocalScan();
            }
        });

        // Footer CTA matching FigCraft "Tambah dari URL"
        addUrlFooter = LayoutInflater.from(this).inflate(R.layout.item_playlist, listView, false);
        ImageView fc = addUrlFooter.findViewById(R.id.playlistCover);
        fc.setImageResource(R.drawable.ic_plus);
        fc.setBackgroundResource(R.drawable.bg_card);
        fc.setPadding(dp(16), dp(16), dp(16), dp(16));
        fc.setColorFilter(Color.parseColor("#F5D2BE"));
        ((TextView) addUrlFooter.findViewById(R.id.playlistTitle)).setText(R.string.library_add_url);
        ((TextView) addUrlFooter.findViewById(R.id.playlistMeta)).setText(R.string.library_add_url_sub);
        addUrlFooter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Dialogs.showAddUrlDialog(LibraryActivity.this, new Dialogs.TrackSavedCallback() {
                    @Override
                    public void onSaved(Track track) { reloadList(); }
                });
            }
        });

        playlistAdapter = new PlaylistAdapter(this);
        trackAdapter = new TrackAdapter(this, new TrackAdapter.OnTrackActionListener() {
            @Override
            public void onTrackClick(Track track, int position) {
                if (playbackService != null) {
                    playbackService.playQueue(trackAdapter.getItems(), position, "Koleksi " + activeChip, "VIDEO".equals(activeChip));
                    startActivity(new Intent(LibraryActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }

            @Override
            public void onTrackMenuClick(Track track, int position) {
                Dialogs.showTrackMenu(LibraryActivity.this, track, playbackService, null, new Dialogs.SimpleCallback() {
                    @Override
                    public void onDone() { reloadList(); }
                });
            }
        });

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if ("PLAYLIST".equals(activeChip) && position < playlistAdapter.getCount()) {
                    Playlist p = playlistAdapter.getItem(position);
                    Intent i = new Intent(LibraryActivity.this, PlaylistDetailActivity.class);
                    i.putExtra(PlaylistDetailActivity.EXTRA_PLAYLIST_ID, p.id);
                    startActivity(i);
                }
            }
        });

        buildChips();
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadList();
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        super.onPlaybackStateChanged(state);
        if (trackAdapter != null) {
            trackAdapter.setActiveTrackId(state != null && state.currentTrack != null ? state.currentTrack.id : -1);
        }
    }

    private void buildChips() {
        chipsRow.removeAllViews();
        for (final String[] pair : CHIPS) {
            boolean active = activeChip.equals(pair[1]);
            TextView chip = new TextView(this);
            chip.setText(pair[0]);
            chip.setTextSize(12);
            chip.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            chip.setTextColor(active ? Color.parseColor("#1A1015") : Color.parseColor("#FBF3EF"));
            chip.setBackgroundResource(active ? R.drawable.bg_chip_active : R.drawable.bg_chip_inactive);
            chip.setPadding(dp(14), dp(7), dp(14), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activeChip = pair[1];
                    buildChips();
                    reloadList();
                }
            });
            chipsRow.addView(chip);
        }
    }

    private void reloadList() {
        if (listView.getFooterViewsCount() > 0) {
            listView.removeFooterView(addUrlFooter);
        }
        if ("PLAYLIST".equals(activeChip)) {
            List<Playlist> pls = db.getAllPlaylists();
            playlistAdapter.setItems(pls);
            listView.setAdapter(playlistAdapter);
            listView.addFooterView(addUrlFooter);
            countLabel.setText("↓↑  " + pls.size() + " koleksi");
        } else {
            List<Track> tracks;
            if ("LOCAL".equals(activeChip)) tracks = db.getOfflineTracks();
            else if ("STREAM".equals(activeChip)) tracks = db.getStreamTracks();
            else tracks = db.getVideoTracks();
            trackAdapter.setItems(tracks);
            listView.setAdapter(trackAdapter);
            countLabel.setText("↓↑  " + tracks.size() + " item");
        }
    }

    private void showAddMenu() {
        String[] opts = {"Buat Playlist Baru", "Tambah Stream dari URL", "Scan File Audio & Video HP"};
        new AlertDialog.Builder(this)
                .setTitle("Tambah ke Koleksi")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            Dialogs.showCreatePlaylistDialog(LibraryActivity.this, null, new Dialogs.SimpleCallback() {
                                @Override
                                public void onDone() { reloadList(); }
                            });
                        } else if (which == 1) {
                            Dialogs.showAddUrlDialog(LibraryActivity.this, new Dialogs.TrackSavedCallback() {
                                @Override
                                public void onSaved(Track track) { reloadList(); }
                            });
                        } else {
                            triggerLocalScan();
                        }
                    }
                })
                .show();
    }

    private void triggerLocalScan() {
        if (!LocalMediaScanner.hasMediaPermission(this)) {
            if (Build.VERSION.SDK_INT >= 23) {
                requestPermissions(LocalMediaScanner.getRequiredPermissions(), REQ_MEDIA_PERM);
            }
            return;
        }
        Toast.makeText(this, "Memindai file audio & video di perangkat...", Toast.LENGTH_SHORT).show();
        LocalMediaScanner.scanAsync(this, new LocalMediaScanner.ScanCallback() {
            @Override
            public void onComplete(final int audioAdded, final int videoAdded) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(LibraryActivity.this,
                                "Selesai scan: " + audioAdded + " audio, " + videoAdded + " video ditemukan.",
                                Toast.LENGTH_SHORT).show();
                        reloadList();
                    }
                });
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERM) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                triggerLocalScan();
            } else {
                Toast.makeText(this, "Izin media ditolak — koleksi offline & stream tetap aktif.", Toast.LENGTH_LONG).show();
            }
        }
    }
}
