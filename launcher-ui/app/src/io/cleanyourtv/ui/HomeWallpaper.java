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
    /** Sharp enough stretched over a 1080p Home, at most 3.5 MB ARGB: about one Recs backdrop pick. */
    static final int MAX_W = 1280, MAX_H = 720;
    private Bitmap image;
    private String identity = "", list = "";
    private boolean visible, rotate;
    private int index, count, dim;
    private final RectF destination = new RectF();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Set<String> failed = new HashSet<>(); // bounded by the configured names (Prefs.WALLPAPER_MAX)

    void open(Context context, int w, int h) {
        visible = false;
        if (!Prefs.wallpaper() || w <= 0 || h <= 0) { release(); return; }
        String pictures = Prefs.wallpaperPictures();
        if (!pictures.equals(list)) { failed.clear(); list = pictures; }
        if (pictures.isEmpty()) { release(); return; }
        String[] names = pictures.split(",");
        visible = true;
        rotate = Prefs.wallpaperRotate();
        count = names.length;
        index = Prefs.wallpaperIndex() % count;
        dim = Prefs.wallpaperDim();
        String name = names[index];
        try {
            File file = pictureFile(context, name);
            String id = name + ":" + file.lastModified() + ":" + file.length() + ":" + w + ":" + h;
            if (!id.equals(identity) || image == null) {
                release(); identity = id;
                // One failure per current file identity, not once per frame or Home visit.
                if (failed.contains(id)) return;
                // Remove obsolete identities for this name: retain at most one failure per configured image.
                failed.removeIf(s -> s.startsWith(name + ":"));
                image = decode(file, Math.min(w, MAX_W), Math.min(h, MAX_H));
                if (image == null) {
                    failed.add(id);
                    AppLog.w("Home wallpaper unavailable; using default background");
                    return;
                }
            }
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

    /** Only private, validated PNG leaf names; both Home and the dream use this boundary. */
    static File pictureFile(Context context, String name) throws IOException {
        if (!Prefs.wallpaperName(name)) throw new IOException();
        File root = TvConfig.dir(context).getCanonicalFile();
        File file = new File(root, name).getCanonicalFile();
        if (!root.equals(file.getParentFile())) throw new IOException();
        return file;
    }

    static Bitmap decode(File file, int w, int h) {
        if (!file.isFile() || file.length() > 16L * 1024 * 1024) return null;
        try (FileInputStream stream = new FileInputStream(file)) {
            DataInputStream header = new DataInputStream(stream);
            if (header.readLong() != 0x89504e470d0a1a0aL || header.readInt() != 13 || header.readInt() != 0x49484452) return null;
            int iw = header.readInt(), ih = header.readInt();
            if (iw <= 0 || ih <= 0 || iw > 8192 || ih > 8192 || (long) iw * ih > 32L * 1024 * 1024) return null;
            int sample = 1;
            while ((iw + sample - 1) / sample > w || (ih + sample - 1) / sample > h) sample *= 2;
            long bytes = (long) ((iw + sample - 1) / sample) * ((ih + sample - 1) / sample) * 4;
            if (bytes > (long) MAX_W * MAX_H * 4) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            stream.getChannel().position(0);
            Bitmap bitmap = BitmapFactory.decodeStream(stream, null, options);
            if (bitmap != null && (bitmap.getWidth() > w || bitmap.getHeight() > h
                    || bitmap.getAllocationByteCount() > MAX_W * MAX_H * 4 || bitmap.getConfig() != Bitmap.Config.ARGB_8888)) {
                bitmap.recycle();  // rejected before it ever reached a Canvas
                return null;
            }
            return bitmap;
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
    }

    boolean active() { return visible && image != null; }

    boolean draw(Canvas canvas, float drawer) {
        if (!active()) return false;
        canvas.drawColor(0xFF000000); // letterbox for fit, no distortion
        canvas.drawBitmap(image, null, destination, paint);
        canvas.drawColor(Math.round(255 * (1 - (1 - dim / 100f) * (1 - 0.42f * drawer))) << 24);
        return true;
    }

    void close() {
        if (visible && rotate && count > 1) Prefs.advanceWallpaperIndex((index + 1) % count);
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
