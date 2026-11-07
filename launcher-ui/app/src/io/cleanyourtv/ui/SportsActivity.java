package io.cleanyourtv.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Native, offline shortcut hub. Each provider owns its content, language and subscription. */
public class SportsActivity extends Activity {
    private LinearLayout list;
    private float k;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.init(this);
        k = TvUi.k(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(TvUi.BG);
        scroll.setFocusable(false);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Math.round(240 * k), Math.round(64 * k), Math.round(240 * k), Math.round(64 * k));
        scroll.addView(list);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!Prefs.showSports()) { finish(); return; }
        build(); // refresh availability after returning from another app; no network fetch
    }

    private void build() {
        View previous = getCurrentFocus();
        Object tag = previous == null ? null : previous.getTag();
        list.removeAllViews();
        text("Sports", 56, TvUi.INK);
        text("Shortcuts only — no live scores or schedules. Availability, language and subscriptions are managed by each app.", 26, TvUi.DIM);
        TextView back = card("back", "Back to Home", v -> finish());
        View restore = back;
        java.util.List<SportsConfig.Item> items = SportsTargets.available(this);
        for (SportsConfig.Item item : items) {
            String hint = item.action.startsWith("input:") ? "Open configured TV input" : "Open app — choose sports inside";
            TextView row = card(item.action, item.label + "\n" + hint, v -> {
                if (!SportsTargets.open(this, item)) {
                    Toast.makeText(this, "This shortcut is no longer available.", Toast.LENGTH_SHORT).show();
                    build();
                }
            });
            if (item.action.equals(tag)) restore = row;
        }
        if (items.isEmpty()) text("No configured apps or connected inputs are available. Install an app or configure sports_items.", 28, TvUi.DIM);
        restore.requestFocus();
    }

    private void text(String value, int size, int color) {
        TextView view = TvUi.text(this, k, size, Ui.regular, color);
        view.setText(value);
        view.setPadding(0, 0, 0, Math.round(24 * k));
        list.addView(view);
    }

    private TextView card(String tag, String label, View.OnClickListener click) {
        TextView row = TvUi.text(this, k, 30, Ui.medium, TvUi.INK);
        row.setText(label);
        row.setTag(tag);
        row.setPadding(Math.round(32 * k), Math.round(24 * k), Math.round(32 * k), Math.round(24 * k));
        row.setBackground(TvUi.round(TvUi.CARD, 18 * k));
        row.setFocusable(true);
        row.setOnClickListener(click);
        row.setOnFocusChangeListener((view, has) -> {
            row.setBackground(TvUi.round(has ? TvUi.INK : TvUi.CARD, 18 * k));
            row.setTextColor(has ? TvUi.BG : TvUi.INK);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Math.round(16 * k);
        list.addView(row, params);
        return row;
    }
}
