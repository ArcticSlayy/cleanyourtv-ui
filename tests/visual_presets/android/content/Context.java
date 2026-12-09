package android.content;
import java.io.File;
import android.content.pm.PackageManager;
import android.content.res.Resources;
public class Context {
    public static final int MODE_PRIVATE = 0, MODE_MULTI_PROCESS = 4;
    private final File dir;
    private final SharedPreferences prefs = new SharedPreferences(), dream = new SharedPreferences();
    public Context(File dir) { this.dir = dir; }
    public SharedPreferences getSharedPreferences(String name, int mode) {
        if (name.equals("dreamPictures")) return dream;
        if (!name.equals("settings")) throw new AssertionError(name);
        return prefs;
    }
    public Context getApplicationContext() { return this; }
    public File getFilesDir() { return dir; }
    public String getPackageName() { return "io.cleanyourtv.ui"; }
    public Resources getResources() { return new Resources(); }
    public ContentResolver getContentResolver() { return null; }
    public PackageManager getPackageManager() { throw new AssertionError("Package lookup"); }
}
