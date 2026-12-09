package io.cleanyourtv.ui;

import java.lang.reflect.Method;
import java.io.File;
import android.content.Context;

/** Execute the production key function; no Android UI or network calls. */
public final class CustomTilesTest {
    static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) throws Exception {
        Method key = CustomTiles.class.getDeclaredMethod("diskKey", String.class, String.class);
        key.setAccessible(true);
        String pkg = "org.example.tile";
        String a = "https://tiles.example/Aa/logo.png", b = "https://tiles.example/BB/logo.png";
        check(!a.equals(b) && (pkg + a).hashCode() == (pkg + b).hashCode(), "Not a legacy hash collision");
        String first = (String) key.invoke(null, pkg, a);
        check(first.matches("sha256-[0-9a-f]{64}"), "Expected a bounded, versioned disk key");
        check(!first.equals(key.invoke(null, pkg, b)), "Colliding URLs must have distinct cache entries");
        check(!first.equals(key.invoke(null, "org.example.other", a)), "Package must be part of the identity");
        check(!first.equals(key.invoke(null, pkg, a + "?size=2")), "Query must be part of the identity");
        check(first.equals(key.invoke(null, pkg, a)), "Same package and URL must reuse the same entry");
        System.out.println("PASS custom tile identity");
    }
}

// Compile-only boundaries: none are invoked by the key test.
final class Prefs {
    static String tile(String pkg) { throw new AssertionError(); }
    static void setTile(String pkg, String source, String color) { throw new AssertionError(); }
}
final class TvConfig {
    static boolean allowedName(String name) { throw new AssertionError(); }
    static File dir(Context c) { throw new AssertionError(); }
}
final class TvUi { static float k(Context c) { throw new AssertionError(); } }
final class Strings { static String get(int id) { throw new AssertionError(); } }
final class AppLog { static void w(String message) { throw new AssertionError(); } }
final class R {
    static final class string {
        static final int a_pngs_url_empty_the_apps_icon = 1, background_color_e_g_e53935 = 2,
                logo_and_color_prefix = 3, save = 4, invalid_color_use_rrggbb = 5, original = 6, cancel = 7;
    }
}
