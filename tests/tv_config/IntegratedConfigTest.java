package io.cleanyourtv.ui;

import android.content.Context;
import java.nio.file.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Composed production TvConfig + Prefs + SportsConfig; only Android boundaries are faked. */
public final class IntegratedConfigTest {
    static final String TOKEN = TvConfigTest.TOKEN;
    static final String BEARER = "SYNTHETIC_BEARER_CANARY_9876543210";
    static final String URL = "https://fixture.invalid/private?api_key=" + TOKEN;
    static final String VALID_ITEMS = "[{\"label\":\"Player\",\"action\":\"com.example.player\"},{\"label\":\"Input\",\"action\":\"input:com.example.Input/HW1\"}]";
    static void check(boolean ok, String message) { TvConfigTest.check(ok, message); }
    static Context context(Path root) throws Exception {
        Context c = TvConfigTest.context(root);
        c.settings.values.put("focusGlow", true);
        c.settings.values.put("showSports", false);
        c.settings.values.put("sportsItems", "[{\"label\":\"Old\",\"action\":\"com.example.oldapp\"}]");
        c.settings.values.put("trailerPlayer", "org.smarttube.stable");
        return c;
    }
    static String mixed(String custom, boolean customFirst) {
        String upstream = TvConfigTest.candidate("true");
        upstream = upstream.substring(1, upstream.length()-1);
        return "{" + (customFirst ? custom + "," + upstream : upstream + "," + custom) + "}";
    }
    static void noCanaryLogs() {
        for (String line : AppLog.lines)
            check(!line.contains(TOKEN) && !line.contains(BEARER) && !line.contains(URL), "Synthetic credential escaped to logs");
    }
    static void rejected(Context c, String text) throws Exception {
        TvConfigTest.Snapshot before = new TvConfigTest.Snapshot(c);
        int commits = c.settings.commits, applies = c.settings.applies;
        TvConfigTest.config(c, text);
        check(!TvConfig.apply(c), "Malformed custom config accepted instead of rejecting whole candidate");
        before.unchanged(c);
        check(c.settings.commits == commits && c.settings.applies == applies, "Validation rejection attempted a preference write");
        noCanaryLogs();
    }
    static String customValues() {
        return "\"focus_glow\":true,\"show_sports\":true,\"sports_items\":" + VALID_ITEMS;
    }
    static void customApplied(Context c) throws Exception {
        check(Prefs.focusGlow() && Prefs.showSports(), "Valid custom boolean values not persisted");
        java.util.List<SportsConfig.Item> items = SportsConfig.parse(new JSONArray(Prefs.sportsItems()));
        check(items.size() == 2 && items.get(0).action.equals("com.example.player")
            && items.get(1).action.equals("input:com.example.Input/HW1"), "Real Sports parser/serialization lost target identity");
        check(Prefs.trailerPlayer().equals("org.smarttube.stable"), "Config reset unrelated explicit trailer player");
    }
    static void valid(Context c, String text) throws Exception {
        int commits = c.settings.commits, applies = c.settings.applies, version = Prefs.version;
        TvConfigTest.config(c, text);
        check(TvConfig.apply(c), "Valid integrated config rejected");
        check(c.settings.commits == commits + 1 && c.settings.applies == applies && Prefs.version == version + 1,
            "Integrated config did not use one synchronous settings/stamp batch");
        check(c.settings.getString("configStamp", "").equals(String.valueOf(text.hashCode()) + ":" + text.length()),
            "Integrated config changed legacy stamp serialization");
        noCanaryLogs();
    }
    static JSONArray items(String label, String action) throws Exception {
        return new JSONArray().put(new JSONObject().put("label", label).put("action", action));
    }
    @SuppressWarnings("removal")
    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args[1]);
        switch (args[0]) {
            case "custom_malformed_sports_order": {
                for (boolean first : new boolean[]{false, true}) {
                    Context c = context(root);
                    rejected(c, mixed("\"sports_items\":{}", first));
                    rejected(c, mixed("\"sports_items\":[{\"label\":\"Invalid\",\"action\":\"" + URL + "\"}]", first));
                }
                break;
            }
            case "custom_boolean_types": {
                for (String key : new String[]{"focus_glow", "show_sports"})
                    for (boolean first : new boolean[]{false, true})
                        for (String value : new String[]{"\"false\"", "null", "1", "[]", "{}", "\"" + BEARER + "\""})
                            rejected(context(root), mixed("\"" + key + "\":" + value, first));
                break;
            }
            case "custom_invalid_targets": {
                for (boolean first : new boolean[]{false, true}) {
                    for (String target : new String[]{"", "home", "settings", "live", "tmdb:explore", "bad", "input:",
                            "input:bad input", "intent:#Intent;end", "am start com.example.app", URL, BEARER})
                        rejected(context(root), mixed("\"sports_items\":" + items("Invalid", target), first));
                    JSONArray duplicate = items("One", "com.example.player");
                    duplicate.put(new JSONObject().put("label", "Two").put("action", "com.example.player"));
                    rejected(context(root), mixed("\"sports_items\":" + duplicate, first));
                    duplicate = items("One", "input:com.example.Input/HW1");
                    duplicate.put(new JSONObject().put("label", "Two").put("action", "input:com.example.Input/HW1"));
                    rejected(context(root), mixed("\"sports_items\":" + duplicate, first));
                }
                break;
            }
            case "custom_invalid_labels": {
                java.util.List<String> labels = new ArrayList<>(Arrays.asList("", "  ", "\t", String.join("", Collections.nCopies(49, "L"))));
                for (int ch : new int[]{0, 1, 9, 10, 13, 31, 127, 0x202a, 0x202b, 0x202c, 0x202d, 0x202e, 0x2066, 0x2067, 0x2068, 0x2069})
                    labels.add("Label" + (char)ch + BEARER);
                for (boolean first : new boolean[]{false, true})
                    for (String label : labels)
                        rejected(context(root), mixed("\"sports_items\":" + items(label, "com.example.player"), first));
                break;
            }
            case "custom_sports_bounds": {
                JSONArray list = new JSONArray();
                String label = String.join("", Collections.nCopies(48, "L"));
                for (int i = 0; i < 12; i++) list.put(new JSONObject().put("label", label).put("action", "com.example.player" + i));
                Context c = context(root);
                valid(c, mixed("\"sports_items\":" + list, false));
                check(SportsConfig.parse(new JSONArray(Prefs.sportsItems())).size() == 12, "Exact 12-item/48-unit boundary rejected");
                list.put(new JSONObject().put("label", "Thirteenth").put("action", "com.example.player12"));
                for (boolean first : new boolean[]{false, true}) rejected(c, mixed("\"sports_items\":" + list, first));
                for (String bad : new String[]{"null", "true", "\"" + TOKEN + "\"", "[7]", "[{}]",
                        "[{\"label\":7,\"action\":\"com.example.app\"}]", "[{\"label\":\"Type\",\"action\":true}]"})
                    for (boolean first : new boolean[]{false, true}) rejected(c, mixed("\"sports_items\":" + bad, first));
                break;
            }
            case "custom_valid_optins": {
                for (boolean first : new boolean[]{false, true}) {
                    Context c = context(root);
                    valid(c, mixed(customValues(), first)); customApplied(c); TvConfigTest.applied(c);
                    Prefs.init(c); customApplied(c);
                    valid(c, "{\"focus_glow\":false,\"show_sports\":false}");
                    check(!Prefs.focusGlow() && !Prefs.showSports(), "Intentional false values not saved");
                    check(new JSONArray(Prefs.sportsItems()).length() == 2, "Absent list was reset");
                }
                break;
            }
            case "custom_empty_absent": {
                Context c = context(root);
                String saved = Prefs.sportsItems();
                valid(c, "{\"theme\":\"dark\"}");
                check(Prefs.focusGlow() && !Prefs.showSports() && Prefs.sportsItems().equals(saved), "Absent custom keys changed existing choices");
                valid(c, "{\"sports_items\":[]}");
                check(Prefs.sportsItems().equals("[]") && SportsConfig.items(Prefs.sportsItems()).isEmpty(), "Empty list became defaults");
                valid(c, "{\"weather\":false}");
                check(Prefs.sportsItems().equals("[]"), "Omission replaced intentional empty list");
                c = context(root);
                for (String key : new String[]{"focusGlow", "showSports", "sportsItems"}) c.settings.values.remove(key);
                valid(c, "{\"theme\":\"dark\"}");
                for (String key : new String[]{"focusGlow", "showSports", "sportsItems"})
                    check(!c.settings.values.containsKey(key), "Absent key staged a default value");
                check(!Prefs.focusGlow() && !Prefs.showSports() && Prefs.sportsItems() == null && SportsConfig.items(null).size() == 4,
                    "Never-configured defaults changed");
                break;
            }
            case "custom_late_upstream_rejection": {
                for (boolean first : new boolean[]{false, true}) {
                    String text = mixed(customValues(), first).replace("\"show_all_providers\":true", "\"show_all_providers\":\"" + BEARER + "\"");
                    rejected(context(root), text);
                }
                break;
            }
            case "custom_corrected_retry": {
                for (boolean first : new boolean[]{false, true})
                    for (String bad : new String[]{"\"sports_items\":{}", "\"focus_glow\":\"true\"", "\"show_sports\":1"}) {
                        Context c = context(root);
                        rejected(c, mixed(bad, first));
                        valid(c, mixed(customValues(), first)); customApplied(c); TvConfigTest.applied(c);
                    }
                break;
            }
            case "custom_legacy_and_tv_edits": {
                Context c = context(root);
                String text = mixed(customValues(), false);
                TvConfigTest.config(c, text);
                c.settings.values.put("configStamp", String.valueOf(text.hashCode()) + ":" + text.length());
                TvConfigTest.Snapshot before = new TvConfigTest.Snapshot(c);
                check(!TvConfig.apply(c), "Unchanged legacy stamp replayed custom settings"); before.unchanged(c);
                valid(c, text + " "); customApplied(c);
                Prefs.setFocusGlow(false); Prefs.setShowSports(false); Prefs.setSportsItems("[]");
                Prefs.setTheme("light"); Prefs.setButton("k4062", "settings"); Prefs.setTrailerPlayer("");
                before = new TvConfigTest.Snapshot(c);
                check(!TvConfig.apply(c), "Unchanged file overwrote later TV edits"); before.unchanged(c);
                Files.delete(TvConfigTest.config(c));
                check(!TvConfig.apply(c), "Absent file reapplied defaults"); before.unchanged(c);
                TvConfigTest.config(c, text + " ");
                check(!TvConfig.apply(c), "Restored unchanged file replayed custom settings"); before.unchanged(c);
                break;
            }
            case "custom_settings_false": case "custom_settings_throw": case "custom_settings_rollback_false":
            case "custom_absent_keys_rollback": case "custom_stage_remote": case "custom_stage_keys":
            case "custom_promote_remote": case "custom_promote_keys": {
                Context c = context(root);
                String mode = args[0].substring("custom_".length());
                if (mode.equals("absent_keys_rollback"))
                    for (String key : new String[]{"focusGlow", "showSports", "sportsItems"}) c.settings.values.remove(key);
                TvConfigTest.Snapshot before = new TvConfigTest.Snapshot(c);
                TvConfigTest.config(c, mixed(customValues(), false));
                TvConfigTest.Fault fault = new TvConfigTest.Fault(mode, c);
                boolean fileFault = mode.startsWith("stage_") || mode.startsWith("promote_");
                if (mode.equals("settings_throw")) c.settings.throwCommit = true;
                else if (!fileFault) c.settings.failCommits = mode.equals("settings_rollback_false") ? 2 : 1;
                boolean result;
                try {
                    if (fileFault) System.setSecurityManager(fault);
                    result = TvConfig.apply(c);
                } finally { if (fileFault) System.setSecurityManager(null); }
                check(!result, "Injected integrated persistence failure reported success"); before.unchanged(c); noCanaryLogs();
                if (fileFault) check(fault.denied > 0, "Integrated file fault hook did not fire");
                if (mode.equals("settings_rollback_false"))
                    check(AppLog.lines.contains("config.json: settings rollback persistence unconfirmed"), "Denied rollback persistence not disclosed");
                check(TvConfig.apply(c), "Integrated config could not retry after persistence failure"); customApplied(c); TvConfigTest.applied(c);
                break;
            }
            default: throw new AssertionError("Unknown integration case");
        }
        noCanaryLogs();
        System.out.println("PASS " + args[0]);
    }
}
