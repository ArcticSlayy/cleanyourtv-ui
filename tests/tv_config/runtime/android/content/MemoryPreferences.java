package android.content;
import java.util.*;
/** Android boundary: commit(false) still publishes in-memory values, as Android does. */
public final class MemoryPreferences implements SharedPreferences {
    public final Map<String,Object> values = new HashMap<>();
    public int commits, applies, failCommits;
    public boolean throwCommit;
    public Map<String,?> getAll() { return new HashMap<>(values); }
    public String getString(String k, String d) { return (String)values.getOrDefault(k,d); }
    @SuppressWarnings("unchecked") public Set<String> getStringSet(String k, Set<String> d) { return (Set<String>)values.getOrDefault(k,d); }
    public int getInt(String k, int d) { return (Integer)values.getOrDefault(k,d); }
    public long getLong(String k, long d) { return (Long)values.getOrDefault(k,d); }
    public float getFloat(String k, float d) { return (Float)values.getOrDefault(k,d); }
    public boolean getBoolean(String k, boolean d) { return (Boolean)values.getOrDefault(k,d); }
    public boolean contains(String k) { return values.containsKey(k); }
    public Editor edit() { return new Change(); }
    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    private final class Change implements Editor {
        final Map<String,Object> delta = new HashMap<>(); boolean clear;
        public Editor putString(String k,String v) { delta.put(k,v); return this; }
        public Editor putBoolean(String k,boolean v) { delta.put(k,v); return this; }
        public Editor putInt(String k,int v) { delta.put(k,v); return this; }
        public Editor putLong(String k,long v) { delta.put(k,v); return this; }
        public Editor putFloat(String k,float v) { delta.put(k,v); return this; }
        public Editor putStringSet(String k,Set<String> v) { delta.put(k,new HashSet<>(v)); return this; }
        public Editor remove(String k) { delta.put(k,null); return this; }
        public Editor clear() { clear=true; return this; }
        private void publish() {
            if (clear) values.clear();
            for (Map.Entry<String,Object> e:delta.entrySet()) { if(e.getValue()==null) values.remove(e.getKey()); else values.put(e.getKey(),e.getValue()); }
        }
        public boolean commit() {
            commits++; publish();
            if(throwCommit) { throwCommit=false; throw new IllegalStateException("injected settings failure"); }
            if(failCommits>0) { failCommits--; return false; }
            return true;
        }
        public void apply() { applies++; publish(); }
    }
}
