package io.cleanyourtv.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Home-owned, private PNG only. All decoding runs off the UI thread; bitmaps stay across Home visits. */
final class HomeWallpaper {
    /** Sharp enough stretched over a 1080p Home, at most 3.5 MB ARGB: about one Recs backdrop pick. */
    static final int MAX_W = 1280, MAX_H = 720;
    static final int NIGHT_DIM_BOOST = 15, MAX_DIM = 90;
    private static final float TOP_SCRIM_END = 0.30f, BOTTOM_SCRIM_START = 0.55f;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "home-wallpaper");
        t.setDaemon(true);
        return t;
    });
    private static volatile HomeWallpaper live;

    private final Handler handler;
    private final Runnable onReady;
    private final Runnable prepareNext = this::prefetchNext;
    private Context appContext;
    private Bitmap image, nextImage;
    private String identity = "", nextIdentity = "", wantedIdentity = "", wantedNextIdentity = "", list = "";
    private String inFlightCurrent = "", inFlightNext = "";
    private String[] names = new String[0];
    private boolean visible, rotate, fill, prefetchPending;
    private int index, count, dim, viewW, viewH, scrimH;
    private volatile int generation;
    private final RectF destination = new RectF();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint topScrim = new Paint(Paint.DITHER_FLAG);
    private final Paint bottomScrim = new Paint(Paint.DITHER_FLAG);
    private final Set<String> failed = new HashSet<>(); // bounded by the configured names (Prefs.WALLPAPER_MAX)

    HomeWallpaper(Handler handler, Runnable onReady) {
        this.handler = handler;
        this.onReady = onReady;
        live = this;
    }

    static void trimLoaded(boolean dropCurrent) {
        HomeWallpaper w = live;
        if (w != null) w.trim(dropCurrent);
    }

    void open(Context context, int w, int h) {
        handler.removeCallbacks(prepareNext);
        prefetchPending = false;
        visible = false;
        if (!Prefs.wallpaper()) { resetAll(); return; }
        if (w <= 0 || h <= 0) return;
        appContext = context.getApplicationContext();
        viewW = w;
        viewH = h;
        String pictures = Prefs.wallpaperPictures();
        if (!pictures.equals(list)) { failed.clear(); releaseNext(); list = pictures; }
        if (pictures.isEmpty()) { resetAll(); return; }
        names = pictures.split(",");
        visible = true;
        updateScrims();
        rotate = Prefs.wallpaperRotate();
        fill = !"fit".equals(Prefs.wallpaperFit());
        count = names.length;
        index = Prefs.wallpaperIndex() % count;
        dim = Prefs.wallpaperDim();
        if (!rotate || count <= 1) releaseNext();
        String name = names[index];
        try {
            File file = pictureFile(appContext, name);
            String id = identityOf(file, name, w, h);
            wantedIdentity = id;
            if (id.equals(identity) && image != null) {
                updateDestination();
                prefetchPending = rotate && count > 1;
                return;
            }
            if (id.equals(nextIdentity) && nextImage != null) {
                Bitmap prevImage = image; String prevIdentity = identity;
                image = nextImage; identity = nextIdentity;
                keepPreviousIfTwo(prevImage, prevIdentity, w, h);
                updateDestination();
                prefetchPending = rotate && count > 1 && nextImage == null;
                return;
            }
            if (id.equals(inFlightCurrent)) return;
            if (id.equals(inFlightNext)) {
                Bitmap prevImage = image; String prevIdentity = identity;
                releaseCurrent();
                keepPreviousIfTwo(prevImage, prevIdentity, w, h);
                inFlightCurrent = id;
                return;
            }
            releaseAll();
            generation++;
            inFlightCurrent = "";
            // One failure per current file identity, not once per frame or Home visit.
            if (failed.contains(id)) return;
            // Remove obsolete identities for this name: retain at most one failure per configured image.
            failed.removeIf(s -> s.startsWith(name + ":"));
            startDecode(file, id, false);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            resetAll();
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

    boolean draw(Canvas canvas, float drawer, boolean night) {
        if (!active()) return false;
        if (!fill) canvas.drawColor(0xFF000000); // letterbox for fit, no distortion
        canvas.drawBitmap(image, null, destination, paint);
        int effectiveDim = Math.min(MAX_DIM, dim + (night ? NIGHT_DIM_BOOST : 0));
        float drawerKeep = 1 - 0.42f * drawer;
        canvas.drawColor(Math.round(255 * (1 - (1 - effectiveDim / 100f) * drawerKeep)) << 24);
        int scrimAlpha = Math.round(255 * drawerKeep);
        topScrim.setAlpha(scrimAlpha);
        bottomScrim.setAlpha(scrimAlpha);
        canvas.drawRect(0, 0, viewW, viewH * TOP_SCRIM_END, topScrim);
        canvas.drawRect(0, viewH * BOTTOM_SCRIM_START, viewW, viewH, bottomScrim);
        if (prefetchPending) {
            prefetchPending = false;
            handler.post(prepareNext);
        }
        return true;
    }

    void close() {
        handler.removeCallbacks(prepareNext);
        prefetchPending = false;
        if (visible && rotate && count > 1) {
            Prefs.advanceWallpaperIndex((index + 1) % count);
            wantedIdentity = "";
        }
        visible = false;
    }

    void destroy() {
        close();
        if (live == this) live = null;
        resetAll();
    }

    void trim(boolean dropCurrent) {
        handler.removeCallbacks(prepareNext);
        prefetchPending = false;
        if (dropCurrent) {
            boolean wasActive = active();
            resetAll();
            if (wasActive) onReady.run();
            return;
        }
        // Hidden and rotating: close() already advanced the index, so the next open shows the prepared
        // picture. Drop the one that will not be shown again, not the one Home is about to need.
        if (!visible && rotate && count > 1 && nextImage != null) releaseCurrent();
        else releaseNext();
    }

    private void prefetchNext() {
        if (!visible || !rotate || count <= 1 || image == null || appContext == null) return;
        String nextName = names[(index + 1) % count];
        try {
            File file = pictureFile(appContext, nextName);
            String nextId = identityOf(file, nextName, viewW, viewH);
            if ((nextId.equals(identity) && image != null) || (nextId.equals(nextIdentity) && nextImage != null)) return;
            if (nextId.equals(inFlightNext) || nextId.equals(inFlightCurrent)) return;
            releaseNext();
            if (failed.contains(nextId)) return;
            failed.removeIf(s -> s.startsWith(nextName + ":"));
            wantedNextIdentity = nextId;
            startDecode(file, nextId, true);
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            releaseNext();
        }
    }

    private void startDecode(File file, String id, boolean forNext) {
        final int gen = generation, maxW = Math.min(viewW, MAX_W), maxH = Math.min(viewH, MAX_H);
        if (forNext) inFlightNext = id; else inFlightCurrent = id;
        WORKER.execute(() -> {
            Bitmap decoded = gen == generation ? decode(file, maxW, maxH) : null;
            handler.post(() -> onDecoded(gen, id, decoded));
        });
    }

    private void onDecoded(int gen, String id, Bitmap decoded) {
        if (gen != generation) { if (decoded != null) decoded.recycle(); return; }
        if (id.equals(inFlightCurrent)) inFlightCurrent = "";
        if (id.equals(inFlightNext)) inFlightNext = "";
        boolean wantCurrent = visible && id.equals(wantedIdentity);
        boolean wantNext = !wantCurrent && id.equals(wantedNextIdentity);
        if (!wantCurrent && !wantNext) { if (decoded != null) decoded.recycle(); return; }
        if (decoded == null) {
            failed.add(id);
            if (wantCurrent) AppLog.w("Home wallpaper unavailable; using default background");
            return;
        }
        if (wantCurrent) {
            if (id.equals(identity) && image != null) { decoded.recycle(); return; }
            image = decoded; identity = id;
            updateDestination();
            prefetchPending = rotate && count > 1;
            onReady.run();
        } else {
            if (id.equals(nextIdentity) && nextImage != null) { decoded.recycle(); return; }
            nextImage = decoded; nextIdentity = id;
        }
    }

    private void keepPreviousIfTwo(Bitmap prevImage, String prevIdentity, int w, int h) {
        releaseNext();
        if (rotate && count == 2 && prevImage != null
                && prevIdentity.equals(resolveIdentity(names[(index + 1) % count], w, h))) {
            nextImage = prevImage; nextIdentity = prevIdentity; wantedNextIdentity = prevIdentity;
        }
    }

    private static String identityOf(File file, String name, int w, int h) {
        return name + ":" + file.lastModified() + ":" + file.length() + ":" + w + ":" + h;
    }

    private String resolveIdentity(String name, int w, int h) {
        try { return identityOf(pictureFile(appContext, name), name, w, h); }
        catch (IOException e) { return ""; }
    }

    private void updateScrims() {
        if (scrimH == viewH) return;
        scrimH = viewH;
        topScrim.setShader(new LinearGradient(0, 0, 0, viewH * TOP_SCRIM_END,
                new int[] {0x8C000000, 0x4D000000, 0}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
        bottomScrim.setShader(new LinearGradient(0, viewH, 0, viewH * BOTTOM_SCRIM_START,
                new int[] {0x99000000, 0x59000000, 0}, new float[] {0, 0.55f, 1}, Shader.TileMode.CLAMP));
    }

    private void updateDestination() {
        float scale = fill
                ? Math.max(viewW / (float) image.getWidth(), viewH / (float) image.getHeight())
                : Math.min(viewW / (float) image.getWidth(), viewH / (float) image.getHeight());
        float bw = image.getWidth() * scale, bh = image.getHeight() * scale;
        destination.set((viewW - bw) / 2, (viewH - bh) / 2, (viewW + bw) / 2, (viewH + bh) / 2);
    }

    private void releaseCurrent() {
        // A queued RenderThread frame can still reference this software bitmap. Dropping our sole
        // reference lets Android release it safely; eager recycle() risks a recycled-bitmap draw.
        image = null;
        identity = "";
    }

    private void releaseNext() { nextImage = null; nextIdentity = ""; wantedNextIdentity = ""; inFlightNext = ""; }

    private void releaseAll() { releaseCurrent(); releaseNext(); }

    private void resetAll() { generation++; wantedIdentity = ""; inFlightCurrent = ""; releaseAll(); }
}
