package android.graphics;
public class LinearGradient extends Shader {
    public static int created;
    public final float y0, y1;
    public final int[] colors;
    public final float[] stops;
    public LinearGradient(float x, float y, float x2, float y2, int[] colors, float[] stops, TileMode mode) {
        created++;
        this.y0 = y; this.y1 = y2; this.colors = colors; this.stops = stops;
    }
}
