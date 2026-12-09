package android.provider;
import android.content.ContentResolver;
public class Settings {
    public static class Secure {
        public static String getString(ContentResolver c, String k) { return null; }
        public static boolean putString(ContentResolver c, String k, String v) { throw new AssertionError("System write"); }
    }
}
