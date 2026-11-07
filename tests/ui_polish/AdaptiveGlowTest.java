package io.cleanyourtv.ui;

import android.graphics.*;
import java.io.File;
import java.util.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Real HomeView -> FocusGlow -> Shadows; only Android drawing is recorded, not rasterized. */
public final class AdaptiveGlowTest {
    static HomeView view() throws Exception {
        HomeView v = (HomeView) allocate(HomeView.class);
        for (String field : new String[] {"cell", "tmp", "gridCell", "focusedCell"}) set(v, field, new RectF());
        for (String field : new String[] {"shadowDeep", "shadow", "sheen", "veil", "border", "rim", "sheetTitle", "bitmapPaint", "tileFill", "fill"})
            set(v, field, new Paint());
        set(v, "gridLabel", allocate(android.text.TextPaint.class));
        set(v, "imageMatrix", new Matrix());
        set(v, "shadows", new Shadows());
        set(v, "focusGlow", new FocusGlow());
        set(v, "k", 1f); set(v, "w", 1920); set(v, "h", 1080); set(v, "liftIndex", -1);
        set(v, "tileRects", new RectF[] {new RectF(0, 0, 210, 126)});
        set(v, "tileFocus", new Spring[] {new Spring(.3f, .9f, 1)});
        set(v, "clip", new Path());
        set(v, "crispLogos", new HashMap<String, Bitmap>());
        return v;
    }

    static Canvas shelf(HomeView view, HomeApps.Item item) throws Exception {
        set(view, "shelf", Collections.singletonList(item));
        Canvas c = new Canvas();
        call(HomeView.class, view, "drawShelfTile", new Class<?>[] {Canvas.class, int.class}, c, 0);
        return c;
    }

    static Canvas grid(HomeView view, HomeApps.Item item) throws Exception {
        set(view, "others", Collections.singletonList(item));
        set(view, "gridLabels", new String[] {item.label});
        set(view, "gridFocus", new Spring[] {new Spring(.3f, .9f, 1)});
        set(view, "scroll", new Spring(.3f, .9f, 0));
        Canvas c = new Canvas();
        call(HomeView.class, view, "drawSheet", new Class<?>[] {Canvas.class}, c);
        return c;
    }

    static int color(Canvas c) {
        check(!c.haloColors.isEmpty(), "focused item must draw a halo");
        int tint = c.haloColors.get(0);
        for (int value : c.haloColors) check(value == tint, "all halo slices must have the same color");
        check((tint >>> 24) == 166, "preserve the existing focused halo opacity");
        return tint | 0xFF000000;
    }

    static void shelfBrands() throws Exception {
        HomeView v = view();
        HomeApps.Item netflix = HomeApps.app("com.netflix.ninja", "Renamed app");
        HomeApps.Item hulu = HomeApps.app("com.hulu.livingroomplus", "Netflix");
        int red = color(shelf(v, netflix));
        check(red == 0xFFE50914, "Netflix shelf must use existing brand red, not fixed cyan: " + Integer.toHexString(red));
        check(color(shelf(v, hulu)) == 0xFF1CE783, "Hulu must use existing brand green, independent of label");
    }

    static void gridBrands() throws Exception {
        HomeView v = view();
        for (String pkg : new String[] {"com.netflix.ninja", "com.hulu.livingroomplus", "com.amazon.amazonvideo.livingroom"}) {
            HomeApps.Item a = HomeApps.app(pkg, "Unrelated label");
            HomeApps.Item b = HomeApps.app(pkg, "Different label");
            check(color(grid(v, b)) == color(shelf(v, a)), "All Apps must preserve package identity: " + pkg);
        }
    }

    static Bitmap art(int foreground, int background) {
        int[] pixels = new int[64 * 64]; Arrays.fill(pixels, background);
        for (int y = 16; y < 48; y++) for (int x = 16; x < 48; x++) pixels[y * 64 + x] = foreground;
        return Bitmap.createBitmap(pixels, 64, 64, Bitmap.Config.ARGB_8888);
    }

