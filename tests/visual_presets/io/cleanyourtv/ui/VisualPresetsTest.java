package io.cleanyourtv.ui;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.view.KeyEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Removing the setters, isolation, captured snapshot, render override, or UI entry makes these fail. */
public final class VisualPresetsTest {
 static TestContext context; static File root;
 static Class<?> model(){try{return Class.forName("io.cleanyourtv.ui.VisualLookSession");}catch(Exception e){throw new AssertionError("Missing production ephemeral visual-look session",e);}}
 static Object session() throws Exception {java.lang.reflect.Constructor<?> c=model().getDeclaredConstructor(Context.class);c.setAccessible(true);return c.newInstance(context);}
 static void select(Object s,int i)throws Exception{call(model(),s,"select",new Class<?>[]{int.class},i);}
 static void apply(Object s)throws Exception{invoke(s,"apply");}
 static void key(SettingsActivity.SettingsView v,int code){v.onKey(new KeyEvent(0,code));v.onKey(new KeyEvent(1,code));}
 static Map<String,byte[]> snapshot() {
  Map<String,byte[]> out=new TreeMap<>();context.getSharedPreferences("settings",0).getAll().forEach((k,v)->out.put(k,(v.getClass().getName()+":"+v).getBytes(StandardCharsets.UTF_8)));return out;
 }
 static void same(Map<String,byte[]> a,Map<String,byte[]> b,boolean omitVisual){
  if(omitVisual){a=new TreeMap<>(a);b=new TreeMap<>(b);for(String k:new String[]{"theme","focusGlow"}){a.remove(k);b.remove(k);}}
  check(a.keySet().equals(b.keySet()),"every other preference key preserved");for(String k:a.keySet())check(Arrays.equals(a.get(k),b.get(k)),"preference bytes preserved: "+k);
 }
 static byte[] disk()throws Exception{return Files.readAllBytes(new File(root,"settings.properties").toPath());}
 static void seed()throws Exception{
  SharedPreferences.Editor e=context.getSharedPreferences("settings",0).edit();
  // Explicitly cover every current nonvisual preference family, and an unknown future key.
  for(String k:new String[]{"language","temperature","clock","screensaver","showSports","sportsItems","city","latitude","longitude","tmdbKey","tmdbRegion","currency","weather","quotes","coin0","coin1","coin2","coin3","shelf","hidden","tile.fixture","provider.1","showAllProviders","trailerPlayer","configStamp","future.unknown"})e.putString(k,"fixture:"+k+":☃");
  e.putString("language","en").putString("theme","light").putBoolean("focusGlow",false).apply();
  Prefs.setButton("k200","fixture.package");
  File dir=TvConfig.dir(context);dir.mkdirs();Files.write(new File(dir,"config.json").toPath(),"{\"fixture\":true}".getBytes(StandardCharsets.UTF_8));Files.write(new File(dir,"remote.json").toPath(),"{\"buttons\":[]}".getBytes(StandardCharsets.UTF_8));
 }
 static void applyTest()throws Exception{
  Map<String,byte[]> before=snapshot();byte[] remote=Files.readAllBytes(new File(root,"remote-keys.txt").toPath());
  Map<String,byte[]> files=new TreeMap<>();for(String n:new String[]{"config.json","remote.json"})files.put(n,Files.readAllBytes(new File(TvConfig.dir(context),n).toPath()));
  Object s=session();select(s,0);int refresh=HomeData.changes;apply(s);check(HomeData.changes==refresh+1,"Apply triggers existing settingsChanged refresh exactly once");check(Prefs.theme().equals("dark")&&Prefs.focusGlow(),"Apply uses actual Prefs setters for dark + glow");
  Prefs.init(new TestContext(root));check(Prefs.theme().equals("dark")&&Prefs.focusGlow(),"allowed keys persist across new preference instance");same(before,snapshot(),true);
  for(String phase:new String[]{"before","after"}){org.json.JSONObject receipt=new org.json.JSONObject();Map<String,byte[]> values=phase.equals("before")?before:snapshot();for(String k:values.keySet())receipt.put(k,java.util.Base64.getEncoder().encodeToString(values.get(k)));Files.write(new File(root,"preferences-"+phase+".json").toPath(),receipt.toString(2).getBytes(StandardCharsets.UTF_8));}
  // Exercise the remaining named looks too, retaining the complete nonvisual snapshot after every Apply.
  select(s,1);apply(s);check(Prefs.theme().equals("light")&&!Prefs.focusGlow(),"Quiet daylight maps to light/off");same(before,snapshot(),true);
  select(s,2);apply(s);check(Prefs.theme().equals("auto")&&Prefs.focusGlow(),"Automatic glow maps to auto/on");same(before,snapshot(),true);
  check(Arrays.equals(remote,Files.readAllBytes(new File(root,"remote-keys.txt").toPath())),"remote bindings byte-identical");for(String n:files.keySet())check(Arrays.equals(files.get(n),Files.readAllBytes(new File(TvConfig.dir(context),n).toPath())),"config files untouched");
 }
 static void cancelTest()throws Exception{
  Object s=session();byte[] before=disk();int version=Prefs.version;
  for(int i=0;i<4;i++){select(s,i);check(Arrays.equals(before,disk())&&version==Prefs.version,"preview never writes disk/version");invoke(s,"cancel");check(Arrays.equals(before,disk()),"Cancel never persists");}
 }
 static void restoreTest()throws Exception{
  Object s=session();int version=Prefs.version;select(s,3);apply(s);check(version==Prefs.version,"already matching restore no-op");
  select(s,0);apply(s);select(s,1);apply(s);select(s,3);apply(s);check(Prefs.theme().equals("light")&&!Prefs.focusGlow(),"restore returns opening values, not last applied look");
  version=Prefs.version;apply(s);check(version==Prefs.version,"repeat Apply no-op");
 }
 static void unknownTest()throws Exception{
  for(String raw:new String[]{"","future-theme"}){
   Prefs.setTheme(raw);Object s=session();select(s,0);invoke(s,"cancel");check(raw.equals(context.getSharedPreferences("settings",0).getString("theme",null)),"Cancel retains unknown raw theme");
   select(s,0);apply(s);select(s,3);apply(s);check(raw.equals(context.getSharedPreferences("settings",0).getString("theme",null)),"restore must not invent auto for empty/unknown theme");
  }
  context.getSharedPreferences("settings",0).edit().remove("theme").apply();Object s=session();select(s,0);apply(s);select(s,3);apply(s);check(!context.getSharedPreferences("settings",0).getAll().containsKey("theme"),"restore missing theme through existing nullable setter");
 }
 static SettingsActivity activity;static SettingsActivity.SettingsView view()throws Exception{
  Prefs.setLanguage("en");activity=new SettingsActivity();activity.base=context;SettingsActivity.SettingsView v=new SettingsActivity.SettingsView(activity);set(activity,"view",v);set(v,"recs",new org.json.JSONObject());return v;
 }
 static void routeTest()throws Exception{
  SettingsActivity.SettingsView v=view();check((Integer)invoke(v,"rowCount")==10,"append preset entry without replacing existing rows");
  String[] old={"Screensaver, preview","Home Settings","Shelf","Remote Buttons","Services","TMDB account","TV Settings","Refresh picks","Remote help"};for(int i=0;i<old.length;i++)check(((String)call(v.getClass(),v,"rowText",new Class<?>[]{int.class},i)).startsWith(old[i]),"existing index "+i);
  for(int i=0;i<12;i++)key(v,20);check((Integer)get(v,"focus")==9,"D-pad reaches and bounds new row");Spoken spoken=(Spoken)get(v,"spoken");List<Integer> ids=new ArrayList<>();spoken.source.items(ids);check(ids.size()==10&&spoken.source.text(10).equals("Visual presets"),"spoken preset row");
  set(v,"k",1f);for(String n:new String[]{"rowLabel","rowValue","header","version","white","shadow"})set(v,n,new Paint());set(v,"notice",new android.text.TextPaint());Canvas c=new Canvas();call(v.getClass(),v,"drawMain",new Class<?>[]{Canvas.class},c);for(float y:c.textY)check(y<=1000,"ten rows/footer fit safe area");
  for(int i=0;i<10;i++){RectF box=(RectF)call(v.getClass(),v,"rowBox",new Class<?>[]{int.class},i);check(box.bottom<=1000,"all spoken bounds fit");}
  spoken.source.focus(10);spoken.source.click(10);check(AlertDialog.last.labels.length==4,"spoken click opens 3 presets + restore");
 }
 static void dialogTest()throws Exception{
  SettingsActivity.SettingsView v=view();for(int i=0;i<9;i++)key(v,20);byte[] before=disk();key(v,23);AlertDialog.Builder list=AlertDialog.last;
  check(list.labels.length==4&&list.labels[3].toString().equals("Restore my previous look"),"short preset list + captured restore");list.choose(0);AlertDialog.Builder preview=AlertDialog.last;
  check("Apply".contentEquals(preview.positiveText)&&"Cancel".contentEquals(preview.negativeText),"explicit Apply and Cancel");check(preview.message.toString().contains("apps, layout")&&preview.message.toString().contains("network"),"honest look-only copy");check(Arrays.equals(before,disk()),"opening preview no persistence");preview.pressNegative();check(Arrays.equals(before,disk()),"native Cancel no persistence");
  AlertDialog.last.choose(0);AlertDialog.last.dialog.cancel();check(Arrays.equals(before,disk()),"native Back no persistence");
  AlertDialog.last.choose(0);AlertDialog.last.pressPositive();check(Prefs.theme().equals("dark")&&Prefs.focusGlow(),"UI Apply reaches production setters");
  AlertDialog.last.choose(3);AlertDialog.last.pressPositive();check(Prefs.theme().equals("light")&&!Prefs.focusGlow(),"same open session restores captured look");
  AlertDialog.last.choose(0);AlertDialog.Builder open=AlertDialog.last;activity.onPause();check(open.dialog.dismissed,"pause closes preview without Apply");check(Prefs.theme().equals("light")&&!Prefs.focusGlow(),"pause cancels");check((Integer)get(v,"focus")==9,"dialog leaves main focus intact");
 }
 static void renderTest()throws Exception{
  Object s=session();Class<?> preview=Class.forName("io.cleanyourtv.ui.VisualPresets$Preview");java.lang.reflect.Constructor<?> ctor=preview.getDeclaredConstructor(Context.class,model());ctor.setAccessible(true);
  byte[] before=disk();select(s,0);Object p=ctor.newInstance(context,s);call(preview,p,"onSizeChanged",new Class<?>[]{int.class,int.class,int.class,int.class},600,240,0,0);Canvas dark=new Canvas();call(preview,p,"onDraw",new Class<?>[]{Canvas.class},dark);int allocations=Bitmap.allocations;
  select(s,1);p=ctor.newInstance(context,s);call(preview,p,"onSizeChanged",new Class<?>[]{int.class,int.class,int.class,int.class},600,240,0,0);Canvas light=new Canvas();call(preview,p,"onDraw",new Class<?>[]{Canvas.class},light);
  check(!dark.colors.equals(light.colors),"actual preview render changes theme colors");check(allocations>0&&Bitmap.allocations==allocations,"glow-on renders actual halo masks, glow-off does not");check(Arrays.equals(before,disk()),"render never persists");
 }
 static void roundtripTest()throws Exception{
  java.nio.file.Path p=new File(TvConfig.dir(context),"config.json").toPath();for(String theme:new String[]{"auto","light","dark"}){Files.write(p,("{\"theme\":\""+theme+"\",\"focus_glow\":"+theme.equals("dark")+"}").getBytes(StandardCharsets.UTF_8));check(TvConfig.apply(context),"existing TvConfig accepts allowed keys");Prefs.init(new TestContext(root));check(Prefs.theme().equals(theme)&&Prefs.focusGlow()==theme.equals("dark"),"existing persistence roundtrip");}
 }
 public static void main(String[] args)throws Exception{
  root=new File(args[1]);init(root);context=new TestContext(root);seed();switch(args[0]){case "apply":applyTest();break;case "cancel":cancelTest();break;case "restore":restoreTest();break;case "unknown":unknownTest();break;case "route":routeTest();break;case "dialog":dialogTest();break;case "render":renderTest();break;case "roundtrip":roundtripTest();break;default:throw new AssertionError(args[0]);}System.out.println("PASS "+args[0]);
 }
}
