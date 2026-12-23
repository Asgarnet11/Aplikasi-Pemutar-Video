package com.an.music.data;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import com.an.music.model.Track;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LocalMediaScanner {
    public interface ScanCallback {
        void onComplete(int audioAdded, int videoAdded);
    }

    private static final int[] PALETTE = {
            0xFF334155, 0xFF4C3375, 0xFF0F766E, 0xFF1D4ED8, 0xFF9F1239, 0xFFB45309
    };

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private LocalMediaScanner() {}

    public static String[] getRequiredPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{
                    Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO
            };
        }
        return new String[]{
                Manifest.permission.READ_EXTERNAL_STORAGE
        };
    }

    public static boolean hasMediaPermission(Context context) {
        if (Build.VERSION.SDK_INT < 23) return true;
        for (String perm : getRequiredPermissions()) {
            if (context.checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    public static void scanAsync(final Context context, final ScanCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                MusicDbHelper db = MusicDbHelper.getInstance(appCtx);
                int before = db.getLocalTracks().size();
                int audioCount = scanAudio(appCtx, db);
                int videoCount = scanVideo(appCtx, db);
                int after = db.getLocalTracks().size();
                if (callback != null) {
                    callback.onComplete(audioCount, Math.max(videoCount, after - before - audioCount));
                }
            }
        });
    }

    private static int scanAudio(Context context, MusicDbHelper db) {
        int found = 0;
        ContentResolver cr = context.getContentResolver();
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION
        };
        Cursor c = null;
        try {
            c = cr.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection,
                    MediaStore.Audio.Media.IS_MUSIC + "!= 0", null,
                    MediaStore.Audio.Media.DATE_ADDED + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String title = safe(c.getString(1), "Audio Lokal");
                    String artist = safe(c.getString(2), "Artis Tidak Diketahui");
                    if ("<unknown>".equals(artist)) artist = "Artis Tidak Diketahui";
                    String album = safe(c.getString(3), "File Perangkat");
                    int duration = c.getInt(4);
                    Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                    Track t = new Track(0, title, artist, album, uri.toString(), null, null,
                            Track.SOURCE_LOCAL, duration, PALETTE[found % PALETTE.length]);
                    db.insertTrack(t);
                    found++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return found;
    }

    private static int scanVideo(Context context, MusicDbHelper db) {
        int found = 0;
        ContentResolver cr = context.getContentResolver();
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.ARTIST,
                MediaStore.Video.Media.DURATION
        };
        Cursor c = null;
        try {
            c = cr.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection,
                    null, null, MediaStore.Video.Media.DATE_ADDED + " DESC");
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    String title = safe(c.getString(1), "Video Lokal");
                    String artist = safe(c.getString(2), "Video Perangkat");
                    if ("<unknown>".equals(artist)) artist = "Video Perangkat";
                    int duration = c.getInt(3);
                    Uri uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                    Track t = new Track(0, title, artist, "Video Perangkat", uri.toString(), uri.toString(), null,
                            Track.SOURCE_LOCAL, duration, PALETTE[(found + 2) % PALETTE.length]);
                    db.insertTrack(t);
                    found++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        return found;
    }

    private static String safe(String s, String fallback) {
        return (s != null && !s.trim().isEmpty()) ? s.trim() : fallback;
    }
}
