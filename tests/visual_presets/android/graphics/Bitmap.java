package android.graphics;
public class Bitmap {
    public enum Config { ARGB_8888 }
    private final int w, h;
    Bitmap(int w, int h) { this.w = w; this.h = h; }
    public Config getConfig() { return Config.ARGB_8888; }
    public void recycle() {}
    public int getWidth() { return w; }
    public int getHeight() { return h; }
    public int getAllocationByteCount() { return w * h * 4; }
}
