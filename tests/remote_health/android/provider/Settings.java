package android.provider;
import android.content.ContentResolver;
/** Secure provider boundary; records reads and makes every attempted write a failure. */
public final class Settings {
 public static final String ACTION_ACCESSIBILITY_SETTINGS="android.settings.ACCESSIBILITY_SETTINGS";
 public static final String ACTION_SETTINGS="android.settings.SETTINGS";
 public static final class Secure {
  public static final String ACCESSIBILITY_ENABLED="accessibility_enabled",ENABLED_ACCESSIBILITY_SERVICES="enabled_accessibility_services";
  public static String master="1",enrollment="";public static int reads,writes;public static String failKey;public static RuntimeException failure;
  public static String getString(ContentResolver r,String name){reads++;if(name.equals(failKey))throw failure;return name.equals(ACCESSIBILITY_ENABLED)?master:enrollment;}
  public static boolean putString(ContentResolver r,String name,String value){writes++;throw new AssertionError("Remote help must never mutate secure settings");}
  public static boolean putInt(ContentResolver r,String name,int value){writes++;throw new AssertionError("Remote help must never mutate secure settings");}
 }
}
