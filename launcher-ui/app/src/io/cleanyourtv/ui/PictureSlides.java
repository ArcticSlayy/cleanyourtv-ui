package io.cleanyourtv.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.SystemClock;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Dream-only slideshow. UI owns displayed bitmaps; one worker decodes at most one replacement. */
final class PictureSlides {
    private static final long SHOW_MS = 60_000, FADE_MS = 1_500;
    private final Context context;
    private final Handler handler;
    private final Runnable redraw;
    private final Runnable next = this::load;
    private final Runnable finish = this::finishFade;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint scrim = new Paint(Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private ExecutorService worker;
    private String list;
    private String[] names;
    private boolean running, loading;
    private volatile int generation;  // worker stops scanning on session close
    private int nextIndex, incomingIndex, w, h;
    private long fadeAt;
    private Bitmap current, incoming;

    PictureSlides(Context context, Handler handler, Runnable redraw) {
        this.context = context.getApplicationContext();
        this.handler = handler;
        this.redraw = redraw;
    }

    void start() {
        running = true;
        list = Prefs.wallpaperPictures();
        names = list.isEmpty() ? new String[0] : list.split(",");
        nextIndex = names.length == 0 ? 0 : Prefs.dreamPictureIndex(list) % names.length;
        worker = Executors.newSingleThreadExecutor();
        load();
    }

    void stop() {
        running = false;
        generation++;
        handler.removeCallbacks(next);
        handler.removeCallbacks(finish);
        // Do not recycle: a queued RenderThread frame may still reference either bitmap.
        current = incoming = null;
        names = null;
        worker.shutdown();  // allow the single pending result to reach its generation check
    }

    void setSize(int w, int h) {
        this.w = w;
        this.h = h;
        if (h > 0) scrim.setShader(new LinearGradient(0, 0, 0, h * 0.55f,
                new int[] {0xA6000000, 0x80000000, 0}, new float[] {0, 0.65f, 1}, Shader.TileMode.CLAMP));
    }

    private void load() {
        if (!running || loading || incoming != null || names.length == 0) return;
        if (current != null && names.length == 1) return;
        if (Prefs.reduceMotion()) {
            current = null;  // one picture only, even during decoding; aurora until ready
            redraw.run();
        }
        final String[] candidates = names;
        final int gen = generation, start = nextIndex, count = names.length - (current == null ? 0 : 1);
        loading = true;
        worker.execute(() -> {
            Bitmap found = null;
            int index = start;
            for (int i = 0; i < count && found == null && gen == generation; i++) {
                index = (start + i) % candidates.length;
                try {
                    found = HomeWallpaper.decode(HomeWallpaper.pictureFile(context, candidates[index]),
                            HomeWallpaper.MAX_W, HomeWallpaper.MAX_H);
                } catch (IOException | RuntimeException | OutOfMemoryError e) { /* try the next picture */ }
            }
            final Bitmap ready = found;
            final int at = index;
            handler.post(() -> accept(gen, ready, at));
        });
    }

    private void accept(int gen, Bitmap ready, int index) {
        loading = false;
        if (!running || gen != generation) {
            if (ready != null) ready.recycle();  // never submitted to drawing
            if (running) load();
            return;
        }
        if (ready == null) {
            handler.postDelayed(next, SHOW_MS);  // retain a readable current picture, else aurora
        } else if (current != null && !Prefs.reduceMotion()) {
            incoming = ready;
            incomingIndex = index;
            fadeAt = SystemClock.uptimeMillis();
            handler.postDelayed(finish, FADE_MS);
        } else {
            current = ready;
            shown(index);
        }
        redraw.run();
    }

    private void finishFade() {
        if (!running || incoming == null) return;
        current = incoming;
        incoming = null;
        shown(incomingIndex);
        redraw.run();
    }

    private void shown(int index) {
        Prefs.rememberDreamPicture(list, index);
        nextIndex = (index + 1) % names.length;
        if (names.length > 1) handler.postDelayed(next, SHOW_MS);
    }

    boolean draw(Canvas c, long up) {
        if (current == null) return false;
        c.drawColor(0xFF000000);
        drawPicture(c, current, 255);
        if (incoming != null) {
            float alpha = Prefs.reduceMotion() ? 1 : Ui.clamp((up - fadeAt) / (float) FADE_MS);
            drawPicture(c, incoming, Math.round(255 * alpha * alpha * (3 - 2 * alpha)));
        }
        c.drawRect(0, 0, w, h * 0.55f, scrim);
        return true;
    }

    private void drawPicture(Canvas c, Bitmap image, int alpha) {
        float scale = Math.max(w / (float) image.getWidth(), h / (float) image.getHeight());
        float bw = image.getWidth() * scale, bh = image.getHeight() * scale;
        rect.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
        paint.setAlpha(alpha);
        c.drawBitmap(image, null, rect, paint);
    }
}