    static void artwork() throws Exception {
        HomeView v = view();
        for (int bg : new int[] {0x0000FFFF, 0xFF090909, 0xFFFAFAFA}) {
            HomeApps.Item smart = HomeApps.app("org.smarttube.stable", "Purple label is not an identity");
            smart.tile = art(0xFFED4224, bg);
            int red = color(shelf(v, smart));
            check(red == 0xFFED4224, "SmartTube must use red/orange foreground, ignoring background: " + Integer.toHexString(red));
            check(color(grid(v, smart)) == red, "SmartTube shelf/grid agree");
            HomeApps.Item stremio = HomeApps.app("com.stremio.one", "Netflix");
            stremio.tile = art(0xFF8B52E6, bg);
            check(color(shelf(v, stremio)) == 0xFF8B52E6, "Stremio must use purple artwork");
            check(color(grid(v, stremio)) == 0xFF8B52E6, "Stremio grid uses the same artwork");
        }
        HomeApps.Item unknown = HomeApps.app("example.unknown", "Netflix");
        unknown.tile = art(0xFFFFAC28, 0);
        check(color(shelf(v, unknown)) == 0xFFFFAC28, "unknown artwork, never guessed from a label");
        int reads = Bitmap.pixelReads, allocations = Bitmap.allocations, copies = Bitmap.copies;
        for (int i = 0; i < 100; i++) color(shelf(v, unknown));
        check(Bitmap.pixelReads == reads && Bitmap.allocations == allocations && Bitmap.copies == copies,
                "cached focus frames must not read/copy/allocate pixels or masks");
    }

    static Canvas appGlow(FocusGlow renderer, HomeApps.Item item, float focus) {
        Canvas c = new Canvas();
        renderer.draw(c, new RectF(0, 0, 210, 126), 22, focus, 1, item);
        return c;
    }

