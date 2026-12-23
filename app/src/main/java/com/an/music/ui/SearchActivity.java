package com.an.music.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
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
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Playlist;
import com.an.music.model.Track;

import java.util.List;

public class SearchActivity extends BaseNavActivity {
    private static final String[][] CHIPS = {
            {"Semua", MusicDbHelper.FILTER_ALL},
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
                    playbackService.playQueue(adapter.getItems(), position, "Hasil Pencarian", false);
                    startActivity(new Intent(SearchActivity.this, NowPlayingActivity.class));
                    overridePendingTransition(R.anim.slide_in_up, 0);
                }
            }

            @Override
            public void onTrackMenuClick(Track track, int position) {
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
                {"Video Klip", "Mode visual HD", "#4A2736", "#23151D", MusicDbHelper.FILTER_VIDEO},
                {"Fokus", "Lo-Fi & Instrumental", "#3D264A", "#1C1324", MusicDbHelper.FILTER_AUDIO},
                {"Stream Online", "Kurasi bebas royalti", "#5A2F26", "#261513", MusicDbHelper.FILTER_STREAM},
                {"File HP", "MP3 & MP4 lokal", "#2E2833", "#18131A", MusicDbHelper.FILTER_OFFLINE},
                {"Malam Tenang", "Ambient & Akustik", "#262B47", "#141624", "QUERY:Malam"},
                {"Favorit", "Lagu yang disukai", "#5C2235", "#291019", "LIKED"}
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
        bg.setCornerRadius(dp(10));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(98), 1f);
        if (isLeft) lp.rightMargin = dp(6);
        else lp.leftMargin = dp(6);
        card.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(cat[0]);
        t.setTextColor(Color.WHITE);
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        card.addView(t);

        TextView s = new TextView(this);
        s.setText(cat[1]);
        s.setTextColor(0xDDFFFFFF);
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
        String q = searchInput.getText().toString().trim();
        if (q.isEmpty() && MusicDbHelper.FILTER_ALL.equals(activeFilter)) {
            browseScroll.setVisibility(View.VISIBLE);
            resultsList.setVisibility(View.GONE);
            emptyText.setVisibility(View.GONE);
            return;
        }
        List<Track> found = db.searchTracks(q, activeFilter);
        adapter.setItems(found);
        browseScroll.setVisibility(View.GONE);
        if (found.isEmpty()) {
            resultsList.setVisibility(View.GONE);
            emptyText.setVisibility(View.VISIBLE);
        } else {
            resultsList.setVisibility(View.VISIBLE);
            emptyText.setVisibility(View.GONE);
        }
    }
}
