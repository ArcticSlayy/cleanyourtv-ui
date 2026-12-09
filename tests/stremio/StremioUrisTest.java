package io.cleanyourtv.ui;

/** Plain JVM regression cases for the Stremio detail links. Run with java -ea. */
public final class StremioUrisTest {
    public static void main(String[] args) {
        String imdb = "tt1234567";
        assert ("stremio:///detail/movie/" + imdb).equals(StremioUris.title("movie", imdb));
        assert ("stremio:///detail/series/" + imdb).equals(StremioUris.title("tv", imdb));
        assert ("stremio:///detail/series/" + imdb + "/" + imdb + ":2:3").equals(StremioUris.episode(imdb, 2, 3));
        assert ("stremio:///detail/series/" + imdb + "/" + imdb + ":0:1").equals(StremioUris.episode(imdb, 0, 1));
        for (String missing : new String[] {null, "", "null", "tt", "tt123/other"}) {
            assert StremioUris.title("movie", missing) == null;
            assert StremioUris.title("tv", missing) == null;
            assert StremioUris.episode(missing, 1, 1) == null;
        }
        assert StremioUris.title("person", imdb) == null;
        assert StremioUris.episode(imdb, -1, 1) == null;
        assert StremioUris.episode(imdb, 1, 0) == null;
        System.out.println("StremioUris: OK");
    }
}
