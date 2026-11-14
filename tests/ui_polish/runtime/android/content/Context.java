package android.content;
import java.io.File;
public abstract class Context {
 public static final int MODE_PRIVATE=0;
 public final android.content.pm.PackageManager pm=new android.content.pm.PackageManager();
 public android.media.tv.TvInputManager tv=new android.media.tv.TvInputManager();
 public final java.util.List<Intent> started=new java.util.ArrayList<>();public boolean denyStart;
 public android.content.pm.PackageManager getPackageManager(){return pm;}
 public Object getSystemService(String name){return tv;}
 public String getPackageName(){return "io.cleanyourtv.ui";}
 public RuntimeException startFailure;
 public void startActivity(Intent i){if(startFailure!=null)throw startFailure;if(denyStart)throw new SecurityException("test denial");if(!pm.canResolve(i))throw new ActivityNotFoundException();started.add(i);}
 public android.content.res.Resources getResources(){return new android.content.res.Resources();}
 public ContentResolver getContentResolver(){return null;}
 public Context getApplicationContext() { return this; }
 public abstract SharedPreferences getSharedPreferences(String name, int mode);
 public File getCacheDir(){File cache=new File(getFilesDir(),"cache");cache.mkdirs();return cache;}
 public abstract File getFilesDir();
}