    static boolean neutral(int c) {
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        return r >= 96 && r <= 200 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) <= 12;
    }

    static void safeArtwork() throws Exception {
        FocusGlow renderer = new FocusGlow();
        Bitmap recycled = art(0xFF8B52E6, 0); recycled.recycle();
        Bitmap hardware = art(0xFF8B52E6, 0).copy(Bitmap.Config.HARDWARE, false);
        Bitmap failing = art(0xFF8B52E6, 0); failing.failReads = true;
        for (Bitmap bitmap : new Bitmap[] {null, art(0xFFAAAAAA, 0xFF111111), art(0x00FF0000, 0x7FFF0000),
                art(0xFFFFFFFF, 0xFF000000), recycled, hardware, failing}) {
            HomeApps.Item item = HomeApps.app("example.unknown", "Netflix"); item.logo = bitmap;
            int reads = Bitmap.pixelReads, copies = Bitmap.copies;
            check(neutral(color(appGlow(renderer, item, 1))), "absent/monochrome/unreadable artwork uses restrained neutral");
            if (bitmap == recycled || bitmap == hardware) check(Bitmap.pixelReads == reads, "never even attempt reading recycled/HARDWARE pixels");
            check(Bitmap.copies == copies, "no GPU readback or bitmap copy for accent selection");
            reads = Bitmap.pixelReads;
            check(neutral(color(appGlow(renderer, item, 1))) && Bitmap.pixelReads == reads, "cache neutral and failed reads too");
        }
        HomeApps.Item fallback = HomeApps.app("example.fallback", "");
        fallback.logo = hardware; fallback.tile = art(0xFF8B52E6, 0xFF111111);
        int reads = Bitmap.pixelReads;
        check(color(appGlow(renderer, fallback, 1)) == 0xFF8B52E6, "unreadable logo may use the already-loaded software tile");
        check(Bitmap.pixelReads - reads <= 256, "sampling must be bounded at 16x16 per source");
        for (int width : new int[] {1, 4096}) {
            int[] pixels = new int[width]; Arrays.fill(pixels, 0xFF8B52E6);
            HomeApps.Item narrow = HomeApps.app("example.narrow", "");
            narrow.logo = Bitmap.createBitmap(pixels, width, 1, Bitmap.Config.ARGB_8888);
            reads = Bitmap.pixelReads;
            check(color(appGlow(renderer, narrow, 1)) == 0xFF8B52E6, "tiny/extreme-aspect images remain sampleable");
            check(Bitmap.pixelReads - reads <= 256, "sample budget does not grow with image size/aspect");
        }
    }

    static void offCache() throws Exception {
        HomeApps.Item item = HomeApps.app("example.off", ""); item.logo = art(0xFF8B52E6, 0);
        FocusGlow renderer = new FocusGlow();
        Prefs.setFocusGlow(false);
        int reads = Bitmap.pixelReads, allocations = Bitmap.allocations, copies = Bitmap.copies;
        check(appGlow(renderer, item, 1).draws == 0, "OFF draws nothing");
        check(Bitmap.pixelReads == reads && Bitmap.allocations == allocations && Bitmap.copies == copies, "OFF skips sampling and masks");
        Prefs.setFocusGlow(true);
        check(appGlow(renderer, item, 0).draws == 0 && Bitmap.pixelReads == reads, "unfocused skips sampling");
        check(color(appGlow(renderer, item, 1)) == 0xFF8B52E6, "enabling computes artwork, not a cached off fallback");
        check(Bitmap.pixelReads > reads && Bitmap.pixelReads - reads <= 256, "first focus takes only a bounded sample");
        reads = Bitmap.pixelReads; allocations = Bitmap.allocations; copies = Bitmap.copies;
        for (int i = 0; i < 100; i++) check(color(appGlow(renderer, item, 1)) == 0xFF8B52E6, "stable cache");
        Prefs.setFocusGlow(false); check(appGlow(renderer, item, 1).draws == 0, "OFF bypasses warm caches too");
        Prefs.setFocusGlow(true); color(appGlow(renderer, item, 1));
        check(Bitmap.pixelReads == reads && Bitmap.allocations == allocations && Bitmap.copies == copies, "repeated frames/toggle reuse color and masks");
    }

    static void customPrecedence() throws Exception {
        FocusGlow renderer = new FocusGlow();
        String pkg = "com.netflix.ninja";
        Prefs.setTile(pkg, "custom.png", "#12CC88");
        HomeApps.Item item = HomeApps.app(pkg, ""); item.logo = art(0xFF8B52E6, 0);
        item.key = "custom:" + pkg;
        int reads = Bitmap.pixelReads;
        check(color(appGlow(renderer, item, 1)) == 0xFF12CC88, "meaningful custom tile color overrides brand and logo");
        check(Bitmap.pixelReads == reads, "explicit color avoids pixel sampling");
        HomeView v = view();
        Prefs.setTile(pkg, "missing-custom.png", "#12CC88");
        check(color(shelf(v, HomeApps.app(pkg, ""))) == 0xFF12CC88, "custom color reaches shelf even without a loaded logo");
        check(color(grid(v, HomeApps.app(pkg, ""))) == 0xFF12CC88, "custom color reaches grid even without a loaded logo");
        // Reloaded items must reflect edits; the old item's cache need not retain any artwork.
        Prefs.setTile(pkg, "custom.png", "#1C1C1E");
        item = HomeApps.app(pkg, ""); item.logo = art(0xFF8B52E6, 0);
        item.key = "custom:" + pkg;
        check(color(appGlow(renderer, item, 1)) == 0xFF8B52E6, "default dark custom background yields to custom logo, not original brand");
        Prefs.setTile(pkg, "custom.png", "bad-color");
        item = HomeApps.app(pkg, ""); item.logo = art(0xFF8B52E6, 0);
        item.key = "custom:" + pkg;
        check(color(appGlow(renderer, item, 1)) == 0xFF8B52E6, "malformed custom color safely falls through to logo");
        Prefs.setTile(pkg, null, null);
        item = HomeApps.app(pkg, ""); item.logo = art(0xFF8B52E6, 0);
        item.key = "netflix";
        check(color(appGlow(renderer, item, 1)) == 0xFFE50914, "without customization the canonical SHELF brand wins");
        item = HomeApps.app("example.logo", ""); item.logo = art(0xFF8B52E6, 0); item.tile = art(0xFFED4224, 0);
        check(color(appGlow(renderer, item, 1)) == 0xFF8B52E6, "unknown logo precedes tile artwork");
    }

    static void customFallback() throws Exception {
        HomeView v = view();
        String pkg = "com.netflix.ninja";
        // Model shelf()'s ordinary-logo fallback after missing/failed custom art.
        // These are loader-result fixtures, not Android decoding or network tests.
        for (String source : new String[] {"missing-custom.png", "undecodable-custom.png", "https://example.invalid/pending.png"}) {
            Prefs.setTile(pkg, source, "#1C1C1E");
            HomeApps.Item shelfItem = HomeApps.app(pkg, "Netflix");
            shelfItem.key = "netflix";
            shelfItem.logo = art(0xFFFFFFFF, 0);
            HomeApps.Item gridItem = HomeApps.app(pkg, "Netflix");
            int shelfColor = color(appGlow(new FocusGlow(), shelfItem, 1));
            int gridColor = color(grid(v, gridItem));
            System.out.printf("custom fallback %s: shelf=%08x grid=%08x%n", source, shelfColor, gridColor);
            check(shelfColor == 0xFFE50914, "configured source is not loaded-custom provenance; ordinary Netflix logo retains canonical red");
            check(gridColor == shelfColor, "missing/failed custom art must not split shelf/grid colors");
        }
        Prefs.setTile(pkg, null, null);
    }

    static Backdrop backdrop(int[] frost) throws Exception {
        Bitmap source = art(0xFF5AC8FA, 0); // deliberately different from the software palette
        Bitmap hardware = Backdrop.gpu(source);
        check(source.isRecycled() && hardware.getConfig() == Bitmap.Config.HARDWARE, "exercise real GPU conversion/recycling");
        java.lang.reflect.Constructor<Backdrop> ctor = Backdrop.class.getDeclaredConstructor(Bitmap.class, int[].class,
                int[].class, Bitmap.class, Bitmap.class, int[].class, int[].class, int[].class, int[].class);
        ctor.setAccessible(true);
        return ctor.newInstance(source, frost, null, hardware, hardware, null, null, null, null);
    }

    static Canvas card(HomeView view, Backdrop b) throws Exception {
        Recs recs = new Recs(); recs.testBackdrop = b; set(view, "recs", recs);
        Recs.Pick pick = new Recs.Pick(); pick.title = "Fixture card";
        set(view, "cards", Collections.singletonList(pick));
        set(view, "cardRects", new RectF[] {new RectF(0, 0, 1040, 442)});
        set(view, "cardFocus", new Spring[] {new Spring(.3f, .9f, 1)});
        set(view, "lightSheens", new LinearGradient[0]);
        set(view, "fitPaint", new android.text.TextPaint()); set(view, "lCardTitle", new Paint());
        Canvas c = new Canvas();
        call(HomeView.class, view, "drawLightCard", new Class<?>[] {Canvas.class, int.class}, c, 0);
        return c;
    }

    static void artCards() throws Exception {
        HomeView v = view();
        int[] frost = new int[Backdrop.FW * Backdrop.FH]; Arrays.fill(frost, 0xFFD56028);
        Backdrop b = backdrop(frost);
        int reads = Bitmap.pixelReads, copies = Bitmap.copies;
        check(color(card(v, b)) == 0xFFD56028, "recommendation glow follows existing software art palette, not fixed cyan");
        check(Bitmap.pixelReads == reads && Bitmap.copies == copies, "never sample/copy final HARDWARE or recycled backdrop bitmaps");
        Arrays.fill(frost, 0xFF8B52E6);
        int allocations = Bitmap.allocations;
        for (int i = 0; i < 100; i++) check(color(card(v, b)) == 0xFFD56028, "card color is cached, not resampled each frame");
        check(Bitmap.allocations == allocations, "repeated card frames reuse masks without bitmap allocations");
        check(neutral(color(card(v, null))), "missing backdrop is neutral");
        check(neutral(color(card(v, backdrop(null)))), "missing software palette is neutral even with hardware art");
        check(neutral(color(card(v, backdrop(new int[0])))), "empty palette is safe");
        Canvas c = new Canvas();
        new FocusGlow().draw(c, new RectF(0,0,210,126),22,1,1);
        check(neutral(color(c)), "non-art shortcut/default glow is neutral, not cyan");
    }

    static void artCardsOff() throws Exception {
        HomeView v = view();
        int[] frost = new int[Backdrop.FW * Backdrop.FH]; Arrays.fill(frost, 0xFFD56028);
        Backdrop b = backdrop(frost);
        Prefs.setFocusGlow(false);
        int reads = Bitmap.pixelReads, copies = Bitmap.copies, allocations = Bitmap.allocations;
        check(card(v, b).haloColors.isEmpty(), "OFF card adds no halo");
        check(Bitmap.pixelReads == reads && Bitmap.copies == copies && Bitmap.allocations == allocations, "OFF card adds no pixel/mask work");
        Arrays.fill(frost, 0xFF8B52E6);
        Prefs.setFocusGlow(true);
        check(color(card(v, b)) == 0xFF8B52E6, "OFF must not populate the palette cache");
    }

    static void customAlpha() throws Exception {
        Prefs.setTile("example.alpha", "", "#80CC3388");
        check(color(appGlow(new FocusGlow(), HomeApps.app("example.alpha", ""), 1)) == 0xFFCC3388,
                "custom hue must not alter the existing focus-driven halo opacity");
    }

    static void idleOn(File dir) throws Exception {
        HomeView v = frameHome(dir); Prefs.setFocusGlow(true);
        HomeApps.Item item = HomeApps.app("example.idle", ""); item.tile = art(0xFF8B52E6, 0);
        color(appGlow(new FocusGlow(), item, 1));
        for (boolean drawer : new boolean[] {false, true}) for (boolean sheet : new boolean[] {false, true}) {
            set(v, "drawerOpen", drawer); ((Spring) get(v, "drawer")).snap(drawer ? 1 : 0);
            set(v, "sheetOpen", sheet); ((Spring) get(v, "sheet")).snap(sheet ? 1 : 0);
            android.view.Choreographer frames = frame(v);
            check(frames.immediate == 0 && frames.delayed == 1 && frames.delay == 1000, "ON retains low-cost stationary idle scheduling");
        }
        ((Spring) get(v, "heroFocus")).target = 1;
        check(frame(v).immediate == 1, "ON retains focus spring wakeups");
    }

    public static void main(String[] args) throws Exception {
        init(new File(args[1])); Prefs.setFocusGlow(true);
        if (args[0].equals("shelf_brands")) shelfBrands();
        else if (args[0].equals("grid_brands")) gridBrands();
        else if (args[0].equals("artwork")) artwork();
        else if (args[0].equals("safe_artwork")) safeArtwork();
        else if (args[0].equals("off_cache")) offCache();
        else if (args[0].equals("custom_precedence")) customPrecedence();
        else if (args[0].equals("custom_fallback")) customFallback();
        else if (args[0].equals("art_cards")) artCards();
        else if (args[0].equals("art_cards_off")) artCardsOff();
        else if (args[0].equals("custom_alpha")) customAlpha();
        else if (args[0].equals("idle_on")) idleOn(new File(args[1]));
        else throw new AssertionError("Unknown adaptive behavior " + args[0]);
        System.out.println("PASS " + args[0]);
    }
}
