package android.graphics;
public class Paint {
 public static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2;
 private int color; public Paint(){} public Paint(int flags){}
 public Typeface setTypeface(Typeface f){return f;}public void setTextSize(float s){}
 public void setColor(int c){color=c;} public int getColor(){return color;}
 public MaskFilter setMaskFilter(MaskFilter f){return f;}
 public Shader setShader(Shader s){return s;} public void setAlpha(int a){} public void setStrokeWidth(float w){}
 public float measureText(String text){return text.length()*15f;}
 public void set(Paint p){color=p.color;}
 public void getTextBounds(String s,int start,int end,Rect out){out.set(0,-20,(end-start)*15,0);}public void setTextAlign(Align a){}
 public enum Align{LEFT,CENTER,RIGHT}
}
