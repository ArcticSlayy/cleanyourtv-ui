package io.cleanyourtv.ui;

import android.content.Context;
import android.content.res.Resources;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Locale;

public final class ErrorPrivacyTest {
    private static void eq(String want, String got) {
        if (!want.equals(got)) throw new AssertionError("expected " + want + ", got " + got);
    }

    public static void main(String[] args) {
        Context c = new Context();
        c.resources = new Resources();
        c.resources.map.put(R.string.no_tmdb_key, "no TMDB key");
        c.resources.map.put(R.string.try_again_later, "try again later.");
        Strings.select(c, Locale.US);

        eq("no TMDB key", Strings.error(new IOException("no TMDB key")));
        eq("TMDB 401", Strings.error(new IOException("TMDB 401: Invalid API key: secret_tok_99")));
        eq("TMDB 500", Strings.error(new IOException("TMDB 500: line1\nhttps://example.test/secret")));
        eq("TMDB 404", Strings.error(new IOException("TMDB 404")));

        String[] leaks = {
                "https://api.themoviedb.org/3/search/multi?query=MySecretSearch&api_key=abc123456789",
                "https://geocoding-api.open-meteo.com/v1/search?name=CanaryCity",
                "/data/user/0/io.cleanyourtv.ui/cache/logo-canary.png (Permission denied)",
                "TMDB 4010: not a three digit code",
                "TMDB 401 extra text without colon",
                "",
        };
        for (String leak : leaks) {
            eq("try again later.", Strings.error(new FileNotFoundException(leak)));
            eq("request failed", Strings.recsError(leak));
        }
        eq("try again later.", Strings.error(new IOException((String) null)));
        eq("try again later.", Strings.error(null));

        eq("no TMDB key", Strings.recsError("no TMDB key"));
        eq("TMDB rejected the key", Strings.recsError("TMDB rejected the key"));
        eq("TMDB returned HTTP 503", Strings.recsError("TMDB returned HTTP 503"));
        eq("couldn't save the image", Strings.recsError("couldn't save the image"));
        eq("request failed", Strings.recsError("TMDB returned HTTP 503: secret"));
        eq("request failed", Strings.recsError(null));

        System.out.println("PASS error privacy");
    }
}
