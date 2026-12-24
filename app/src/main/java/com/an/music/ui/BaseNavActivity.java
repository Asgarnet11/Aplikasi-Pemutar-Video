package com.an.music.ui;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.an.music.R;
import com.an.music.model.PlaybackState;
import com.an.music.playback.PlaybackListener;
import com.an.music.playback.PlaybackService;

public abstract class BaseNavActivity extends Activity implements PlaybackListener {
    public static final int TAB_HOME = 0;
    public static final int TAB_SEARCH = 1;
    public static final int TAB_LIBRARY = 2;

    protected PlaybackService playbackService;
    protected boolean serviceBound = false;
    protected MiniPlayerController miniPlayer;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            playbackService = ((PlaybackService.LocalBinder) binder).getService();
            serviceBound = true;
            if (miniPlayer != null) miniPlayer.attachService(playbackService);
            playbackService.addListener(BaseNavActivity.this);
            onServiceReady(playbackService);
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceBound = false;
            playbackService = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Edge-to-edge clean system bars
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    protected void setupChrome(int activeTab, View topInsetTarget, View bottomInsetTarget) {
        applyEdgeToEdgeInsets(topInsetTarget, bottomInsetTarget);
        miniPlayer = new MiniPlayerController(this);
        setupBottomNav(activeTab);
    }

    protected void applyEdgeToEdgeInsets(final View topTarget, final View bottomTarget) {
        final int topBase = topTarget != null ? topTarget.getPaddingTop() : 0;
        final int botBase = bottomTarget != null ? bottomTarget.getPaddingBottom() : 0;
        View root = findViewById(android.R.id.content);
        if (root == null) return;
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = insets.getSystemWindowInsetTop();
                int bottom = insets.getSystemWindowInsetBottom();
                if (topTarget != null) {
                    topTarget.setPadding(topTarget.getPaddingLeft(), topBase + top,
                            topTarget.getPaddingRight(), topTarget.getPaddingBottom());
                }
                if (bottomTarget != null) {
                    bottomTarget.setPadding(bottomTarget.getPaddingLeft(), bottomTarget.getPaddingTop(),
                            bottomTarget.getPaddingRight(), botBase + bottom);
                }
                return insets;
            }
        });
    }

    private void setupBottomNav(final int activeTab) {
        View navHome = findViewById(R.id.navHome);
        View navSearch = findViewById(R.id.navSearch);
        View navLibrary = findViewById(R.id.navLibrary);

        ImageView homeIcon = findViewById(R.id.navHomeIcon);
        ImageView searchIcon = findViewById(R.id.navSearchIcon);
        ImageView libIcon = findViewById(R.id.navLibraryIcon);

        TextView homeLbl = findViewById(R.id.navHomeLabel);
        TextView searchLbl = findViewById(R.id.navSearchLabel);
        TextView libLbl = findViewById(R.id.navLibraryLabel);

        if (homeIcon != null) {
            homeIcon.setImageResource(activeTab == TAB_HOME ? R.drawable.ic_home_filled : R.drawable.ic_home_outline);
            homeIcon.setColorFilter(activeTab == TAB_HOME ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
        }
        if (searchIcon != null) searchIcon.setColorFilter(activeTab == TAB_SEARCH ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
        if (libIcon != null) {
            libIcon.setImageResource(activeTab == TAB_LIBRARY ? R.drawable.ic_library_filled : R.drawable.ic_library_outline);
            libIcon.setColorFilter(activeTab == TAB_LIBRARY ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
        }

        if (homeLbl != null) {
            homeLbl.setTextColor(activeTab == TAB_HOME ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
            homeLbl.setTypeface(null, activeTab == TAB_HOME ? Typeface.BOLD : Typeface.NORMAL);
        }
        if (searchLbl != null) {
            searchLbl.setTextColor(activeTab == TAB_SEARCH ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
            searchLbl.setTypeface(null, activeTab == TAB_SEARCH ? Typeface.BOLD : Typeface.NORMAL);
        }
        if (libLbl != null) {
            libLbl.setTextColor(activeTab == TAB_LIBRARY ? Color.parseColor("#F5D2BE") : Color.parseColor("#9E8990"));
            libLbl.setTypeface(null, activeTab == TAB_LIBRARY ? Typeface.BOLD : Typeface.NORMAL);
        }

        if (navHome != null) {
            GlassMotion.applyPressSpring(navHome);
            if (activeTab == TAB_HOME) GlassMotion.popTab(homeIcon);
            navHome.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (activeTab != TAB_HOME) switchTab(HomeActivity.class);
                }
            });
        }
        if (navSearch != null) {
            GlassMotion.applyPressSpring(navSearch);
            if (activeTab == TAB_SEARCH) GlassMotion.popTab(searchIcon);
            navSearch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (activeTab != TAB_SEARCH) switchTab(SearchActivity.class);
                }
            });
        }
        if (navLibrary != null) {
            GlassMotion.applyPressSpring(navLibrary);
            if (activeTab == TAB_LIBRARY) GlassMotion.popTab(libIcon);
            navLibrary.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (activeTab != TAB_LIBRARY) switchTab(LibraryActivity.class);
                }
            });
        }
    }

    protected void switchTab(Class<?> cls) {
        Intent i = new Intent(this, cls);
        i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        startActivity(i);
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Intent serviceIntent = new Intent(this, PlaybackService.class);
        startService(serviceIntent);
        bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onStop() {
        if (serviceBound) {
            if (playbackService != null) playbackService.removeListener(this);
            unbindService(connection);
            serviceBound = false;
        }
        super.onStop();
    }

    protected void onServiceReady(PlaybackService service) {}

    @Override
    public void onPlaybackStateChanged(PlaybackState state) {
        if (miniPlayer != null) miniPlayer.render(state);
    }

    @Override
    public void onProgressChanged(int positionMs, int durationMs) {
        if (miniPlayer != null) miniPlayer.updateProgress(positionMs, durationMs);
    }

    @Override
    public void onError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onVideoSizeChanged(int width, int height) {}

    protected int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }
}
