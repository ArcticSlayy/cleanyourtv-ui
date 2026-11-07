package io.cleanyourtv.ui;
import android.graphics.*;
import java.io.File;
import java.util.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Exercises actual production routes. No Android pixels or external app launches. */
public final class CurrentUpgradeTest {
 static void sportsRtl() throws Exception {
  HomeView v=AdaptiveGlowTest.view();
  RectF[] top=new RectF[7], cards=new RectF[3];
  for(int i=0;i<top.length;i++)top[i]=new RectF();
  for(int i=0;i<cards.length;i++)cards[i]=new RectF();
  set(v,"topRects",top);set(v,"cardRects",cards);
  set(v,"lTab",new Paint());set(v,"lTabOn",new Paint());
  Prefs.setShowSports(true);Recs.key=true;
  Prefs.setLanguage("en");invoke(v,"layoutLight");
  float left=top[6].left,right=top[6].right;
  Prefs.setLanguage("he");invoke(v,"layoutLight");
  check(Math.abs(top[6].right-(top[2].left-4))<.01f && Math.abs((top[6].right-top[6].left)-(right-left))<.01f,
    "Sports must mirror with the tabs in Hebrew, preserving width and visual order");
 }
 static void trailerExplicit(File dir) throws Exception {
  DetailActivity a=new DetailActivity();a.base=new TestContext(dir);
  a.pm.leanback.add("com.google.android.youtube.tv");a.pm.leanback.add("org.smarttube.stable");
  a.pm.youtube.addAll(Arrays.asList("com.google.android.youtube.tv","org.smarttube.stable"));
  call(Prefs.class,null,"setTrailerPlayer",new Class<?>[]{String.class},"org.smarttube.stable");
  Prefs.init(new TestContext(dir));
  call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
  check(a.started.size()==1&&"org.smarttube.stable".equals(a.started.get(0).pkg),"explicit persistent SmartTube selection must win over installed official YouTube");
  check(a.started.get(0).data.toString().equals("https://www.youtube.com/watch?v=fixture123"),"trailer key is forwarded only on the explicit action");
 }
 static void trailerUnavailable(File dir) throws Exception {
  for(boolean installed:new boolean[]{false,true}){
   DetailActivity a=new DetailActivity();a.base=new TestContext(dir);
   a.pm.leanback.add("com.google.android.youtube.tv");
   a.pm.youtube.addAll(Arrays.asList("org.smarttube.stable","com.google.android.youtube.tv"));
   if(installed)a.pm.leanback.add("org.smarttube.stable");
   a.pm.unresolvable.add("org.smarttube.stable");
   Prefs.setTrailerPlayer("org.smarttube.stable");
   call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
   check(a.started.size()==1&&"com.google.android.youtube.tv".equals(a.started.get(0).pkg),
     "uninstalled/unresolvable selected player falls back to resolvable automatic YouTube, not the stale pick");
  }
 }
 static void trailerDiscovery(File dir) throws Exception {
  TestContext c=new TestContext(dir);
  c.pm.youtube.addAll(Arrays.asList("org.smarttube.stable","org.schabi.newpipe","example.browser","com.google.android.youtube.tv","org.smarttube.stable"));
  c.pm.browsers.add("example.browser");
  List<String> got=Providers.youtubePlayers(c);
  check(got.equals(Arrays.asList("com.google.android.youtube.tv","org.schabi.newpipe","org.smarttube.stable")),
    "YouTube-specific handlers are deduplicated and deterministic; general browsers never appear: "+got);
  check(c.started.isEmpty(),"discovery never launches an app");
 }
 static void trailerAutomatic(File dir) throws Exception {
  DetailActivity a=new DetailActivity();a.base=new TestContext(dir);Prefs.setTrailerPlayer("");
  a.pm.youtube.addAll(Arrays.asList("org.smarttube.stable","com.google.android.youtube.tv"));
  a.pm.leanback.add("com.google.android.youtube.tv");
  call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
  check("com.google.android.youtube.tv".equals(a.started.get(0).pkg),"Automatic prefers resolvable official YouTube");
  a.started.clear();a.pm.unresolvable.add("com.google.android.youtube.tv");
  call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
  check("org.smarttube.stable".equals(a.started.get(0).pkg),"Automatic uses a supported player when official is unresolvable");
  a.started.clear();a.pm.youtube.clear();android.widget.Toast.shown=0;
  call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
  check(a.started.isEmpty()&&android.widget.Toast.shown==1,"no handler has an honest failure, not a launch/crash");
  a.pm.youtube.add("example.browser");a.pm.browsers.add("example.browser");
  call(DetailActivity.class,a,"playTrailer",new Class<?>[]{String.class},"fixture123");
  check(a.started.size()==1&&a.started.get(0).pkg==null,"browser-only keeps the existing plain-view fallback, not a forced trailer preference");
  check((a.started.get(0).flags&0x00008000)==0,"generic browser fallback never clears another app's task");
 }
 static void trailerSettings(File dir) throws Exception {
  ServicesActivity a=new ServicesActivity();a.base=new TestContext(dir);
  a.pm.youtube.addAll(Arrays.asList("org.smarttube.stable","example.browser"));a.pm.browsers.add("example.browser");
  set(a,"list",new android.widget.LinearLayout(a));set(a,"k",1f);
  call(ServicesActivity.class,a,"pickTrailerPlayer",new Class<?>[]{List.class},Collections.emptyList());
  android.app.AlertDialog.Builder dialog=android.app.AlertDialog.last;
  check(Arrays.asList(dialog.labels).equals(Arrays.asList("Automatic","org.smarttube.stable")),"settings uses the production browser-excluded names and Automatic");
  check(a.started.isEmpty(),"opening the picker does not autoplay");
  dialog.choose(1);Prefs.init(new TestContext(dir));
  check(Prefs.trailerPlayer().equals("org.smarttube.stable"),"choosing the actual dialog persists SmartTube");
  check(invoke(a,"trailerPlayerValue").equals("org.smarttube.stable"),"settings reports the selected available player");
  a.pm.unresolvable.add("org.smarttube.stable");
  check(invoke(a,"trailerPlayerValue").equals("Automatic"),"stale unavailable selection is not presented as usable");
 }
 static void sportsRecheck(File dir) throws Exception {
  TestContext c=new TestContext(dir);c.pm.leanback.add("com.peacocktv.peacockandroid");
  SportsConfig.Item app=SportsTargets.available(c).get(0);c.pm.leanback.clear();
  check(!SportsTargets.open(c,app)&&c.started.isEmpty(),"app disappearing after hub construction must not launch a stale target");
  Prefs.setSportsItems("[{\"label\":\"Public input fixture\",\"action\":\"input:com.example.input/.Service/HDMI1\"}]");
  String id="com.example.input/.Service/HDMI1";android.media.tv.TvInputInfo info=new android.media.tv.TvInputInfo();c.tv.inputs.put(id,info);
  SportsConfig.Item input=SportsTargets.available(c).get(0);c.tv.state=2;
  check(!SportsTargets.open(c,input)&&c.started.isEmpty(),"input disconnecting before click is rechecked");
  c.tv.state=0;info.passthrough=false;
  check(SportsTargets.available(c).isEmpty()&&!SportsTargets.open(c,input),"registered non-passthrough channels are never Sports targets");
 }
 public static void main(String[] args) throws Exception {
  init(new File(args[1]));
  if(args[0].equals("sports_rtl"))sportsRtl();
  else if(args[0].equals("trailer_explicit"))trailerExplicit(new File(args[1]));
  else if(args[0].equals("trailer_unavailable"))trailerUnavailable(new File(args[1]));
  else if(args[0].equals("trailer_discovery"))trailerDiscovery(new File(args[1]));
  else if(args[0].equals("trailer_automatic"))trailerAutomatic(new File(args[1]));
  else if(args[0].equals("trailer_settings"))trailerSettings(new File(args[1]));
  else if(args[0].equals("sports_recheck"))sportsRecheck(new File(args[1]));
  else throw new AssertionError("Unknown case "+args[0]);
  System.out.println("PASS "+args[0]);
 }
}
