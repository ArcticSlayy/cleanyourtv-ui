package android.graphics;
import java.util.ArrayList;
import java.util.List;
public class Canvas {
    public Bitmap bitmap;
    public RectF dest;
    public int color, draws, colorDraws, rectDraws;
    public final List<RectF> rects = new ArrayList<>();
    public final List<Integer> rectAlphas = new ArrayList<>();
    public final List<Shader> rectShaders = new ArrayList<>();
    public void drawRect(float l, float t, float r, float b, Paint p) {
        rectDraws++;
        RectF rect = new RectF();
        rect.set(l, t, r, b);
        rects.add(rect);
        rectAlphas.add(p.alpha);
        rectShaders.add(p.shader);
    }
    public void drawColor(int c) { color = c; colorDraws++; }
    public void drawBitmap(Bitmap b, RectF src, RectF dst, Paint p) { bitmap = b; dest = dst; draws++; }
}
