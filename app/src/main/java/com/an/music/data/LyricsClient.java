package com.an.music.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.an.music.model.Track;
import com.an.music.util.LyricsQueryCleaner;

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

public final class LyricsClient {
    private static final String PREFS = "an_lyrics_cache";
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static class LyricsResult {
        public final String syncedLrc;
        public final String plainLyrics;
        public final boolean fromCache;
        public final String sourceLabel;
        public final boolean instrumental;

        public LyricsResult(String syncedLrc, String plainLyrics, boolean fromCache, String sourceLabel, boolean instrumental) {
            this.syncedLrc = syncedLrc != null ? syncedLrc : "";
            this.plainLyrics = plainLyrics != null ? plainLyrics : "";
            this.fromCache = fromCache;
            this.sourceLabel = sourceLabel != null ? sourceLabel : "";
            this.instrumental = instrumental;
        }

        public boolean hasSynced() {
            return !syncedLrc.trim().isEmpty();
        }

        public boolean hasAny() {
            return hasSynced() || !plainLyrics.trim().isEmpty();
        }
    }

    public static class LyricsCandidate {
        public final String artistName;
        public final String trackName;
        public final String albumName;
        public final int durationSec;
        public final String syncedLrc;
        public final String plainLyrics;

        public LyricsCandidate(String artistName, String trackName, String albumName,
                               int durationSec, String syncedLrc, String plainLyrics) {
            this.artistName = artistName != null ? artistName : "";
            this.trackName = trackName != null ? trackName : "";
            this.albumName = albumName != null ? albumName : "";
            this.durationSec = durationSec;
            this.syncedLrc = syncedLrc != null ? syncedLrc : "";
            this.plainLyrics = plainLyrics != null ? plainLyrics : "";
        }

        public boolean hasSynced() {
            return !syncedLrc.trim().isEmpty();
        }
    }

    public interface Callback {
        void onResult(LyricsResult result);
    }

    public interface SearchCallback {
        void onResults(List<LyricsCandidate> candidates);
    }

    private LyricsClient() {}

    public static void saveManualLyrics(Context context, Track track, String plainText) {
        if (context == null || track == null) return;
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putString(keyPlain(track), plainText != null ? plainText.trim() : "")
                .remove(keySynced(track))
                .putString(keySrc(track), "Manual")
                .apply();
    }

    public static void saveSelectedCandidate(Context context, Track track, LyricsCandidate c) {
        if (context == null || track == null || c == null) return;
        LyricsQueryCleaner.ParsedQuery parsed = LyricsQueryCleaner.parse(track.artist, track.title);
        String normKey = LyricsQueryCleaner.normalizeForCacheKey(parsed.artist, parsed.title);
        String src = c.hasSynced() ? "LRCLIB Sync" : "LRCLIB";
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        ed.putString(keySynced(track), c.syncedLrc);
        ed.putString(keyPlain(track), c.plainLyrics);
        ed.putString(keySrc(track), src);
        if (!normKey.equals("|")) {
            ed.putString("ns_" + normKey, c.syncedLrc);
            ed.putString("np_" + normKey, c.plainLyrics);
            ed.putString("nr_" + normKey, src);
        }
        ed.apply();
    }

