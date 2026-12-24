package com.an.music.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.an.music.model.Track;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class LyricsClient {
    private static final String PREFS = "an_lyrics_cache";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static class LyricsResult {
        public final String syncedLrc;
        public final String plainLyrics;
        public final boolean fromCache;

        public LyricsResult(String syncedLrc, String plainLyrics, boolean fromCache) {
            this.syncedLrc = syncedLrc != null ? syncedLrc : "";
            this.plainLyrics = plainLyrics != null ? plainLyrics : "";
            this.fromCache = fromCache;
        }

        public boolean hasSynced() {
            return !syncedLrc.trim().isEmpty();
        }

        public boolean hasAny() {
            return hasSynced() || !plainLyrics.trim().isEmpty();
        }
    }

    public interface Callback {
        void onResult(LyricsResult result);
    }

    private LyricsClient() {}

    public static void saveManualLyrics(Context context, Track track, String plainText) {
        if (track == null) return;
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putString(keyPlain(track), plainText != null ? plainText.trim() : "")
                .remove(keySynced(track))
                .apply();
    }

    public static void fetchAsync(final Context context, final Track track, final Callback callback) {
        if (track == null) {
            if (callback != null) callback.onResult(new LyricsResult("", "", false));
            return;
        }
        final Context appCtx = context.getApplicationContext();
        final SharedPreferences sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String cachedSynced = sp.getString(keySynced(track), "");
        String cachedPlain = sp.getString(keyPlain(track), "");
        if (!cachedSynced.isEmpty() || !cachedPlain.isEmpty()) {
            if (callback != null) callback.onResult(new LyricsResult(cachedSynced, cachedPlain, true));
            return;
        }

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                String synced = "";
                String plain = "";
                HttpURLConnection conn = null;
                BufferedReader reader = null;
                try {
                    String artist = cleanQuery(track.artist);
                    String title = cleanQuery(track.title);
                    String urlStr = "https://lrclib.net/api/get?artist_name="
                            + URLEncoder.encode(artist, "UTF-8")
                            + "&track_name="
                            + URLEncoder.encode(title, "UTF-8");
                    conn = (HttpURLConnection) new URL(urlStr).openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("User-Agent", "an-music-player/1.0");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(7000);
                    if (conn.getResponseCode() == 200) {
                        reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) sb.append(line);
                        JSONObject json = new JSONObject(sb.toString());
                        if (!json.isNull("syncedLyrics")) synced = json.optString("syncedLyrics", "");
                        if (!json.isNull("plainLyrics")) plain = json.optString("plainLyrics", "");
                        if (!synced.isEmpty() || !plain.isEmpty()) {
                            sp.edit()
                                    .putString(keySynced(track), synced)
                                    .putString(keyPlain(track), plain)
                                    .apply();
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    try { if (reader != null) reader.close(); } catch (Exception ignored) {}
                    if (conn != null) conn.disconnect();
                }
                final LyricsResult res = new LyricsResult(synced, plain, false);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onResult(res);
                    }
                });
            }
        });
    }

    private static String cleanQuery(String raw) {
        if (raw == null) return "";
        // Strip "(feat. ...)" so LRCLIB matches track names cleanly
        String cleaned = raw.replaceAll("\\s*\\(feat\\..*?\\)", "");
        return cleaned.trim();
    }

    private static String keySynced(Track t) {
        return "s_" + t.id + "_" + t.title.hashCode();
    }

    private static String keyPlain(Track t) {
        return "p_" + t.id + "_" + t.title.hashCode();
    }
}
