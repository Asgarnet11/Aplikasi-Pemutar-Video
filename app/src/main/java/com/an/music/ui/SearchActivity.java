package com.an.music.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.an.music.R;
import com.an.music.adapter.TrackAdapter;
import com.an.music.data.AudiusClient;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;

import java.util.ArrayList;
import java.util.List;

public class SearchActivity extends BaseNavActivity {
    private static final String FILTER_AUDIUS = "AUDIUS";
    private static final String FILTER_RADIO = "RADIO";
    private static final String[][] CHIPS = {
            {"Semua", MusicDbHelper.FILTER_ALL},
            {"Audius Full", FILTER_AUDIUS},
            {"Radio Live", FILTER_RADIO},
            {"Ada Video", MusicDbHelper.FILTER_VIDEO},
            {"Audio", MusicDbHelper.FILTER_AUDIO},
            {"Stream", MusicDbHelper.FILTER_STREAM},
            {"Offline", MusicDbHelper.FILTER_OFFLINE}
    };

    private EditText searchInput;
    private ImageButton clearBtn;
    private LinearLayout chipsRow;
    private View browseScroll;
    private LinearLayout categoryGrid;
    private ListView resultsList;
    private TextView emptyText;

    private MusicDbHelper db;
    private TrackAdapter adapter;
    private String activeFilter = MusicDbHelper.FILTER_ALL;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private int searchToken = 0;

