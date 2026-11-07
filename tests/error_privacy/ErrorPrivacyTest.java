package io.cleanyourtv.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.json.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Actual production catches and callbacks, never a copied sanitizer or logger. */
public final class ErrorPrivacyTest {
 private static final String MARK = "SYNTHETIC_PRIVACY_OPERAND_";
 static String operand(String role) { return MARK + role + "_NOT_A_SECRET"; }
 static String failure() { return "https://example.invalid/?query=" + operand("query")
     + "&token=" + operand("token") + " Bearer " + operand("bearer"); }
 static void observe(File root, String visible) throws Exception {
  JSONArray logs = new JSONArray();
  for (String message : android.util.Log.messages) logs.put(message);
  JSONObject value = new JSONObject().put("visible", visible).put("logs", logs)
      .put("boundary", "production AppLog -> host android.util.Log capture, not device logcat");
  Files.write(new File(root, "observations.json").toPath(), value.toString(2).getBytes(StandardCharsets.UTF_8));
 }
 static void privateError(File root, String visible, String category) throws Exception {
  observe(root, visible);
  check(android.util.Log.messages.size() == 1, "failure must emit one diagnostic, not silently disappear");
  check(!android.util.Log.messages.toString().contains(MARK), "raw synthetic operands reached the production log sink");
  check(!visible.contains(MARK), "raw synthetic operands reached the city UI");
  check(android.util.Log.messages.get(0).equals(category), "failure diagnostic must be a fixed safe category");
 }
 static final class LaunchActivity extends Activity {
  RuntimeException fault; int attempts; Intent intent; Bundle options;
  @Override public void startActivity(Intent i, Bundle b) {
   attempts++; if (fault != null) throw fault; intent=i; options=b;
  }
 }
 static HomeApps.Item item() {
  HomeApps.Item item = new HomeApps.Item(); item.kind=HomeApps.APP;
  item.pkg="com.example.synthetic"; item.label=operand("label"); return item;
 }
 static void launch(File root, String mode) throws Exception {
  LaunchActivity activity=new LaunchActivity(); activity.base=new TestContext(root);
  activity.pm.leanback.add("com.example.synthetic"); HomeApps.Item item=item();
  if (mode.equals("missing")) activity.fault=new ActivityNotFoundException() {
   @Override public String getMessage() { return failure(); }
  };
  if (mode.equals("denied")) activity.fault=new SecurityException(failure());
  boolean result=HomeApps.open(activity,item,new View(activity),0,0,0,0);
  check(activity.attempts==1, "real launch must be attempted exactly once");
  if (!mode.equals("positive")) {
   check(!result && activity.intent==null, "failed launch returns false, never success");
   privateError(root,"","app launch failed");
  } else {
   check(result && activity.intent!=null && activity.options!=null, "ordinary app launch still succeeds with animation");
   // Android SDK constants; the small host Intent fake only records flags.
   check((activity.intent.flags & 268435456)!=0
       && (activity.intent.flags & 2097152)!=0, "original launch flags preserved");
   check(android.app.ActivityOptions.width==1 && android.app.ActivityOptions.height==1, "minimum animation dimensions preserved");
   item.pkg="com.example.absent";
   check(!HomeApps.open(activity,item,new View(activity),0,0,1,1) && activity.attempts==1,
       "missing target stays false without a spurious start");
   check(android.util.Log.messages.isEmpty(), "positive and ordinary unavailable routes do not report failure");
   observe(root,"");
  }
 }
 static void logo(File root, boolean fail) throws Exception {
  File dir=new File(root,operand("path"));
  if (fail) Files.write(dir.toPath(), new byte[]{1}); else check(dir.mkdirs(), "logo fixture directory created");
  File file=new File(dir,"synthetic-1-v3.png"), none=new File(file.getPath()+".none");
  call(HomeApps.class,null,"saveLogo",new Class<?>[]{android.graphics.Bitmap.class,File.class,File.class},null,file,none);
  if (fail) {
   check(!file.exists() && !none.exists() && dir.isFile(), "failed write cannot claim a saved logo or marker");
   privateError(root,"","logo not saved: write failed");
  } else {
   check(!file.exists() && none.isFile() && none.length()==0, "normal empty-logo marker still saves");
   check(android.util.Log.messages.isEmpty(), "successful logo write is not an error");
   observe(root,"");
  }
 }
 static final class MainQueue extends android.os.Handler {
  final BlockingQueue<Runnable> ready=new LinkedBlockingQueue<>();
  final List<Runnable> delayed=new ArrayList<>();
  @Override public boolean post(Runnable r){return ready.offer(r);}
  @Override public boolean postDelayed(Runnable r,long delay){
   check(delay==4000,"existing city error visibility timer preserved"); delayed.add(r); return true;
  }
  void deliver() throws Exception {
   Runnable r=ready.poll(10,TimeUnit.SECONDS);
   check(r!=null,"production worker must post its completion to the UI queue"); r.run();
  }
 }
 static final class CityNetwork implements AutoCloseable {
  final HttpServer server;
  final AtomicInteger opens=new AtomicInteger(), requests=new AtomicInteger();
  volatile boolean fail;
  volatile String body="{\"results\":[]}";
  volatile CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
  CityNetwork() throws Exception {
   server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/",exchange->{
    requests.incrementAndGet(); byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(200,bytes.length);
    try(OutputStream out=exchange.getResponseBody()){out.write(bytes);}finally{exchange.close();}
   });
   server.start();
   URL.setURLStreamHandlerFactory(protocol->protocol.equals("https")?new URLStreamHandler(){
    @Override protected URLConnection openConnection(URL url) throws IOException {
     opens.incrementAndGet(); entered.countDown();
     try {if(!release.await(10,TimeUnit.SECONDS))throw new IOException("test barrier timed out");}
     catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IOException("test interrupted");}
     if(fail)throw new IOException(failure()+" location="+operand("location"));
     return new URL("http://127.0.0.1:"+server.getAddress().getPort()+url.getFile()).openConnection();
    }
   }:null);
  }
  void reset(){entered=new CountDownLatch(1);release=new CountDownLatch(1);}
  void await() throws Exception {check(entered.await(10,TimeUnit.SECONDS),"real HomeData transport must be reached");}
  @Override public void close(){release.countDown();server.stop(0);}
 }
 static SettingsActivity.SettingsView settings(File root,MainQueue queue) throws Exception {
  SettingsActivity activity=new SettingsActivity(); activity.base=new TestContext(root); View.testContext=activity;
  SettingsActivity.SettingsView view=(SettingsActivity.SettingsView)allocate(SettingsActivity.SettingsView.class);
  set(view,"activity",activity); set(view,"handler",queue); set(view,"cityStatus",""); set(view,"screen",2);
  set(view,"spoken",new Spoken()); set(view,"cities",new ArrayList<String[]>()); set(view,"pickLabels",new ArrayList<String>());
  Spring[] springs=new Spring[16]; for(int i=0;i<springs.length;i++)springs[i]=new Spring(.3f,.9f,0); set(view,"pop",springs);
  String[] labels=(String[])invoke(view,"settingLabels");
  set(view,"focus",Arrays.asList(labels).indexOf(Ui.tr("Cidade","City")));
  return view;
 }
 static void submit(SettingsActivity.SettingsView view,String query) throws Exception {
  invoke(view,"activate");
  android.app.AlertDialog.Builder dialog=android.app.AlertDialog.last;
  check(dialog!=null && dialog.dialog.shown,"City activation opens the actual search dialog route");
  ((android.widget.EditText)dialog.view).setText(query); dialog.search();
 }
 static String visibleCity(SettingsActivity.SettingsView view) throws Exception {
  String status=(String)get(view,"cityStatus");
  String[] values=(String[])invoke(view,"settingValues");
  check(Arrays.asList(values).contains(status),"city status must feed the actual visible setting values");
  return status;
 }
 static void city(File root,String mode,String language) throws Exception {
  Prefs.setLanguage(language); MainQueue queue=new MainQueue();
  SettingsActivity.SettingsView view=settings(root,queue);
  String before=Prefs.city();
  try(CityNetwork network=new CityNetwork()) {
   if(mode.equals("blank")) {
    submit(view,"   ");
    check(network.opens.get()==0 && queue.ready.isEmpty() && ((String)get(view,"cityStatus")).isEmpty(),
        "blank search stays idle without threads, requests or false success");
    observe(root,""); return;
   }
   network.fail=mode.equals("failure");
   if(mode.equals("success")) network.body="{\"results\":[{\"name\":\"Fixture City\",\"latitude\":1,\"longitude\":2,\"country\":\"Fixture Country\"}]}";
   submit(view,operand("query")); network.await();
   check(((String)get(view,"cityStatus")).equals(Ui.tr("Procurando…","Searching…")),"in-flight search reports searching, not failure/success");
   network.release.countDown(); queue.deliver();
   check(network.opens.get()==1 && queue.ready.isEmpty(),"one user search performs one request and one UI completion, never a retry loop");
   if(mode.equals("failure")) {
    String visible=visibleCity(view); observe(root,visible);
    check(!visible.contains(MARK),"raw synthetic operands reached the city UI");
    String expected=Ui.tr("Não deu para buscar agora: ","Couldn't search now: ")+Ui.tr("OK para buscar de novo.","OK to search again.");
    check(visible.equals(expected),"city error must explain inability and the supported OK search action with existing language fallback");
    privateError(root,visible,"city search unavailable");
    check(network.requests.get()==0 && (Integer)get(view,"screen")==2 && before.equals(Prefs.city()),"failed search cannot open an empty picker, save a city or make extra requests");
    check(queue.delayed.size()==1,"failure keeps the existing bounded status clear timer");
    // The stated OK recovery is the real dialog callback, not a fake successful result.
    network.fail=false; network.body="{\"results\":[{\"name\":\"Recovered City\",\"latitude\":1,\"longitude\":2}]}"; network.reset();
    submit(view,"Recovered fixture"); network.await(); network.release.countDown(); queue.deliver();
    check(network.opens.get()==2 && network.requests.get()==1 && (Integer)get(view,"screen")==4,
        "explicit OK search recovers through real HomeData and opens the city picker");
    check(((String)get(view,"cityStatus")).isEmpty(),"recovered search clears the prior error");
   } else if(mode.equals("success")) {
    check(network.requests.get()==1 && (Integer)get(view,"screen")==4 && ((String)get(view,"cityStatus")).isEmpty(),
        "successful real city search opens the picker without an error");
    List<?> cities=(List<?>)get(view,"cities"), labels=(List<?>)get(view,"pickLabels");
    check(cities.size()==1 && labels.size()==1 && labels.get(0).equals("Fixture City, Fixture Country"),"parsed city result and picker labels preserved");
    check(((String[])cities.get(0))[2].equals("1.0000") && ((String[])cities.get(0))[3].equals("2.0000"),"production coordinate serialization unchanged");
    check(queue.delayed.isEmpty() && android.util.Log.messages.isEmpty(),"positive search is not silently converted into an error"); observe(root,"");
   } else {
    String status=visibleCity(view);
    check(status.equals(Ui.tr("Nenhuma cidade com esse nome.","No city with that name.")) && (Integer)get(view,"screen")==2,
        "verified empty result stays distinct from request failure and never opens an empty picker");
    check(network.requests.get()==1 && android.util.Log.messages.isEmpty() && queue.delayed.size()==1,"ordinary empty search is not logged as a failure");
    observe(root,status); queue.delayed.remove(0).run(); check(((String)get(view,"cityStatus")).isEmpty(),"existing empty-status timer still clears");
   }
  }
 }
 static final class ScreensaverActivity extends SettingsActivity {
  RuntimeException fault; int attempts; Intent launched;
  @Override public void startActivity(Intent intent) {
   attempts++; if(fault!=null)throw fault; launched=intent;
  }
 }
 static void screensaver(File root,boolean fail) throws Exception {
  MainQueue queue=new MainQueue(); SettingsActivity.SettingsView view=settings(root,queue);
  ScreensaverActivity activity=new ScreensaverActivity(); activity.base=new TestContext(root);
  activity.getSharedPreferences("settings",0).edit().putString("screensaver","google").commit();
  set(view,"activity",activity); set(view,"screen",0); set(view,"focus",0); View.testContext=activity;
  if(fail)activity.fault=new IllegalStateException(failure());
  invoke(view,"activate");
  check(activity.attempts==1 && (Integer)get(view,"screen")==0 && (Integer)get(view,"focus")==0,
      "Google settings is attempted once and retains the user's current screen/focus");
  check(Prefs.screensaverStyle().equals("google") && activity.content==null && queue.ready.isEmpty(),
      "intent failure or success cannot change the configured screensaver, open the local preview or queue retries");
  if(fail) {
   check(activity.launched==null,"failed settings intent must not claim it launched");
   privateError(root,"","Google screensaver settings unavailable");
  } else {
   check(activity.launched!=null && activity.launched.action.equals("dreamx.two.panel.SETTINGS")
       && (activity.launched.flags & 268435456)!=0,"ordinary Google screensaver settings route and flags remain unchanged");
   check(android.util.Log.messages.isEmpty(),"successful settings intent is not an error"); observe(root,"");
  }
 }
 public static void main(String[] args) throws Exception {
  File root=new File(args[1]); init(root); android.util.Log.messages.clear();
  switch(args[0]) {
   case "launch_missing": launch(root,"missing"); break;
   case "launch_denied": launch(root,"denied"); break;
   case "launch_positive": launch(root,"positive"); break;
   case "logo_write_failure": logo(root,true); break;
   case "logo_empty_success": logo(root,false); break;
   case "city_failure_en": city(root,"failure","en"); break;
   case "city_failure_pt": city(root,"failure","pt"); break;
   case "city_failure_de": city(root,"failure","de"); break;
   case "city_success": city(root,"success","en"); break;
   case "city_empty": city(root,"empty","en"); break;
   case "city_blank": city(root,"blank","en"); break;
   case "screensaver_failure": screensaver(root,true); break;
   case "screensaver_success": screensaver(root,false); break;
   default: throw new AssertionError("Unknown privacy case");
  }
  System.out.println("PASS " + args[0]);
 }
}
