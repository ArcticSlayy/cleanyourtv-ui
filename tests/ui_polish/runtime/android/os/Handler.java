package android.os;public class Handler {
 public int posts,removes;public Handler(){} public Handler(Looper l){} public boolean postDelayed(Runnable r,long n){posts++;return true;}
 public boolean post(Runnable r){posts++;return true;}public void removeCallbacks(Runnable r){removes++;}
}
