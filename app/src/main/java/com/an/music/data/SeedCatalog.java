package com.an.music.data;

import android.content.Context;

import com.an.music.R;
import com.an.music.model.Playlist;
import com.an.music.model.Track;

public final class SeedCatalog {
    private SeedCatalog() {}

    public static void ensureSeeded(Context context, MusicDbHelper db) {
        // Sistem playlist otomatis selalu dipastikan ada
        db.createPlaylist("Liked Songs", "Lagu dan klip yang kamu sukai.", 0xFF450AF5, Playlist.SYS_LIKED);
        db.createPlaylist("Video Musik", "Semua lagu yang mendukung mode Switch to Video.", 0xFF0D9488, Playlist.SYS_VIDEO);
        db.createPlaylist("Stream Pilihan", "Kurasi URL streaming bebas royalti dan link kustom.", 0xFFC2410C, Playlist.SYS_STREAM);
        db.createPlaylist("File Perangkat", "Audio dan video lokal hasil scan penyimpanan HP.", 0xFF334155, Playlist.SYS_LOCAL);

        if (db.countTracks() > 0) {
            return;
        }

        String pkg = context.getPackageName();

        // 1. 3 Bundel Offline (Audio + Video sync via raw MP4)
        String raw1 = "android.resource://" + pkg + "/" + R.raw.video1;
        String raw2 = "android.resource://" + pkg + "/" + R.raw.video2;
        String raw3 = "android.resource://" + pkg + "/" + R.raw.video3;

        Track t1 = new Track(0, "Malam di Kota", "Lana & Senja", "Sesi Lokal Vol. 1",
                raw1, raw1, null, Track.SOURCE_BUNDLED, 6000, 0xFF4C3375);
        t1.isLiked = true;
        t1.lastPlayedAt = System.currentTimeMillis() - 1000L * 60 * 5;
        long id1 = db.insertTrack(t1);

        Track t2 = new Track(0, "Neon Drift (Official Clip)", "Bima & Arka", "Visual Demo",
                raw2, raw2, null, Track.SOURCE_BUNDLED, 6000, 0xFF0F766E);
        t2.lastPlayedAt = System.currentTimeMillis() - 1000L * 60 * 18;
        long id2 = db.insertTrack(t2);

        Track t3 = new Track(0, "Sesi Akustik Malam", "Nadia Laras", "Koleksi Offline",
                raw3, raw3, null, Track.SOURCE_BUNDLED, 6000, 0xFF9F1239);
        t3.isLiked = true;
        long id3 = db.insertTrack(t3);

        // 2. Kurasi Stream Bebas Royalti (terverifikasi HTTP 200 saat pengembangan)
        Track s1 = new Track(0, "Lo-Fi Hujan", "SoundHelix Radio", "Royalty-Free Stream",
                "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                null, null, Track.SOURCE_STREAM, 372000, 0xFF059669);
        s1.lastPlayedAt = System.currentTimeMillis() - 1000L * 60 * 35;
        long ids1 = db.insertTrack(s1);

        Track s2 = new Track(0, "Fokus Tanpa Batas", "SoundHelix Collective", "Royalty-Free Stream",
                "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                null, null, Track.SOURCE_STREAM, 425000, 0xFF1D4ED8);
        long ids2 = db.insertTrack(s2);

        Track s3 = new Track(0, "Senja Tropis Live", "SoundHelix × MDN CC0", "Audio + Video Stream",
                "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
                null, Track.SOURCE_STREAM, 344000, 0xFFB45309);
        long ids3 = db.insertTrack(s3);

        // 3. Playlist Editorial Pengguna Awal
        long plKopi = db.createPlaylist("Kopi & Kode", "Musik fokus & klip visual untuk sesi ngoding malam.", 0xFF6D28D9, null);
        db.addTrackToPlaylist(plKopi, id1);
        db.addTrackToPlaylist(plKopi, ids1);
        db.addTrackToPlaylist(plKopi, id2);
        db.addTrackToPlaylist(plKopi, id3);

        long plMalam = db.createPlaylist("Malam Tenang", "Campuran akustik offline dan stream santai.", 0xFF1D4ED8, null);
        db.addTrackToPlaylist(plMalam, id3);
        db.addTrackToPlaylist(plMalam, ids2);
        db.addTrackToPlaylist(plMalam, ids3);
        db.addTrackToPlaylist(plMalam, id1);
    }
}
