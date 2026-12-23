package com.an.music.model;

public class Track {
    public static final String SOURCE_BUNDLED = "BUNDLED";
    public static final String SOURCE_LOCAL = "LOCAL";
    public static final String SOURCE_STREAM = "STREAM";
    public static final String SOURCE_CUSTOM_URL = "CUSTOM_URL";

    public long id;
    public String title;
    public String artist;
    public String album;
    public String audioUri;
    public String videoUri;
    public String coverUrl;
    public String sourceType;
    public int durationMs;
    public int accentColor;
    public boolean isLiked;
    public int playCount;
    public long lastPlayedAt;
    public long createdAt;

    public Track() {
        this.title = "";
        this.artist = "";
        this.album = "";
        this.audioUri = "";
        this.sourceType = SOURCE_BUNDLED;
        this.accentColor = 0xFF3D2B56;
    }

    public Track(long id, String title, String artist, String album,
                 String audioUri, String videoUri, String coverUrl,
                 String sourceType, int durationMs, int accentColor) {
        this.id = id;
        this.title = title != null ? title : "";
        this.artist = artist != null ? artist : "";
        this.album = album != null ? album : "";
        this.audioUri = audioUri != null ? audioUri : "";
        this.videoUri = videoUri;
        this.coverUrl = coverUrl;
        this.sourceType = sourceType != null ? sourceType : SOURCE_BUNDLED;
        this.durationMs = durationMs;
        this.accentColor = accentColor;
    }

    public boolean hasVideo() {
        return videoUri != null && !videoUri.trim().isEmpty();
    }

    public boolean isSameAudioAndVideo() {
        return hasVideo() && audioUri != null && audioUri.equals(videoUri);
    }

    public boolean isStreamSource() {
        return SOURCE_STREAM.equals(sourceType) || SOURCE_CUSTOM_URL.equals(sourceType);
    }

    public String getSourceBadgeLabel() {
        if (SOURCE_STREAM.equals(sourceType) || SOURCE_CUSTOM_URL.equals(sourceType)) {
            return "STREAM";
        }
        if (SOURCE_LOCAL.equals(sourceType)) {
            return "LOKAL";
        }
        return "OFFLINE";
    }
}
