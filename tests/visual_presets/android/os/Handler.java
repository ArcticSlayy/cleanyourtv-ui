package android.os;
import java.util.concurrent.*;
/** Manual UI timers; real worker completions are handed back via a blocking queue. */
public class Handler {
    private final BlockingQueue<Runnable> posted = new LinkedBlockingQueue<>();
    private Runnable delayed;
    public long delay;
    public boolean post(Runnable r) { return posted.offer(r); }
    public boolean postDelayed(Runnable r, long ms) {
        if (delayed != null) throw new AssertionError("duplicate timer");
        delayed = r; delay = ms; return true;
    }
    public void removeCallbacks(Runnable r) { if (delayed == r) delayed = null; }
    public void fire(long ms) {
        if (delayed == null || delay != ms) throw new AssertionError("unexpected timer");
        Runnable r = delayed; delayed = null; SystemClock.now += ms; r.run();
    }
    public void result() throws InterruptedException {
        Runnable r = posted.poll(5, TimeUnit.SECONDS);
        if (r == null) throw new AssertionError("no worker completion");
        r.run();
    }
}
