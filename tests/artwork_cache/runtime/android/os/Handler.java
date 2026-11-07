package android.os;
public final class Handler {
    public Handler(Looper looper) {}
    public boolean post(Runnable r) { throw new AssertionError("Unexpected UI post"); }
    public static Runnable pending;
    public static long delay;
    public static int removals, posts;
    public void removeCallbacks(Runnable r) { if(pending==r) pending=null; removals++; }
    public boolean postDelayed(Runnable r,long ms) { pending=r; delay=ms; posts++; return true; }
}
