package android.content.res;

import java.util.HashMap;
import java.util.Map;

public class Resources {
    public final Map<Integer, String> map = new HashMap<>();
    public Configuration getConfiguration() { return new Configuration(); }
    public String getString(int id) { return map.get(id); }
    public String getString(int id, Object... args) { return String.format(map.get(id), args); }
    public String getQuantityString(int id, int count, Object... args) { return String.format(map.get(id), args); }
}
