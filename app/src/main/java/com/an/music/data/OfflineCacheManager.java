package com.an.music.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.an.music.model.Track;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class OfflineCacheManager {
    private static final String DIR_NAME = "offline_tracks";
    private static final String META_PREFS = "an_offline_meta";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface DownloadCallback {
        void onProgress(int percent);
        void onComplete(Track updatedTrack, File localFile);
        void onError(String message);
    }

    private OfflineCacheManager() {}

    public static boolean canDownload(Track t) {
        if (t == null || t.audioUri == null) return false;
        if (RadioBrowserClient.isRadioTrack(t)) return false;
        return t.isStreamSource() && (t.audioUri.startsWith("http://") || t.audioUri.startsWith("https://"));
    }

    public static boolean isCachedOffline(Context ctx, Track t) {
        if (ctx == null || t == null) return false;
        String origUrl = getOriginalRemoteUrl(ctx, t.id);
        if (origUrl != null && Track.SOURCE_LOCAL.equals(t.sourceType) && t.audioUri != null && t.audioUri.startsWith("file://")) {
            return true;
        }
        return false;
    }

    public static String getOriginalRemoteUrl(Context ctx, long trackId) {
        if (ctx == null || trackId <= 0) return null;
        return ctx.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE).getString("orig_" + trackId, null);
    }

    public static File getCacheDir(Context ctx) {
        File dir = new File(ctx.getFilesDir(), DIR_NAME);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File getTargetFile(Context ctx, String remoteUrl) {
        String name = sha256Short(remoteUrl) + ".mp3";
        return new File(getCacheDir(ctx), name);
    }

    public static void downloadAsync(final Context ctx, final Track track, final DownloadCallback callback) {
        if (ctx == null || track == null || !canDownload(track)) {
            if (callback != null) callback.onError("Track ini tidak mendukung simpan offline.");
            return;
        }
        final Context app = ctx.getApplicationContext();
        final String origUrl = track.audioUri;
        final File target = getTargetFile(app, origUrl);
        final File tmp = new File(target.getAbsolutePath() + ".tmp");

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                InputStream in = null;
                FileOutputStream out = null;
                try {
                    MusicDbHelper db = MusicDbHelper.getInstance(app);
                    if (track.id <= 0) {
                        db.insertTrack(track);
                    }

                    String downloadUrl = AudiusClient.isAudiusStreamUrl(origUrl)
                            ? AudiusClient.resolveStreamUrl(origUrl)
                            : origUrl;

                    conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(20000);
                    conn.connect();
                    int code = conn.getResponseCode();
                    if (code != 200 && code != 206) {
                        throw new Exception("HTTP " + code);
                    }

                    long total = conn.getContentLength();
                    in = conn.getInputStream();
                    out = new FileOutputStream(tmp);
                    byte[] buf = new byte[16384];
                    long readSum = 0;
                    int lastPct = -1;
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        readSum += n;
                        if (total > 0) {
                            final int pct = (int) Math.min(99, (readSum * 100L) / total);
                            if (pct != lastPct && pct % 5 == 0) {
                                lastPct = pct;
                                MAIN.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (callback != null) callback.onProgress(pct);
                                    }
                                });
                            }
                        }
                    }
                    out.flush();
                    out.close();
                    out = null;

                    if (tmp.length() < 4096) {
                        throw new Exception("File unduhan terlalu kecil / rusak.");
                    }
                    if (target.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        target.delete();
                    }
                    if (!tmp.renameTo(target)) {
                        throw new Exception("Gagal menyimpan file offline.");
                    }

                    String localUri = target.toURI().toString();
                    SharedPreferences sp = app.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE);
                    sp.edit()
                            .putString("orig_" + track.id, origUrl)
                            .putString("file_" + track.id, target.getAbsolutePath())
                            .apply();

                    db.updateTrackSource(track.id, localUri, Track.SOURCE_LOCAL);
                    track.audioUri = localUri;
                    track.sourceType = Track.SOURCE_LOCAL;

                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) {
                                callback.onProgress(100);
                                callback.onComplete(track, target);
                            }
                        }
                    });
                } catch (final Exception e) {
                    //noinspection ResultOfMethodCallIgnored
                    if (tmp.exists()) tmp.delete();
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onError("Gagal unduh offline: " + e.getMessage());
                        }
                    });
                } finally {
                    try { if (out != null) out.close(); } catch (Exception ignored) {}
                    try { if (in != null) in.close(); } catch (Exception ignored) {}
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    public static boolean removeOfflineCopy(Context ctx, Track track) {
        if (ctx == null || track == null || track.id <= 0) return false;
        SharedPreferences sp = ctx.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE);
        String origUrl = sp.getString("orig_" + track.id, null);
        String path = sp.getString("file_" + track.id, null);
        if (path != null) {
            File f = new File(path);
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
        sp.edit().remove("orig_" + track.id).remove("file_" + track.id).apply();
        if (origUrl != null && !origUrl.isEmpty()) {
            MusicDbHelper.getInstance(ctx).updateTrackSource(track.id, origUrl, Track.SOURCE_STREAM);
            track.audioUri = origUrl;
            track.sourceType = Track.SOURCE_STREAM;
            return true;
        }
        return false;
    }

    private static String sha256Short(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(input.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) {
                sb.append(String.format("%02x", dig[i] & 0xFF));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Math.abs(input.hashCode()));
        }
    }
}
