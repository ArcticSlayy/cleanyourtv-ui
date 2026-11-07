package android.widget;
import android.content.Context;
public class Toast {
 public static int shown;public static CharSequence last;
 public static Toast makeText(Context c,CharSequence s,int n){last=s;return new Toast();}
 public void show(){shown++;}
}
