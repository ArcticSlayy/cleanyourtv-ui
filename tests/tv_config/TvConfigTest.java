package io.cleanyourtv.ui;

import android.content.Context;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Calls actual TvConfig.apply and Prefs methods; only Android framework edges are faked. */
public final class TvConfigTest {
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    static final String TOKEN = "SYNTHETIC_TMDB_CANARY_0123456789";
    static final String REMOTE = "{\"remote\":\"Fixture\",\"buttons\":[{\"key\":4062,\"kind\":\"configurable\",\"name\":\"App\",\"default\":\"com.example.player\"}]}";
    static Path config(Context c) { return TvConfig.dir(c).toPath().resolve("config.json"); }
    static void config(Context c, String text) throws Exception { Files.write(config(c), text.getBytes(StandardCharsets.UTF_8)); }
    static String candidate(String last) {
        return "{\"shelf\":[\"com.example.newapp\"],\"hidden_apps\":[\"com.example.hide\"],"
            + "\"theme\":\"dark\",\"weather\":false,\"language\":\"he\",\"screensaver\":\"google\","
            + "\"tmdb_key\":\"" + TOKEN + "\",\"remote\":" + REMOTE + ","
            + "\"buttons\":{\"k4062\":\"home\"},\"show_all_providers\":" + last + "}";
    }
    static final class Snapshot {
        final Map<String,?> prefs;
        final byte[] remote, keys;
        final String language, dream;
        static byte[] bytes(Path path) throws Exception { return Files.exists(path) ? Files.readAllBytes(path) : null; }
        final int version, languageCalls, dreamWrites;
        Snapshot(Context c) throws Exception {
            prefs = c.settings.getAll();
            remote = bytes(TvConfig.dir(c).toPath().resolve("remote.json"));
            keys = bytes(c.getFilesDir().toPath().resolve("remote-keys.txt"));
            language = Ui.effective; dream = c.resolver.screensaver;
            version = Prefs.version; languageCalls = Ui.calls; dreamWrites = c.resolver.writes;
        }
        void unchanged(Context c) throws Exception {
            check(prefs.equals(c.settings.getAll()), "Rejected config mutated exact preference snapshot or stamp");
            check(Arrays.equals(remote, bytes(TvConfig.dir(c).toPath().resolve("remote.json"))), "Rejected config changed remote file");
            check(Arrays.equals(keys, bytes(c.getFilesDir().toPath().resolve("remote-keys.txt"))), "Rejected config changed button file");
            check(Objects.equals(language, Ui.effective) && languageCalls == Ui.calls, "Rejected config changed effective language");
            check(Objects.equals(dream, c.resolver.screensaver) && dreamWrites == c.resolver.writes, "Rejected config changed system screensaver");
            check(Prefs.version == version, "Rejected config advanced settings version");
        }
    }
    static Context context(Path root) throws Exception {
        Path files = Files.createTempDirectory(root, "config-");
        Context c = new Context(files.toFile());
        TvConfig.dir(c).mkdirs();
        c.settings.values.put("configStamp", "prior-applied-stamp");
        c.settings.values.put("theme", "light");
        c.settings.values.put("language", "en");
        c.settings.values.put("weather", true);
        c.settings.values.put("screensaver", "photos");
        c.settings.values.put("shelf", "com.example.oldapp");
        c.settings.values.put("unrelated", "keep");
        Files.write(TvConfig.dir(c).toPath().resolve("remote.json"), "original remote bytes\n".getBytes(StandardCharsets.UTF_8));
        Files.write(files.resolve("remote-keys.txt"), "k4062=settings\n".getBytes(StandardCharsets.UTF_8));
        Prefs.init(c);
        AppLog.lines.clear();
        return c;
    }
    static void noCanaryLogs() {
        for(String line: AppLog.lines) check(!line.contains(TOKEN), "Config/token operand escaped to captured logs");
    }
    static void applied(Context c) throws Exception {
        check(Prefs.theme().equals("dark"), "Valid theme not saved");
        check(Prefs.language().equals("he") && Ui.effective.equals("he"), "Valid language not effective");
        check(c.resolver.screensaver.equals(Prefs.GOOGLE_SCREENSAVER), "Valid screensaver not effective");
        check(Prefs.shelf().equals(Collections.singletonList("com.example.newapp")), "Valid shelf not saved");
        check(Prefs.button("k4062").equals("home"), "Valid button not saved");
        check(Prefs.tmdbKey().equals(TOKEN), "Valid synthetic key not saved");
        check(c.settings.getString("unrelated", "").equals("keep"), "Unrelated preference changed");
        check(new org.json.JSONObject(new String(Files.readAllBytes(TvConfig.dir(c).toPath().resolve("remote.json")), StandardCharsets.UTF_8)).getJSONArray("buttons").length()==1, "Valid remote not saved");
    }
    static void rejected(Context c, String text) throws Exception {
        Snapshot before = new Snapshot(c); config(c, text);
        check(!TvConfig.apply(c), "Invalid config accepted"); before.unchanged(c); noCanaryLogs();
    }
    @SuppressWarnings("removal")
    static final class Fault extends SecurityManager {
        final String mode, root; int denied, remoteWrites;
        Fault(String mode, Context c) { this.mode=mode; root=c.getFilesDir().toPath().toAbsolutePath().toString(); }
        @Override public void checkPermission(java.security.Permission p) {}
        @Override public void checkRead(String file) {
            if(mode.equals("unreadable") && file.endsWith("config.json")) { denied++; throw new SecurityException("injected read denial"); }
        }
        @Override public void checkWrite(String file) {
            boolean temp = new java.io.File(file).getName().startsWith("config-");
            boolean pushed = new java.io.File(file).getParentFile().getName().equals("pushed");
            boolean hit = (mode.equals("stage_remote") && temp && pushed) || (mode.equals("stage_keys") && temp && !pushed)
                || (mode.equals("promote_remote") && file.endsWith("remote.json")) || (mode.equals("promote_keys") && file.endsWith("remote-keys.txt"));
            if(mode.equals("rollback_denied") && file.endsWith("remote.json")) hit = ++remoteWrites > 1;
            if(mode.equals("rollback_denied") && file.endsWith("remote-keys.txt")) hit = true;
            if(hit) { denied++; throw new SecurityException("injected file denial"); }
        }
    }
    @SuppressWarnings("removal")
    public static void main(String[] args) throws Exception {
        Context c = context(Paths.get(args[1]));
        switch(args[0]) {
            case "late_rejection": {
                Snapshot before = new Snapshot(c);
                config(c, candidate("\"" + TOKEN + "\""));
                check(!TvConfig.apply(c), "Malformed late boolean accepted");
                before.unchanged(c);
                noCanaryLogs();
                config(c, candidate("true"));
                check(TvConfig.apply(c), "Corrected config cannot be retried");
                applied(c);
                break;
            }
            case "log_rejection": {
                config(c, candidate("\"" + TOKEN + "\""));
                check(!TvConfig.apply(c), "Malformed late boolean accepted");
                noCanaryLogs();
                break;
            }
            case "lifecycle": {
                // Native Windows File.renameTo cannot replace a file; baseline happy path starts without one.
                Files.delete(c.getFilesDir().toPath().resolve("remote-keys.txt"));
                Files.delete(TvConfig.dir(c).toPath().resolve("remote.json"));
                config(c, candidate("true"));
                check(TvConfig.apply(c), "First valid apply rejected");
                applied(c);
                Prefs.setTheme("light"); Prefs.setLanguage("en"); Prefs.setWeather(true); Prefs.setButton("k4062", "settings");
                Snapshot edited = new Snapshot(c);
                check(!TvConfig.apply(c), "Duplicate valid file reapplied over TV edits");
                edited.unchanged(c);
                config(c, "{\"theme\":\"dark\",\"weather\":false}");
                check(TvConfig.apply(c), "Valid update rejected");
                check(Prefs.theme().equals("dark") && !Prefs.weather(), "Valid update not saved");
                break;
            }
            case "missing": {
                Snapshot before = new Snapshot(c);
                check(!TvConfig.apply(c), "Missing config applied"); before.unchanged(c);
                break;
            }
            case "malformed": {
                rejected(c, "{\"theme\":\"dark\",\"tmdb_key\":\"" + TOKEN + "\",\"weather\":}");
                rejected(c, "[true,false]");
                rejected(c, "{\"theme\":\"dark\"} trailing");
                break;
            }
            case "types": {
                String[] fragments = {
                    "\"weather\":\"false\"", "\"show_crypto\":1", "\"show_all_providers\":{}", "\"language\":[]",
                    "\"shelf\":{}", "\"hidden_apps\":[{}]", "\"city\":{\"latitude\":{},\"longitude\":2}",
                    "\"city\":{\"name\":[],\"latitude\":1,\"longitude\":2}", "\"city\":{\"latitude\":\"NaN\",\"longitude\":2}",
                    "\"remote\":{\"buttons\":[true]}", "\"remote\":{\"buttons\":[{\"key\":{},\"kind\":\"configurable\"}]}",
                    "\"buttons\":{\"k1\":{}}", "\"app_keys\":[false]", "\"providers\":{\"283\":[]}",
                    "\"app_tiles\":{\"com.example.app\":{\"logo\":{}}}", "\"tmdb_key\":{}", "\"clock\":null"
                };
                for(String fragment:fragments) rejected(c, "{\"theme\":\"dark\"," + fragment + "}");
                break;
            }
            case "long_package": {
                String pkg=String.join(".",Collections.nCopies(3000,"a"));
                config(c,"{\"theme\":\"dark\",\"shelf\":[\""+pkg+"\"]}");
                check(TvConfig.apply(c),"Bounded long package caused parser/validator failure");
                check(Prefs.shelf().equals(Collections.singletonList(pkg)),"Package grammar changed");
                break;
            }
            case "serialization": {
                String text="{\"dock_apps\":[\"com.example.one\",\"bad\",\"com.example.two\"],\"hidden_apps\":[\"com.example.hide\"],"
                    +"\"city\":{\"name\":\"Fixture\",\"latitude\":10.5,\"longitude\":\"-20.25\"},\"temperature\":\"F\",\"clock\":\"24h\","
                    +"\"show_crypto\":true,\"currency\":\" eur \",\"tmdb_region\":\"us\",\"providers\":{\"283\":\"com.example.player\",\"8\":\"off\",\"9\":\"\"},"
                    +"\"app_tiles\":{\"com.example.logo\":{\"logo\":\" fixture.png \",\"color\":\"#AAbBcC\"},\"com.example.clear\":{}},"
                    +"\"buttons\":{\"k1\":\"home\",\"s395\":\"com.example.player\"},\"app_keys\":[\"scan:395:settings\",\"4062:live\"]}";
                int commits=c.settings.commits, applies=c.settings.applies, version=Prefs.version;
                config(c,text); check(TvConfig.apply(c),"Valid serialized candidate rejected");
                check(c.settings.commits==commits+1 && c.settings.applies==applies && Prefs.version==version+1,"Not one settings batch/invalidation");
                check(Prefs.shelf().equals(Arrays.asList("com.example.one","com.example.two")),"dock alias/package serialization wrong");
                check(Prefs.hidden().contains("com.example.hide"),"Hidden serialization wrong");
                check(Prefs.city().equals("Fixture") && Prefs.latitude().equals("10.5") && Prefs.longitude().equals("-20.25"),"City serialization wrong");
                check(Prefs.temperature().equals("F") && Prefs.clockFormat().equals("24h") && Prefs.quotes(),"Units/widgets serialization wrong");
                check(Prefs.currency().equals("EUR") && Prefs.tmdbRegion().equals("US"),"Region/currency serialization wrong");
                check(Prefs.provider("283").equals("com.example.player") && Prefs.provider("8").equals("off") && Prefs.provider("9").isEmpty(),"Provider mapping wrong");
                check(Prefs.tile("com.example.logo").equals("fixture.png|#AAbBcC") && Prefs.tile("com.example.clear").isEmpty(),"Tile mapping wrong");
                check(Prefs.button("k1").equals("home") && Prefs.button("s395").equals("settings") && Prefs.button("k4062").equals("live"),"Button merge/alias precedence wrong");
                check(c.settings.getString("configStamp","").equals(String.valueOf(text.hashCode())+":"+text.length()),"Legacy stamp format changed");
                break;
            }
            case "optional_skip": {
                byte[] remote=Files.readAllBytes(TvConfig.dir(c).toPath().resolve("remote.json"));
                config(c,"{\"theme\":\"dark\",\"language\":\"unsupported\",\"currency\":\"not-currency\",\"tmdb_region\":\"invalid\",\"tmdb_key\":\"invalid token\","
                    +"\"city\":{\"latitude\":999,\"longitude\":0},\"remote\":{},\"buttons\":{\""+TOKEN+"\":\"home\"},"
                    +"\"app_keys\":[\"hold:1:"+TOKEN+"\"],\"providers\":{\"bad\":\"off\"},\"app_tiles\":{\"com.example.bad\":{\"color\":\"bad\"}},\"unknown\":{\"keep\":true}}");
                check(TvConfig.apply(c),"Semantic optional skips rejected a valid candidate");
                check(Prefs.theme().equals("dark") && Prefs.language().equals("en") && Prefs.currency().equals("USD") && Prefs.tmdbKey().isEmpty() && Prefs.tmdbRegion().isEmpty(),"Invalid optional field replaced a prior setting");
                check(Prefs.city().isEmpty() && Prefs.provider("bad").isEmpty() && Prefs.tile("com.example.bad").isEmpty(),"Invalid optional entry stored");
                check(Arrays.equals(remote,Files.readAllBytes(TvConfig.dir(c).toPath().resolve("remote.json"))),"Skipped remote changed file");
                check(Prefs.button("k4062").equals("settings"),"Skipped invalid buttons changed file");
                noCanaryLogs(); break;
            }
            case "secure_denied": case "google_missing": {
                if(args[0].equals("secure_denied")) c.resolver.deny=true; else c.pm.google=false;
                String old=c.resolver.screensaver;
                config(c,"{\"theme\":\"dark\",\"screensaver\":\"google\"}");
                check(TvConfig.apply(c),"Unavailable optional system effect rejected saved settings");
                check(Prefs.theme().equals("dark") && c.resolver.screensaver.equals(old) && c.resolver.writes==0,"Unavailable system effect changed effective screensaver");
                check(Prefs.screensaverStyle().equals(c.pm.google?"google":"photos"),"Legacy screensaver skip/save policy changed");
                Snapshot before=new Snapshot(c); check(!TvConfig.apply(c),"Unavailable effect caused duplicate replay"); before.unchanged(c); break;
            }
            case "complete_candidate": {
                rejected(c, "{\"theme\":\"dark\",\"shelf\":[],\"dock_apps\":[{}]}");
                rejected(c, "{\"theme\":\"dark\",\"city\":{\"latitude\":{}}}");
                break;
            }
            case "collection_limit": {
                rejected(c, "{\"theme\":\"dark\",\"shelf\":[" + String.join(",", Collections.nCopies(1025,"\"com.example.app\"")) + "]}");
                break;
            }
            case "string_limit": {
                rejected(c, "{\"theme\":\"dark\",\"city\":{\"name\":\"" + String.join("", Collections.nCopies(8193,"x")) + "\",\"latitude\":1,\"longitude\":2}}");
                break;
            }
            case "utf8": {
                Snapshot before=new Snapshot(c);
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                out.write("{\"theme\":\"dark\",\"city\":{\"name\":\"".getBytes(StandardCharsets.UTF_8));
                out.write(new byte[]{(byte)0xc3,0x28});
                out.write("\",\"latitude\":1,\"longitude\":2}}".getBytes(StandardCharsets.UTF_8));
                Files.write(config(c),out.toByteArray());
                check(!TvConfig.apply(c),"Malformed UTF-8 was silently replaced and applied"); before.unchanged(c); break;
            }
            case "quoted_depth": {
                String name=String.join("",Collections.nCopies(100,"[ { \" ' \\ ] }"));
                org.json.JSONObject city=new org.json.JSONObject().put("name",name).put("latitude",1).put("longitude",2);
                config(c,new org.json.JSONObject().put("city",city).put("theme","dark").toString());
                check(TvConfig.apply(c) && Prefs.city().equals(name),"Quoted brackets/escapes counted as nesting"); break;
            }
            case "object_limit": {
                org.json.JSONObject o=new org.json.JSONObject().put("theme","dark");
                for(int i=0;i<1024;i++) o.put("unknown"+i,true);
                rejected(c,o.toString()); break;
            }
            case "bounds": {
                rejected(c, "{\"theme\":\"dark\"}" + String.join("", Collections.nCopies((1<<20), " ")));
                break;
            }
            case "android_lexical_control": {
                config(c,"{/* \" [ */ \"theme\":\"dark\",\"unknown\":[literal\",0,literal\"]}");
                check(TvConfig.apply(c) && Prefs.theme().equals("dark"),"Bounded Android JSON dialect control rejected");
                break;
            }
            case "comment_depth": {
                String nested=String.join("",Collections.nCopies(80,"["))+"0"+String.join("",Collections.nCopies(80,"]"));
                rejected(c,"{\"theme\":\"dark\",\"unknown\":/* \" */"+nested+"/* \" */}");
                break;
            }
            case "literal_quote_depth": {
                String nested=String.join("",Collections.nCopies(80,"["))+"0"+String.join("",Collections.nCopies(80,"]"));
                rejected(c,"{\"theme\":\"dark\",\"unknown\":[literal\","+nested+",literal\"]}");
                break;
            }
            case "nul_depth": {
                String nested=String.join("",Collections.nCopies(80,"["))+"0"+String.join("",Collections.nCopies(80,"]"));
                rejected(c,"{\"theme\":\"dark\",\"unknown\":["+((char)0)+","+nested+"]}");
                break;
            }
            case "depth": {
                rejected(c, "{\"theme\":\"dark\",\"unknown\":" + String.join("", Collections.nCopies(80,"[")) + "0" + String.join("", Collections.nCopies(80,"]")) + "}");
                break;
            }
            case "legacy_stamp": {
                String text = candidate("true"); config(c,text);
                c.settings.values.put("configStamp", String.valueOf(text.hashCode()) + ":" + text.length());
                Snapshot before=new Snapshot(c);
                check(!TvConfig.apply(c), "Unchanged legacy-stamped config replayed over TV edits"); before.unchanged(c);
                Files.delete(config(c)); check(!TvConfig.apply(c), "Deleted config applied"); before.unchanged(c);
                config(c,text); check(!TvConfig.apply(c), "Same config replayed after temporary absence"); before.unchanged(c);
                break;
            }
            case "empty": {
                config(c,"{}"); int commits=c.settings.commits, applies=c.settings.applies, version=Prefs.version;
                check(TvConfig.apply(c), "Empty valid config rejected");
                check(c.settings.commits==commits+1 && c.settings.applies==applies, "Config must use one synchronous settings batch");
                check(Prefs.version==version+1,"Config should invalidate once");
                Snapshot before=new Snapshot(c); check(!TvConfig.apply(c),"Empty duplicate reapplied"); before.unchanged(c);
                break;
            }
            case "absent_file_rollback": {
                Files.delete(c.getFilesDir().toPath().resolve("remote-keys.txt"));
                Files.delete(TvConfig.dir(c).toPath().resolve("remote.json"));
                Snapshot before=new Snapshot(c); config(c,candidate("true")); c.settings.failCommits=1;
                check(!TvConfig.apply(c),"Settings failure accepted with newly created files"); before.unchanged(c);
                check(TvConfig.apply(c),"Absent file rollback prevented retry"); applied(c); break;
            }
            case "settings_rollback_false": {
                Snapshot before=new Snapshot(c); config(c,candidate("true")); c.settings.failCommits=2;
                int commits=c.settings.commits;
                check(!TvConfig.apply(c),"Repeated persistence failure accepted"); before.unchanged(c);
                check(c.settings.commits==commits+2,"Settings rollback is not bounded to one attempt");
                check(AppLog.lines.contains("config.json: settings rollback persistence unconfirmed"),"Unconfirmed persistence not disclosed");
                break;
            }
            case "rollback_denied": {
                Snapshot before=new Snapshot(c); config(c,candidate("true")); Fault fault=new Fault(args[0],c);
                boolean result;
                try { System.setSecurityManager(fault); result=TvConfig.apply(c); } finally { System.setSecurityManager(null); }
                check(!result && fault.denied==2,"Rollback denial control did not fire");
                check(before.prefs.equals(c.settings.getAll()) && before.language.equals(Ui.effective) && before.dream.equals(c.resolver.screensaver),"Rollback failure changed settings/system state");
                check(AppLog.lines.contains("config.json: file rollback incomplete"),"Partial runtime rollback not disclosed");
                try(java.util.stream.Stream<Path> paths=Files.walk(c.getFilesDir().toPath())) {
                    Path backup=paths.filter(p->p.toString().endsWith(".bak")).findFirst().orElseThrow(()->new AssertionError("Rollback backup lost"));
                    check(Arrays.equals(before.remote,Files.readAllBytes(backup)),"Original remote backup not preserved");
                }
                break;
            }
            case "settings_false": case "settings_throw": case "stage_remote": case "stage_keys": case "promote_remote": case "promote_keys": case "unreadable": {
                Snapshot before=new Snapshot(c); config(c,candidate("true"));
                Fault fault=new Fault(args[0],c);
                if(args[0].equals("settings_false")) c.settings.failCommits=1;
                else if(args[0].equals("settings_throw")) c.settings.throwCommit=true;
                else System.setSecurityManager(fault);
                boolean result;
                try { result=TvConfig.apply(c); } finally { if(!args[0].startsWith("settings_")) System.setSecurityManager(null); }
                check(!result,"Injected write/read failure reported success");
                if(!args[0].startsWith("settings_")) check(fault.denied>0,"Fault hook did not fire");
                before.unchanged(c); noCanaryLogs();
                check(TvConfig.apply(c),"Same file cannot retry after failure"); applied(c);
                try(java.util.stream.Stream<Path> paths=Files.walk(c.getFilesDir().toPath())) {
                    check(paths.noneMatch(p->Files.isRegularFile(p) && p.getFileName().toString().startsWith("config-")),"Staging file leaked");
                }
                break;
            }
            default: throw new AssertionError("Unknown test case");
        }
        noCanaryLogs();
        System.out.println("PASS " + args[0]);
    }
}
