package io.cleanyourtv.ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Honest app/input shortcuts only. No feeds, schedules, streams or arbitrary intents. */
final class SportsConfig {
    private SportsConfig() {}
    static final int MAX_ITEMS = 12;

    static final class Item {
        final String label, action;
        Item(String label, String action) { this.label = label; this.action = action; }
    }

    static boolean validTarget(String action) {
        return action != null && !action.equals(RemoteKeys.NEXT_INPUT) && TvConfig.validAction(action)
                && (TvConfig.validPackage(action) || action.startsWith("input:"));
    }

    static List<Item> parse(Object raw) throws JSONException {
        if (!(raw instanceof JSONArray)) throw new JSONException("sports_items must be an array");
        JSONArray array = (JSONArray) raw;
        if (array.length() > MAX_ITEMS) throw new JSONException("sports_items allows at most 12 shortcuts");
        List<Item> out = new ArrayList<>();
        Set<String> actions = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            Object label = item.get("label"), action = item.get("action");
            if (!(label instanceof String) || !(action instanceof String)) {
                throw new JSONException("Sports label and action must be strings");
            }
            String name = (String) label, target = (String) action;
            if (name.trim().isEmpty() || name.length() > 48 || name.matches("(?s).*[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069].*")
                    || !validTarget(target) || !actions.add(target)) {
                throw new JSONException("Invalid or duplicate Sports shortcut");
            }
            out.add(new Item(name, target));
        }
        return out;
    }

    /** Null means never configured; [] is an intentional empty hub. */
    static List<Item> items(String saved) {
        if (saved != null) {
            try { return parse(new JSONArray(saved)); }
            catch (JSONException e) { return new ArrayList<>(); } // fail closed, never launch corrupt entries
        }
        List<Item> out = new ArrayList<>();
        out.add(new Item("Peacock", "com.peacocktv.peacockandroid"));
        out.add(new Item("Prime Video", "com.amazon.amazonvideo.livingroom"));
        out.add(new Item("SmartTube", "org.smarttube.stable"));
        out.add(new Item("Stremio", "com.stremio.one"));
        return out;
    }
}
