package android.graphics;

/** Software pixel fixture; counts attempted reads, including forbidden ones. */
public final class Bitmap {
    public enum Config { ARGB_8888, HARDWARE }
    private final int w, h;
    private final int[] pixels;
    public Config config = Config.ARGB_8888;
    public boolean recycled, failReads;
    public int reads;
    public Bitmap(int w, int h, int[] pixels) { this.w = w; this.h = h; this.pixels = pixels; }
    public int getWidth() { return w; }
    public int getHeight() { return h; }
    public Config getConfig() { return config; }
    public boolean isRecycled() { return recycled; }
    public int getPixel(int x, int y) {
        reads++;
        if (recycled || config == Config.HARDWARE || failReads) throw new IllegalStateException();
        if (x < 0 || x >= w || y < 0 || y >= h) throw new AssertionError("out of bounds");
        return pixels[y * w + x];
    }
}
