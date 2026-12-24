package com.an.music.model;

import java.util.ArrayList;
import java.util.List;

public class PlaybackState {
    public Track currentTrack;
    public List<Track> queue = new ArrayList<>();
    public int queueIndex = -1;
    public String contextTitle = "Koleksi";
    public boolean isPlaying;
    public boolean isBuffering;
    public boolean isVideoMode;
    public boolean shuffleEnabled;
    public int repeatMode;
    public int positionMs;
    public int durationMs;
    public long sleepRemainingMs;
    public boolean eqEnabled;
    public int bassBoostStrength;

    public PlaybackState copy() {
        PlaybackState c = new PlaybackState();
        c.currentTrack = this.currentTrack;
        c.queue = new ArrayList<>(this.queue);
        c.queueIndex = this.queueIndex;
        c.contextTitle = this.contextTitle;
        c.isPlaying = this.isPlaying;
        c.isBuffering = this.isBuffering;
        c.isVideoMode = this.isVideoMode;
        c.shuffleEnabled = this.shuffleEnabled;
        c.repeatMode = this.repeatMode;
        c.positionMs = this.positionMs;
        c.durationMs = this.durationMs;
        c.sleepRemainingMs = this.sleepRemainingMs;
        c.eqEnabled = this.eqEnabled;
        c.bassBoostStrength = this.bassBoostStrength;
        return c;
    }
}
