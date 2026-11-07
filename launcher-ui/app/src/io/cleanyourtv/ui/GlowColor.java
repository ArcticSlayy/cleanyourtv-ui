package io.cleanyourtv.ui;

import android.graphics.Bitmap;

/** Small, deterministic accent sample. Call once per source, never once per animation frame. */
final class GlowColor {
    static final int NEUTRAL = 0xFFB8B8B8;
    private static final int GRID = 16, BINS = 64;

    private GlowColor() {}

    /** Zero means no usable accent. No copies/readback: GPU-only and recycled sources are skipped. */
    static int from(Bitmap image) {
        if (image == null || image.isRecycled() || image.getConfig() == Bitmap.Config.HARDWARE) return 0;
        int w = image.getWidth(), h = image.getHeight();
        if (w <= 0 || h <= 0) return 0;
        int[] bins = new int[BINS * 4];
        int nx = Math.min(GRID, w), ny = Math.min(GRID, h);
        try {
            for (int y = 0; y < ny; y++) {
                for (int x = 0; x < nx; x++) {
                    add(bins, image.getPixel((2 * x + 1) * w / (2 * nx), (2 * y + 1) * h / (2 * ny)));
                }
            }
        } catch (IllegalStateException | IllegalArgumentException e) {
            // The owner may have recycled the image since the guard. Do not retry on subsequent frames.
            return 0;
        }
        return accent(bins);
    }

    /** Existing software reductions, made before the photo is recycled/uploaded. No new pixel buffer. */
    static int fromPixels(int[] pixels) {
        if (pixels == null || pixels.length == 0) return 0;
        int[] bins = new int[BINS * 4];
        int n = Math.min(GRID * GRID, pixels.length);
        for (int i = 0; i < n; i++) add(bins, pixels[(int) ((2L * i + 1) * pixels.length / (2 * n))]);
        return accent(bins);
    }

    /** Reject transparent, near-black and low-chroma (including near-white) background pixels. */
    static boolean colorful(int color) {
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        return (color >>> 24) >= 128 && max >= 48 && max - min >= 40 && (max - min) * 4 >= max;
    }

    private static void add(int[] bins, int color) {
        if (!colorful(color)) return;
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        int weight = (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b))) * (color >>> 24) / 255;
        int i = ((r >> 6) * 16 + (g >> 6) * 4 + (b >> 6)) * 4;
        bins[i] += weight;
        bins[i + 1] += r * weight;
        bins[i + 2] += g * weight;
        bins[i + 3] += b * weight;
    }

    /** Keep the strongest color family instead of averaging complementary colors into gray. */
    private static int accent(int[] bins) {
        int best = 0;
        for (int i = 4; i < bins.length; i += 4) if (bins[i] > bins[best]) best = i;
        int weight = bins[best];
        return weight == 0 ? 0 : 0xFF000000 | (bins[best + 1] / weight << 16)
                | (bins[best + 2] / weight << 8) | bins[best + 3] / weight;
    }
}
