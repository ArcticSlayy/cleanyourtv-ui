package android.graphics;
public class Canvas {
    public Bitmap bitmap;
    public RectF dest;
    public int color, draws, colorDraws;
    public void drawRect(float l, float t, float r, float b, Paint p) {}
    public void drawColor(int c) { color = c; colorDraws++; }
    public void drawBitmap(Bitmap b, RectF src, RectF dst, Paint p) { bitmap = b; dest = dst; draws++; }
}