    private final Runnable onlineSearchRunnable = new Runnable() {
        @Override
        public void run() {
            final String q = searchInput.getText().toString().trim();
            final int token = searchToken;
            if (q.isEmpty()) {
                if (FILTER_AUDIUS.equals(activeFilter)) {
                    emptyText.setText("Memuat lagu full-length dari Audius...");
                    emptyText.setVisibility(View.VISIBLE);
                    resultsList.setVisibility(View.GONE);
                    AudiusClient.getTrendingAsync(15, new AudiusClient.TracksCallback() {
                        @Override
                        public void onSuccess(List<Track> tracks) {
                            if (token != searchToken) return;
                            showResults(tracks, "Belum ada hasil dari Audius.");
                        }
                        @Override
                        public void onError(String message) {
                            if (token != searchToken) return;
                            showResults(new ArrayList<Track>(), "Tidak terhubung ke Audius.");
                        }
                    });
                } else if (FILTER_RADIO.equals(activeFilter)) {
                    emptyText.setText("Memuat stasiun radio live 24/7...");
                    emptyText.setVisibility(View.VISIBLE);
                    resultsList.setVisibility(View.GONE);
                    com.an.music.data.RadioBrowserClient.getFeaturedStationsAsync(15, new AudiusClient.TracksCallback() {
                        @Override
                        public void onSuccess(List<Track> stations) {
                            if (token != searchToken) return;
                            showResults(stations, "Tidak ada stasiun radio tersedia.");
                        }
                        @Override
                        public void onError(String message) {
                            if (token != searchToken) return;
                            showResults(new ArrayList<Track>(), "Tidak terhubung ke Radio Browser.");
                        }
                    });
                }
                return;
            }

            if (FILTER_RADIO.equals(activeFilter)) {
                com.an.music.data.RadioBrowserClient.searchStationsAsync(q, 15, new AudiusClient.TracksCallback() {
                    @Override
                    public void onSuccess(List<Track> stations) {
                        if (token != searchToken) return;
                        showResults(stations, "Tidak ada stasiun radio yang cocok.");
                    }
                    @Override
                    public void onError(String message) {
                        if (token != searchToken) return;
                        showResults(new ArrayList<Track>(), "Radio Browser offline.");
                    }
                });
                return;
            }

            final boolean includeAudius = FILTER_AUDIUS.equals(activeFilter)
                    || MusicDbHelper.FILTER_ALL.equals(activeFilter)
                    || MusicDbHelper.FILTER_AUDIO.equals(activeFilter)
                    || MusicDbHelper.FILTER_STREAM.equals(activeFilter);
            if (!includeAudius) return;

            final List<Track> local = FILTER_AUDIUS.equals(activeFilter)
                    ? new ArrayList<Track>()
                    : db.searchTracks(q, activeFilter);

            AudiusClient.searchTracksAsync(q, 12, new AudiusClient.TracksCallback() {
                @Override
                public void onSuccess(List<Track> remote) {
                    if (token != searchToken) return;
                    List<Track> merged = new ArrayList<>(local);
                    for (Track rt : remote) {
                        boolean dup = false;
                        for (Track lt : merged) {
                            if (rt.audioUri.equals(lt.audioUri)) {
                                dup = true;
                                break;
                            }
                        }
                        if (!dup) merged.add(rt);
                    }
                    showResults(merged, "Tidak ada lagu atau video yang cocok.");
                }

                @Override
                public void onError(String message) {
                    if (token != searchToken) return;
                    showResults(local, "Tidak ada hasil lokal (Audius offline).");
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        db = MusicDbHelper.getInstance(this);
        setupChrome(TAB_SEARCH, findViewById(R.id.searchTopContent), findViewById(R.id.bottomNavContainer));

        searchInput = findViewById(R.id.searchInput);
        clearBtn = findViewById(R.id.searchClearBtn);
        chipsRow = findViewById(R.id.searchChipsRow);
        browseScroll = findViewById(R.id.searchBrowseScroll);
        categoryGrid = findViewById(R.id.searchCategoryGrid);
        resultsList = findViewById(R.id.searchResultsList);
        emptyText = findViewById(R.id.searchEmptyText);

        adapter = new TrackAdapter(this, new TrackAdapter.OnTrackActionListener() {
            @Override
            public void onTrackClick(Track track, int position) {
                if (playbackService != null) {
                    // Simpan track online Audius ke SQLite agar Like / History / Playlist tetap jalan
                    List<Track> items = adapter.getItems();
                    for (Track t : items) {
                        if (t.id <= 0) db.insertTrack(t);
                    }
                    String ctx = FILTER_AUDIUS.equals(activeFilter) ? "Audius Full Track"
                            : FILTER_RADIO.equals(activeFilter) ? "Radio Live 24/7" : "Hasil Pencarian";
                    playbackService.playQueue(items, position, ctx, false);
                    startActivity(new Intent(SearchActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }

            @Override
            public void onTrackMenuClick(Track track, int position) {
                if (track.id <= 0) db.insertTrack(track);
                Dialogs.showTrackMenu(SearchActivity.this, track, playbackService, null, new Dialogs.SimpleCallback() {
                    @Override
                    public void onDone() { runSearch(); }
                });
            }
        });
        resultsList.setAdapter(adapter);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                clearBtn.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                runSearch();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchInput.setText("");
            }
        });

        buildChips();
        buildCategories();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!searchInput.getText().toString().trim().isEmpty() || !MusicDbHelper.FILTER_ALL.equals(activeFilter)) {
            runSearch();
        }
    }

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        super.onPlaybackStateChanged(state);
        if (adapter != null) {
            adapter.setActiveTrackId(state != null && state.currentTrack != null ? state.currentTrack.id : -1);
        }
    }

    private void buildChips() {
        chipsRow.removeAllViews();
        for (final String[] pair : CHIPS) {
            boolean active = activeFilter.equals(pair[1]);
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
                    activeFilter = pair[1];
                    buildChips();
                    runSearch();
                }
            });
            chipsRow.addView(chip);
        }
    }

    private void buildCategories() {
        categoryGrid.removeAllViews();
        final String[][] cats = {
                {"Audius Full", "Gratis, lagu penuh online", "#5C2235", "#291019", FILTER_AUDIUS},
                {"Radio 24/7", "Indonesia & Lo-Fi nonstop", "#3D264A", "#1C1324", FILTER_RADIO},
                {"Fokus", "Lo-Fi & Instrumental", "#4B2B3F", "#1E121B", "QUERY:lofi"},
                {"File HP", "MP3 & MP4 lokal", "#2E2833", "#18131A", MusicDbHelper.FILTER_OFFLINE},
                {"Video Klip", "Mode Switch to Video", "#262B47", "#141624", MusicDbHelper.FILTER_VIDEO},
                {"Favorit", "Lagu yang disukai", "#4A2736", "#23151D", "LIKED"}
        };

        for (int i = 0; i < cats.length; i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(12);
            row.setLayoutParams(rlp);
            row.addView(makeCategoryCard(cats[i], true));
            if (i + 1 < cats.length) {
                row.addView(makeCategoryCard(cats[i + 1], false));
            }
            categoryGrid.addView(row);
        }
    }

    private View makeCategoryCard(final String[] cat, boolean isLeft) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor(cat[2]), Color.parseColor(cat[3])});
        bg.setCornerRadius(dp(12));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(98), 1f);
        if (isLeft) lp.rightMargin = dp(6);
        else lp.leftMargin = dp(6);
        card.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(cat[0]);
        t.setTextColor(Color.parseColor("#FBF3EF"));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        card.addView(t);

        TextView s = new TextView(this);
        s.setText(cat[1]);
        s.setTextColor(0xDDFBF3EF);
        s.setTextSize(11);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(4);
        card.addView(s, slp);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String action = cat[4];
                if ("LIKED".equals(action)) {
                    Playlist liked = db.getPlaylistBySystemKey(Playlist.SYS_LIKED);
                    if (liked != null) {
                        Intent i = new Intent(SearchActivity.this, PlaylistDetailActivity.class);
                        i.putExtra(PlaylistDetailActivity.EXTRA_PLAYLIST_ID, liked.id);
                        startActivity(i);
                    }
                } else if (action.startsWith("QUERY:")) {
                    activeFilter = FILTER_AUDIUS;
                    buildChips();
                    searchInput.setText(action.substring(6));
                } else {
                    activeFilter = action;
                    buildChips();
                    runSearch();
                }
            }
        });
        return card;
    }

    private void runSearch() {
        searchHandler.removeCallbacks(onlineSearchRunnable);
        searchToken++;
        String q = searchInput.getText().toString().trim();

        if (q.isEmpty() && MusicDbHelper.FILTER_ALL.equals(activeFilter)) {
            browseScroll.setVisibility(View.VISIBLE);
            resultsList.setVisibility(View.GONE);
            emptyText.setVisibility(View.GONE);
            return;
        }

        browseScroll.setVisibility(View.GONE);
        if (FILTER_AUDIUS.equals(activeFilter) || FILTER_RADIO.equals(activeFilter)) {
            searchHandler.postDelayed(onlineSearchRunnable, q.isEmpty() ? 0 : 320);
            return;
        }

        List<Track> found = db.searchTracks(q, activeFilter);
        showResults(found, q.isEmpty() ? "Tidak ada lagu atau video yang cocok." : "Mencari di lokal & Audius...");

        if (!q.isEmpty() && (MusicDbHelper.FILTER_ALL.equals(activeFilter)
                || MusicDbHelper.FILTER_AUDIO.equals(activeFilter)
                || MusicDbHelper.FILTER_STREAM.equals(activeFilter))) {
            searchHandler.postDelayed(onlineSearchRunnable, 350);
        }
    }

    private void showResults(List<Track> tracks, String emptyMsg) {
        adapter.setItems(tracks);
        if (tracks == null || tracks.isEmpty()) {
            resultsList.setVisibility(View.GONE);
            emptyText.setText(emptyMsg);
            emptyText.setVisibility(View.VISIBLE);
        } else {
            resultsList.setVisibility(View.VISIBLE);
            emptyText.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        searchHandler.removeCallbacks(onlineSearchRunnable);
        super.onDestroy();
    }
}
