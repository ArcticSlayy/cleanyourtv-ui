package io.cleanyourtv.ui;
import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
public final class VisualPresetsTest {
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    static Map<String,Object> other(SharedPreferences prefs) {
        Map<String,Object> map = new HashMap<>(prefs.getAll());
        map.remove("theme"); map.remove("focusGlow");
        return map;
    }
    public static void main(String[] args) throws Exception {
        Context context = new Context(new File(args[0]));
        Prefs.init(context);
        SharedPreferences prefs = context.getSharedPreferences("settings", 0);
        check(Prefs.focusStyle().equals("solid") && !Prefs.glassFocus, "solid default");
        Prefs.setFocusStyle("glass");
        check(Prefs.focusStyle().equals("glass") && Prefs.glassFocus, "glass enabled");
        int focusWrites = prefs.writes;
        Prefs.setFocusStyle("invalid");
        check(Prefs.focusStyle().equals("glass") && Prefs.glassFocus && prefs.writes == focusWrites, "invalid style ignored");
        prefs.edit().putString("focusStyle", "invalid").apply();
        Prefs.reload();
        check(Prefs.focusStyle().equals("solid") && !Prefs.glassFocus, "invalid stored style falls back");
        Prefs.setFocusStyle("glass");  // the visual preset must leave the independent style alone
        for (String key : new String[]{"shelf", "hidden", "inputsOrder", "inputsHidden", "powerOn", "topOfScreen",
                "city", "language", "screensaver", "tmdbKey", "tile.fixture", "future.unknown"})
            prefs.edit().putString(key, "fixture:" + key).apply();
        Prefs.setButton("k200", "fixture.package");
        File remote = new File(args[0], "remote-keys.txt");
        byte[] bindings = Files.readAllBytes(remote.toPath());
        Map<String,Object> unrelated = other(prefs);
        for (boolean initialGlow : new boolean[]{true, false})
        for (String raw : new String[]{"light", "dark", "auto", "", "future-theme", null}) {
            Prefs.setTheme(raw); Prefs.setFocusGlow(initialGlow);
            VisualLookSession session = new VisualLookSession(context);
            Map<String,?> before = prefs.getAll();
            int writes = prefs.writes, version = Prefs.version;
            session.apply();
            String[] themes = {"dark", "light", "auto"};
            for (int i = 0; i < 4; i++) {
                session.select(i);
                check(session.glow() == (i == 3 ? initialGlow : i != 1), "preview glow");
                if (i < 3) check(session.theme().equals(themes[i]), "preview theme");
                session.cancel(); session.apply();
                check(before.equals(prefs.getAll()) && writes == prefs.writes && version == Prefs.version, "local or cancelled preview");
            }
            for (int i = 0; i < 3; i++) {
                session.select(i); session.apply();
                check(Prefs.theme().equals(themes[i]) && Prefs.focusGlow() == (i != 1), "apply");
                check(unrelated.equals(other(prefs)), "only visual fields");
                writes = prefs.writes; version = Prefs.version;
                session.apply();
                check(writes == prefs.writes && version == Prefs.version, "repeat apply no-op");
            }
            session.select(3); session.apply();
            check(before.equals(prefs.getAll()), "restore exact opening values, including missing or unknown theme");
            check(Arrays.equals(bindings, Files.readAllBytes(remote.toPath())), "unchanged remote bindings");
        }
        System.out.println("PASS visual presets");
    }
}
// Unrelated dependencies of actual Prefs; none implement preset behavior.
class Config {
    static final String LANGUAGE="", TEMPERATURE="", CITY="", LATITUDE="", LONGITUDE="", TMDB_KEY="", TMDB_REGION="", CURRENCY="USD";
    static final boolean SHOW_CRYPTO=false;
}
class Ui { static void applyLanguage(Context c) {} static void applyDrawing() {} static float clamp(float x) { return Math.max(0, Math.min(1, x)); } }
class R { static class bool { static final int dream_alone=1; } }
class AppLog { static void w(String s) { if (!s.equals("Home wallpaper unavailable; using default background")) throw new AssertionError(s); } }
class Recent { static void clear(Context c) { throw new AssertionError("Recent mutation"); } }
