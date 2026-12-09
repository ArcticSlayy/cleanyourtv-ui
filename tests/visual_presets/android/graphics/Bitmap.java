package android.graphics;
public class Bitmap {
    public enum Config { ARGB_8888 }
    private final int w, h;
    Bitmap(int w, int h) { this.w = w; this.h = h; }
    public int getWidth() { return w; }
    public int getHeight() { return h; }
    public int getAllocationByteCount() { return w * h * 4; }
}
