package android.graphics;
public class Paint {
 public static final int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2;
 private int color; public Paint(){} public Paint(int flags){}
 public void setColor(int c){color=c;} public int getColor(){return color;}
 public MaskFilter setMaskFilter(MaskFilter f){return f;}
 public Shader setShader(Shader s){return s;} public void setAlpha(int a){} public void setStrokeWidth(float w){}
 public float measureText(String text){return text.length()*15f;}
 public void set(Paint p){color=p.color;}
}
