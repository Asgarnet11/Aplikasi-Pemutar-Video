package com.an.music.data;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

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

    private ArtworkLoader() {}

    public static void loadTrackCover(final ImageView target, final Track track, final int sizePx) {
        if (target == null || track == null) return;
        final String key = "t_" + track.id + "_" + track.accentColor + "_" + sizePx + "_" + (track.coverUrl != null ? track.coverUrl : "");
        target.setTag(key);

        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }

        // Tampilkan cover prosedural instan agar tidak pernah ada kotak hitam kosong
        Bitmap generated = generateArtwork(key + "_gen", track.accentColor, sizePx, track.hasVideo());
        target.setImageBitmap(generated);

        if (track.coverUrl != null && (track.coverUrl.startsWith("http://") || track.coverUrl.startsWith("https://"))) {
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

    public static void loadPlaylistCover(ImageView target, Playlist playlist, int sizePx) {
        if (target == null || playlist == null) return;
        String key = "p_" + playlist.id + "_" + playlist.accentColor + "_" + sizePx + "_" + String.valueOf(playlist.systemKey);
        Bitmap cached = CACHE.get(key);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }
        int baseColor = playlist.accentColor != 0 ? playlist.accentColor : 0xFF3D2B56;
        Bitmap bmp = drawProceduralArtwork(baseColor, sizePx, Playlist.SYS_VIDEO.equals(playlist.systemKey),
                Playlist.SYS_LIKED.equals(playlist.systemKey));
        CACHE.put(key, bmp);
        target.setImageBitmap(bmp);
    }

    private static Bitmap generateArtwork(String cacheKey, int accentColor, int sizePx, boolean isVideoStyle) {
        Bitmap cached = CACHE.get(cacheKey);
        if (cached != null) return cached;
        int sz = Math.max(64, Math.min(sizePx, 512));
        Bitmap bmp = drawProceduralArtwork(accentColor, sz, isVideoStyle, false);
        CACHE.put(cacheKey, bmp);
        return bmp;
    }

    private static Bitmap drawProceduralArtwork(int accentColor, int size, boolean videoGlyph, boolean heartGlyph) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        int darker = darken(accentColor, 0.36f);
        int brighter = brighten(accentColor, 1.25f);
        if (heartGlyph) {
            brighter = 0xFF450AF5;
            darker = 0xFF8FB8D9;
        }

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(0, 0, size, size, brighter, darker, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, bg);

        Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
        shape.setColor(0x2EFFFFFF);
        if (heartGlyph) {
            float cx = size * 0.5f;
            float cy = size * 0.52f;
            float r = size * 0.14f;
            shape.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx - r * 0.85f, cy - r * 0.55f, r, shape);
            canvas.drawCircle(cx + r * 0.85f, cy - r * 0.55f, r, shape);
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(cx - r * 1.78f, cy - r * 0.15f);
            path.lineTo(cx, cy + r * 1.85f);
            path.lineTo(cx + r * 1.78f, cy - r * 0.15f);
            path.close();
            canvas.drawPath(path, shape);
        } else if (videoGlyph) {
            // Subtle architectural concentric ring + rounded play bar
            canvas.drawCircle(size * 0.5f, size * 0.48f, size * 0.25f, shape);
            Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
            inner.setColor(0xE6FFFFFF);
            android.graphics.Path tri = new android.graphics.Path();
            float cx = size * 0.52f;
            float cy = size * 0.48f;
            float s = size * 0.11f;
            tri.moveTo(cx - s * 0.7f, cy - s);
            tri.lineTo(cx + s, cy);
            tri.lineTo(cx - s * 0.7f, cy + s);
            tri.close();
            canvas.drawPath(tri, inner);
        } else {
            // Modern vinyl / geometric motif
            canvas.drawCircle(size * 0.5f, size * 0.42f, size * 0.23f, shape);
            Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
            bar.setColor(0x3DFFFFFF);
            float bw = size * 0.24f;
            RectF rect = new RectF(size * 0.5f - bw * 0.5f, size * 0.71f, size * 0.5f + bw * 0.5f, size * 0.71f + bw * 0.9f);
            canvas.drawRoundRect(rect, size * 0.04f, size * 0.04f, bar);
        }

        return bmp;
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

    public static int brighten(int color, float factor) {
        int r = Math.min(255, Math.round(Color.red(color) * factor));
        int g = Math.min(255, Math.round(Color.green(color) * factor));
        int b = Math.min(255, Math.round(Color.blue(color) * factor));
        return Color.rgb(r, g, b);
    }
}
