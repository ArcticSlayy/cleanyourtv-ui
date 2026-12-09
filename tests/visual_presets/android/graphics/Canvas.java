package android.graphics;
public class Canvas {
    public Bitmap bitmap;
    public RectF dest;
    public int color;
    public void drawColor(int c) { color = c; }
    public void drawBitmap(Bitmap b, RectF src, RectF dst, Paint p) { bitmap = b; dest = dst; }
}
