package android.view;
public class KeyEvent {
 private final int action,code;public KeyEvent(int a,int c){action=a;code=c;}
 public int getAction(){return action;}public int getKeyCode(){return code;}public int getRepeatCount(){return 0;}
 public boolean isCanceled(){return false;}public boolean isLongPress(){return false;}
}
