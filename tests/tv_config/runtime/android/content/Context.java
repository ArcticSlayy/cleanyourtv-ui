package android.content;
import java.io.File;
import android.content.res.Resources;
import android.content.pm.PackageManager;
public class Context {
    public static final int MODE_PRIVATE = 0, MODE_MULTI_PROCESS = 4;
    public final MemoryPreferences settings = new MemoryPreferences();
    public final ContentResolver resolver = new ContentResolver();
    public final PackageManager pm = new PackageManager();
    private final File files;
    public Context(File files) { this.files = files; }
    public Context getApplicationContext() { return this; }
    public File getFilesDir() { return files; }
    public SharedPreferences getSharedPreferences(String name, int mode) {
        if (!"settings".equals(name)) throw new AssertionError("Unexpected preferences name");
        return settings;
    }
    public ContentResolver getContentResolver() { return resolver; }
    public PackageManager getPackageManager() { return pm; }
    public String getPackageName() { return "io.cleanyourtv.ui"; }
    public Resources getResources() { return new Resources(); }
}
