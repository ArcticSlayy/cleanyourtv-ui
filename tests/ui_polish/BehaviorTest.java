package io.cleanyourtv.ui;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
public final class BehaviorTest {
 static Object call(Class<?> type, Object receiver, String name, Class<?>[] types, Object... args) throws Exception {
  Method m;
  try {m=type.getDeclaredMethod(name,types);} catch(NoSuchMethodException e){throw new AssertionError("Missing production behavior: "+type.getSimpleName()+"."+name,e);}
  m.setAccessible(true);
  try{return m.invoke(receiver,args);}catch(InvocationTargetException e){throw new AssertionError(e.getCause());}
 }
 static Object pref(String name) throws Exception {return call(Prefs.class,null,name,new Class<?>[0]);}
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void init(File dir) throws Exception {
  if(dir.exists())try(java.util.stream.Stream<Path> s=Files.walk(dir.toPath())){s.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException e){throw new UncheckedIOException(e);}});}
  Prefs.init(new TestContext(dir));
 }
 static void glowPersistence(File dir) throws Exception {
  init(dir);
  check(Boolean.FALSE.equals(pref("focusGlow")),"focus glow must default OFF");
  int version=Prefs.version;
  call(Prefs.class,null,"setFocusGlow",new Class<?>[]{boolean.class},true);
  check(Prefs.version>version,"change must invalidate preferences consumers");
  Prefs.init(new TestContext(dir));
  check(Boolean.TRUE.equals(pref("focusGlow")),"ON must survive a fresh preferences instance");
  call(Prefs.class,null,"setFocusGlow",new Class<?>[]{boolean.class},false);
  Prefs.init(new TestContext(dir));
  check(Boolean.FALSE.equals(pref("focusGlow")),"OFF must persist too");
 }
 static void configGlow(File dir) throws Exception {
  init(dir); TestContext c=new TestContext(dir);
  File pushed=TvConfig.dir(c); pushed.mkdirs(); Path config=new File(pushed,"config.json").toPath();
  Files.write(config,"{\"focus_glow\":true}".getBytes("UTF-8"));
  check(TvConfig.apply(c),"valid glow config must apply");
  check(Boolean.TRUE.equals(pref("focusGlow")),"config must enable glow");
  check(!TvConfig.apply(c),"unchanged config is applied only once");
  for(String bad:new String[]{"\"false\"","0","null","[]","{}"}) {
   Files.write(config,("{\"focus_glow\":"+bad+"}").getBytes("UTF-8"));
   check(!TvConfig.apply(c),"malformed glow type must reject: "+bad);
   check(Boolean.TRUE.equals(pref("focusGlow")),"bad config must not flip the switch");
  }
  Files.write(config,"{\"focus_glow\":false}".getBytes("UTF-8"));
  check(TvConfig.apply(c),"false is valid");
  check(Boolean.FALSE.equals(pref("focusGlow")),"config must disable glow");
 }
 static void glowDraw(File dir) throws Exception {
  init(dir); Class<?> glow;
  try {glow=Class.forName("io.cleanyourtv.ui.FocusGlow");} catch(ClassNotFoundException e){throw new AssertionError("Missing production focus-glow renderer",e);}
  java.lang.reflect.Constructor<?> ctor=glow.getDeclaredConstructor(); ctor.setAccessible(true); Object renderer=ctor.newInstance();
  android.graphics.Canvas canvas=new android.graphics.Canvas();
  android.graphics.RectF rect=new android.graphics.RectF(0,0,210,126);
  Class<?>[] sig={android.graphics.Canvas.class,android.graphics.RectF.class,float.class,float.class,float.class};
  call(glow,renderer,"draw",sig,canvas,rect,22f,1f,1f);
  check(canvas.draws==0 && android.graphics.Bitmap.allocations==0,"OFF must add no drawing or masks");
  Prefs.setFocusGlow(true);
  call(glow,renderer,"draw",sig,canvas,rect,22f,1f,1f);
  check(canvas.draws>0 && android.graphics.Bitmap.allocations>0,"ON draws cached halo masks even on modern SDK");
  int masks=android.graphics.Bitmap.allocations, draws=canvas.draws;
  call(glow,renderer,"draw",sig,canvas,rect,22f,1f,1f);
  check(android.graphics.Bitmap.allocations==masks,"same shape must reuse masks");
  check(canvas.draws>draws,"cached masks still draw; not zero cost");
  draws=canvas.draws;
  call(glow,renderer,"draw",sig,canvas,rect,22f,0f,1f);
  check(canvas.draws==draws,"unfocused shapes do not glow");
  Prefs.setFocusGlow(false);
  call(glow,renderer,"draw",sig,canvas,rect,22f,1f,1f);
  check(canvas.draws==draws,"turning OFF restores baseline draw behavior");
 }
 static Object allocate(Class<?> type) throws Exception {
  Class<?> unsafe=Class.forName("sun.misc.Unsafe");
  Field field=unsafe.getDeclaredField("theUnsafe"); field.setAccessible(true);
  return unsafe.getMethod("allocateInstance",Class.class).invoke(field.get(null),type);
 }
 static void set(Object obj,String name,Object value) throws Exception {
  Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
 }
 static Object get(Object obj,String name) throws Exception {
  Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
 }
 static Object invoke(Object obj,String method) throws Exception {return call(obj.getClass(),obj,method,new Class<?>[0]);}
 static void adjust(Object view,int row) throws Exception {set(view,"focus",row);call(view.getClass(),view,"adjust",new Class<?>[]{int.class},1);}
 static void settingsGlow(File dir) throws Exception {
  init(dir); android.view.View.testContext=new TestContext(dir);
  Object view=allocate(SettingsActivity.SettingsView.class); set(view,"cityStatus","");set(view,"screen",2);
  String[] labels=(String[])invoke(view,"settingLabels");
  int glow=Arrays.asList(labels).indexOf("Focus glow");
  check(glow>=0,"Home Settings needs an obvious Focus glow toggle");
  String[] values=(String[])invoke(view,"settingValues");check(values.length==labels.length,"labels and values align");
  check(values[glow].equals("Off"),"glow row defaults Off");
  adjust(view,glow);check(Prefs.focusGlow(),"OK/arrow toggles real preference");
  adjust(view,glow);check(!Prefs.focusGlow(),"toggle returns to Off");
  int weather=Arrays.asList(labels).indexOf("Weather widget"), city=Arrays.asList(labels).indexOf("City");
  adjust(view,weather);check(!Prefs.weather(),"weather row must still toggle weather");
  Prefs.setCity("Test City","1","2");adjust(view,city);check(Prefs.city().equals("Test City"),"arrow on city must not alter coins");
  int quotes=Arrays.asList(labels).indexOf("Quotes widget"), coin=Arrays.asList(labels).indexOf("Bitcoin");
  adjust(view,quotes);adjust(view,coin);check(Prefs.coin(0),"coins stay locked while quotes are off");
  adjust(view,quotes);adjust(view,coin);check(!Prefs.coin(0),"Bitcoin row maps to coin zero");
  for(String lang:new String[]{"en","pt","es","de","ru"}) {
   Prefs.setLanguage(lang);labels=(String[])invoke(view,"settingLabels");values=(String[])invoke(view,"settingValues");
   check(labels.length==values.length,"locale rows align: "+lang);
   check(!labels[glow].equals("Focus glow")||lang.equals("en"),"glow label translated: "+lang);
   set(view,"focusBox",new android.graphics.RectF());set(view,"k",1f);
   android.graphics.RectF box=(android.graphics.RectF)call(view.getClass(),view,"rowBox",new Class<?>[]{int.class},labels.length-1);
   check(box.bottom<=1000,"all rows must fit the TV safe area: "+box.bottom);
  }
 }
 static void settingsCity(File dir) throws Exception {
  init(dir);android.view.View.testContext=new TestContext(dir);Object view=allocate(SettingsActivity.SettingsView.class);
  set(view,"cityStatus","");set(view,"spoken",new Spoken());set(view,"screen",4);set(view,"pickFor",0);
  Class<?>[] key={android.view.KeyEvent.class};
  call(view.getClass(),view,"onKey",key,new android.view.KeyEvent(0,4));
  call(view.getClass(),view,"onKey",key,new android.view.KeyEvent(1,4));
  String[] labels=(String[])invoke(view,"settingLabels");
  check(labels[(Integer)get(view,"focus")].equals("City")&&(Integer)get(view,"screen")==2,"city picker Back restores the correct row");
  set(view,"screen",4);set(view,"focus",0);set(view,"cities",Collections.singletonList(new String[]{"Result","Chosen City","1","2"}));
  Spring[] pop=new Spring[12];for(int i=0;i<pop.length;i++)pop[i]=new Spring(.3f,.9f,0);set(view,"pop",pop);
  invoke(view,"activate");check(Prefs.city().equals("Chosen City"),"city picker selection still persists");
  check(labels[(Integer)get(view,"focus")].equals("City"),"selection returns to City, not a new toggle");
  Prefs.setCurrency("USD");labels=(String[])invoke(view,"settingLabels");
  check(labels.length==12&&labels[3].equals("Clock format")&&labels[labels.length-1].equals("Solana"),"non-BRL rows include upstream clock and keep coins aligned");
  check(((String[])invoke(view,"settingValues")).length==labels.length,"non-BRL values align");
 }
 static void sportsToggle(File dir) throws Exception {
  init(dir); TestContext c=new TestContext(dir); android.view.View.testContext=c;
  check(Boolean.FALSE.equals(pref("showSports")),"Sports defaults OFF upstream");
  Object view=allocate(SettingsActivity.SettingsView.class);set(view,"cityStatus","");set(view,"screen",2);
  String[] labels=(String[])invoke(view,"settingLabels");int row=Arrays.asList(labels).indexOf("Sports shortcut");
  check(row>=0,"Sports must have a named Settings toggle");
  adjust(view,row);Prefs.init(new TestContext(dir));check(Boolean.TRUE.equals(pref("showSports")),"Sports ON persists");
  adjust(view,row);Prefs.init(new TestContext(dir));check(Boolean.FALSE.equals(pref("showSports")),"Sports OFF persists");
  File pushed=TvConfig.dir(c);pushed.mkdirs();Path config=new File(pushed,"config.json").toPath();
  Files.write(config,"{\"show_sports\":true}".getBytes("UTF-8"));
  check(TvConfig.apply(c)&&Boolean.TRUE.equals(pref("showSports")),"config enables Sports");
  for(String bad:new String[]{"\"false\"","0","null","[]","{}"}) {
   Files.write(config,("{\"show_sports\":"+bad+"}").getBytes("UTF-8"));
   check(!TvConfig.apply(c),"Sports must reject malformed boolean");
   check(Boolean.TRUE.equals(pref("showSports")),"bad config leaves Sports unchanged");
  }
  for(String lang:new String[]{"en","pt","es","de","ru"}) {
   Prefs.setLanguage(lang);labels=(String[])invoke(view,"settingLabels");
   check(!labels[row].equals("Sports shortcut")||lang.equals("en"),"Sports settings label translated: "+lang);
  }
 }
 static List<?> sportsItems() throws Exception {
  Class<?> model;
  try {model=Class.forName("io.cleanyourtv.ui.SportsConfig");} catch(ClassNotFoundException e){throw new AssertionError("Missing Sports shortcut model",e);}
  return (List<?>)call(model,null,"items",new Class<?>[]{String.class},pref("sportsItems"));
 }
 static void sportsConfig(File dir) throws Exception {
  init(dir);List<?> defaults=sportsItems();check(defaults.size()==4,"four generic defaults, not a claimed live guide");
  for(Object it:defaults) {check(TvConfig.validPackage((String)get(it,"action")),"defaults are apps, never private inputs/URLs");check(!((String)get(it,"label")).isEmpty(),"English labels required");}
  TestContext c=new TestContext(dir);File pushed=TvConfig.dir(c);pushed.mkdirs();Path config=new File(pushed,"config.json").toPath();
  String valid="[{\"label\":\"Dish / HDMI\",\"action\":\"input:com.example.input/.Service/HDMI1\"},{\"label\":\"Player\",\"action\":\"com.example.player\"}]";
  Files.write(config,("{\"sports_items\":"+valid+"}").getBytes("UTF-8"));
  check(TvConfig.apply(c),"safe Sports config applies");Prefs.init(new TestContext(dir));
  List<?> items=sportsItems();check(items.size()==2,"configured list replaces generic defaults");
  check(get(items.get(0),"action").equals("input:com.example.input/.Service/HDMI1"),"input token preserved exactly");
  String saved=(String)pref("sportsItems");
  for(String bad:new String[]{"null","{}","[7]","[{\"label\":7,\"action\":\"com.example.app\"}]","[{\"label\":\"\",\"action\":\"com.example.app\"}]",
    "[{\"label\":\"URL\",\"action\":\"https://example.org/live\"}]","[{\"label\":\"Intent\",\"action\":\"intent:#Intent;end\"}]",
    "[{\"label\":\"Shell\",\"action\":\"am start com.example.app\"}]","[{\"label\":\"Wrong\",\"action\":\"home\"}]",
    "[{\"label\":\"Wrong\",\"action\":\"tmdb:explore\"}]","[{\"label\":\"Wrong\",\"action\":\"input:bad input\"}]"}) {
   Files.write(config,("{\"sports_items\":"+bad+"}").getBytes("UTF-8"));check(!TvConfig.apply(c),"reject unsafe/malformed Sports items: "+bad);
   check(saved.equals(pref("sportsItems")),"invalid list must not replace saved items");
  }
  Files.write(config,"{\"sports_items\":[]}".getBytes("UTF-8"));
  check(TvConfig.apply(c)&&sportsItems().isEmpty(),"explicit empty list stays empty, not defaults");
  Files.write(config,"{\"weather\":false}".getBytes("UTF-8"));TvConfig.apply(c);
  check(sportsItems().isEmpty(),"omitting sports_items preserves the user's list");
 }
 static void sportsTargets(File dir) throws Exception {
  init(dir); TestContext c=new TestContext(dir);Class<?> targets;
  try {targets=Class.forName("io.cleanyourtv.ui.SportsTargets");}catch(ClassNotFoundException e){throw new AssertionError("Missing safe Sports target routing",e);}
  Class<?>[] ctx={android.content.Context.class};
  check(((List<?>)call(targets,null,"available",ctx,c)).isEmpty(),"missing apps filtered");
  c.pm.leanback.add("com.peacocktv.peacockandroid");c.pm.mobile.add("com.stremio.one");
  List<?> available=(List<?>)call(targets,null,"available",ctx,c);check(available.size()==2,"only installed launchable apps shown");
  Object item=available.get(1);Class<?>[] launch={android.content.Context.class,item.getClass()};
  check(Boolean.TRUE.equals(call(targets,null,"open",launch,c,item)),"app opens");
  check(c.started.get(0).pkg.equals("com.stremio.one"),"Stremio opens its app, not an unverified sports deep link");
  c.denyStart=true;check(Boolean.FALSE.equals(call(targets,null,"open",launch,c,item)),"launch denial handled honestly");c.denyStart=false;
  Prefs.setSportsItems("[{\"label\":\"Dish / HDMI\",\"action\":\"input:com.example.input/.Service/HDMI1\"}]");
  check(((List<?>)call(targets,null,"available",ctx,c)).isEmpty(),"unknown input filtered");
  String id="com.example.input/.Service/HDMI1";c.tv.inputs.put(id,new android.media.tv.TvInputInfo());
  available=(List<?>)call(targets,null,"available",ctx,c);check(available.size()==1,"known connected passthrough input shown");
  check(Boolean.TRUE.equals(call(targets,null,"open",launch,c,available.get(0))),"input opens via existing RemoteKeys route");
  check(id.equals(android.media.tv.TvContract.lastInputId),"exact input passed to Android passthrough contract");
  c.tv.state=2;check(((List<?>)call(targets,null,"available",ctx,c)).isEmpty(),"disconnected input filtered");
  c.tv.state=0;c.pm.resolvable=false;check(((List<?>)call(targets,null,"available",ctx,c)).isEmpty(),"no input handler means unavailable");
 }
 static Object home(File dir) throws Exception {
  init(dir);android.view.View.testContext=new TestContext(dir);Object view=allocate(HomeView.class);
  for(String name:new String[]{"shelf","drawerItems","others","cards","lightButtons"})set(view,name,new ArrayList<>());
  for(String name:new String[]{"tileFocus","drawerFocus","statusFocus","cardFocus","gridFocus"})set(view,name,new Spring[0]);
  Spring[] top=new Spring[7];for(int i=0;i<top.length;i++)top[i]=new Spring(.26f,.85f,0);set(view,"topFocus",top);
  set(view,"heroFocus",new Spring(.28f,.85f,0));set(view,"spoken",new Spoken());set(view,"click",new Click());
  set(view,"lightButtons",Arrays.asList(null,null,null));
  return view;
 }
 static List<Integer> a11y(Object view) throws Exception {
  List<Integer> out=new ArrayList<>();call(view.getClass(),view,"a11yItems",new Class<?>[]{List.class},out);return out;
 }
 static void sportsHome(File dir) throws Exception {
  Object view=home(dir);Recs.key=true;
  check(a11y(view).equals(Arrays.asList(4001,4002,4003,4004,4005,4006)),"OFF preserves baseline top row");
  Prefs.setShowSports(true);
  check(a11y(view).equals(Arrays.asList(4001,4002,4003,4007,4004,4005,4006)),"Sports follows Shows, before icon buttons");
  check(call(view.getClass(),view,"a11yText",new Class<?>[]{int.class},4007).equals("Sports shortcuts"),"English accessibility label");
  set(view,"zone",4);set(view,"topIndex",2);set(view,"tab",2);
  call(view.getClass(),view,"moveLight",new Class<?>[]{int.class,int.class},1,0);
  check((Integer)get(view,"topIndex")==6 && (Integer)get(view,"tab")==2,"Right from Shows focuses Sports without fetching another catalog");
  invoke(view,"activate");check(android.view.View.testContext.started.size()==1,"Sports activates once");
  check(android.view.View.testContext.started.get(0).className.equals("io.cleanyourtv.ui.SportsActivity"),"Sports opens internal hub, not network/deep link");
  call(view.getClass(),view,"moveLight",new Class<?>[]{int.class,int.class},1,0);check((Integer)get(view,"topIndex")==3,"Right reaches existing Explore icon");
  call(view.getClass(),view,"moveLight",new Class<?>[]{int.class,int.class},-1,0);check((Integer)get(view,"topIndex")==6,"Left returns to Sports");
  Recs.key=false;check(a11y(view).equals(Arrays.asList(4007,4004,4005,4006)),"Sports remains obvious without a TMDB key");
  set(view,"shelf",Arrays.asList((Object)null));set(view,"zone",2);
  call(view.getClass(),view,"moveLight",new Class<?>[]{int.class,int.class},0,-1);check((Integer)get(view,"topIndex")==6,"Up from shelf reaches Sports without picks");
  Prefs.setShowSports(false);set(view,"shelf",new ArrayList<>());check(a11y(view).equals(Arrays.asList(4004,4005,4006)),"disabling Sports removes its a11y node");
 }
 static void sportsHub(File dir) throws Exception {
  init(dir);Class<?> hub;
  try {hub=Class.forName("io.cleanyourtv.ui.SportsActivity");}catch(ClassNotFoundException e){throw new AssertionError("Missing native Sports hub",e);}
  Field loaded=Ui.class.getDeclaredField("loaded");loaded.setAccessible(true);loaded.set(null,true);
  android.app.Activity a=(android.app.Activity)hub.getDeclaredConstructor().newInstance();a.base=new TestContext(dir);
  call(hub,a,"onCreate",new Class<?>[]{android.os.Bundle.class},(Object)null);
  call(hub,a,"onResume",new Class<?>[0]);check(a.finished,"disabled hub fails closed");
  Prefs.setShowSports(true);a=(android.app.Activity)hub.getDeclaredConstructor().newInstance();a.base=new TestContext(dir);
  call(hub,a,"onCreate",new Class<?>[]{android.os.Bundle.class},(Object)null);call(hub,a,"onResume",new Class<?>[0]);
  android.widget.LinearLayout list=(android.widget.LinearLayout)get(a,"list");
  String text="";for(android.view.View v:list.children)if(v instanceof android.widget.TextView)text+=((android.widget.TextView)v).getText()+"\n";
  check(text.contains("Sports")&&text.contains("Shortcuts only")&&text.contains("No configured apps"),"honest English empty state and disclaimer");
  check(a.started.isEmpty(),"no autoplay on opening hub");
  a.pm.leanback.add("com.peacocktv.peacockandroid");call(hub,a,"onResume",new Class<?>[0]);
  android.view.View card=null,back=null;
  for(android.view.View v:list.children)if(v instanceof android.widget.TextView){String t=((android.widget.TextView)v).getText().toString();if(t.startsWith("Peacock"))card=v;if(t.equals("Back to Home"))back=v;}
  check(card!=null&&card.isFocusable(),"installed app becomes a remote-focusable card");
  check(back!=null&&back.isFocusable(),"empty or full hub always has a safe Back exit");
  card.performClick();check(a.started.size()==1,"explicit click launches once");
  back.performClick();check(a.finished,"Back returns to caller, never replaces stock Home");
 }
 static HomeView frameHome(File dir) throws Exception {
  HomeView view=(HomeView)home(dir);set(view,"running",true);set(view,"toasts",new ArrayDeque<>());
  for(String name:new String[]{"drawer","sheet","scroll"})set(view,name,new Spring(.38f,.9f,0));
  for(String name:new String[]{"sky","heroLayer","status","platter","tiles","drawerLayer","sheetLayer","toastLayer"})set(view,name,allocate(Class.forName("io.cleanyourtv.ui.HomeView$Layer")));
  set(view,"scene",new Scene());set(view,"neutralGlassPx",new int[1]);set(view,"neutralFrostPx",new int[1]);
  set(view,"data",new HomeData());set(view,"recs",new Recs());set(view,"handler",new android.os.Handler());
  return view;
 }
 static android.view.Choreographer frame(HomeView view) {
  android.view.Choreographer frames=android.view.Choreographer.getInstance();frames.reset();view.doFrame(1000000000L);return frames;
 }
 static void stationaryOverlay(File dir) throws Exception {
  HomeView view=frameHome(dir);
  for(boolean drawer:new boolean[]{false,true})for(boolean sheet:new boolean[]{false,true}) {
   set(view,"drawerOpen",drawer);((Spring)get(view,"drawer")).snap(drawer?1:0);
   set(view,"sheetOpen",sheet);((Spring)get(view,"sheet")).snap(sheet?1:0);
   android.view.Choreographer frames=frame(view);
   check(frames.immediate==0,"stationary drawer="+drawer+", sheet="+sheet+" must not keep vsync busy");
   check(frames.delayed==1&&frames.delay==1000,"keep low-rate clock wakeup");
   check((Boolean)get(view,"idle"),"stationary overlays must be wakeable");
  }
 }
 static void frameWakeups(File dir) throws Exception {
  HomeView view=frameHome(dir);android.view.Choreographer frames;
  for(String name:new String[]{"drawer","sheet","scroll","heroFocus"}) {
   Spring spring=(Spring)get(view,name);spring.target=1;frames=frame(view);
   check(frames.immediate==1&&frames.delayed==0,"active spring continues: "+name);spring.snap(0);
  }
  for(String name:new String[]{"tileFocus","statusFocus","drawerFocus","gridFocus","topFocus","cardFocus"}) {
   Spring spring=new Spring(.3f,.9f,0);spring.target=1;set(view,name,new Spring[]{spring});
   check(frame(view).immediate==1,"active focus continues: "+name);spring.snap(0);
  }
  for(String name:new String[]{"heroFadeAt","bgFadeAt","nightAt"}) {
   set(view,name,android.os.SystemClock.now-100);check(frame(view).immediate==1,"active fade continues: "+name);set(view,name,0L);
  }
  set(view,"toast",allocate(android.text.StaticLayout.class));set(view,"toastAt",android.os.SystemClock.now);
  check(frame(view).immediate==1,"toast fade continues");
  set(view,"toastAt",android.os.SystemClock.now-1000);check(frame(view).immediate==1,"pending toast dismissal retained");
  set(view,"toastAt",android.os.SystemClock.now-7000);check(frame(view).delayed==1,"expired toast lets loop idle");
  set(view,"clockPaint",new android.graphics.Paint());set(view,"clockMinute",-1L);frame(view);
  check(!((String)get(view,"clockText")).isEmpty(),"clock refreshes on an idle callback");
  frames=android.view.Choreographer.getInstance();frames.reset();set(view,"idle",true);
  invoke(view,"wake");check(frames.removed==1&&frames.immediate==1,"wake replaces delayed clock callback");
  invoke(view,"wake");check(frames.immediate==1,"repeated wake does not duplicate callbacks");
  set(view,"idle",true);frames.reset();Recs.key=false;
  call(view.getClass(),view,"a11yFocus",new Class<?>[]{int.class},4004);
  check(frames.immediate==1,"accessibility focus wakes idle Home");
  invoke(view,"pause");check(!(Boolean)get(view,"running"),"pause stops running");frames.reset();invoke(view,"wake");view.doFrame(2000000000L);
  check(frames.immediate==0&&frames.delayed==0,"pause blocks frames and wakeups");
 }
 static org.json.JSONArray shortcut(String label) throws Exception {
  return new org.json.JSONArray().put(new org.json.JSONObject().put("label",label).put("action","com.example.player"));
 }
 static void sportsBounds(File dir) throws Exception {
  init(dir);
  for(String label:new String[]{"a\nb\nc","a\tb","a\u202Eb",String.join("",Collections.nCopies(49,"a"))}) {
   boolean rejected=false;try {SportsConfig.parse(shortcut(label));}catch(org.json.JSONException e){rejected=true;}
   check(rejected,"reject control/bidi/oversize label");
  }
  check(SportsConfig.parse(shortcut(String.join("",Collections.nCopies(48,"a")))).size()==1,"48-char label allowed");
  org.json.JSONArray many=new org.json.JSONArray();
  for(int i=0;i<12;i++)many.put(new org.json.JSONObject().put("label","Player "+i).put("action","com.example.player"+i));
  check(SportsConfig.parse(many).size()==12,"12 items allowed");
  many.put(new org.json.JSONObject().put("label","Extra").put("action","com.example.extra"));
  boolean rejected=false;try{SportsConfig.parse(many);}catch(org.json.JSONException e){rejected=true;}check(rejected,"bounded at 12");
  org.json.JSONArray duplicate=shortcut("Player");duplicate.put(duplicate.get(0));
  rejected=false;try{SportsConfig.parse(duplicate);}catch(org.json.JSONException e){rejected=true;}check(rejected,"duplicate actions rejected");
  check(SportsConfig.items("not JSON").isEmpty(),"corrupt stored config fails closed");
 }
 static void frameLifecycle(File dir) throws Exception {
  HomeView view=frameHome(dir);invoke(view,"pause");
  // reload() crosses the async package-discovery boundary. Capture, never execute that I/O job here.
  java.util.concurrent.ExecutorService queue=new java.util.concurrent.AbstractExecutorService(){
   public void execute(Runnable r){}public void shutdown(){}public List<Runnable> shutdownNow(){return Collections.emptyList();}
   public boolean isShutdown(){return false;}public boolean isTerminated(){return false;}public boolean awaitTermination(long n,java.util.concurrent.TimeUnit t){return false;}
  };
  Class<?> u=Class.forName("sun.misc.Unsafe");Field uf=u.getDeclaredField("theUnsafe");uf.setAccessible(true);Object unsafe=uf.get(null);
  Field loader=HomeView.class.getDeclaredField("LOADER");
  Object owner=u.getMethod("staticFieldBase",Field.class).invoke(unsafe,loader);
  long offset=(Long)u.getMethod("staticFieldOffset",Field.class).invoke(unsafe,loader);
  u.getMethod("putObject",Object.class,long.class,Object.class).invoke(unsafe,owner,offset,queue);
  android.view.Choreographer frames=android.view.Choreographer.getInstance();frames.reset();
  invoke(view,"resume");check((Boolean)get(view,"running")&&frames.immediate==1,"resume schedules a fresh frame");
  invoke(view,"resume");check(frames.immediate==1,"second resume does not duplicate frames");
  set(view,"idle",true);frames.reset();((HomeView)view).onData();check(frames.immediate==1,"data callback wakes idle Home");
  set(view,"gridDirty",true);android.view.View sheet=(android.view.View)get(view,"sheetLayer");int before=sheet.invalidations;
  frame(view);check(sheet.invalidations==before+1,"dirty stationary sheet redraws once");
  invoke(view,"pause");frames.reset();view.doFrame(2000000000L);check(frames.immediate==0&&frames.delayed==0,"pause removes all scheduling");
 }
 static final class CaptionRecording extends Recording {
  int draws;float alpha,translation;
  android.graphics.Canvas beginRecording(int w,int h){return new android.graphics.Canvas();}void endRecording(){}void setPosition(int l,int t,int r,int b){}void setUseCompositingLayer(boolean b,android.graphics.Paint p){}void setAlpha(float a){alpha=a;}void setTranslationX(float x){}void setTranslationY(float y){translation=y;}void draw(android.graphics.Canvas c){draws++;}
 }
 static void reduceMotion(File dir) throws Exception {
  init(dir);
  check(Boolean.FALSE.equals(pref("reduceMotion")),"motion defaults unchanged");
  Spring a=new Spring(.3f,.85f,0), b=new Spring(.3f,.85f,0);a.target=b.target=1;
  a.step(.016f);call(Spring.class,b,"step",new Class<?>[]{float.class,boolean.class},.016f,false);
  check(Float.floatToIntBits(a.value)==Float.floatToIntBits(b.value),"OFF spring is byte-identical");
  call(Prefs.class,null,"setReduceMotion",new Class<?>[]{boolean.class},true);
  HomeView home=(HomeView)allocate(HomeView.class);
  Spring focus=new Spring(.3f,.85f,0);focus.target=1;
  call(HomeView.class,null,"step",new Class<?>[]{Spring[].class,float.class},new Spring[]{focus},.016f);
  check(focus.value==1&&focus.settled(),"Home focus instantly visible, not erased");
  check((Float)call(HomeView.class,null,"fadeEase",new Class<?>[]{long.class,long.class,float.class},100L,101L,500f)==1f,"Home fades skipped");
  check((Float)call(DreamView.class,null,"fadeIn",new Class<?>[]{long.class,long.class},1L,500L)==1f,"screensaver entrance skipped");
  Object dream=allocate(DreamView.class);Class<?> slide=Class.forName("io.cleanyourtv.ui.DreamView$Slide");Object oldSlide=allocate(slide),newSlide=allocate(slide);CaptionRecording oldCaption=new CaptionRecording(),newCaption=new CaptionRecording();set(oldSlide,"caption",oldCaption);set(newSlide,"caption",newCaption);set(newSlide,"startedAt",100L);set(dream,"current",oldSlide);set(dream,"incoming",newSlide);set(dream,"k",1f);
  call(DreamView.class,dream,"drawCaptions",new Class<?>[]{android.graphics.Canvas.class,long.class},new android.graphics.Canvas(),101L);
  check(oldCaption.draws==0&&newCaption.draws==1&&newCaption.alpha==1&&newCaption.translation==0,"reduced screensaver swaps captions without overlapping outgoing fade");
  String theme=Prefs.theme();boolean glow=Prefs.focusGlow();
  Object view=allocate(SettingsActivity.SettingsView.class);set(view,"screen",0);set(view,"focus",10);
  Spring[] rows=new Spring[16];for(int i=0;i<rows.length;i++)rows[i]=new Spring(.3f,.85f,i==10?1:0);
  set(view,"pop",rows);set(view,"rowRect",new android.graphics.RectF(1000,798,1824,864));set(view,"tmp",new android.graphics.RectF());set(view,"white",new android.graphics.Paint());set(view,"shadow",new android.graphics.Paint());set(view,"k",1f);
  android.graphics.Canvas canvas=new android.graphics.Canvas();call(view.getClass(),view,"drawRowBackground",new Class<?>[]{android.graphics.Canvas.class,int.class},canvas,10);
  check(canvas.draws>0,"Settings selected highlight remains drawn without animation");
  check(Prefs.theme().equals(theme)&&Prefs.focusGlow()==glow,"motion does not alter preset identity");
  check(((String)call(view.getClass(),view,"rowText",new Class<?>[]{int.class},10)).contains("Reduce motion"),"appended Settings row");
  invoke(view,"activate");check(!(Boolean)pref("reduceMotion"),"real Settings activation reverses without restart");
  check((Float)call(DreamView.class,null,"fadeIn",new Class<?>[]{long.class,long.class},1L,500L)<1f,"motion restored live");
  Prefs.init(new TestContext(dir));check(!(Boolean)pref("reduceMotion"),"Off persists");
 }
 public static void main(String[] args) throws Exception {
  if(args[0].equals("reduce_motion")){reduceMotion(new File(args[1]));System.out.println("PASS "+args[0]);return;}
  if(args[0].equals("glow_persistence"))glowPersistence(new File(args[1]));
  else if(args[0].equals("config_glow"))configGlow(new File(args[1]));
  else if(args[0].equals("glow_draw"))glowDraw(new File(args[1]));
  else if(args[0].equals("settings_glow"))settingsGlow(new File(args[1]));
  else if(args[0].equals("sports_toggle"))sportsToggle(new File(args[1]));
  else if(args[0].equals("sports_config"))sportsConfig(new File(args[1]));
  else if(args[0].equals("sports_targets"))sportsTargets(new File(args[1]));
  else if(args[0].equals("sports_home"))sportsHome(new File(args[1]));
  else if(args[0].equals("sports_hub"))sportsHub(new File(args[1]));
  else if(args[0].equals("stationary_overlay"))stationaryOverlay(new File(args[1]));
  else if(args[0].equals("frame_wakeups"))frameWakeups(new File(args[1]));
  else if(args[0].equals("sports_bounds"))sportsBounds(new File(args[1]));
  else if(args[0].equals("settings_city"))settingsCity(new File(args[1]));
  else if(args[0].equals("frame_lifecycle"))frameLifecycle(new File(args[1]));
  else throw new AssertionError("Unknown behavior "+args[0]);
  System.out.println("PASS "+args[0]);
 }
}
