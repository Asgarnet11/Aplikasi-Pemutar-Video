package com.an.music.util;

import java.util.Locale;

/**
 * Membersihkan judul/artis lagu yang berantakan dari upload Audius/YouTube/lokal
 * agar pencarian lirik LRCLIB & lyrics.ovh akurat.
 */
public final class LyricsQueryCleaner {
    public static class ParsedQuery {
        public final String artist;
        public final String title;
        public final String combinedQuery;
        public final boolean likelyInstrumental;

        public ParsedQuery(String artist, String title, boolean likelyInstrumental) {
            this.artist = artist != null ? artist.trim() : "";
            this.title = title != null ? title.trim() : "";
            String comb = (this.artist + " " + this.title).trim().replaceAll("\\s+", " ");
            this.combinedQuery = comb;
            this.likelyInstrumental = likelyInstrumental;
        }
    }

    private LyricsQueryCleaner() {}

    public static ParsedQuery parse(String rawArtist, String rawTitle) {
        String title = rawTitle != null ? rawTitle : "";
        String artist = rawArtist != null ? rawArtist : "";

        boolean instrumental = isInstrumentalText(title) || isInstrumentalText(artist);

        // Normalkan underscore & spasi
        title = title.replace('_', ' ').replaceAll("\\s+", " ").trim();
        artist = artist.replace('_', ' ').replaceAll("\\s+", " ").trim();

        // Hapus trailing YouTube ID acak (11 char alphanumeric campuran huruf besar/kecil/angka)
        title = title.replaceAll("\\s+[A-Za-z0-9_-]{11}\\s*$", "").trim();

        // Jika judul berupa slug bertanda hubung (mis. "Dewa-19-Selalu-Terdepan"), ubah '-' menjadi spasi
        if (!title.contains(" - ") && countChar(title, '-') >= 3) {
            title = title.replace('-', ' ').replaceAll("\\s+", " ").trim();
        }

        // Hapus prefix download site / nomor urut lagu di depan judul
        title = title.replaceAll("(?i)^\\s*(x2download\\.com|y2mate\\.com|ytmp3|ssyoutube\\.com|savefrom\\.net|snapsave\\.app|cobalt\\.tools)\\s*[-–—|:]*\\s*", "");
        title = title.replaceAll("^\\s*\\d{1,2}\\s*[-._)]\\s*", "");

        // Hapus tag bracket/paren yang mengganggu pencocokan lirik
        title = stripNoiseTags(title);
        artist = stripNoiseTags(artist);

        title = title.replaceAll("(?i)128kbit\\s*aac|128k|192k|256k|320k(bps)?", "").trim();
        title = title.replaceAll("\\(\\s*\\)|\\[\\s*\\]", "").replaceAll("\\s+", " ").trim();

        // Jika di dalam judul ada pola "Artis - Judul", prioritaskan SEBELUM menghapus "feat. ..."
        // agar judul setelah tanda "-" (mis. "For Revenge Feat. Fiersa Besari - Ada Selamanya") tidak ikut terpotong!
        String parsedArtist = artist;
        String parsedTitle = title;
        String[] split = splitArtistTitle(title);
        if (split != null) {
            parsedArtist = split[0];
            parsedTitle = split[1];
        }

        // Hapus "feat./ft." dan akhiran noise dari masing-masing field
        parsedTitle = parsedTitle.replaceAll("(?i)\\s+(feat\\.?|ft\\.?|featuring)\\s+.*$", "").trim();
        parsedTitle = parsedTitle.replaceAll("(?i)\\s+(prod\\.?|remix\\s+by)\\s+.*$", "").trim();
        parsedTitle = parsedTitle.replaceAll("(?i)\\s+(official\\s+music\\s+video|official\\s+video|official\\s+audio|official\\s+lyric\\s+video|lyric\\s+video|lyrics|acoustic\\s+cover|cover)\\s*$", "").trim();

        // Rapikan kolaborasi "For Revenge X Stereo Wall" -> ambil artis utama
        parsedArtist = simplifyCollabArtist(parsedArtist);

        // Hapus tanda baca sisa di tepi
        parsedArtist = trimEdgePunct(parsedArtist);
        parsedTitle = trimEdgePunct(parsedTitle);

        // Jika artis masih tampak kosong atau sama dengan judul, kosongkan agar pencarian fokus ke judul
        if (parsedArtist.equalsIgnoreCase(parsedTitle)) {
            parsedArtist = "";
        }

        return new ParsedQuery(parsedArtist, parsedTitle, instrumental);
    }

    public static String normalizeForCacheKey(String artist, String title) {
        String a = (artist != null ? artist : "").toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
        String t = (title != null ? title : "").toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
        return (a + "|" + t);
    }

    private static boolean isInstrumentalText(String s) {
        if (s == null) return false;
        String l = s.toLowerCase(Locale.US);
        return l.contains("instrumental") || l.contains("karaoke") || l.contains("no vocal") || l.contains("type beat");
    }

    private static String stripNoiseTags(String s) {
        String out = s;
        // Hapus isi [...] atau (...) jika mengandung kata kunci noise di posisi mana pun
        out = out.replaceAll("(?i)\\[[^\\]]*(official|music|video|audio|lyric|lyrics|hd|hq|4k|mv|live|cover|acoustic|instrumental|karaoke|slowed|reverb|nightcore|remix|flip|bootleg|mashup|redo|rework|vip|extended|remaster|explicit|bonus|clip|visualizer|128|192|256|320)[^\\]]*\\]", " ");
        out = out.replaceAll("(?i)\\([^)]*(official|music|video|audio|lyric|lyrics|hd|hq|4k|mv|live|cover|acoustic|instrumental|karaoke|slowed|reverb|nightcore|sped\\s+up|remix|flip|edit|bootleg|mashup|redo|rework|vip|extended|remaster|explicit|feat\\.?|ft\\.?|featuring|prod\\.?|clip|visualizer|ver\\.?|version|128|192|256|320|mp3|aac|flac|revenged)[^)]*\\)", " ");
        // Hapus akhiran "LYRICS(128k)" menempel tanpa spasi
        out = out.replaceAll("(?i)\\s*lyrics\\s*$", " ");
        out = out.replaceAll("(?i)\\s*\\(\\s*\\d+k[^)]*\\)", " ");
        return out.replaceAll("\\s+", " ").trim();
    }

    private static String[] splitArtistTitle(String title) {
        String[] seps = {" - ", " – ", " — ", " | "};
        for (String sep : seps) {
            int idx = title.indexOf(sep);
            if (idx > 1 && idx + sep.length() < title.length() - 1) {
                String left = title.substring(0, idx).trim();
                String right = title.substring(idx + sep.length()).trim();
                // Hindari memotong jika sisi kiri terlalu pendek (angka/inisial)
                if (left.length() >= 2 && right.length() >= 2) {
                    return new String[]{left, right};
                }
            }
        }
        return null;
    }

    private static String simplifyCollabArtist(String artist) {
        if (artist == null) return "";
        String out = artist.replaceAll("(?i)\\s+(x|&|feat\\.?|ft\\.?|featuring|vs\\.?)\\s+.*$", "").trim();
        return out.isEmpty() ? artist.trim() : out;
    }

    private static String trimEdgePunct(String s) {
        if (s == null) return "";
        return s.replaceAll("^[-–—|•·:;,\\s]+|[-–—|•·:;,\\s]+$", "").trim();
    }

    private static int countChar(String s, char target) {
        if (s == null) return 0;
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == target) n++;
        }
        return n;
    }
}