    public static void searchOptionsAsync(final String rawQuery, final SearchCallback callback) {
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
            if (callback != null) callback.onResults(new ArrayList<LyricsCandidate>());
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final List<LyricsCandidate> list = fetchLrclibSearch(rawQuery.trim(), 12);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onResults(list);
                    }
                });
            }
        });
    }

    public static void fetchAsync(final Context context, final Track track, final Callback callback) {
        if (track == null) {
            if (callback != null) callback.onResult(new LyricsResult("", "", false, "", false));
            return;
        }
        final Context appCtx = context.getApplicationContext();
        final SharedPreferences sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        final LyricsQueryCleaner.ParsedQuery parsed = LyricsQueryCleaner.parse(track.artist, track.title);
        final String normKey = LyricsQueryCleaner.normalizeForCacheKey(parsed.artist, parsed.title);

        // 1. Cek cache per-track ID
        String cSynced = sp.getString(keySynced(track), "");
        String cPlain = sp.getString(keyPlain(track), "");
        if (!cSynced.isEmpty() || !cPlain.isEmpty()) {
            String src = sp.getString(keySrc(track), "Cache");
            if (callback != null) callback.onResult(new LyricsResult(cSynced, cPlain, true, src, false));
            return;
        }

        // 2. Cek cache bersama berdasarkan judul+artis bersih (re-upload Audius langsung kena!)
        if (!normKey.equals("|")) {
            String nSynced = sp.getString("ns_" + normKey, "");
            String nPlain = sp.getString("np_" + normKey, "");
            if (!nSynced.isEmpty() || !nPlain.isEmpty()) {
                String src = sp.getString("nr_" + normKey, "Cache");
                if (callback != null) callback.onResult(new LyricsResult(nSynced, nPlain, true, src, false));
                return;
            }
        }

        if (parsed.likelyInstrumental) {
            if (callback != null) callback.onResult(new LyricsResult("", "", false, "Instrumental", true));
            return;
        }

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                LyricsResult found = resolveMultiStage(parsed, track.durationMs);
                if (found.hasAny()) {
                    SharedPreferences.Editor ed = sp.edit();
                    ed.putString(keySynced(track), found.syncedLrc);
                    ed.putString(keyPlain(track), found.plainLyrics);
                    ed.putString(keySrc(track), found.sourceLabel);
                    if (!normKey.equals("|")) {
                        ed.putString("ns_" + normKey, found.syncedLrc);
                        ed.putString("np_" + normKey, found.plainLyrics);
                        ed.putString("nr_" + normKey, found.sourceLabel);
                    }
                    ed.apply();
                }
                final LyricsResult finalRes = found;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onResult(finalRes);
                    }
                });
            }
        });
    }

    private static LyricsResult resolveMultiStage(LyricsQueryCleaner.ParsedQuery q, int durationMs) {
        // Stage 1: Exact LRCLIB /api/get
        if (!q.artist.isEmpty() && !q.title.isEmpty()) {
            LyricsResult exact = fetchLrclibGet(q.artist, q.title);
            if (exact != null && exact.hasSynced()) return exact;

            // Stage 2: Swapped (Title - Artist) LRCLIB /api/get
            LyricsResult swapped = fetchLrclibGet(q.title, q.artist);
            if (swapped != null && swapped.hasSynced()) return swapped;

            if (exact != null && exact.hasAny()) {
                // Coba search dulu barangkali ada versi synced
                LyricsResult better = pickBestSearch(q.combinedQuery, q.artist, q.title, durationMs);
                if (better != null && better.hasSynced()) return better;
                return exact;
            }
            if (swapped != null && swapped.hasAny()) return swapped;
        }

        // Stage 3: Fuzzy LRCLIB /api/search?q=<artist> <title>
        if (!q.combinedQuery.isEmpty()) {
            LyricsResult searched = pickBestSearch(q.combinedQuery, q.artist, q.title, durationMs);
            if (searched != null && searched.hasAny()) return searched;
        }

        // Stage 4: Fallback LRCLIB /api/search?q=<title> (jika nama uploader Audius acak seperti "buyung")
        if (!q.title.isEmpty() && !q.title.equalsIgnoreCase(q.combinedQuery)) {
            LyricsResult titleOnly = pickBestSearch(q.title, "", q.title, durationMs);
            if (titleOnly != null && titleOnly.hasAny()) return titleOnly;
        }

        // Stage 5: Secondary open API (api.lyrics.ovh)
        if (!q.artist.isEmpty() && !q.title.isEmpty()) {
            LyricsResult ovh = fetchLyricsOvh(q.artist, q.title);
            if (ovh != null && ovh.hasAny()) return ovh;
        }

        return new LyricsResult("", "", false, "", false);
    }

    private static LyricsResult fetchLrclibGet(String artist, String title) {
        try {
            String urlStr = "https://lrclib.net/api/get?artist_name="
                    + URLEncoder.encode(artist, "UTF-8")
                    + "&track_name="
                    + URLEncoder.encode(title, "UTF-8");
            String body = httpGet(urlStr, 6000, 7000);
            if (body == null) return null;
            JSONObject json = new JSONObject(body);
            String synced = json.isNull("syncedLyrics") ? "" : json.optString("syncedLyrics", "");
            String plain = json.isNull("plainLyrics") ? "" : json.optString("plainLyrics", "");
            if (synced.trim().isEmpty() && plain.trim().isEmpty()) return null;
            return new LyricsResult(synced, plain, false, !synced.trim().isEmpty() ? "LRCLIB Sync" : "LRCLIB", false);
        } catch (Exception e) {
            return null;
        }
    }

    private static LyricsResult pickBestSearch(String query, String targetArtist, String targetTitle, int durationMs) {
        List<LyricsCandidate> candidates = fetchLrclibSearch(query, 15);
        if (candidates.isEmpty()) return null;

        LyricsCandidate best = null;
        int bestScore = Integer.MIN_VALUE;
        int durSec = durationMs > 45000 ? durationMs / 1000 : -1;
        String normTitle = targetTitle.toLowerCase(Locale.US);
        String normArtist = targetArtist.toLowerCase(Locale.US);

        for (LyricsCandidate c : candidates) {
            if (!c.hasSynced() && c.plainLyrics.trim().isEmpty()) continue;
            int score = 0;
            if (c.hasSynced()) score += 40;
            String ct = c.trackName.toLowerCase(Locale.US);
            String ca = c.artistName.toLowerCase(Locale.US);

            if (!normTitle.isEmpty()) {
                if (ct.equals(normTitle)) score += 30;
                else if (ct.contains(normTitle) || normTitle.contains(ct)) score += 16;
                score += tokenOverlapScore(normTitle, ct, 4);
            }
            if (!normArtist.isEmpty()) {
                if (ca.equals(normArtist)) score += 25;
                else if (ca.contains(normArtist) || normArtist.contains(ca)) score += 14;
                score += tokenOverlapScore(normArtist, ca, 3);
            }
            if (durSec > 0 && c.durationSec > 0) {
                int diff = Math.abs(c.durationSec - durSec);
                if (diff <= 3) score += 15;
                else if (diff <= 10) score += 8;
                else if (diff > 60) score -= 12;
            }
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        if (best == null) return null;
        return new LyricsResult(best.syncedLrc, best.plainLyrics, false, best.hasSynced() ? "LRCLIB Sync" : "LRCLIB", false);
    }

    private static List<LyricsCandidate> fetchLrclibSearch(String query, int limit) {
        List<LyricsCandidate> out = new ArrayList<>();
        try {
            String urlStr = "https://lrclib.net/api/search?q=" + URLEncoder.encode(query, "UTF-8");
            String body = httpGet(urlStr, 6500, 8000);
            if (body == null) return out;
            JSONArray arr = new JSONArray(body);
            for (int i = 0; i < arr.length() && out.size() < limit; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String synced = o.isNull("syncedLyrics") ? "" : o.optString("syncedLyrics", "");
                String plain = o.isNull("plainLyrics") ? "" : o.optString("plainLyrics", "");
                if (synced.trim().isEmpty() && plain.trim().isEmpty()) continue;
                out.add(new LyricsCandidate(
                        o.optString("artistName", ""),
                        o.optString("trackName", ""),
                        o.optString("albumName", ""),
                        o.optInt("duration", 0),
                        synced,
                        plain
                ));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static LyricsResult fetchLyricsOvh(String artist, String title) {
        try {
            String urlStr = "https://api.lyrics.ovh/v1/"
                    + URLEncoder.encode(artist, "UTF-8").replace("+", "%20")
                    + "/"
                    + URLEncoder.encode(title, "UTF-8").replace("+", "%20");
            String body = httpGet(urlStr, 6000, 7500);
            if (body == null) return null;
            JSONObject json = new JSONObject(body);
            String lyrics = json.optString("lyrics", "").trim();
            if (lyrics.isEmpty()) return null;
            return new LyricsResult("", lyrics, false, "lyrics.ovh", false);
        } catch (Exception e) {
            return null;
        }
    }

    private static String httpGet(String urlStr, int connectMs, int readMs) {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "an-music-player/2.0 (Android)");
            conn.setRequestProperty("Accept", "application/json");
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            if (conn.getResponseCode() != 200) return null;
            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static int tokenOverlapScore(String a, String b, int weight) {
        String[] ta = a.split("\\s+");
        int hits = 0;
        for (String tok : ta) {
            if (tok.length() >= 2 && b.contains(tok)) hits++;
        }
        return Math.min(20, hits * weight);
    }

    private static String keySynced(Track t) {
        return "s_" + t.id + "_" + (t.title != null ? t.title.hashCode() : 0);
    }

    private static String keyPlain(Track t) {
        return "p_" + t.id + "_" + (t.title != null ? t.title.hashCode() : 0);
    }

    private static String keySrc(Track t) {
        return "r_" + t.id + "_" + (t.title != null ? t.title.hashCode() : 0);
    }
}
