package com.an.music.playback;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.view.SurfaceHolder;

import com.an.music.R;
import com.an.music.data.AudiusClient;
import com.an.music.data.MusicDbHelper;
import com.an.music.model.PlaybackState;
import com.an.music.model.Track;
import com.an.music.ui.NowPlayingActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PlaybackService extends Service {
    public static final String ACTION_PREV = "com.an.music.ACTION_PREV";
    public static final String ACTION_PLAY_PAUSE = "com.an.music.ACTION_PLAY_PAUSE";
    public static final String ACTION_NEXT = "com.an.music.ACTION_NEXT";
    public static final String ACTION_STOP = "com.an.music.ACTION_STOP";

    private static final String CHANNEL_ID = "an_playback";
    private static final int NOTIF_ID = 1001;
    private static final String PREFS = "an_prefs";

    private final IBinder binder = new LocalBinder();
    private final CopyOnWriteArrayList<PlaybackListener> listeners = new CopyOnWriteArrayList<>();
    private final QueueManager queueManager = new QueueManager();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService streamExecutor = Executors.newSingleThreadExecutor();
    private int loadGeneration = 0;

    private MediaPlayer mediaPlayer;
    private MediaSession mediaSession;
    private AudioManager audioManager;
    private AudioFocusRequest audioFocusRequest;
    private SurfaceHolder activeSurfaceHolder;
    private Equalizer equalizer;
    private BassBoost bassBoost;
    private boolean eqEnabled = false;
    private int bassBoostStrength = 0; // 0..1000
    private short[] savedBandLevels;
    private long sleepEndTimeMs = 0L;

    private boolean isPrepared = false;
    private boolean isBuffering = false;
    private boolean isVideoMode = false;
    private boolean playWhenPrepared = false;
    private int pendingSeekMs = 0;
    private String activeLoadedUri = null;
    private String contextTitle = "Koleksi";
    private int lastKnownDuration = 0;
    private int lastKnownPosition = 0;
    private int videoWidth = 0;
    private int videoHeight = 0;
    private boolean foregroundStarted = false;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (sleepEndTimeMs > 0L) {
                long rem = sleepEndTimeMs - System.currentTimeMillis();
                if (rem <= 0L) {
                    sleepEndTimeMs = 0L;
                    pause();
                    notifyError("Sleep timer selesai — pemutaran dijeda");
                }
            }
            if (mediaPlayer != null && isPrepared) {
                try {
                    if (mediaPlayer.isPlaying()) {
                        lastKnownPosition = mediaPlayer.getCurrentPosition();
                        lastKnownDuration = Math.max(mediaPlayer.getDuration(), lastKnownDuration);
                        notifyProgress();
                    }
                } catch (Exception ignored) {
                }
            }
            mainHandler.postDelayed(this, 300);
        }
    };

    private final AudioManager.OnAudioFocusChangeListener focusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override
        public void onAudioFocusChange(int focusChange) {
            if (mediaPlayer == null) return;
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                pause();
            } else if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                try { mediaPlayer.setVolume(0.3f, 0.3f); } catch (Exception ignored) {}
            } else if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                try { mediaPlayer.setVolume(1f, 1f); } catch (Exception ignored) {}
            }
        }
    };

    public class LocalBinder extends Binder {
        public PlaybackService getService() {
            return PlaybackService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        createNotificationChannel();
        initMediaSession();
        restoreLastState();
        mainHandler.post(progressTicker);
    }

    private void initMediaSession() {
        mediaSession = new MediaSession(this, "an_music_session");
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() { play(); }
            @Override
            public void onPause() { pause(); }
            @Override
            public void onSkipToNext() { next(false); }
            @Override
            public void onSkipToPrevious() { previous(); }
            @Override
            public void onStop() { stopAndReset(); }
            @Override
            public void onSeekTo(long pos) { seekTo((int) pos); }
        });
        mediaSession.setActive(true);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Pemutar an", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Kontrol pemutaran musik & video an");
            ch.setShowBadge(false);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private void restoreLastState() {
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        queueManager.setShuffleEnabled(sp.getBoolean("shuffle", false));
        queueManager.setRepeatMode(sp.getInt("repeat_mode", QueueManager.REPEAT_ALL));
        eqEnabled = sp.getBoolean("eq_enabled", false);
        bassBoostStrength = sp.getInt("bass_boost", 0);
        long lastId = sp.getLong("last_track_id", -1);
        MusicDbHelper db = MusicDbHelper.getInstance(this);
        List<Track> all = db.getAllTracks();
        if (!all.isEmpty()) {
            int startIdx = 0;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id == lastId) {
                    startIdx = i;
                    break;
                }
            }
            queueManager.setQueue(all, startIdx);
            Track t = queueManager.getCurrentTrack();
            if (t != null) {
                lastKnownDuration = t.durationMs;
                lastKnownPosition = Math.min(sp.getInt("last_position_ms", 0), Math.max(t.durationMs, 0));
            }
        }
    }

    private void saveState() {
        Track t = queueManager.getCurrentTrack();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong("last_track_id", t != null ? t.id : -1)
                .putInt("last_position_ms", lastKnownPosition)
                .putBoolean("shuffle", queueManager.isShuffleEnabled())
                .putInt("repeat_mode", queueManager.getRepeatMode())
                .apply();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String action = intent.getAction();
            if (ACTION_PREV.equals(action)) previous();
            else if (ACTION_PLAY_PAUSE.equals(action)) togglePlayPause();
            else if (ACTION_NEXT.equals(action)) next(false);
            else if (ACTION_STOP.equals(action)) stopAndReset();
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public void addListener(PlaybackListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            listener.onPlaybackStateChanged(getPlaybackState());
            if (videoWidth > 0 && videoHeight > 0) {
                listener.onVideoSizeChanged(videoWidth, videoHeight);
            }
        }
    }

    public void removeListener(PlaybackListener listener) {
        listeners.remove(listener);
    }

    public PlaybackState getPlaybackState() {
        PlaybackState st = new PlaybackState();
        st.currentTrack = queueManager.getCurrentTrack();
        st.queue = new ArrayList<>(queueManager.getQueue());
        st.queueIndex = queueManager.getCurrentIndex();
        st.contextTitle = contextTitle;
        st.isPlaying = isPlaying();
        st.isBuffering = isBuffering;
        st.isVideoMode = isVideoMode && st.currentTrack != null && st.currentTrack.hasVideo();
        st.shuffleEnabled = queueManager.isShuffleEnabled();
        st.repeatMode = queueManager.getRepeatMode();
        st.positionMs = lastKnownPosition;
        st.durationMs = lastKnownDuration;
        st.sleepRemainingMs = sleepEndTimeMs > 0L ? Math.max(0L, sleepEndTimeMs - System.currentTimeMillis()) : 0L;
        st.eqEnabled = eqEnabled;
        st.bassBoostStrength = bassBoostStrength;
        return st;
    }

    public boolean isPlaying() {
        try {
            return mediaPlayer != null && isPrepared && mediaPlayer.isPlaying();
        } catch (Exception e) {
            return false;
        }
    }

    public int getVideoWidth() { return videoWidth; }
    public int getVideoHeight() { return videoHeight; }

    public void playQueue(List<Track> tracks, int startIndex, String contextTitle, boolean startAsVideo) {
        if (tracks == null || tracks.isEmpty()) return;
        this.contextTitle = (contextTitle != null && !contextTitle.isEmpty()) ? contextTitle : "Koleksi";
        queueManager.setQueue(tracks, startIndex);
        Track t = queueManager.getCurrentTrack();
        this.isVideoMode = startAsVideo && t != null && t.hasVideo();
        loadCurrentTrack(true, 0);
    }

    public void playQueueIndex(int index) {
        Track t = queueManager.moveToIndex(index);
        if (t == null) return;
        if (!t.hasVideo()) isVideoMode = false;
        loadCurrentTrack(true, 0);
    }

    public void playNextInQueue(Track track) {
        queueManager.playNext(track);
        notifyState();
    }

    public void addToQueue(Track track) {
        queueManager.addToQueue(track);
        notifyState();
    }

    public void moveQueueItem(int fromIndex, int toIndex) {
        if (queueManager.moveItem(fromIndex, toIndex)) {
            notifyState();
        }
    }

    // --- Sleep Timer ---
    public void setSleepTimerMinutes(int minutes) {
        if (minutes <= 0) {
            sleepEndTimeMs = 0L;
        } else {
            sleepEndTimeMs = System.currentTimeMillis() + minutes * 60_000L;
        }
        notifyState();
    }

    public long getSleepRemainingMs() {
        return sleepEndTimeMs > 0L ? Math.max(0L, sleepEndTimeMs - System.currentTimeMillis()) : 0L;
    }

    // --- Audio Equalizer & Bass Boost ---
    public Equalizer getEqualizer() {
        attachAudioEffects();
        return equalizer;
    }

    public BassBoost getBassBoost() {
        attachAudioEffects();
        return bassBoost;
    }

    public boolean isEqEnabled() { return eqEnabled; }
    public int getBassBoostStrength() { return bassBoostStrength; }

    public void setEqEnabled(boolean enabled) {
        this.eqEnabled = enabled;
        try { if (equalizer != null) equalizer.setEnabled(enabled); } catch (Exception ignored) {}
        try { if (bassBoost != null) bassBoost.setEnabled(enabled); } catch (Exception ignored) {}
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("eq_enabled", enabled).apply();
        notifyState();
    }

    public void setEqBandLevel(short band, short levelMb) {
        attachAudioEffects();
        try {
            if (equalizer != null && band < equalizer.getNumberOfBands()) {
                equalizer.setBandLevel(band, levelMb);
                if (savedBandLevels == null || savedBandLevels.length != equalizer.getNumberOfBands()) {
                    savedBandLevels = new short[equalizer.getNumberOfBands()];
                }
                savedBandLevels[band] = levelMb;
            }
        } catch (Exception ignored) {}
    }

    public void setBassBoostStrength(int strength) {
        this.bassBoostStrength = Math.max(0, Math.min(1000, strength));
        attachAudioEffects();
        try {
            if (bassBoost != null && bassBoost.getStrengthSupported()) {
                bassBoost.setStrength((short) this.bassBoostStrength);
            }
        } catch (Exception ignored) {}
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("bass_boost", this.bassBoostStrength).apply();
        notifyState();
    }

    private void attachAudioEffects() {
        if (mediaPlayer == null) return;
        try {
            int sessionId = mediaPlayer.getAudioSessionId();
            if (sessionId <= 0) return;
            if (equalizer == null) {
                equalizer = new Equalizer(0, sessionId);
                equalizer.setEnabled(eqEnabled);
                if (savedBandLevels != null) {
                    for (short b = 0; b < Math.min(savedBandLevels.length, equalizer.getNumberOfBands()); b++) {
                        equalizer.setBandLevel(b, savedBandLevels[b]);
                    }
                }
            }
            if (bassBoost == null) {
                bassBoost = new BassBoost(0, sessionId);
                bassBoost.setEnabled(eqEnabled);
                if (bassBoost.getStrengthSupported()) {
                    bassBoost.setStrength((short) bassBoostStrength);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void removeFromQueue(int index) {
        boolean wasCurrent = (index == queueManager.getCurrentIndex());
        if (queueManager.removeAt(index)) {
            if (wasCurrent) {
                Track next = queueManager.getCurrentTrack();
                if (next != null) {
                    loadCurrentTrack(isPlaying(), 0);
                } else {
                    stopAndReset();
                }
            }
            notifyState();
        }
    }

    public void togglePlayPause() {
        if (isPlaying()) {
            pause();
        } else {
            play();
        }
    }

    public void play() {
        Track t = queueManager.getCurrentTrack();
        if (t == null) return;
        if (!isPrepared || activeLoadedUri == null) {
            loadCurrentTrack(true, lastKnownPosition);
            return;
        }
        requestAudioFocus();
        try {
            mediaPlayer.start();
            updateMediaSessionAndNotification();
            notifyState();
        } catch (Exception e) {
            loadCurrentTrack(true, 0);
        }
    }

    public void pause() {
        if (mediaPlayer != null && isPrepared) {
            try {
                if (mediaPlayer.isPlaying()) {
                    lastKnownPosition = mediaPlayer.getCurrentPosition();
                    mediaPlayer.pause();
                }
            } catch (Exception ignored) {
            }
        }
        playWhenPrepared = false;
        saveState();
        updateMediaSessionAndNotification();
        notifyState();
    }

    public void stopAndReset() {
        if (mediaPlayer != null && isPrepared) {
            try {
                mediaPlayer.pause();
                mediaPlayer.seekTo(0);
            } catch (Exception ignored) {
            }
        }
        playWhenPrepared = false;
        lastKnownPosition = 0;
        isBuffering = false;
        saveState();
        updateMediaSessionAndNotification();
        notifyProgress();
        notifyState();
    }

    public void seekTo(int positionMs) {
        Track t = queueManager.getCurrentTrack();
        if (com.an.music.data.RadioBrowserClient.isRadioTrack(t)) {
            return;
        }
        int clamped = Math.max(0, positionMs);
        lastKnownPosition = clamped;
        if (mediaPlayer != null && isPrepared) {
            try {
                mediaPlayer.seekTo(clamped);
            } catch (Exception ignored) {
            }
        } else {
            pendingSeekMs = clamped;
        }
        notifyProgress();
        updateMediaSessionAndNotification();
    }

    public void next(boolean fromCompletion) {
        Track next = queueManager.next(fromCompletion);
        if (next == null) {
            stopAndReset();
            return;
        }
        if (fromCompletion && queueManager.getRepeatMode() == QueueManager.REPEAT_ONE) {
            seekTo(0);
            play();
            return;
        }
        if (!next.hasVideo()) isVideoMode = false;
        loadCurrentTrack(true, 0);
    }

    public void previous() {
        if (lastKnownPosition > 4000) {
            seekTo(0);
            return;
        }
        Track prev = queueManager.previous();
        if (prev == null) return;
        if (!prev.hasVideo()) isVideoMode = false;
        loadCurrentTrack(true, 0);
    }

    public void toggleShuffle() {
        queueManager.setShuffleEnabled(!queueManager.isShuffleEnabled());
        saveState();
        notifyState();
    }

    public void cycleRepeat() {
        queueManager.cycleRepeatMode();
        saveState();
        notifyState();
    }

    public void refreshTrackLike(long trackId, boolean liked) {
        Track t = queueManager.getCurrentTrack();
        if (t != null && t.id == trackId) {
            t.isLiked = liked;
        }
        for (Track q : queueManager.getQueue()) {
            if (q.id == trackId) {
                q.isLiked = liked;
            }
        }
        notifyState();
    }

    public void refreshTrackSource(long trackId, String audioUri, String sourceType) {
        Track t = queueManager.getCurrentTrack();
        if (t != null && t.id == trackId) {
            t.audioUri = audioUri;
            t.sourceType = sourceType;
        }
        for (Track q : queueManager.getQueue()) {
            if (q.id == trackId) {
                q.audioUri = audioUri;
                q.sourceType = sourceType;
            }
        }
        notifyState();
    }

    public void setVideoSurface(SurfaceHolder holder) {
        this.activeSurfaceHolder = holder;
        if (mediaPlayer != null) {
            try {
                if (isVideoMode && holder != null && holder.getSurface() != null && holder.getSurface().isValid()) {
                    mediaPlayer.setDisplay(holder);
                } else {
                    mediaPlayer.setDisplay(null);
                }
            } catch (Exception ignored) {
            }
        }
    }

    public void setVideoMode(boolean enableVideo) {
        Track t = queueManager.getCurrentTrack();
        if (t == null || !t.hasVideo()) {
            this.isVideoMode = false;
            setVideoSurface(activeSurfaceHolder);
            notifyState();
            return;
        }
        if (this.isVideoMode == enableVideo) {
            return;
        }
        this.isVideoMode = enableVideo;

        String targetUri = enableVideo ? t.videoUri : t.audioUri;
        if (targetUri != null && targetUri.equals(activeLoadedUri) && isPrepared) {
            // Sama persis (MP4 bundel/lokal): instan 0ms tanpa reload!
            setVideoSurface(enableVideo ? activeSurfaceHolder : null);
            notifyState();
        } else {
            // Berbeda sumber (mis. MP3 stream + MP4 video): sinkronkan posisi detik
            int savedPos = lastKnownPosition;
            boolean wasPlaying = isPlaying();
            if (mediaPlayer != null && isPrepared) {
                try {
                    savedPos = mediaPlayer.getCurrentPosition();
                } catch (Exception ignored) {}
            }
            loadCurrentTrack(wasPlaying, savedPos);
        }
    }

    private void loadCurrentTrack(boolean autoPlay, int seekMs) {
        Track t = queueManager.getCurrentTrack();
        if (t == null) return;

        ensurePlayer();
        final String uriStr = (isVideoMode && t.hasVideo()) ? t.videoUri : t.audioUri;
        final int gen = ++loadGeneration;
        activeLoadedUri = uriStr;
        playWhenPrepared = autoPlay;
        pendingSeekMs = Math.max(0, seekMs);
        lastKnownPosition = pendingSeekMs;
        lastKnownDuration = t.durationMs;
        isPrepared = false;
        isBuffering = t.isStreamSource();
        videoWidth = 0;
        videoHeight = 0;

        notifyState();

        if (AudiusClient.isAudiusStreamUrl(uriStr)) {
            streamExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final String resolved = AudiusClient.resolveStreamUrl(uriStr);
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (gen != loadGeneration) return;
                                prepareDataSource(t, resolved);
                            }
                        });
                    } catch (final Exception e) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (gen != loadGeneration) return;
                                isBuffering = false;
                                isPrepared = false;
                                notifyError(getString(R.string.error_stream));
                                notifyState();
                            }
                        });
                    }
                }
            });
            updateMediaSessionAndNotification();
            return;
        }

        prepareDataSource(t, uriStr);
        updateMediaSessionAndNotification();
    }

    private void prepareDataSource(Track t, String dataSourceUri) {
        try {
            mediaPlayer.reset();
            mediaPlayer.setDisplay(null);
            if (Build.VERSION.SDK_INT >= 21) {
                mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
            } else {
                mediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            }
            mediaPlayer.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mediaPlayer.setDataSource(getApplicationContext(), Uri.parse(dataSourceUri));
            if (isVideoMode && activeSurfaceHolder != null && activeSurfaceHolder.getSurface() != null && activeSurfaceHolder.getSurface().isValid()) {
                mediaPlayer.setDisplay(activeSurfaceHolder);
            }
            mediaPlayer.prepareAsync();
            MusicDbHelper.getInstance(this).recordPlay(t.id);
        } catch (Exception e) {
            isBuffering = false;
            isPrepared = false;
            notifyError(getString(R.string.error_stream));
            notifyState();
        }
    }

    private void ensurePlayer() {
        if (mediaPlayer != null) return;
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                isPrepared = true;
                isBuffering = false;
                Track t = queueManager.getCurrentTrack();
                int dur = mp.getDuration();
                if (dur > 0) {
                    lastKnownDuration = dur;
                    if (t != null) MusicDbHelper.getInstance(PlaybackService.this).updateDuration(t.id, dur);
                }
                if (isVideoMode && activeSurfaceHolder != null && activeSurfaceHolder.getSurface() != null && activeSurfaceHolder.getSurface().isValid()) {
                    try { mp.setDisplay(activeSurfaceHolder); } catch (Exception ignored) {}
                }
                if (pendingSeekMs > 0) {
                    try { mp.seekTo(pendingSeekMs); } catch (Exception ignored) {}
                    pendingSeekMs = 0;
                }
                if (playWhenPrepared) {
                    requestAudioFocus();
                    try { mp.start(); } catch (Exception ignored) {}
                }
                attachAudioEffects();
                saveState();
                updateMediaSessionAndNotification();
                notifyProgress();
                notifyState();
            }
        });
        mediaPlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                next(true);
            }
        });
        mediaPlayer.setOnInfoListener(new MediaPlayer.OnInfoListener() {
            @Override
            public boolean onInfo(MediaPlayer mp, int what, int extra) {
                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) {
                    isBuffering = true;
                    notifyState();
                } else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                    isBuffering = false;
                    notifyState();
                }
                return false;
            }
        });
        mediaPlayer.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
            @Override
            public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                videoWidth = width;
                videoHeight = height;
                for (PlaybackListener l : listeners) {
                    l.onVideoSizeChanged(width, height);
                }
            }
        });
        mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                isBuffering = false;
                isPrepared = false;
                playWhenPrepared = false;
                notifyError(getString(R.string.error_stream));
                notifyState();
                return true;
            }
        });
    }

    private void requestAudioFocus() {
        if (audioManager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            if (audioFocusRequest == null) {
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setOnAudioFocusChangeListener(focusListener)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build())
                        .build();
            }
            audioManager.requestAudioFocus(audioFocusRequest);
        } else {
            audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
    }

    private void updateMediaSessionAndNotification() {
        Track t = queueManager.getCurrentTrack();
        if (t == null) return;

        boolean playing = isPlaying();
        mediaSession.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, lastKnownDuration)
                .build());

        long actions = android.media.session.PlaybackState.ACTION_PLAY
                | android.media.session.PlaybackState.ACTION_PAUSE
                | android.media.session.PlaybackState.ACTION_PLAY_PAUSE
                | android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT
                | android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS
                | android.media.session.PlaybackState.ACTION_SEEK_TO
                | android.media.session.PlaybackState.ACTION_STOP;
        int sessionState = playing
                ? android.media.session.PlaybackState.STATE_PLAYING
                : android.media.session.PlaybackState.STATE_PAUSED;
        mediaSession.setPlaybackState(new android.media.session.PlaybackState.Builder()
                .setActions(actions)
                .setState(sessionState, lastKnownPosition, playing ? 1f : 0f)
                .build());

        Intent openApp = new Intent(this, NowPlayingActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        nb.setSmallIcon(R.drawable.ic_play)
                .setContentTitle(t.title)
                .setContentText(t.artist + (isVideoMode ? " · Video" : ""))
                .setContentIntent(contentIntent)
                .setOngoing(playing)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(R.drawable.ic_skip_prev, "Prev", servicePending(ACTION_PREV, 1))
                .addAction(playing ? R.drawable.ic_pause : R.drawable.ic_play, playing ? "Pause" : "Play", servicePending(ACTION_PLAY_PAUSE, 2))
                .addAction(R.drawable.ic_skip_next, "Next", servicePending(ACTION_NEXT, 3))
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(mediaSession.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));

        Notification notif = nb.build();
        try {
            if (playing) {
                if (Build.VERSION.SDK_INT >= 29) {
                    startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                } else {
                    startForeground(NOTIF_ID, notif);
                }
                foregroundStarted = true;
            } else {
                if (foregroundStarted) {
                    stopForeground(false);
                    foregroundStarted = false;
                }
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.notify(NOTIF_ID, notif);
            }
        } catch (Exception ignored) {
        }
    }

    private PendingIntent servicePending(String action, int reqCode) {
        Intent i = new Intent(this, PlaybackService.class);
        i.setAction(action);
        return PendingIntent.getService(this, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    private void notifyState() {
        final PlaybackState snapshot = getPlaybackState();
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                for (PlaybackListener l : listeners) {
                    l.onPlaybackStateChanged(snapshot);
                }
            }
        });
    }

    private void notifyProgress() {
        final int pos = lastKnownPosition;
        final int dur = lastKnownDuration;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                for (PlaybackListener l : listeners) {
                    l.onProgressChanged(pos, dur);
                }
            }
        });
    }

    private void notifyError(final String message) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                for (PlaybackListener l : listeners) {
                    l.onError(message);
                }
            }
        });
    }

    @Override
    public void onDestroy() {
        saveState();
        mainHandler.removeCallbacks(progressTicker);
        if (equalizer != null) {
            try { equalizer.release(); } catch (Exception ignored) {}
            equalizer = null;
        }
        if (bassBoost != null) {
            try { bassBoost.release(); } catch (Exception ignored) {}
            bassBoost = null;
        }
        if (mediaPlayer != null) {
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (mediaSession != null) {
            mediaSession.release();
            mediaSession = null;
        }
        if (audioManager != null && Build.VERSION.SDK_INT >= 26 && audioFocusRequest != null) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest);
        }
        super.onDestroy();
        streamExecutor.shutdownNow();
    }
}
