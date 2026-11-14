package io.cleanyourtv.ui;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.provider.Settings;
import android.view.KeyEvent;
import java.io.File;
import java.lang.reflect.*;
import java.util.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Real production classifier and Settings routing, synthetic framework/provider only. */
public final class RemoteHealthTest {
 static final String FULL="io.cleanyourtv.ui/io.cleanyourtv.ui.RemoteKeyService",SHORT="io.cleanyourtv.ui/.RemoteKeyService";
 static Class<?> model() {try{return Class.forName("io.cleanyourtv.ui.RemoteHealth");}catch(ClassNotFoundException e){throw new AssertionError("Missing production read-only remote health model",e);}}
 static String status(Object snapshot) throws Exception {return get(snapshot,"status").toString();}
 static String classify(String master,String enrolled) throws Exception {return status(call(model(),null,"classify",new Class<?>[]{String.class,String.class},master,enrolled));}
 static void expect(String expected,String master,String enrolled) throws Exception {check(expected.equals(classify(master,enrolled)),"expected "+expected+" for observation category");}
 static void key(SettingsActivity.SettingsView v,int code){v.onKey(new KeyEvent(0,code));v.onKey(new KeyEvent(1,code));}
 static SettingsActivity activity;
 static SettingsActivity.SettingsView view(File dir) throws Exception {
  activity=new SettingsActivity();activity.base=new TestContext(dir);
  SettingsActivity.SettingsView v=new SettingsActivity.SettingsView(activity);set(activity,"view",v);
  set(v,"recs",new org.json.JSONObject());return v;
 }
 static void remoteRow(SettingsActivity.SettingsView v) throws Exception {for(int i=0;i<8;i++)key(v,20);check((Integer)get(v,"focus")==8,"missing ninth Remote help row");}
 static AlertDialog.Builder open(SettingsActivity.SettingsView v){key(v,23);check(AlertDialog.last!=null,"ninth row must open a native remote help dialog, not TV Settings");return AlertDialog.last;}
 static void read(File dir) throws Exception {
  Settings.Secure.enrollment=SHORT;Settings.Secure.reads=0;
  Object snapshot=call(model(),null,"read",new Class<?>[]{Context.class},new TestContext(dir));
  check(status(snapshot).equals("ENROLLED_UNVERIFIED"),"successful secure observation reaches actual classifier");
  check(Settings.Secure.reads==2&&Settings.Secure.writes==0,"exactly one master and enrollment read, no writes");
  for(Field f:snapshot.getClass().getDeclaredFields())check(Modifier.isFinal(f.getModifiers())&&f.getType().isEnum(),"immutable category-only snapshot, no raw service list");
 }
 static void denied(File dir) throws Exception {
  for(String name:new String[]{Settings.Secure.ACCESSIBILITY_ENABLED,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES})for(RuntimeException e:new RuntimeException[]{new SecurityException("PRIVATE_OPERAND"),new IllegalStateException("PRIVATE_OPERAND")}){
   Settings.Secure.failKey=name;Settings.Secure.failure=e;
   check(status(call(model(),null,"read",new Class<?>[]{Context.class},new TestContext(dir))).equals("UNAVAILABLE"),"denied/throwing provider must not become enabled");
  }
  check(Settings.Secure.writes==0,"failed reads never repair settings");
 }
 static void route(File dir) throws Exception {
  SettingsActivity.SettingsView v=view(dir);check((Integer)invoke(v,"rowCount")==11,"existing nine rows plus visual presets");
  String[] old={"Screensaver, preview","Home Settings","Shelf","Remote Buttons","Services","TMDB account","TV Settings","Refresh picks"};
  for(int i=0;i<8;i++)check(((String)call(v.getClass(),v,"rowText",new Class<?>[]{int.class},i)).startsWith(old[i]),"existing main index "+i+" unchanged");
  remoteRow(v);check((Integer)get(v,"focus")==8,"D-pad reaches row 8");key(v,20);check((Integer)get(v,"focus")==9,"presets appended after Remote help");key(v,19);
  Spoken spoken=(Spoken)get(v,"spoken");List<Integer> ids=new ArrayList<>();spoken.source.items(ids);
  check(ids.size()==10&&spoken.source.text(9).equals("Remote help"),"TalkBack exposes ninth label");
  spoken.source.focus(9);spoken.source.click(9);check(AlertDialog.last!=null,"production spoken click opens dialog");
  check(Settings.Secure.reads==2&&activity.started.isEmpty(),"no secure reads before requested open, no automatic navigation");
  key(v,19);check((Integer)get(v,"focus")==7,"up restores previous main row");
 }
 static void layout(File dir) throws Exception {
  SettingsActivity.SettingsView v=view(dir);set(v,"k",1f);
  RectF box=(RectF)call(v.getClass(),v,"rowBox",new Class<?>[]{int.class},8);check(box.bottom<=1000,"ninth row fits logical safe area");
  for(String name:new String[]{"rowLabel","rowValue","header","version","white","shadow"})set(v,name,new Paint());
  set(v,"notice",new android.text.TextPaint());Canvas c=new Canvas();call(v.getClass(),v,"drawMain",new Class<?>[]{Canvas.class},c);
  check(c.texts.contains("Remote help"),"draw path renders new row");
  for(float y:c.textY)check(y<=1000,"rows and recommendations credit must fit safe area: "+y);
  check(Settings.Secure.reads==0,"draw does not read accessibility state");
 }
 static AlertDialog.Builder dialog(File dir) throws Exception {SettingsActivity.SettingsView v=view(dir);remoteRow(v);return open(v);}
 static void unverified(File dir) throws Exception {
  Settings.Secure.enrollment=FULL;AlertDialog.Builder d=dialog(dir);String text=d.message.toString().toLowerCase(Locale.ROOT);
  check(text.contains("enrolled")&&text.contains("running")&&text.contains("unverified"),"enabled enrollment explicitly disclaims running status");
  check(text.contains("physical")&&text.contains("button"),"guidance calls for physical button test, not injected proof");
  check(!text.contains(FULL)&&!text.contains("PRIVATE_OPERAND"),"no raw service components or exceptions displayed");
 }
 static void explicit(File dir) throws Exception {
  AlertDialog.Builder d=dialog(dir);check(activity.started.isEmpty(),"opening help must not navigate");
  check("Accessibility settings".contentEquals(d.positiveText)&&"Close".contentEquals(d.negativeText),"explicit native actions");
  d.pressPositive();check(d.dialog.dismissed,"close snapshot before leaving app");
  check(activity.started.size()==1&&activity.started.get(0).action.equals(Settings.ACTION_ACCESSIBILITY_SETTINGS),"only button opens platform Accessibility settings");
  check(Settings.Secure.reads==2&&Settings.Secure.writes==0,"navigation no mutation or extra reads");
 }
 static void unavailable(File dir,String kind) throws Exception {
  AlertDialog.Builder d=dialog(dir);if(kind.equals("unavailable"))activity.pm.resolvable=false;
  else if(kind.equals("denied_start"))activity.denyStart=true;else activity.startFailure=new IllegalStateException("PRIVATE_OPERAND");
  d.pressPositive();check(activity.started.isEmpty()&&!activity.finished,"failure leaves Settings usable");
  String message=String.valueOf(android.widget.Toast.last).toLowerCase(Locale.ROOT);
  check(message.contains("unavailable")&&message.contains("manually")&&!message.contains("private_operand"),"neutral manual navigation fallback, no operands");
 }
 static void fresh(File dir) throws Exception {
  Settings.Secure.enrollment=FULL;SettingsActivity.SettingsView v=view(dir);remoteRow(v);AlertDialog.Builder d=open(v);d.pressNegative();
  check((Integer)get(v,"focus")==8&&(Integer)get(v,"screen")==0&&!activity.finished&&activity.started.isEmpty(),"Close preserves main state");
  Settings.Secure.master="0";d=open(v);check(d.message.toString().contains("off"),"reopen reads current master, not cached success");d.dialog.cancel();
  check((Integer)get(v,"focus")==8&&(Integer)get(v,"screen")==0,"native Back/cancel preserves main state");
  Settings.Secure.master="1";Settings.Secure.enrollment=null;d=open(v);check(d.message.toString().contains("unavailable"),"reopen never retains enabled after null read");
  check(Settings.Secure.reads==6,"one fresh pair per dialog session");
 }
 static void pause(File dir) throws Exception {
  AlertDialog.Builder d=dialog(dir);activity.onPause();check(d.dialog.dismissed,"onPause closes snapshot so return cannot show stale enrollment");
  Settings.Secure.enrollment=FULL;activity.onResume();check(Settings.Secure.reads==2,"resume never polls or revives old dialog");
  open((SettingsActivity.SettingsView)get(activity,"view"));check(Settings.Secure.reads==4&&AlertDialog.last.message.toString().contains("unverified"),"return and reopen reads fresh enrollment");
 }
 static void locales(File dir) throws Exception {
  for(String lang:new String[]{"pt","en","es","de","fr","tr","he","ru"}){
   Prefs.setLanguage(lang);AlertDialog.Builder d=dialog(dir);
   check((lang.equals("pt")?"Ajuda do controle":"Remote help").contentEquals(d.title),"normal Ui.tr fallback locale "+lang);
   check(d.message!=null&&d.message.length()>40,"bounded guidance for locale "+lang);
  }
 }
 static void keys(File dir,int count) throws Exception {
  SettingsActivity.SettingsView v=view(dir);File configDir=TvConfig.dir(activity);configDir.mkdirs();org.json.JSONArray buttons=new org.json.JSONArray();
  for(int i=0;i<count;i++)buttons.put(new org.json.JSONObject().put("kind","configurable").put("key",200+i).put("name","Fixture "+i));
  java.nio.file.Files.write(new File(configDir,"remote.json").toPath(),new org.json.JSONObject().put("buttons",buttons).toString().getBytes("UTF-8"));
  for(int i=0;i<3;i++)key(v,20);key(v,23);check((Integer)get(v,"screen")==3,"existing index3 still opens remote mapping");
  check((Integer)invoke(v,"rowCount")==Math.min(count,9),"remote visible count unchanged");
  if(count==0){
   Map<String,?> before=new HashMap<>(activity.getSharedPreferences("settings",0).getAll());
   int version=Prefs.version;Map<String,String> buttonsBefore=Prefs.buttons();
   byte[] remoteBefore=java.nio.file.Files.readAllBytes(new File(configDir,"remote.json").toPath());
   for(int code:new int[]{23,66})key(v,code);
   check((Integer)get(v,"screen")==3&&(Integer)get(v,"focus")==0&&(Integer)get(v,"keysScroll")==0,"empty OK/Enter stays on empty list without focus corruption or picker");
   check(before.equals(activity.getSharedPreferences("settings",0).getAll())&&version==Prefs.version&&buttonsBefore.equals(Prefs.buttons()),"empty activation writes no preferences or remote bindings");
   check(Arrays.equals(remoteBefore,java.nio.file.Files.readAllBytes(new File(configDir,"remote.json").toPath())),"empty activation leaves remote config byte-identical");
  } else {for(int i=1;i<count;i++)key(v,20);key(v,23);check((Integer)get(v,"screen")==4,"last scrolling key still opens picker");key(v,4);check((Integer)get(v,"screen")==3,"picker Back returns to remote list");}
  key(v,4);check((Integer)get(v,"screen")==0&&(Integer)get(v,"focus")==3,"remote Back keeps original main index");
  check(Settings.Secure.reads==0,"existing remote mapping does not read health");
 }
 public static void main(String[] args) throws Exception {
  File dir=new File(args[1]);init(dir);Prefs.setLanguage("en");Settings.Secure.reads=Settings.Secure.writes=0;AlertDialog.last=null;
  String name=args[0];
  switch(name){
   case "full":expect("ENROLLED_UNVERIFIED","1",FULL);break;
   case "abbreviated":expect("ENROLLED_UNVERIFIED","1",SHORT);break;
   case "exact":for(String s:new String[]{"other.pkg/io.cleanyourtv.ui.RemoteKeyService",FULL+"Other","io.cleanyourtv.ui.extra/.RemoteKeyService","io.cleanyourtv.ui/.OtherService"})expect("NOT_ENROLLED","1",s);break;
   case "off":expect("MASTER_OFF","0",FULL);expect("MASTER_OFF","0",null);break;
   case "empty":expect("NOT_ENROLLED","1","");break;
   case "missing":expect("UNAVAILABLE",null,FULL);expect("UNAVAILABLE","1",null);expect("UNAVAILABLE",null,null);break;
   case "master":for(String s:new String[]{"", "true", "2", "-1", "01", " 1", "1x", "2147483648"})expect("UNAVAILABLE",s,FULL);break;
   case "malformed":for(String s:new String[]{"bad", ":"+SHORT,SHORT+":",SHORT+"::other.pkg/.Service",SHORT+":bad","/Service","pkg/","pkg/.A/B","pkg/with space","pkg/..Service","pkg/Service"})expect("UNAVAILABLE","1",s);break;
   case "duplicates":expect("ENROLLED_UNVERIFIED","1","other.pkg/.Service:"+SHORT+":"+FULL);expect("NOT_ENROLLED","1","other.pkg/.Service:another.pkg/.Service");break;
   case "read":read(dir);break;case "denied":denied(dir);break;
   case "route":route(dir);break;case "layout":layout(dir);break;case "unverified":unverified(dir);break;case "explicit":explicit(dir);break;
   case "unavailable":case "denied_start":case "runtime_start":unavailable(dir,name);break;
   case "fresh":fresh(dir);break;case "pause":pause(dir);break;case "locales":locales(dir);break;
   case "zero_keys":keys(dir,0);break;case "nine_keys":keys(dir,9);break;case "scroll_keys":keys(dir,15);break;
   default:throw new AssertionError("Unknown case "+name);
  }
  check(Settings.Secure.writes==0,"no secure mutations in any route");System.out.println("PASS "+name);
 }
}
