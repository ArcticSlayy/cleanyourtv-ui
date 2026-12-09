package io.cleanyourtv.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Optional static halo, driven by the existing focus spring; no extra animation or vsync. */
final class FocusGlow {
    private Shadows masks;
    private Paint tint;

    void draw(Canvas canvas, RectF shape, float radius, float focus, float scale) {
        if (focus <= 0.01f || !Prefs.focusGlow()) return;
        drawColor(canvas, shape, radius, focus, scale, GlowColor.NEUTRAL);
    }

    void draw(Canvas canvas, RectF shape, float radius, float focus, float scale, HomeApps.Item item) {
        if (focus <= 0.01f || !Prefs.focusGlow()) return;
        drawColor(canvas, shape, radius, focus, scale, item.glowColor());
    }

    void draw(Canvas canvas, RectF shape, float radius, float focus, float scale, Backdrop art) {
        if (focus <= 0.01f || !Prefs.focusGlow()) return;
        drawColor(canvas, shape, radius, focus, scale, art == null ? GlowColor.NEUTRAL : art.glowColor());
    }

    /** Local settings sample only: explicit state, never a preference override. */
    void drawPreview(Canvas canvas, RectF shape, float radius, float scale, boolean enabled) {
        if (enabled) drawColor(canvas, shape, radius, 1, scale, GlowColor.NEUTRAL);
    }

    private void drawColor(Canvas canvas, RectF shape, float radius, float focus, float scale, int color) {
        // Upstream caches nine-slice masks on every SDK, including LEGACY/low-RAM TVs.
        if (masks == null) {
            masks = new Shadows();
            tint = new Paint();
        }
        tint.setColor(Ui.alpha(color, 0.65f * Ui.clamp(focus)));
        masks.draw(canvas, shape, radius, 24 * scale, tint);
    }
}
