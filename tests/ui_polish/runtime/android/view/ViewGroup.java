package android.view;import android.content.Context;
public class ViewGroup extends View {
 public final java.util.List<View> children=new java.util.ArrayList<>();public ViewGroup(Context c){super(c);}
 public void addView(View v){children.add(v);}public void addView(View v,LayoutParams p){children.add(v);}
 public void removeAllViews(){children.clear();}public int getChildCount(){return children.size();}public View getChildAt(int i){return children.get(i);}
 public View findViewWithTag(Object value){View found=super.findViewWithTag(value);if(found!=null)return found;for(View v:children){found=v.findViewWithTag(value);if(found!=null)return found;}return null;}
 public static class LayoutParams {public int width,height;public LayoutParams(int w,int h){width=w;height=h;}}
}
