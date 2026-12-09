package io.cleanyourtv.ui;

/** Stremio detail links only, without asking the app about add-ons or streams. */
final class StremioUris {
    private StremioUris() {}

    static String title(String kind, String imdb) {
        if (imdb == null || !imdb.matches("tt[0-9]+")) return null;
        if ("movie".equals(kind)) return "stremio:///detail/movie/" + imdb;
        if ("tv".equals(kind)) return "stremio:///detail/series/" + imdb;
        return null;
    }

    static String episode(String imdb, int season, int episode) {
        String series = title("tv", imdb);
        return series == null || season < 0 || episode <= 0 ? null
                : series + "/" + imdb + ":" + season + ":" + episode;
    }
}
