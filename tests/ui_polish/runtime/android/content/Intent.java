package android.content;
import android.net.Uri; import android.content.pm.PackageManager;
public class Intent {
 public String action,pkg,type,className;public Uri data;public int flags;
 public Intent(){} public Intent(String a){action=a;} public Intent(String a,Uri u){action=a;data=u;} public Intent(Context c,Class<?> type){className=type.getName();}
 public final java.util.Set<String> categories=new java.util.HashSet<>();
 public Intent addCategory(String c){categories.add(c);return this;} public Intent setPackage(String p){pkg=p;return this;}
 public Intent setClassName(Context c,String n){className=n;return this;}
 public Intent putExtra(String k,String v){return this;}
 public boolean getBooleanExtra(String k,boolean fallback){return fallback;}public void removeExtra(String k){}
 public Intent addFlags(int f){flags|=f;return this;}
 public Intent setDataAndType(Uri d,String t){data=d;type=t;return this;}
 public ComponentName resolveActivity(PackageManager pm){return pm.canResolve(this)?new ComponentName():null;}
}
