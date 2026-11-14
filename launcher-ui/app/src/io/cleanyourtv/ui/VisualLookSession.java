package io.cleanyourtv.ui;

import android.content.Context;
import java.util.Objects;

/** Visit-local preview. Never writes a config or changes unrelated settings. */
final class VisualLookSession {
    private final Context context;
    // Keep the raw string: the normal getter intentionally folds unknown values to auto.
    private final String previousTheme;
    private final boolean previousGlow;
    private String theme;
    private boolean glow;
    private boolean selected;

    VisualLookSession(Context context) {
        this.context = context;
        previousTheme = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", null);
        previousGlow = Prefs.focusGlow();
        cancel();
    }

    void select(int index) {
        switch (index) {
            case 0: theme = "dark"; glow = true; break;
            case 1: theme = "light"; glow = false; break;
            case 2: theme = "auto"; glow = true; break;
            case 3: theme = previousTheme; glow = previousGlow; break;
            default: throw new IllegalArgumentException("Unknown visual preset");
        }
        selected = true;
    }

    String theme() { return "light".equals(theme) || "dark".equals(theme) ? theme : "auto"; }
    boolean glow() { return glow; }

    void cancel() {
        theme = previousTheme;
        glow = previousGlow;
        selected = false;
    }

    void apply() {
        if (!selected) return;
        String current = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("theme", null);
        boolean changed = false;
        if (!Objects.equals(current, theme)) { Prefs.setTheme(theme); changed = true; }
        if (Prefs.focusGlow() != glow) { Prefs.setFocusGlow(glow); changed = true; }
        if (changed) HomeData.get(context).settingsChanged();
    }
}
