package com.an.music.playback;

import com.an.music.model.PlaybackState;

public interface PlaybackListener {
    void onPlaybackStateChanged(PlaybackState state);
    void onProgressChanged(int positionMs, int durationMs);
    void onError(String message);
    void onVideoSizeChanged(int width, int height);
}
