package io.cleanyourtv.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.util.Locale;

/** Resource lookup for views drawn in the language selected in the launcher. */
final class Strings {
    private static volatile Resources resources;

    private Strings() {}

    static void select(Context app, Locale locale) {
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.setLocales(new LocaleList(locale));
        resources = app.createConfigurationContext(config).getResources();
    }

    static String get(int id) { return resources.getString(id); }

    static String get(int id, Object... args) { return resources.getString(id, args); }

    static String quantity(int id, int count) { return resources.getQuantityString(id, count, count); }

    static String duration(int minutes) {
        return minutes >= 60 ? get(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
                : get(R.string.duration_minutes, minutes);
    }

    /** Safe user-facing failure detail: keeps only fixed TMDB/key status, never raw URLs, paths or queries. */
    static String error(Throwable e) {
        String m = e == null ? null : e.getMessage();
        if (m != null) {
            String noKey = get(R.string.no_tmdb_key);
            if (m.equals(noKey)) return noKey;
            if (m.length() >= 8 && m.substring(0, 8).matches("TMDB [0-9]{3}")
                    && (m.length() == 8 || m.charAt(8) == ':')) return m.substring(0, 8);
        }
        return get(R.string.try_again_later);
    }

    /** Fixed recommendation status categories: keeps only known fixed messages, never raw exception text. */
    static String recsError(String m) {
        if (m != null && (m.equals("no TMDB key") || m.equals("TMDB rejected the key")
                || m.matches("TMDB returned HTTP [0-9]{3}") || m.equals("couldn't save the image"))) return m;
        return "request failed";
    }
}
