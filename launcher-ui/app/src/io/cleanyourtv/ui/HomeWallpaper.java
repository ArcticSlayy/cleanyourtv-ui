package io.cleanyourtv.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Home-owned, private PNG only. All I/O is on explicit open/size changes, never draw/frame. */
final class HomeWallpaper {
    private Bitmap image;
    private String selected = "", identity = "", list = "";
    private boolean visible;
    private int width, height;
    private final RectF destination = new RectF();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Set<String> failed = new HashSet<>(); // bounded by the five configured names

    void open(Context context, int w, int h) {
        visible = true;
        if (!Prefs.wallpaper() || w <= 0 || h <= 0) { release(); return; }
        String pictures = Prefs.wallpaperPictures();
        if (!pictures.equals(list)) { failed.clear(); list = pictures; }
        if (pictures.isEmpty()) { release(); return; }
        String[] names = pictures.split(",");
        String name = names[Prefs.wallpaperIndex() % names.length];
        File file = new File(TvConfig.dir(context), name);
        try {
            File root = TvConfig.dir(context).getCanonicalFile();
            if (!file.getCanonicalFile().getParentFile().equals(root)) throw new IOException();
            String id = name + ":" + file.lastModified() + ":" + file.length() + ":" + w + ":" + h;
            if (!id.equals(identity) || image == null) {
                release(); selected = name; identity = id;
                // One failure per current file identity, not once per frame or Home visit.
                if (failed.contains(id)) return;
                // Remove obsolete identities for this name: retain at most one failure per configured image.
                failed.removeIf(s -> s.startsWith(name + ":"));
                image = decode(file, Math.min(w, 1920), Math.min(h, 1080));
                if (image == null) {
                    failed.add(id);
                    AppLog.w("Home wallpaper unavailable; using default background");
                    return;
                }
            }
            width = w; height = h;
            float scale = "fit".equals(Prefs.wallpaperFit())
                    ? Math.min(w / (float) image.getWidth(), h / (float) image.getHeight())
                    : Math.max(w / (float) image.getWidth(), h / (float) image.getHeight());
            float bw = image.getWidth() * scale, bh = image.getHeight() * scale;
            destination.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            release();
            AppLog.w("Home wallpaper unavailable; using default background");
        }
    }

    private static Bitmap decode(File file, int w, int h) {
        if (!file.isFile() || file.length() > 16L * 1024 * 1024) return null;
        try (FileInputStream stream = new FileInputStream(file)) {
            DataInputStream header = new DataInputStream(stream);
            if (header.readLong() != 0x89504e470d0a1a0aL || header.readInt() != 13 || header.readInt() != 0x49484452) return null;
            int iw = header.readInt(), ih = header.readInt();
            if (iw <= 0 || ih <= 0 || iw > 8192 || ih > 8192 || (long) iw * ih > 32L * 1024 * 1024) return null;
            int sample = 1;
            while ((iw + sample - 1) / sample > w || (ih + sample - 1) / sample > h) sample *= 2;
            long bytes = (long) ((iw + sample - 1) / sample) * ((ih + sample - 1) / sample) * 4;
            if (bytes > 1920L * 1080 * 4) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            stream.getChannel().position(0);
            return BitmapFactory.decodeStream(stream, null, options);
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    boolean active() { return visible && image != null && Prefs.wallpaper(); }

    boolean draw(Canvas canvas) {
        if (!active()) return false;
        canvas.drawColor(0xFF000000); // letterbox for fit, no distortion
        canvas.drawBitmap(image, null, destination, paint);
        canvas.drawColor(Math.round(255 * Prefs.wallpaperDim() / 100f) << 24);
        return true;
    }

    void close() {
        if (visible && Prefs.wallpaper() && Prefs.wallpaperRotate() && !list.isEmpty())
            Prefs.setWallpaperIndex((Prefs.wallpaperIndex() + 1) % list.split(",").length);
        visible = false;
        release();
    }

    private void release() {
        // A queued RenderThread frame can still reference this software bitmap. Dropping our sole
        // reference lets Android release it safely; eager recycle() risks a recycled-bitmap draw.
        image = null;
        identity = "";
    }
}
