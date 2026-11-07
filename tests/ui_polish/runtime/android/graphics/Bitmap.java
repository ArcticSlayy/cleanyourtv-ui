package android.graphics;
public class Bitmap {
 public static int allocations, pixelReads, bulkReads, copies;
 public enum Config {ARGB_8888, HARDWARE, ALPHA_8}
 private int w,h; private Config config; private int[] pixels; private boolean recycled;
 public boolean failReads;
 public static Bitmap createBitmap(int w,int h,Config c){
  if(w<=0||h<=0)throw new IllegalArgumentException("dimensions");
  allocations++;Bitmap b=new Bitmap();b.w=w;b.h=h;b.config=c;b.pixels=new int[w*h];return b;
 }
 public static Bitmap createBitmap(int[] px,int w,int h,Config c){Bitmap b=createBitmap(w,h,c);System.arraycopy(px,0,b.pixels,0,w*h);return b;}
 public int getWidth(){return w;} public int getHeight(){return h;} public Config getConfig(){return config;}
 public boolean isRecycled(){return recycled;} public void recycle(){recycled=true;}
 public int getPixel(int x,int y){pixelReads++;readable();return pixels[y*w+x];}
 public void setPixel(int x,int y,int color){readable();pixels[y*w+x]=color;}
 private void readable(){if(recycled||config==Config.HARDWARE||failReads)throw new IllegalStateException("unreadable bitmap");}
 public Bitmap extractAlpha(){return createBitmap(w,h,Config.ALPHA_8);}
 public Bitmap copy(Config c,boolean mutable){copies++;Bitmap b=createBitmap(w,h,c);System.arraycopy(pixels,0,b.pixels,0,pixels.length);return b;}
}
