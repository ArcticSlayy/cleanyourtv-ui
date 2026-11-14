package android.graphics;
import java.io.*;
public class BitmapFactory {
 public static int decodes;
 public static class Options {public int inSampleSize=1; public Bitmap.Config inPreferredConfig;}
 public static Bitmap decodeStream(InputStream in,Rect padding,Options o){
  decodes++;
  try(javax.imageio.stream.ImageInputStream stream=javax.imageio.ImageIO.createImageInputStream(in)) {
   java.util.Iterator<javax.imageio.ImageReader> readers=javax.imageio.ImageIO.getImageReaders(stream);if(!readers.hasNext())return null;
   javax.imageio.ImageReader r=readers.next();try {r.setInput(stream);javax.imageio.ImageReadParam p=r.getDefaultReadParam();p.setSourceSubsampling(o.inSampleSize,o.inSampleSize,0,0);java.awt.image.BufferedImage b=r.read(0,p);return Bitmap.createBitmap(b.getWidth(),b.getHeight(),Bitmap.Config.ARGB_8888);}finally{r.dispose();}
  }catch(IOException|RuntimeException e){return null;}
 }
}
