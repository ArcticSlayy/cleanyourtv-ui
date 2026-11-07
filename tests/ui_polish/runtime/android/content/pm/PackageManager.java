package android.content.pm;
import java.util.*;import android.content.Intent;
/** Installed-app/intent boundary only: queries never use the network. */
public class PackageManager {
 public final Set<String> leanback=new HashSet<>(),mobile=new HashSet<>();public boolean resolvable=true;
 public final List<String> youtube=new ArrayList<>(),browsers=new ArrayList<>();
 public final Set<String> unresolvable=new HashSet<>();
 public int queries;
 public Intent getLeanbackLaunchIntentForPackage(String p){return leanback.contains(p)?new Intent("leanback").setPackage(p):null;}
 public Intent getLaunchIntentForPackage(String p){return mobile.contains(p)?new Intent("launcher").setPackage(p):null;}
 public List<ResolveInfo> queryIntentActivities(Intent i,int flags){
  queries++;List<ResolveInfo> out=new ArrayList<>();
  List<String> values=i.data!=null&&i.data.toString().contains("youtube.com")?youtube:browsers;
  for(String p:values)if((i.pkg==null||i.pkg.equals(p))&&!unresolvable.contains(p)){
   ResolveInfo r=new ResolveInfo();r.activityInfo=new ActivityInfo();r.activityInfo.packageName=p;r.activityInfo.enabled=true;r.activityInfo.exported=true;out.add(r);
  }
  return out;
 }
 public boolean canResolve(Intent i){
  if(!resolvable)return false;
  if(i.data!=null&&i.data.toString().contains("youtube.com"))return !queryIntentActivities(i,0).isEmpty();
  return true;
 }
 public ApplicationInfo getApplicationInfo(String p,int f){ApplicationInfo a=new ApplicationInfo();a.packageName=p;return a;}
 public CharSequence getApplicationLabel(ApplicationInfo a){return a.packageName;}
}
