package android.view;
public class Choreographer {
 public interface FrameCallback {void doFrame(long n);}
 private static final Choreographer INSTANCE=new Choreographer();public static Choreographer getInstance(){return INSTANCE;}
 public int immediate,delayed,removed;public long delay;public FrameCallback callback;
 public void reset(){immediate=delayed=removed=0;delay=0;callback=null;}
 public void postFrameCallback(FrameCallback c){immediate++;callback=c;}
 public void postFrameCallbackDelayed(FrameCallback c,long ms){delayed++;delay=ms;callback=c;}
 public void removeFrameCallback(FrameCallback c){removed++;callback=null;}
}
