package com.an.music.data;

import android.content.Context;

import com.an.music.model.Playlist;
import com.an.music.model.Track;

public final class SeedCatalog {
    public static final String FOR_REVENGE_COVER =
            "https://is1-ssl.mzstatic.com/image/thumb/Music221/v4/18/7a/fd/187afd3b-ce83-f444-d46f-24e7dc998f5d/cover.jpg/600x600bb.jpg";

    private SeedCatalog() {}

    public static void ensureSeeded(Context context, MusicDbHelper db) {
        if (db.countTracks() > 0 && db.getAllPlaylists().size() > 0) {
            return;
        }

        // 1. Playlist Pertama: Album For Revenge — Perayaan Patah Hati - Babak 1 (Preview Resmi iTunes 30s)
        long plAlbum = db.createPlaylist(
                "Perayaan Patah Hati - Babak 1",
                "For Revenge · Album 2022 · 9 lagu (Preview resmi 30 dtk)",
                0xFF5C2235,
                null
        );

        String albumLabel = "Perayaan Patah Hati - Babak 1 (Preview 30s)";
        String[][] tracks = {
                {"Gemaung", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/36/9c/55/369c55e7-f768-7ec0-c511-87864b53ce13/mzaf_11118606781882286368.plus.aac.p.m4a",
                        "30000"},
                {"Derana", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/33/02/5c/33025cd9-fb54-7a9c-2ede-9c078c4a1c09/mzaf_8274294360227267225.plus.aac.p.m4a",
                        "30000"},
                {"Jentaka (feat. Faizal Permana)", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/00/e6/cb/00e6cb35-0c6c-ca4e-86a0-06b7511e1eeb/mzaf_14955990551982824704.plus.aac.p.m4a",
                        "30000"},
                {"Jeda", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/dc/00/5f/dc005f59-f74c-8ed0-3391-5961205b48b4/mzaf_4836560571578952281.plus.aac.p.m4a",
                        "30000"},
                {"Serana", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview221/v4/f8/58/66/f85866bf-fe60-416b-88e5-da095a985d40/mzaf_7974733018100769312.plus.aac.p.m4a",
                        "30000"},
                {"Untuk Siapa?", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview221/v4/f9/9c/06/f99c0684-333d-3ed6-862d-aa4aee7c9c99/mzaf_18239535565185965930.plus.aac.p.m4a",
                        "30000"},
                {"Jakarta Hari Ini (feat. Stereowall)", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/d3/13/77/d31377fc-62d0-0726-71d5-e4d2c406b2cb/mzaf_8666278412518739755.plus.aac.p.m4a",
                        "30000"},
                {"Perayaan Patah Hati (feat. Wira Nagara)", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview221/v4/0d/92/24/0d9224df-4f60-c9d0-5026-84225ddb45da/mzaf_427324236019094627.plus.aac.p.m4a",
                        "30000"},
                {"Bersambung (feat. Andi Cakcak)", "For Revenge",
                        "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview211/v4/cd/54/f1/cd54f16e-1d88-2d6c-2306-2729995e5a28/mzaf_16355983078045710722.plus.aac.p.m4a",
                        "30000"}
        };

        int[] tints = {0xFF4A2535, 0xFF5C2235, 0xFF3E2236, 0xFF4E2A32, 0xFF63283B, 0xFF3B2433, 0xFF542838, 0xFF4C2234, 0xFF351D2B};
        long now = System.currentTimeMillis();
        for (int i = 0; i < tracks.length; i++) {
            String[] row = tracks[i];
            Track t = new Track(
                    0,
                    row[0],
                    row[1],
                    albumLabel,
                    row[2],
                    null,
                    FOR_REVENGE_COVER,
                    Track.SOURCE_STREAM,
                    Integer.parseInt(row[3]),
                    tints[i % tints.length]
            );
            t.lastPlayedAt = (i == 0) ? now : 0;
            t.isLiked = (i == 4 || i == 6); // Serana & Jakarta Hari Ini liked by default
            long tid = db.insertTrack(t);
            db.addTrackToPlaylist(plAlbum, tid);
        }

        // 2. Playlist sistem (tetap tersedia untuk Like, Scan HP, Tambah URL & Video)
        db.createPlaylist("Liked Songs", "Lagu dan klip yang kamu sukai.", 0xFF450AF5, Playlist.SYS_LIKED);
        db.createPlaylist("Video Musik", "Semua lagu yang mendukung mode Switch to Video.", 0xFF4A2736, Playlist.SYS_VIDEO);
        db.createPlaylist("Stream Pilihan", "Stream online & tautan kustom.", 0xFF5A2F26, Playlist.SYS_STREAM);
        db.createPlaylist("File Perangkat", "Audio dan video lokal hasil scan penyimpanan HP.", 0xFF2E2833, Playlist.SYS_LOCAL);
    }
}
