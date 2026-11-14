package io.cleanyourtv.ui;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONTokener;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * config.json pushed from the computer (launcher-ui/config.sh, through ConfigProvider) into the app's private folder. Each new file is
 * applied once, as if the person had made those choices on the TV; what they change on the TV afterwards still wins
 * until the next push. remote.json (the remote's buttons, launcher-ui/config.sh --remote) sits in the same folder, or
 * comes inside config.json as "remote". This is what lets one release APK serve every TV: the keys are listed in
 * launcher-ui/README.md, and CleanYourTV themes' dock_apps and app_keys are read too.
 */
final class TvConfig {
    private TvConfig() {}

    static File dir(Context c) {
        return new File(c.getFilesDir(), "pushed");
    }

    static boolean allowedName(String name) {
        return name.equals("config.json") || name.equals("remote.json") || name.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]{0,63}\\.(png|PNG)");
    }

    /** A button id ("s395" scancode, "k4062" keycode) and an action RemoteKeys knows: anything else is dropped. */
    static boolean validButton(String id) {
        return id.matches("[sk][0-9]{1,6}");
    }

    static boolean validAction(String action) {
        return action.isEmpty() || action.equals("home") || action.equals("settings") || action.equals("live")
                || action.equals("tmdb:explore") || action.equals("tmdb:watchlist")
                || action.matches("input:[A-Za-z0-9_.$/]{1,200}") || validPackage(action);
    }

    static boolean validPackage(String pkg) {
        // A repeated regex group can exhaust the Java stack on bounded but dot-heavy input.
        boolean first = true, dot = false;
        for (int i = 0; i < pkg.length(); i++) {
            char ch = pkg.charAt(i);
            boolean letter = (ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z');
            if (ch == '.') {
                if (first) return false;
                dot = true; first = true;
            } else if (letter || (!first && ((ch >= '0' && ch <= '9') || ch == '_'))) first = false;
            else return false;
        }
        return dot && !first;
    }

    private static final int MAX_BYTES = 1 << 20, MAX_DEPTH = 64;

    /** Never parse a truncated prefix or replace malformed UTF-8 silently. */
    static String read(File f) {
        try {
            if (!f.isFile() || f.length() > MAX_BYTES) return null;
            try (InputStream in = new FileInputStream(f)) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) != -1) {
                    if (bytes.size() + n > MAX_BYTES) return null;
                    bytes.write(buf, 0, n);
                }
                return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
            }
        } catch (IOException | SecurityException e) { return null; }
    }

    /** Use Android's lexer before its recursive parser: comments and unquoted literals cannot hide nesting. */
    private static JSONObject parse(String text) throws JSONException {
        if (text.indexOf(0) >= 0) throw invalid(); // nextClean uses NUL as its end-of-input sentinel.
        JSONTokener lexical = new JSONTokener(text);
        int depth = 0;
        while (lexical.more()) {
            char ch = lexical.nextClean();
            if (ch == 0) break;
            if (ch == '"' || ch == 39) lexical.nextString(ch);
            else if (ch == '{' || ch == '[') { if (++depth > MAX_DEPTH) throw invalid(); }
            else if (ch == '}' || ch == ']') { if (--depth < 0) throw invalid(); }
            else if (":,;=".indexOf(ch) < 0) lexical.nextTo("{}[]/\\:,=;# \t\f");
        }
        JSONTokener tokens = new JSONTokener(text);
        Object value = tokens.nextValue();
        if (!(value instanceof JSONObject) || tokens.nextClean() != 0) throw invalid();
        return (JSONObject) value;
    }

    /** True only after staged files and the settings/stamp batch succeed; duplicate files are no-ops. */
    static synchronized boolean apply(Context c) {
        String text = read(new File(dir(c), "config.json"));
        if (text == null) return false;
        SharedPreferences sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        // Keep this format: legacy applied stamps must not replay unchanged files over later TV edits.
        String stamp = String.valueOf(text.hashCode()) + ":" + text.length();
        if (stamp.equals(sp.getString("configStamp", ""))) return false;
        List<FileChange> files = new ArrayList<>();
        boolean committed = false;
        try {
            Candidate p = validate(parse(text));
            if (p.remote != null) files.add(new FileChange(new File(dir(c), "remote.json"), p.remote));
            if (!p.buttons.isEmpty()) {
                Map<String, String> buttons = new TreeMap<>(Prefs.buttons());
                buttons.putAll(p.buttons);
                StringBuilder lines = new StringBuilder();
                for (Map.Entry<String, String> e : buttons.entrySet()) lines.append(e.getKey()).append('=').append(e.getValue()).append('\n');
                files.add(new FileChange(new File(c.getFilesDir(), "remote-keys.txt"), lines.toString()));
            }
            for (FileChange file : files) file.promote();
            p.settings.put("configStamp", stamp);
            if (!Prefs.commitConfig(p.settings)) throw new IOException("Settings batch failed");
            committed = true;
            Prefs.configEffects(p.settings);
            AppLog.w("config.json applied");
            return true;
        } catch (Exception e) {
            if (!committed) for (int i = files.size() - 1; i >= 0; i--) files.get(i).rollback();
            // Parser exceptions may contain input operands, including API tokens. Never log them.
            AppLog.w("config.json not applied");
            return false;
        } finally {
            for (FileChange file : files) file.clean();
        }
    }

    private static final class Candidate {
        final Map<String, Object> settings = new LinkedHashMap<>();
        final Map<String, String> buttons = new LinkedHashMap<>();
        String remote;
    }

    /** Prevalidation/serialization: no setters, system writes, settings edits, or file writes here. */
    private static Candidate validate(JSONObject o) throws JSONException {
        boundedValues(o);
        Candidate p = new Candidate();
        bool(p, "focusGlow", bool(o, "focus_glow"));
        bool(p, "showSports", bool(o, "show_sports"));
        // Wallpaper extensions are tolerant; malformed/unknown mode is safely Off, absent leaves TV edits alone.
        if (o.has("wallpaper")) p.settings.put("wallpaper", Boolean.TRUE.equals(o.get("wallpaper")));
        if (o.has("wallpaper_rotate")) p.settings.put("wallpaperRotate", Boolean.TRUE.equals(o.get("wallpaper_rotate")));
        if (o.has("wallpaper_pictures")) {
            Object raw = o.get("wallpaper_pictures");
            List<String> names = new ArrayList<>();
            if (raw instanceof JSONArray && ((JSONArray) raw).length() <= 5) {
                JSONArray a = (JSONArray) raw;
                for (int i = 0; i < a.length(); i++) {
                    Object name = a.get(i);
                    if (!(name instanceof String) || !Prefs.wallpaperName((String) name)) { names.clear(); break; }
                    if (!names.contains((String) name)) names.add((String) name);
                }
            }
            p.settings.put("wallpaperPictures", String.join(",", names));
            p.settings.put("wallpaperIndex", 0);
        }
        if (o.has("wallpaper_dim")) {
            Object raw = o.get("wallpaper_dim");
            int dim = raw instanceof Number && (((Number) raw).doubleValue() == 40 || ((Number) raw).doubleValue() == 80) ? ((Number) raw).intValue() : 60;
            p.settings.put("wallpaperDim", dim);
        }
        if (o.has("wallpaper_fit")) p.settings.put("wallpaperFit", "fit".equals(o.get("wallpaper_fit")) ? "fit" : "fill");
        if (o.has("sports_items")) {
            Object raw = o.get("sports_items");
            SportsConfig.parse(raw);
            p.settings.put("sportsItems", ((JSONArray) raw).toString());
        }
        JSONArray shelf = array(o, "shelf"), dock = array(o, "dock_apps");
        List<String> shelfPackages = shelf == null ? null : packages(shelf);
        List<String> dockPackages = dock == null ? null : packages(dock);
        if (shelfPackages != null || dockPackages != null)
            p.settings.put("shelf", String.join(",", shelfPackages != null ? shelfPackages : dockPackages));
        JSONArray hidden = array(o, "hidden_apps");
        if (hidden != null) p.settings.put("hidden", String.join(",", packages(hidden)));
        JSONObject city = object(o, "city");
        if (city != null) {
            String name = string(city, "name");
            Double lat = city.has("latitude") ? coordinate(city.get("latitude")) : null;
            Double lon = city.has("longitude") ? coordinate(city.get("longitude")) : null;
            if (lat != null && lon != null) {
                if (Math.abs(lat) <= 90 && Math.abs(lon) <= 180) {
                    p.settings.put("city", name == null ? "" : name);
                    p.settings.put("latitude", String.valueOf(lat)); p.settings.put("longitude", String.valueOf(lon));
                } else skipped();
            } else skipped();
        }
        choice(p, "theme", string(o, "theme"), "auto", "light", "dark");
        choice(p, "temperature", string(o, "temperature"), "auto", "C", "F");
        bool(p, "weather", bool(o, "weather"));
        choice(p, "language", string(o, "language"), "auto", "pt", "en", "es", "de", "ru", "fr", "tr", "he");
        choice(p, "clock", string(o, "clock"), "auto", "24h", "12h");
        String screensaver = string(o, "screensaver");
        if ("google".equals(screensaver) && !Prefs.googleScreensaver()) skipped();
        else choice(p, "screensaver", screensaver, "photos", "aurora", "google");
        bool(p, "quotes", bool(o, "show_crypto"));
        String currency = string(o, "currency");
        if (currency != null) {
            currency = currency.trim();
            if (currency.matches("[A-Za-z]{3}")) p.settings.put("currency", currency.toUpperCase(Locale.ROOT)); else skipped();
        }
        String key = string(o, "tmdb_key");
        if (key != null) {
            key = key.trim();
            if (key.isEmpty() || validTmdbKey(key)) p.settings.put("tmdbKey", key); else skipped();
        }
        String region = string(o, "tmdb_region");
        if (region != null) {
            region = region.trim();
            if (region.isEmpty() || region.equalsIgnoreCase("auto")) p.settings.put("tmdbRegion", "");
            else if (region.matches("[A-Za-z]{2}")) p.settings.put("tmdbRegion", region.toUpperCase(Locale.ROOT)); else skipped();
        }
        JSONObject remote = object(o, "remote");
        if (remote != null && remoteValid(remote)) p.remote = remote.toString(2);
        JSONObject buttons = object(o, "buttons");
        if (buttons != null) for (java.util.Iterator<String> it = buttons.keys(); it.hasNext();) {
            String id = it.next(), action = string(buttons, id);
            if (validButton(id) && validAction(action)) p.buttons.put(id, action); else skipped();
        }
        JSONArray appKeys = array(o, "app_keys");
        if (appKeys != null) for (int i = 0; i < appKeys.length(); i++) {
            String[] b = appKey(asString(appKeys.get(i)));
            if (b != null && validAction(b[1])) p.buttons.put(b[0], b[1]); else skipped();
        }
        JSONObject providers = object(o, "providers");
        if (providers != null) for (java.util.Iterator<String> it = providers.keys(); it.hasNext();) {
            String id = it.next(), app = string(providers, id);
            if (id.matches("[0-9]{1,7}") && (app.isEmpty() || app.equals("off") || validPackage(app))) p.settings.put("provider." + id, app); else skipped();
        }
        JSONObject tiles = object(o, "app_tiles");
        if (tiles != null) for (java.util.Iterator<String> it = tiles.keys(); it.hasNext();) {
            String pkg = it.next(); JSONObject tile = object(tiles, pkg);
            String logo = string(tile, "logo"), color = string(tile, "color");
            logo = logo == null ? "" : logo.trim(); color = color == null ? "" : color.trim();
            boolean logoOk = logo.isEmpty() || logo.startsWith("https://") || allowedName(logo);
            if (validPackage(pkg) && logoOk && (color.isEmpty() || color.matches("#[0-9A-Fa-f]{6}")))
                p.settings.put("tile." + pkg, logo.isEmpty() && color.isEmpty() ? "" : logo + "|" + color);
            else skipped();
        }
        bool(p, "showAllProviders", bool(o, "show_all_providers"));
        return p;
    }

    /** Per-container and string limits include unknown extension values, without interpreting their meaning. */
    private static void boundedValues(Object value) throws JSONException {
        if (value instanceof String) { if (((String) value).length() > 8192) throw invalid(); }
        else if (value instanceof JSONArray) {
            JSONArray a = (JSONArray) value;
            if (a.length() > 1024) throw invalid();
            for (int i = 0; i < a.length(); i++) boundedValues(a.get(i));
        } else if (value instanceof JSONObject) {
            JSONObject o = (JSONObject) value;
            if (o.length() > 1024) throw invalid();
            for (java.util.Iterator<String> it = o.keys(); it.hasNext();) {
                String key = it.next(); boundedValues(key); boundedValues(o.get(key));
            }
        }
    }

    private static JSONException invalid() { return new JSONException("Invalid config value"); }
    private static void skipped() { AppLog.w("config.json: invalid optional entry skipped"); }
    private static String asString(Object v) throws JSONException { if (!(v instanceof String)) throw invalid(); return (String) v; }
    private static String string(JSONObject o, String key) throws JSONException { return o.has(key) ? asString(o.get(key)) : null; }
    private static Boolean bool(JSONObject o, String key) throws JSONException {
        if (!o.has(key)) return null;
        Object v = o.get(key); if (!(v instanceof Boolean)) throw invalid(); return (Boolean) v;
    }
    private static JSONArray array(JSONObject o, String key) throws JSONException {
        if (!o.has(key)) return null;
        Object v = o.get(key); if (!(v instanceof JSONArray)) throw invalid(); return (JSONArray) v;
    }
    private static JSONObject object(JSONObject o, String key) throws JSONException {
        if (!o.has(key)) return null;
        Object v = o.get(key); if (!(v instanceof JSONObject)) throw invalid(); return (JSONObject) v;
    }
    private static double coordinate(Object v) throws JSONException {
        if (!(v instanceof String) && !(v instanceof Number)) throw invalid();
        try {
            double n = Double.parseDouble(v.toString());
            if (Double.isNaN(n) || Double.isInfinite(n)) throw invalid();
            return n;
        } catch (NumberFormatException e) { throw invalid(); }
    }
    private static void bool(Candidate p, String key, Boolean v) { if (v != null) p.settings.put(key, v); }
    private static void choice(Candidate p, String key, String v, String... accepted) {
        if (v == null) return;
        for (String option : accepted) if (option.equals(v)) { p.settings.put(key, v); return; }
        skipped();
    }
    private static boolean remoteValid(JSONObject remote) throws JSONException {
        string(remote, "remote"); JSONArray buttons = array(remote, "buttons");
        if (buttons == null) { skipped(); return false; }
        boolean valid = true;
        for (int i = 0; i < buttons.length(); i++) {
            Object raw = buttons.get(i); if (!(raw instanceof JSONObject)) throw invalid();
            JSONObject b = (JSONObject) raw;
            String kind = string(b, "kind"), action = string(b, "default"); string(b, "name");
            boolean id = false;
            for (String field : new String[] {"scan", "key"}) if (b.has(field)) {
                Object n = b.get(field); if (!(n instanceof Number)) throw invalid();
                double value = ((Number) n).doubleValue();
                if (value < 0 || value > 999999 || value != Math.rint(value)) valid = false;
                id = true;
            }
            if ((!"native".equals(kind) && !"configurable".equals(kind)) || !id || (action != null && !validAction(action))) valid = false;
        }
        if (!valid) skipped();
        return valid;
    }

    /** Stage new bytes and a rollback copy before changing any live file. Not a crash-recovery protocol. */
    private static final class FileChange {
        final File target;
        File staged, backup;
        boolean promoted, keepBackup;
        FileChange(File target, String text) throws IOException {
            this.target = target;
            try {
                if (target.exists()) {
                    if (!target.isFile() || target.length() > MAX_BYTES) throw new IOException("Invalid existing config file");
                    backup = File.createTempFile("config-", ".bak", target.getParentFile());
                    Files.copy(target.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    try (FileOutputStream out = new FileOutputStream(backup, true)) { out.getFD().sync(); }
                }
                staged = File.createTempFile("config-", ".tmp", target.getParentFile());
                byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_BYTES) throw new IOException("Config output too large");
                try (FileOutputStream out = new FileOutputStream(staged)) { out.write(bytes); out.getFD().sync(); }
            } catch (IOException | RuntimeException e) { clean(); throw e; }
        }
        void promote() throws IOException {
            Files.move(staged.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            promoted = true;
        }
        void rollback() {
            if (!promoted) return;
            try {
                if (backup == null) Files.delete(target.toPath());
                else Files.move(backup.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException e) {
                keepBackup = true;
                AppLog.w("config.json: file rollback incomplete");
            }
        }
        void clean() {
            try { if (staged != null) staged.delete(); } catch (SecurityException ignored) {}
            try { if (backup != null && !keepBackup) backup.delete(); } catch (SecurityException ignored) {}
        }
    }

    /** A TMDB v3 API key (32 hex) or a v4 read access token (a JWT): letters, digits and . _ - only. */
    static boolean validTmdbKey(String key) {
        return key.matches("[A-Za-z0-9._-]{20,1024}");
    }

    /**
     * The CleanYourTV launcher's app_keys entry, as {button id, action}: "scan:395:com.app" is "s395", "4062:com.app"
     * (a keycode) is "k4062". Long presses ("hold:...") and key names have no button here: null.
     */
    static String[] appKey(String entry) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(scan:)?([0-9]{1,6}):(.+)").matcher(entry.trim());
        if (!m.matches()) return null;
        return new String[] {(m.group(1) != null ? "s" : "k") + m.group(2), m.group(3)};
    }

    private static List<String> packages(JSONArray a) throws JSONException {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            String s = asString(a.get(i)).trim();
            if (validPackage(s)) out.add(s); else skipped();
        }
        return out;
    }
}
