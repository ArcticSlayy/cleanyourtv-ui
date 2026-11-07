package android.widget;
import android.view.ViewGroup;import android.content.Context;
public class LinearLayout extends ViewGroup {
 public LinearLayout(Context c){super(c);}public void setOrientation(int o){}public void setGravity(int gravity){}
 public static class LayoutParams extends ViewGroup.LayoutParams {public int bottomMargin,rightMargin; public LayoutParams(int w,int h){super(w,h);}public LayoutParams(int w,int h,float weight){super(w,h);}}
}
