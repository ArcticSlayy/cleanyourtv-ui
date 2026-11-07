package android.app;
/** Records the Android animation boundary without a window/device. */
public class ActivityOptions {
 public static int calls, width, height;
 public static ActivityOptions makeScaleUpAnimation(android.view.View from,int x,int y,int w,int h){
  calls++; width=w; height=h; return new ActivityOptions();
 }
 public android.os.Bundle toBundle(){return new android.os.Bundle();}
}
