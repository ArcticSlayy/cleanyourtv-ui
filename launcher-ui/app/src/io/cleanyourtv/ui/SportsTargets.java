package io.cleanyourtv.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import java.util.ArrayList;
import java.util.List;

/** Resolves only the existing safe package/passthrough routes; never changes remote mappings. */
final class SportsTargets {
    private SportsTargets() {}

    static List<SportsConfig.Item> available(Context c) {
        List<SportsConfig.Item> out = new ArrayList<>();
        for (SportsConfig.Item item : SportsConfig.items(Prefs.sportsItems())) {
            if (intent(c, item) != null) out.add(item);
        }
        return out;
    }

    private static Intent intent(Context c, SportsConfig.Item item) {
        if (!SportsConfig.validTarget(item.action)) return null;
        try {
            if (item.action.startsWith("input:")) {
                String id = item.action.substring(6);
                TvInputManager manager = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
                TvInputInfo info = manager == null ? null : manager.getTvInputInfo(id);
                if (info == null || !info.isPassthroughInput()
                        || manager.getInputState(id) != TvInputManager.INPUT_STATE_CONNECTED) return null;
            }
            Intent intent = RemoteKeys.intent(c, item.action);
            return intent != null && intent.resolveActivity(c.getPackageManager()) != null ? intent : null;
        } catch (SecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    static boolean open(Context c, SportsConfig.Item item) {
        Intent intent = intent(c, item); // recheck: apps/inputs may have disappeared since the hub opened
        if (intent == null) return false;
        try {
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
