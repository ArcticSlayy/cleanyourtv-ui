package android.view;
import android.content.Context;
public class View {
 public static Context testContext;
 private Context context;public static View focused;private Object tag;private OnClickListener click;private OnFocusChangeListener focus;
 private boolean focusable;public View(Context c){context=c;}
 public Context getContext(){return context==null?testContext:context;}
 public interface OnClickListener{void onClick(View v);}public interface OnFocusChangeListener{void onFocusChange(View v,boolean b);}
 public void setOnClickListener(OnClickListener l){click=l;}public void setOnFocusChangeListener(OnFocusChangeListener l){focus=l;}
 public boolean performClick(){if(click==null)return false;click.onClick(this);return true;}
 public View findViewWithTag(Object value){return value.equals(tag)?this:null;}
 public void setTag(Object t){tag=t;}public Object getTag(){return tag;}
 public void setFocusable(boolean b){focusable=b;}public boolean isFocusable(){return focusable;}
 public boolean requestFocus(){focused=this;if(focus!=null)focus.onFocusChange(this,true);return true;}
 public void setBackgroundColor(int c){}public void setBackground(android.graphics.drawable.Drawable d){}
 public void setMinimumHeight(int h){}
 public void setPadding(int l,int t,int r,int b){}public void setLayoutParams(ViewGroup.LayoutParams p){}
 public void setContentDescription(CharSequence s){}public int invalidations;public void invalidate(){invalidations++;}
 private float translation;private int visibility;
 public void setTranslationY(float y){translation=y;}public float getTranslationY(){return translation;}
 public void setVisibility(int v){visibility=v;}public int getVisibility(){return visibility;}
 public void setAlpha(float a){}public void setScaleX(float x){}public void setScaleY(float y){}
}
