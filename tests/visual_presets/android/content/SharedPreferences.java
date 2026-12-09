package android.content;
import java.util.HashMap;
import java.util.Map;
/** In-memory Android preference boundary, including nullable putString removal. */
public class SharedPreferences {
    private final Map<String,Object> values = new HashMap<>();
    public int writes, booleanReads;
    public String getString(String k, String d) { return (String) values.getOrDefault(k, d); }
    public boolean getBoolean(String k, boolean d) { booleanReads++; return (boolean) values.getOrDefault(k, d); }
    public int getInt(String k, int d) { return (int) values.getOrDefault(k, d); }
    public Map<String,?> getAll() { return new HashMap<>(values); }
    public Editor edit() { return new Editor(); }
    public class Editor {
        private final Map<String,Object> pending = new HashMap<>();
        public Editor putString(String k, String v) { pending.put(k, v); return this; }
        public Editor putBoolean(String k, boolean v) { pending.put(k, v); return this; }
        public Editor putInt(String k, int v) { pending.put(k, v); return this; }
        public void apply() {
            pending.forEach((k,v) -> { if (v == null) values.remove(k); else values.put(k,v); });
            writes++;
        }
    }
}
