package android.util;
/** Fetch must not depend on this boundary; only trim eviction is counted. */
public class LruCache<K, V> {
    public LruCache(int size) {}
    protected int sizeOf(K key, V value) { return 1; }
    public V get(K key) { throw new AssertionError("Unexpected memory-cache access"); }
    public V put(K key, V value) { throw new AssertionError("Unexpected memory-cache access"); }
    public static int evictions;
    public void evictAll() { evictions++; }
}
