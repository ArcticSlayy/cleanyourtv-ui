package android.widget;
import android.view.View;import android.content.Context;import android.graphics.Typeface;
public class TextView extends View {
 private CharSequence text="";public TextView(Context c){super(c);}
 public void setText(CharSequence t){text=t;} public CharSequence getText(){return text;}
 public void setTextSize(int u,float f){}public void setTypeface(Typeface t){}public void setTextColor(int c){}public void setIncludeFontPadding(boolean b){}
}
