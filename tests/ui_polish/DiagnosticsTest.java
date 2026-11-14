package io.cleanyourtv.ui;
import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.*;
import com.sun.net.httpserver.HttpServer;
import org.json.*;
import static io.cleanyourtv.ui.BehaviorTest.*;

/** Production Recs, not the UI test's network service fake. */
public final class DiagnosticsTest {
 static void missingKey(File dir) throws Exception {
  TestContext c=new TestContext(dir);Prefs.setTmdbKey("");
  JSONObject s=Recs.status(c);
  check(s.optString("state").equals("missing_key"),"missing API key must be distinct from loading or transient failure");
  check(!s.optBoolean("fetching"),"missing key never claims an active request");
 }
 static void statusStates(File dir) throws Exception {
  TestContext c=new TestContext(dir);Prefs.setTmdbKey("00000000000000000000000000000000");
  Recs r=Recs.get(c);
  check(Recs.status(c).optString("state").equals("not_requested"),"an idle key is not proof of a live request or success");
  long now=System.currentTimeMillis();
  set(r,"fetching",true);check(Recs.status(c).optString("state").equals("loading"),"loading requires an actual queued fetch");
  set(r,"fetching",false);set(r,"error","synthetic-canary https://example.invalid/?api_key=synthetic-canary Bearer synthetic-canary");set(r,"failedAt",now);
  JSONObject failed=Recs.status(c);
  check(failed.optString("state").equals("request_failed"),"failure without cache is not loading or stale success");
  check(!failed.toString().contains("synthetic-canary"),"status must never copy raw exception or legacy credential-bearing text");
  Recs.Pick p=new Recs.Pick();p.title="Synthetic cached title";p.kind="movie";p.id=1;
  set(r,"picks",Collections.singletonList(p));set(r,"listAt",now-1000);
  JSONObject stale=Recs.status(c);
  check(stale.optString("state").equals("stale")&&stale.optInt("count")==1,"cached results with a failed refresh are explicitly stale");
  check(stale.optLong("listAt")==now-1000&&stale.optLong("failedAt")==now,"retain original success/failure times, not status-read time");
  set(r,"error","");set(r,"failedAt",0L);
  check(Recs.status(c).optString("state").equals("ready"),"fresh cached picks are ready, without claiming network connectivity");
  set(r,"listAt",now-7*3600_000L);check(Recs.status(c).optString("state").equals("stale"),"old cache is stale even without a current failure");
 }
 static final class Queue extends AbstractExecutorService {
  final List<Runnable> tasks=new ArrayList<>();
  public void execute(Runnable r){tasks.add(r);}public void shutdown(){}public List<Runnable> shutdownNow(){return Collections.emptyList();}
  public boolean isShutdown(){return false;}public boolean isTerminated(){return false;}public boolean awaitTermination(long n,TimeUnit u){return true;}
  void run(){check(tasks.size()==1,"exactly one refresh job is queued");tasks.remove(0).run();}
 }
 static final class Network implements AutoCloseable {
  final HttpServer server;int code=200,requests;
  Network() throws Exception {
   server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/",exchange->{
    requests++;String path=exchange.getRequestURI().getPath();String body;
    if(path.contains("/watch/providers/movie"))body="{\"results\":[{\"provider_id\":8,\"provider_name\":\"Netflix\"}]}";
    else if(path.contains("/discover/movie"))body="{\"results\":[{\"id\":1,\"title\":\"Synthetic fixture\",\"backdrop_path\":\"/fixture.png\"}]}";
    else if(path.endsWith("/movie/1"))body="{\"title\":\"Synthetic fixture\",\"original_language\":\"en\",\"runtime\":90,\"watch/providers\":{\"results\":{\"US\":{\"flatrate\":[{\"provider_id\":8,\"provider_name\":\"Netflix\"}]}}}}";
    else body="{\"results\":[]}";
    byte[] bytes=path.endsWith(".png")?Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aZioAAAAASUVORK5CYII="):body.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(code,bytes.length);try(OutputStream out=exchange.getResponseBody()){out.write(bytes);}finally{exchange.close();}
   });
   server.start();
   URL.setURLStreamHandlerFactory(protocol->protocol.equals("https")?new URLStreamHandler(){
    protected URLConnection openConnection(URL u)throws IOException {
     if(code==599)throw new IOException("synthetic-canary https://example.invalid/?api_key=synthetic-canary Bearer synthetic-canary");
     return new URL("http://127.0.0.1:"+server.getAddress().getPort()+u.getFile()).openConnection();
    }
   }:null);
  }
  public void close(){server.stop(0);}
 }
 static Recs recs(File dir,Queue q) throws Exception {
  TestContext c=new TestContext(dir);c.pm.leanback.add("com.netflix.ninja");
  Prefs.setTmdbKey("eyJ.synthetic-canary");
  Recs r=Recs.get(c);set(r,"io",q);return r;
 }
 static void requestFailure(File dir) throws Exception {
  Queue q=new Queue();Recs r=recs(dir,q);
  try(Network network=new Network()){
   network.code=599;r.refreshIfStale();
   check(Recs.status(new TestContext(dir)).optString("state").equals("loading"),"queued request reports loading");
   q.run();
   check(!r.error().contains("synthetic-canary")&&!android.util.Log.messages.toString().contains("synthetic-canary"),
     "request exceptions must never expose keys/bearer/URLs through error() or app logs");
   JSONObject s=Recs.status(new TestContext(dir));
   check(s.optString("state").equals("request_failed")&&s.optLong("failedAt")>0,"actual failed request records a transient failure");
   String disk=new String(Files.readAllBytes(new File(dir,"recs-status.json").toPath()),StandardCharsets.UTF_8);
   check(!disk.contains("synthetic-canary"),"diagnostic persistence must be sanitized too");
  }
 }
 static void httpFailures(File dir) throws Exception {
  Queue q=new Queue();Recs r=recs(dir,q);
  try(Network network=new Network()){
   int[] codes={401,429,503};String[] expected={"key_rejected","rate_limited","request_failed"};
   for(int i=0;i<codes.length;i++){
    set(r,"failedAt",0L);network.code=codes[i];r.refreshIfStale();q.run();
    check(Recs.status(new TestContext(dir)).optString("error").equals(expected[i]),"HTTP outcome must retain a safe typed reason: "+codes[i]);
   }
   check(network.requests==3,"one bounded loopback metadata request per failure, without retries");
  }
 }
 static boolean retry(Recs r) throws Exception {return (Boolean)invoke(r,"retry");}
 static void retryRecovery(File dir) throws Exception {
  Queue q=new Queue();Recs r=recs(dir,q);Prefs.setTmdbKey("");
  check(!retry(r)&&q.tasks.isEmpty(),"missing key cannot queue a retry");
  Prefs.setTmdbKey("eyJ.synthetic-canary");
  try(Network network=new Network()){
   network.code=503;check(retry(r),"explicit retry starts one existing refresh");
   check(!retry(r)&&q.tasks.size()==1,"in-flight repeated presses cannot duplicate work");q.run();
   check(!retry(r)&&q.tasks.isEmpty(),"completed failure is still throttled for one minute");
   r.refreshIfStale();check(q.tasks.isEmpty(),"existing ten-minute automatic backoff is preserved");
   android.os.SystemClock.now+=60_001;network.code=200;
   check(retry(r),"user retry can bypass failure backoff after its bounded cooldown");q.run();
   JSONObject ready=Recs.status(new TestContext(dir));
   check(ready.optString("state").equals("ready")&&ready.optInt("count")==1&&ready.optString("error").isEmpty(),"real loopback metadata success replaces the failed status");
   long fetched=ready.optLong("listAt");check(fetched>0&&q.tasks.isEmpty(),"success records list time and creates no background retry loop");
   android.os.SystemClock.now+=60_001;network.code=503;check(retry(r),"a later explicit refresh is allowed");q.run();
   JSONObject stale=Recs.status(new TestContext(dir));
   check(stale.optString("state").equals("stale")&&stale.optInt("count")==1&&stale.optLong("listAt")==fetched,
     "real refresh failure keeps the prior list and its original provenance as stale");
   check(network.requests<=12&&q.tasks.isEmpty(),"all user-triggered refreshes are bounded, never self-retrying");
  }
 }
 static void settingsRetry(File dir) throws Exception {
  TestContext c=new TestContext(dir);android.view.View.testContext=c;
  Queue q=new Queue();Recs r=recs(dir,q);
  Object v=allocate(SettingsActivity.SettingsView.class);set(v,"screen",0);set(v,"focus",7);set(v,"recs",Recs.status(c));
  set(v,"spoken",new Spoken());set(v,"hasKey",true);
  Spring[] springs=new Spring[16];for(int i=0;i<springs.length;i++)springs[i]=new Spring(.3f,.9f,0);set(v,"pop",springs);
  SettingsActivity activity=new SettingsActivity();activity.base=c;set(v,"activity",activity);
  String row=(String)call(v.getClass(),v,"rowText",new Class<?>[]{int.class},7);
  check(row.contains("Refresh picks"),"native Settings exposes a remote/accessibility-reachable named retry action");
  check((Integer)invoke(v,"rowCount")==9,"retry remains reachable at index7 after appending Remote help at index8");
  invoke(v,"activate");check(q.tasks.size()==1&&c.started.isEmpty(),"native action queues one metadata refresh, never an app/account/network-settings launch");
  invoke(v,"activate");check(q.tasks.size()==1&&(Integer)get(v,"focus")==7,"repeat activation is bounded and retains focus");
  for(String state:new String[]{"missing_key","loading","request_failed","stale","ready","not_requested"}){
   JSONObject s=new JSONObject().put("state",state).put("count",1).put("error","synthetic-canary https://example.invalid/?api_key=synthetic-canary");
   String text=(String)call(Recs.class,null,"statusText",new Class<?>[]{JSONObject.class},s);
   check(!text.isEmpty()&&!text.contains("synthetic-canary"),"native diagnostic text is an allowlisted state, never raw server/URL text");
   if(state.equals("stale"))check(text.toLowerCase(Locale.ROOT).contains("stale"),"retained cached results must be visibly stale");
  }
 }
 public static void main(String[] args) throws Exception {
  init(new File(args[1]));
  if(args[0].equals("missing_key"))missingKey(new File(args[1]));
  else if(args[0].equals("status_states"))statusStates(new File(args[1]));
  else if(args[0].equals("request_failure"))requestFailure(new File(args[1]));
  else if(args[0].equals("http_failures"))httpFailures(new File(args[1]));
  else if(args[0].equals("retry_recovery"))retryRecovery(new File(args[1]));
  else if(args[0].equals("settings_retry"))settingsRetry(new File(args[1]));
  else throw new AssertionError("Unknown case "+args[0]);
  System.out.println("PASS "+args[0]);
 }
}
