package android.graphics;
public class Paint {
    public static final int FILTER_BITMAP_FLAG = 2, DITHER_FLAG = 4;
    public int alpha = 255;
    public Shader shader;
    public Paint(int flags) {}
    public void setAlpha(int alpha) { this.alpha = alpha; }
    public void setShader(Shader shader) { this.shader = shader; }
}
