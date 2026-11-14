package android.graphics;
public class Canvas {
 public final java.util.List<Integer> haloColors=new java.util.ArrayList<>();
 public final java.util.List<Integer> colors=new java.util.ArrayList<>();
 public int draws; public Canvas(){} public Canvas(Bitmap b){}
 public int save(){return 1;} public void restore(){} public void translate(float x,float y){} public void scale(float x,float y){}
 public boolean clipPath(Path p){return true;}
 public final java.util.List<String> texts=new java.util.ArrayList<>();public final java.util.List<Float> textY=new java.util.ArrayList<>();
 public void drawColor(int color){draws++;colors.add(color);} public void drawText(String text,float x,float y,Paint p){draws++;texts.add(text);textY.add(y);}
 public void drawRoundRect(RectF r,float x,float y,Paint p){draws++;}
 public void drawRoundRect(float l,float t,float r,float b,float x,float y,Paint p){draws++;}
 public void drawBitmap(Bitmap b,Matrix m,Paint p){draws++;}
 public void drawBitmap(Bitmap b,Rect src,RectF dst,Paint p){draws++;if(b.getConfig()==Bitmap.Config.ALPHA_8)haloColors.add(p.getColor());}
}
