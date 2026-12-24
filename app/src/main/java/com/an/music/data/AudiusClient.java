package com.an.music.data;

import android.os.Handler;
import android.os.Looper;

import com.an.music.model.Track;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AudiusClient {
    public static final String BASE_URL = "https://api.audius.co";
    public static final String APP_NAME = "an_music_player";

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final int[] WARM_TINTS = {
            0xFF4A2535, 0xFF5C2235, 0xFF3D264A, 0xFF5A2F26, 0xFF262B47, 0xFF3F2333
    };

    public interface TracksCallback {
        void onSuccess(List<Track> tracks);
        void onError(String message);
    }

    private AudiusClient() {}

    public static boolean isAudiusStreamUrl(String url) {
        return url != null && url.contains("api.audius.co/v1/tracks/") && url.contains("/stream");
    }

    public static void getTrendingAsync(final int limit, final TracksCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int fetchLimit = Math.min(50, Math.max(limit * 3, 20));
                    String endpoint = BASE_URL + "/v1/tracks/trending?limit=" + fetchLimit + "&app_name=" + APP_NAME;
                    final List<Track> tracks = fetchTracks(endpoint, limit);
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onSuccess(tracks);
                        }
                    });
                } catch (final Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onError("Gagal memuat trending Audius");
                        }
                    });
                }
            }
        });
    }

    public static void searchTracksAsync(final String query, final int limit, final TracksCallback callback) {
        if (query == null || query.trim().isEmpty()) {
            if (callback != null) callback.onSuccess(new ArrayList<Track>());
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String q = URLEncoder.encode(query.trim(), "UTF-8");
                    int fetchLimit = Math.min(50, Math.max(limit * 3, 20));
                    String endpoint = BASE_URL + "/v1/tracks/search?query=" + q + "&limit=" + fetchLimit + "&app_name=" + APP_NAME;
                    final List<Track> tracks = fetchTracks(endpoint, limit);
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onSuccess(tracks);
                        }
                    });
                } catch (final Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onError("Gagal mencari di Audius");
                        }
                    });
                }
            }
        });
    }

    /**
     * Mengikuti redirect HTTP (301/302/303/307/308) agar Android MediaPlayer menerima URL MP3 langsung.
     * Wajib dipanggil dari background thread.
     */
    public static String resolveStreamUrl(String initialUrl) throws Exception {
        String current = initialUrl;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Range", "bytes=0-1");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.connect();
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String location = conn.getHeaderField("Location");
                    if (location == null || location.trim().isEmpty()) {
                        throw new Exception("Redirect Audius kosong");
                    }
                    current = location;
                    continue;
                }
                if (code == 200 || code == 206) {
                    return current;
                }
                throw new Exception("Stream tidak tersedia (HTTP " + code + ")");
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return current;
    }

    private static List<Track> fetchTracks(String endpoint, int maxCount) throws Exception {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(9000);
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new Exception("HTTP " + code);
            }
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }

            JSONObject root = new JSONObject(sb.toString());
            JSONArray data = root.optJSONArray("data");
            List<Track> result = new ArrayList<>();
            if (data == null) return result;

            for (int i = 0; i < data.length() && result.size() < maxCount; i++) {
                JSONObject item = data.optJSONObject(i);
                if (item == null) continue;

                // Filter ketat: hanya lagu full-length yang benar-benar bisa di-stream bebas
                boolean streamable = item.optBoolean("is_streamable", false);
                boolean unlisted = item.optBoolean("is_unlisted", false);
                boolean gated = !item.isNull("stream_conditions");
                int durationSec = item.optInt("duration", 0);
                String trackId = item.optString("id", "").trim();
                String title = item.optString("title", "").trim();

                if (!streamable || unlisted || gated || durationSec <= 0 || trackId.isEmpty() || title.isEmpty()) {
                    continue;
                }

                JSONObject user = item.optJSONObject("user");
                String artist = (user != null) ? user.optString("name", "Audius Artist").trim() : "Audius Artist";
                if (artist.isEmpty()) artist = "Audius Artist";

                String coverUrl = null;
                JSONObject artwork = item.optJSONObject("artwork");
                if (artwork != null) {
                    coverUrl = artwork.optString("480x480", "");
                    if (coverUrl.isEmpty()) coverUrl = artwork.optString("150x150", "");
                    if (coverUrl.isEmpty()) coverUrl = null;
                }

                String streamUrl = BASE_URL + "/v1/tracks/" + trackId + "/stream?app_name=" + APP_NAME;
                int tint = WARM_TINTS[Math.abs(trackId.hashCode()) % WARM_TINTS.length];
                Track t = new Track(
                        0,
                        title,
                        artist,
                        "Audius · Full Track",
                        streamUrl,
                        null,
                        coverUrl,
                        Track.SOURCE_STREAM,
                        durationSec * 1000,
                        tint
                );
                result.add(t);
            }
            return result;
        } finally {
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
