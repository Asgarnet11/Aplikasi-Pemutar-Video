package com.an.music.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import com.an.music.R;
import com.an.music.model.Playlist;
import com.an.music.model.Track;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ArtworkLoader {
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(48);
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final int[] COVERS = {
            R.drawable.cover_sunset_city,
            R.drawable.cover_evening_vibes,
            R.drawable.cover_midnight_drive,
            R.drawable.cover_better_days
    };

    private ArtworkLoader() {}

    public static int pickCoverRes(Track track) {
        if (track == null) return COVERS[0];
        String t = (track.title != null ? track.title : "").toLowerCase();
        if (t.contains("malam") || t.contains("kota") || t.contains("after")) return R.drawable.cover_sunset_city;
        if (t.contains("neon") || t.contains("drift") || t.contains("midnight")) return R.drawable.cover_midnight_drive;
        if (t.contains("akustik") || t.contains("fokus") || t.contains("better")) return R.drawable.cover_better_days;
        if (t.contains("senja") || t.contains("hujan") || t.contains("evening")) return R.drawable.cover_evening_vibes;
        return COVERS[(int) (Math.abs(track.id) % COVERS.length)];
    }

    public static int pickPlaylistCoverRes(Playlist playlist) {
        if (playlist == null) return R.drawable.cover_evening_vibes;
        if (Playlist.SYS_LIKED.equals(playlist.systemKey)) return R.drawable.cover_sunset_city;
        if (Playlist.SYS_VIDEO.equals(playlist.systemKey)) return R.drawable.cover_midnight_drive;
        if (Playlist.SYS_STREAM.equals(playlist.systemKey)) return R.drawable.cover_evening_vibes;
        if (Playlist.SYS_LOCAL.equals(playlist.systemKey)) return R.drawable.cover_better_days;
        return COVERS[(int) (Math.abs(playlist.id) % COVERS.length)];
    }

    public static void loadDrawable(ImageView target, int resId, int sizePx) {
        if (target == null) return;
        String key = "res_" + resId + "_" + sizePx;
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        Bitmap bmp = decodeSampled(target.getContext(), resId, sizePx);
        if (bmp != null) {
            CACHE.put(key, bmp);
            target.setImageBitmap(bmp);
        }
    }

    public static void loadTrackCover(final ImageView target, final Track track, final int sizePx) {
        if (target == null || track == null) return;
        final boolean hasRemote = track.coverUrl != null && (track.coverUrl.startsWith("http://") || track.coverUrl.startsWith("https://"));
        final String key = hasRemote
                ? ("remote_" + track.coverUrl)
                : ("local_" + track.id + "_" + sizePx + "_" + (track.audioUri != null ? track.audioUri.hashCode() : 0));
        target.setTag(key);

        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }

        // Real sunset/cinematic bundled cover artwork immediately (no blank boxes!)
        loadDrawable(target, pickCoverRes(track), sizePx);

        if (hasRemote) {
            EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    Bitmap remote = downloadBitmap(track.coverUrl);
                    if (remote != null) {
                        CACHE.put(key, remote);
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (key.equals(target.getTag())) {
                                    target.setImageBitmap(remote);
                                }
                            }
                        });
                    }
                }
            });
        }
    }

    public static void loadRemoteUrl(final ImageView target, final String url, final int fallbackRes, final int sizePx) {
        if (target == null) return;
        loadDrawable(target, fallbackRes, sizePx);
        if (url == null || url.trim().isEmpty()) return;
        final String key = "url_" + url;
        target.setTag(key);
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap remote = downloadBitmap(url);
                if (remote != null) {
                    CACHE.put(key, remote);
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (key.equals(target.getTag())) {
                                target.setImageBitmap(remote);
                            }
                        }
                    });
                }
            }
        });
    }

    public static void loadPlaylistCover(final ImageView target, final Playlist playlist, final int sizePx) {
        if (target == null || playlist == null) return;
        // Load official remote cover URL for playlists with remote tracks (e.g. For Revenge album)
        if (playlist != null && !playlist.isSystem() && playlist.name != null
                && playlist.name.toLowerCase().contains("perayaan patah hati")) {
            final String key = "pl_url_" + SeedCatalog.FOR_REVENGE_COVER;
            target.setTag(key);
            Bitmap cached = CACHE.get(key);
            if (cached != null) {
                target.setImageBitmap(cached);
                return;
            }
            loadDrawable(target, pickPlaylistCoverRes(playlist), sizePx);
            EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    final Bitmap remote = downloadBitmap(SeedCatalog.FOR_REVENGE_COVER);
                    if (remote != null) {
                        CACHE.put(key, remote);
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (key.equals(target.getTag())) {
                                    target.setImageBitmap(remote);
                                }
                            }
                        });
                    }
                }
            });
            return;
        }
        loadDrawable(target, pickPlaylistCoverRes(playlist), sizePx);
    }

    private static Bitmap decodeSampled(Context ctx, int resId, int sizePx) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
            int sample = 1;
            int target = Math.max(64, sizePx);
            while ((opts.outWidth / sample) > target * 2 && (opts.outHeight / sample) > target * 2) {
                sample *= 2;
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            Bitmap decoded = BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
            if (decoded != null) return decoded;
        } catch (Exception ignored) {
        }
        Bitmap fallback = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(fallback);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 128, 128, 0xFF4C2836, 0xFF1A1015, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 128, 128, p);
        return fallback;
    }

    private static Bitmap downloadBitmap(String urlStr) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(6000);
            conn.setDoInput(true);
            conn.connect();
            if (conn.getResponseCode() == 200) {
                in = conn.getInputStream();
                return BitmapFactory.decodeStream(in);
            }
        } catch (Exception ignored) {
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    public static int darken(int color, float factor) {
        int r = Math.max(0, Math.round(Color.red(color) * factor));
        int g = Math.max(0, Math.round(Color.green(color) * factor));
        int b = Math.max(0, Math.round(Color.blue(color) * factor));
        return Color.rgb(r, g, b);
    }

    public static int blendWarm(int color, int base, float ratio) {
        int r = Math.round(Color.red(color) * ratio + Color.red(base) * (1f - ratio));
        int g = Math.round(Color.green(color) * ratio + Color.green(base) * (1f - ratio));
        int b = Math.round(Color.blue(color) * ratio + Color.blue(base) * (1f - ratio));
        return Color.rgb(r, g, b);
    }
}
