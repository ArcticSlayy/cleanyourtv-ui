package io.cleanyourtv.ui;

import android.graphics.*;
import java.util.Arrays;

/** Actual sampler and focus gate; the Android/shadow and artwork-owner boundaries are records, not rasterization. */
public final class AdaptiveGlowTest {
    private static final int RED = 0xFFE50914, PURPLE = 0xFF8B52E6;
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    static void sampling() {
        for (int bg : new int[] {0x0000FFFF, 0x7FFF0000, 0xFF090909, 0xFFFAFAFA}) {
            int[] pixels = new int[64 * 64]; Arrays.fill(pixels, bg);
            for (int y = 16; y < 48; y++) for (int x = 16; x < 48; x++) pixels[y * 64 + x] = PURPLE;
            Bitmap art = new Bitmap(64, 64, pixels);
            check(GlowColor.from(art) == PURPLE && art.reads <= 256, "bounded foreground sample");
            check(GlowColor.from(new Bitmap(1, 1, new int[] {bg})) == 0, "background rejected");
        }
        for (int width : new int[] {1, 4096}) {
            int[] pixels = new int[width]; Arrays.fill(pixels, RED);
            Bitmap art = new Bitmap(width, 1, pixels);
            check(GlowColor.from(art) == RED && art.reads <= 256, "tiny and extreme aspect ratios");
            art.config = Bitmap.Config.HARDWARE; int reads = art.reads;
            check(GlowColor.from(art) == 0 && art.reads == reads, "no GPU readback");
            art.config = Bitmap.Config.ARGB_8888; art.recycled = true;
            check(GlowColor.from(art) == 0 && art.reads == reads, "skip recycled source");
            art.recycled = false; art.failReads = true;
            check(GlowColor.from(art) == 0, "failed read is safe");
        }
        check(GlowColor.from(null) == 0 && GlowColor.fromPixels(null) == 0, "missing art");
        check(GlowColor.fromPixels(new int[0]) == 0, "empty palette");
        int[] frost = {RED, RED, RED, PURPLE, 0xFFFFFFFF};
        check(GlowColor.fromPixels(frost) == RED, "dominant palette, not mixed gray");
    }

    static void gateAndPreview() {
        FocusGlow glow = new FocusGlow(); Canvas canvas = new Canvas(); RectF shape = new RectF();
        HomeApps.Item item = new HomeApps.Item(); Backdrop art = new Backdrop();
        glow.draw(canvas, shape, 22, 1, 1, item);
        glow.draw(canvas, shape, 22, 1, 1, art);
        check(canvas.draws == 0 && Shadows.instances == 0 && item.requests == 0 && art.requests == 0, "off is lazy");
        Prefs.enabled = true;
        glow.draw(canvas, shape, 22, 0.01f, 1, item);
        check(canvas.draws == 0 && Shadows.instances == 0 && item.requests == 0, "unfocused is lazy");
        glow.draw(canvas, shape, 22, 1, 1, item);
        check(canvas.color == 0xA6E50914 && canvas.draws == 1, "full focus brand tint and opacity");
        glow.draw(canvas, shape, 22, 0.5f, 1, art);
        check(canvas.color == 0x538B52E6 && canvas.draws == 2, "artwork tint follows focus");
        glow.draw(canvas, shape, 22, 1, 1, (Backdrop) null);
        check(canvas.color == 0xA6B8B8B8 && Shadows.instances == 1, "neutral fallback, mask owner reused");
        Prefs.enabled = false;
        glow.draw(canvas, shape, 22, 1, 1, item);
        glow.drawPreview(canvas, shape, 22, 1, false);
        check(canvas.draws == 3 && item.requests == 1, "off bypasses warm renderer");
        glow.drawPreview(canvas, shape, 22, 1, true);
        check(canvas.draws == 4 && canvas.color == 0xA6B8B8B8 && !Prefs.enabled, "preview does not change preference");
    }

    public static void main(String[] args) {
        sampling(); gateAndPreview();
        System.out.println("PASS adaptive focus glow");
    }
}

final class Prefs { static boolean enabled; static boolean focusGlow() { return enabled; } }
final class Ui {
    static float clamp(float f) { return Math.max(0, Math.min(1, f)); }
    static int alpha(int color, float a) { return Math.round((color >>> 24) * clamp(a)) << 24 | color & 0xFFFFFF; }
}
final class HomeApps {
    static final class Item { int requests; int glowColor() { requests++; return 0xFFE50914; } }
}
final class Backdrop { int requests; int glowColor() { requests++; return 0xFF8B52E6; } }
final class Shadows {
    static int instances;
    Shadows() { instances++; }
    void draw(Canvas canvas, RectF shape, float r, float blur, Paint paint) {
        AdaptiveGlowTest.check(blur == 24, "existing halo blur");
        canvas.draws++; canvas.color = paint.color;
    }
}
