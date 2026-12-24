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
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class RadioBrowserClient {
    public static final String BASE_URL = "https://de1.api.radio-browser.info";
    public static final String ALBUM_PREFIX = "Radio Live";

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int[] RADIO_TINTS = {
            0xFF4A2535, 0xFF3A2338, 0xFF5A2D28, 0xFF282E4A, 0xFF4F2233
    };

    private RadioBrowserClient() {}

    public static boolean isRadioTrack(Track t) {
        return t != null && t.album != null && t.album.startsWith(ALBUM_PREFIX);
    }

    public static boolean isPlayableStreamUrl(String url, String codec) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(Locale.US);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false;
        if (lower.contains(".m3u8") || lower.endsWith(".m3u") || lower.endsWith(".pls") || lower.endsWith(".asx")) {
            return false;
        }
        String c = codec != null ? codec.trim().toUpperCase(Locale.US) : "";
        return c.isEmpty() || c.contains("MP3") || c.contains("AAC") || c.contains("OGG") || c.equals("UNKNOWN");
    }

    public static void getFeaturedStationsAsync(final int limit, final AudiusClient.TracksCallback callback) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    int idCount = Math.max(2, (limit + 1) / 2);
                    int lofiCount = Math.max(2, limit - idCount);

                    List<Track> combined = new ArrayList<>();
                    try {
                        combined.addAll(fetchStations(
                                BASE_URL + "/json/stations/search?countrycode=ID&lastcheckok=1&limit=" + (idCount * 3) +
                                        "&order=clickcount&reverse=true&hidebroken=true",
                                "Indonesia", idCount));
                    } catch (Exception ignored) {}

                    try {
                        combined.addAll(fetchStations(
                                BASE_URL + "/json/stations/search?tag=lofi&lastcheckok=1&limit=" + (lofiCount * 3) +
                                        "&order=clickcount&reverse=true&hidebroken=true",
                                "Lo-Fi 24/7", lofiCount));
                    } catch (Exception ignored) {}

                    final List<Track> result = deduplicate(combined, limit);
                    if (result.isEmpty()) {
                        throw new Exception("Tidak ada stasiun radio tersedia");
                    }
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onSuccess(result);
                        }
                    });
                } catch (final Exception e) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onError("Gagal memuat Radio Live");
                        }
                    });
                }
            }
        });
    }

    public static void searchStationsAsync(final String query, final int limit, final AudiusClient.TracksCallback callback) {
        if (query == null || query.trim().isEmpty()) {
            getFeaturedStationsAsync(limit, callback);
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String q = URLEncoder.encode(query.trim(), "UTF-8");
                    String endpoint = BASE_URL + "/json/stations/search?name=" + q +
                            "&lastcheckok=1&limit=" + Math.min(40, limit * 3) +
                            "&order=clickcount&reverse=true&hidebroken=true";
                    final List<Track> tracks = deduplicate(fetchStations(endpoint, "Live", limit), limit);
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
                            if (callback != null) callback.onError("Gagal mencari stasiun radio");
                        }
                    });
                }
            }
        });
    }

    private static List<Track> fetchStations(String endpoint, String fallbackTag, int maxCount) throws Exception {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "an-music-player/1.0");
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(9000);
            if (conn.getResponseCode() != 200) {
                throw new Exception("HTTP " + conn.getResponseCode());
            }
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }

            JSONArray arr = new JSONArray(sb.toString());
            List<Track> list = new ArrayList<>();
            for (int i = 0; i < arr.length() && list.size() < maxCount; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = o.optString("name", "").trim();
                String streamUrl = o.optString("url_resolved", "").trim();
                if (streamUrl.isEmpty()) streamUrl = o.optString("url", "").trim();
                String codec = o.optString("codec", "").trim();
                if (name.isEmpty() || !isPlayableStreamUrl(streamUrl, codec)) continue;

                // Pendekkan nama stasiun yang terlalu panjang
                if (name.length() > 42) {
                    int cut = name.indexOf("||");
                    if (cut > 4) name = name.substring(0, cut).trim();
                    else name = name.substring(0, 40).trim() + "…";
                }

                String country = o.optString("country", "").trim();
                int bitrate = o.optInt("bitrate", 0);
                String meta = fallbackTag;
                if (!country.isEmpty()) meta = country;
                if (!codec.isEmpty() && !"UNKNOWN".equalsIgnoreCase(codec)) meta += " · " + codec;
                if (bitrate > 0) meta += " " + bitrate + "k";

                String favicon = o.optString("favicon", "").trim();
                if (!favicon.startsWith("http://") && !favicon.startsWith("https://")) {
                    favicon = null;
                }

                int tint = RADIO_TINTS[Math.abs(name.hashCode()) % RADIO_TINTS.length];
                Track t = new Track(
                        0,
                        name,
                        meta,
                        ALBUM_PREFIX + " · " + fallbackTag,
                        streamUrl,
                        null,
                        favicon,
                        Track.SOURCE_STREAM,
                        0,
                        tint
                );
                list.add(t);
            }
            return list;
        } finally {
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static List<Track> deduplicate(List<Track> input, int limit) {
        List<Track> out = new ArrayList<>();
        for (Track t : input) {
            boolean dup = false;
            for (Track e : out) {
                if (e.audioUri.equals(t.audioUri)) {
                    dup = true;
                    break;
                }
            }
            if (!dup) out.add(t);
            if (out.size() >= limit) break;
        }
        return out;
    }
}
