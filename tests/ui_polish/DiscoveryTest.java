package io.cleanyourtv.ui;
import android.content.*;
import android.content.pm.*;
import java.io.File;
import java.util.*;
import static io.cleanyourtv.ui.BehaviorTest.*;
/** Production discovery with only the Android package catalog edge replaced. */
public final class DiscoveryTest {
 static ResolveInfo row(String pkg,String label,boolean system){ResolveInfo r=new ResolveInfo();r.label=label;r.activityInfo=new ActivityInfo();r.activityInfo.packageName=pkg;r.activityInfo.applicationInfo=new ApplicationInfo();r.activityInfo.applicationInfo.flags=system?1:0;r.activityInfo.applicationInfo.banner=0;return r;}
 static final class Catalog extends PackageManager {
  final List<String> categories=new ArrayList<>();
  @Override public List<ResolveInfo> queryIntentActivities(Intent i,int flags){
   check(i.action.equals("android.intent.action.MAIN")&&flags==0,"bounded MAIN category queries");
   if(i.categories.contains("android.intent.category.LEANBACK_LAUNCHER")){categories.add("tv");return Arrays.asList(row("example.both","TV label",false),row("example.both","second activity",false));}
   check(i.categories.contains("android.intent.category.LAUNCHER"),"standard category explicitly queried");categories.add("standard");return Arrays.asList(row("example.both","Phone label",false),row("example.standard","Standard only",false),row("example.system","System utility",true),row("example.noart","No banner",false));
  }
 }
 public static void main(String[] a)throws Exception {
  Catalog catalog=new Catalog();catalog.leanback.add("example.both");catalog.mobile.addAll(Arrays.asList("example.standard","example.noart"));
  Context c=new Context(){public PackageManager getPackageManager(){return catalog;}public File getFilesDir(){return new File(a[1]);}public SharedPreferences getSharedPreferences(String n,int m){throw new AssertionError("discovery must not read settings");}};
  List<String[]> found=HomeApps.launchable(c);Map<String,String> names=new LinkedHashMap<>();for(String[] row:found){check(!names.containsKey(row[0]),"one tile per package, even two Leanback activities plus LAUNCHER");names.put(row[0],row[1]);}
  if(a[0].equals("dual")){check(found.size()==3,"exact filtered population");check("TV label".equals(names.get("example.both")),"Leanback first label wins");check(catalog.categories.equals(Arrays.asList("tv","standard")),"Leanback then standard");}
  else if(a[0].equals("standard")){check(names.containsKey("example.standard"),"standard-only non-system app listed");check(!names.containsKey("example.system"),"standard-only system utility intentionally omitted");}
  else if(a[0].equals("noart")){check(names.containsKey("example.noart"),"bannerless app still listed");Intent intent=HomeApps.launchIntent(catalog,"example.noart");check(intent!=null&&intent.pkg.equals("example.noart")&&intent.action.equals("launcher"),"bannerless app launchable using standard fallback");}
  else throw new AssertionError(a[0]);System.out.println("PASS "+a[0]);
 }
}
