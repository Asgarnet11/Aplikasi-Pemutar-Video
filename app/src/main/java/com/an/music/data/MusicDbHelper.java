package com.an.music.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.an.music.model.Playlist;
import com.an.music.model.Track;

import java.util.ArrayList;
import java.util.List;

public class MusicDbHelper extends SQLiteOpenHelper {
    public static final String FILTER_ALL = "ALL";
    public static final String FILTER_VIDEO = "VIDEO";
    public static final String FILTER_AUDIO = "AUDIO";
    public static final String FILTER_OFFLINE = "OFFLINE";
    public static final String FILTER_STREAM = "STREAM";

    private static final String DB_NAME = "an_music.db";
    private static final int DB_VERSION = 2;

    private static MusicDbHelper sInstance;
    private final Context appContext;

    public static synchronized MusicDbHelper getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new MusicDbHelper(context.getApplicationContext());
            SeedCatalog.ensureSeeded(context.getApplicationContext(), sInstance);
        }
        return sInstance;
    }

    private MusicDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
        this.appContext = context.getApplicationContext();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tracks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "title TEXT NOT NULL, " +
                "artist TEXT NOT NULL, " +
                "album TEXT, " +
                "audio_uri TEXT NOT NULL UNIQUE, " +
                "video_uri TEXT, " +
                "cover_url TEXT, " +
                "source_type TEXT NOT NULL, " +
                "duration_ms INTEGER DEFAULT 0, " +
                "accent_color INTEGER DEFAULT -12768426, " +
                "is_liked INTEGER DEFAULT 0, " +
                "play_count INTEGER DEFAULT 0, " +
                "last_played_at INTEGER DEFAULT 0, " +
                "created_at INTEGER DEFAULT 0" +
                ")");

        db.execSQL("CREATE TABLE playlists (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "name TEXT NOT NULL, " +
                "description TEXT, " +
                "accent_color INTEGER DEFAULT -12768426, " +
                "system_key TEXT UNIQUE, " +
                "created_at INTEGER DEFAULT 0" +
                ")");

        db.execSQL("CREATE TABLE playlist_tracks (" +
                "playlist_id INTEGER NOT NULL, " +
                "track_id INTEGER NOT NULL, " +
                "position INTEGER DEFAULT 0, " +
                "PRIMARY KEY (playlist_id, track_id)" +
                ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS playlist_tracks");
        db.execSQL("DROP TABLE IF EXISTS playlists");
        db.execSQL("DROP TABLE IF EXISTS tracks");
        onCreate(db);
    }

    public int countTracks() {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM tracks", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public long insertTrack(Track track) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor existing = db.rawQuery("SELECT id FROM tracks WHERE audio_uri = ?", new String[]{track.audioUri});
        try {
            if (existing.moveToFirst()) {
                long id = existing.getLong(0);
                track.id = id;
                return id;
            }
        } finally {
            existing.close();
        }
        ContentValues cv = new ContentValues();
        cv.put("title", track.title);
        cv.put("artist", track.artist);
        cv.put("album", track.album);
        cv.put("audio_uri", track.audioUri);
        cv.put("video_uri", track.videoUri);
        cv.put("cover_url", track.coverUrl);
        cv.put("source_type", track.sourceType);
        cv.put("duration_ms", track.durationMs);
        cv.put("accent_color", track.accentColor);
        cv.put("is_liked", track.isLiked ? 1 : 0);
        cv.put("play_count", track.playCount);
        cv.put("last_played_at", track.lastPlayedAt);
        cv.put("created_at", track.createdAt > 0 ? track.createdAt : System.currentTimeMillis());
        long id = db.insert("tracks", null, cv);
        track.id = id;
        return id;
    }

    public void deleteTrack(long trackId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("playlist_tracks", "track_id = ?", new String[]{String.valueOf(trackId)});
        db.delete("tracks", "id = ?", new String[]{String.valueOf(trackId)});
    }

    public void setLiked(long trackId, boolean liked) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("is_liked", liked ? 1 : 0);
        db.update("tracks", cv, "id = ?", new String[]{String.valueOf(trackId)});
    }

    public void recordPlay(long trackId) {
        SQLiteDatabase db = getWritableDatabase();
        db.execSQL("UPDATE tracks SET play_count = play_count + 1, last_played_at = ? WHERE id = ?",
                new Object[]{System.currentTimeMillis(), trackId});
    }

    public void updateDuration(long trackId, int durationMs) {
        if (durationMs <= 0) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("duration_ms", durationMs);
        db.update("tracks", cv, "id = ?", new String[]{String.valueOf(trackId)});
    }

    public void updateTrackSource(long trackId, String audioUri, String sourceType) {
        if (trackId <= 0 || audioUri == null || sourceType == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("audio_uri", audioUri);
        cv.put("source_type", sourceType);
        db.update("tracks", cv, "id = ?", new String[]{String.valueOf(trackId)});
    }

    public Track getTrackById(long id) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM tracks WHERE id = ?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? readTrack(c) : null;
        } finally {
            c.close();
        }
    }

    public List<Track> getAllTracks() {
        return queryTracks("SELECT * FROM tracks ORDER BY created_at DESC", null);
    }

    public List<Track> getLikedTracks() {
        return queryTracks("SELECT * FROM tracks WHERE is_liked = 1 ORDER BY last_played_at DESC, id DESC", null);
    }

    public List<Track> getVideoTracks() {
        return queryTracks("SELECT * FROM tracks WHERE video_uri IS NOT NULL AND TRIM(video_uri) != '' ORDER BY id ASC", null);
    }

    public List<Track> getStreamTracks() {
        return queryTracks("SELECT * FROM tracks WHERE source_type IN (?, ?) ORDER BY created_at DESC",
                new String[]{Track.SOURCE_STREAM, Track.SOURCE_CUSTOM_URL});
    }

    public List<Track> getLocalTracks() {
        return queryTracks("SELECT * FROM tracks WHERE source_type = ? ORDER BY title ASC",
                new String[]{Track.SOURCE_LOCAL});
    }

    public List<Track> getOfflineTracks() {
        return queryTracks("SELECT * FROM tracks WHERE source_type IN (?, ?) ORDER BY id ASC",
                new String[]{Track.SOURCE_BUNDLED, Track.SOURCE_LOCAL});
    }

    public List<Track> getRecentlyPlayed(int limit) {
        List<Track> played = queryTracks("SELECT * FROM tracks WHERE last_played_at > 0 ORDER BY last_played_at DESC LIMIT ?",
                new String[]{String.valueOf(limit)});
        if (played.size() < Math.min(limit, 4)) {
            List<Track> fallback = queryTracks("SELECT * FROM tracks ORDER BY id ASC LIMIT ?",
                    new String[]{String.valueOf(limit)});
            for (Track t : fallback) {
                boolean exists = false;
                for (Track p : played) {
                    if (p.id == t.id) {
                        exists = true;
                        break;
                    }
                }
                if (!exists && played.size() < limit) {
                    played.add(t);
                }
            }
        }
        return played;
    }

    public List<Track> searchTracks(String query, String filter) {
        String q = query != null ? query.trim() : "";
        String like = "%" + q + "%";
        StringBuilder sql = new StringBuilder("SELECT * FROM tracks WHERE (title LIKE ? OR artist LIKE ? OR album LIKE ? OR source_type LIKE ?)");
        if (FILTER_VIDEO.equals(filter)) {
            sql.append(" AND video_uri IS NOT NULL AND TRIM(video_uri) != ''");
        } else if (FILTER_AUDIO.equals(filter)) {
            sql.append(" AND (video_uri IS NULL OR TRIM(video_uri) = '')");
        } else if (FILTER_OFFLINE.equals(filter)) {
            sql.append(" AND source_type IN ('BUNDLED', 'LOCAL')");
        } else if (FILTER_STREAM.equals(filter)) {
            sql.append(" AND source_type IN ('STREAM', 'CUSTOM_URL')");
        }
        sql.append(" ORDER BY last_played_at DESC, id ASC");
        return queryTracks(sql.toString(), new String[]{like, like, like, like});
    }

    private List<Track> queryTracks(String sql, String[] args) {
        List<Track> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(sql, args);
        try {
            while (c.moveToNext()) {
                result.add(readTrack(c));
            }
        } finally {
            c.close();
        }
        return result;
    }

    private Track readTrack(Cursor c) {
        Track t = new Track();
        t.id = c.getLong(c.getColumnIndexOrThrow("id"));
        t.title = c.getString(c.getColumnIndexOrThrow("title"));
        t.artist = c.getString(c.getColumnIndexOrThrow("artist"));
        t.album = c.getString(c.getColumnIndexOrThrow("album"));
        t.audioUri = c.getString(c.getColumnIndexOrThrow("audio_uri"));
        t.videoUri = c.getString(c.getColumnIndexOrThrow("video_uri"));
        t.coverUrl = c.getString(c.getColumnIndexOrThrow("cover_url"));
        t.sourceType = c.getString(c.getColumnIndexOrThrow("source_type"));
        t.durationMs = c.getInt(c.getColumnIndexOrThrow("duration_ms"));
        t.accentColor = c.getInt(c.getColumnIndexOrThrow("accent_color"));
        t.isLiked = c.getInt(c.getColumnIndexOrThrow("is_liked")) == 1;
        t.playCount = c.getInt(c.getColumnIndexOrThrow("play_count"));
        t.lastPlayedAt = c.getLong(c.getColumnIndexOrThrow("last_played_at"));
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return t;
    }

    // --- Playlists ---

    public long createPlaylist(String name, String description, int accentColor, String systemKey) {
        SQLiteDatabase db = getWritableDatabase();
        if (systemKey != null && !systemKey.isEmpty()) {
            Cursor existing = db.rawQuery("SELECT id FROM playlists WHERE system_key = ?", new String[]{systemKey});
            try {
                if (existing.moveToFirst()) {
                    return existing.getLong(0);
                }
            } finally {
                existing.close();
            }
        }
        ContentValues cv = new ContentValues();
        cv.put("name", name);
        cv.put("description", description != null ? description : "");
        cv.put("accent_color", accentColor);
        cv.put("system_key", systemKey);
        cv.put("created_at", System.currentTimeMillis());
        return db.insert("playlists", null, cv);
    }

    public void renamePlaylist(long playlistId, String newName) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("name", newName);
        db.update("playlists", cv, "id = ?", new String[]{String.valueOf(playlistId)});
    }

    public void deletePlaylist(long playlistId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("playlist_tracks", "playlist_id = ?", new String[]{String.valueOf(playlistId)});
        db.delete("playlists", "id = ? AND (system_key IS NULL OR system_key = '')", new String[]{String.valueOf(playlistId)});
    }

    public void addTrackToPlaylist(long playlistId, long trackId) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlist_id = ?",
                new String[]{String.valueOf(playlistId)});
        int pos = 0;
        try {
            if (c.moveToFirst()) pos = c.getInt(0);
        } finally {
            c.close();
        }
        ContentValues cv = new ContentValues();
        cv.put("playlist_id", playlistId);
        cv.put("track_id", trackId);
        cv.put("position", pos);
        db.insertWithOnConflict("playlist_tracks", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void removeTrackFromPlaylist(long playlistId, long trackId) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("playlist_tracks", "playlist_id = ? AND track_id = ?",
                new String[]{String.valueOf(playlistId), String.valueOf(trackId)});
    }

    public Playlist getPlaylistById(long playlistId) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM playlists WHERE id = ?", new String[]{String.valueOf(playlistId)});
        try {
            if (c.moveToFirst()) {
                Playlist p = readPlaylist(c);
                p.trackCount = resolvePlaylistTrackCount(p);
                return p;
            }
            return null;
        } finally {
            c.close();
        }
    }

    public Playlist getPlaylistBySystemKey(String key) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM playlists WHERE system_key = ?", new String[]{key});
        try {
            if (c.moveToFirst()) {
                Playlist p = readPlaylist(c);
                p.trackCount = resolvePlaylistTrackCount(p);
                return p;
            }
            return null;
        } finally {
            c.close();
        }
    }

    public List<Playlist> getAllPlaylists() {
        List<Playlist> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM playlists ORDER BY (CASE WHEN system_key IS NULL OR system_key = '' THEN 0 WHEN system_key = 'LIKED' THEN 1 ELSE 2 END), id ASC", null);
        try {
            while (c.moveToNext()) {
                Playlist p = readPlaylist(c);
                p.trackCount = resolvePlaylistTrackCount(p);
                list.add(p);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public List<Playlist> getUserPlaylists() {
        List<Playlist> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT * FROM playlists WHERE system_key IS NULL OR system_key = '' ORDER BY id ASC", null);
        try {
            while (c.moveToNext()) {
                Playlist p = readPlaylist(c);
                p.trackCount = resolvePlaylistTrackCount(p);
                list.add(p);
            }
        } finally {
            c.close();
        }
        return list;
    }

    public List<Track> getTracksForPlaylist(Playlist playlist) {
        if (playlist == null) return new ArrayList<>();
        if (Playlist.SYS_LIKED.equals(playlist.systemKey)) return getLikedTracks();
        if (Playlist.SYS_VIDEO.equals(playlist.systemKey)) return getVideoTracks();
        if (Playlist.SYS_STREAM.equals(playlist.systemKey)) return getStreamTracks();
        if (Playlist.SYS_LOCAL.equals(playlist.systemKey)) return getLocalTracks();

        return queryTracks("SELECT t.* FROM tracks t INNER JOIN playlist_tracks pt ON t.id = pt.track_id " +
                "WHERE pt.playlist_id = ? ORDER BY pt.position ASC, pt.track_id ASC",
                new String[]{String.valueOf(playlist.id)});
    }

    private int resolvePlaylistTrackCount(Playlist p) {
        if (Playlist.SYS_LIKED.equals(p.systemKey)) return getLikedTracks().size();
        if (Playlist.SYS_VIDEO.equals(p.systemKey)) return getVideoTracks().size();
        if (Playlist.SYS_STREAM.equals(p.systemKey)) return getStreamTracks().size();
        if (Playlist.SYS_LOCAL.equals(p.systemKey)) return getLocalTracks().size();

        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM playlist_tracks WHERE playlist_id = ?", new String[]{String.valueOf(p.id)});
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    private Playlist readPlaylist(Cursor c) {
        Playlist p = new Playlist();
        p.id = c.getLong(c.getColumnIndexOrThrow("id"));
        p.name = c.getString(c.getColumnIndexOrThrow("name"));
        p.description = c.getString(c.getColumnIndexOrThrow("description"));
        p.accentColor = c.getInt(c.getColumnIndexOrThrow("accent_color"));
        p.systemKey = c.getString(c.getColumnIndexOrThrow("system_key"));
        p.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return p;
    }

    public Context getAppContext() {
        return appContext;
    }
}
