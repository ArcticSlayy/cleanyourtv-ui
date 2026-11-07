package android.provider;
import android.content.ContentResolver;
public final class Settings {
    public static final class Secure {
        public static String getString(ContentResolver r, String key) { return r.screensaver; }
        public static boolean putString(ContentResolver r, String key, String value) {
            if(r.deny) throw new SecurityException("denied"); r.screensaver=value; r.writes++; return true;
        }
    }
}
