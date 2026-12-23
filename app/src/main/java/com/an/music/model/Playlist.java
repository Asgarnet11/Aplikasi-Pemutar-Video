package com.an.music.model;

public class Playlist {
    public static final String SYS_LIKED = "LIKED";
    public static final String SYS_VIDEO = "VIDEO";
    public static final String SYS_STREAM = "STREAM";
    public static final String SYS_LOCAL = "LOCAL";

    public long id;
    public String name;
    public String description;
    public int accentColor;
    public String systemKey;
    public int trackCount;
    public long createdAt;

    public Playlist() {
        this.name = "";
        this.description = "";
        this.accentColor = 0xFF3D2B56;
    }

    public Playlist(long id, String name, String description, int accentColor, String systemKey, int trackCount) {
        this.id = id;
        this.name = name != null ? name : "";
        this.description = description != null ? description : "";
        this.accentColor = accentColor;
        this.systemKey = systemKey;
        this.trackCount = trackCount;
    }

    public boolean isSystem() {
        return systemKey != null && !systemKey.isEmpty();
    }
}
