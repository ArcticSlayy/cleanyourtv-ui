package android.graphics;
import java.io.*;
public class BitmapFactory {
    public static int decodes;
    public static class Options { public int inSampleSize; public Bitmap.Config inPreferredConfig; }
    public static Bitmap decodeStream(InputStream stream, RectF ignored, Options o) {
        decodes++;
        try {
            DataInputStream in = new DataInputStream(stream);
            in.readLong(); in.readInt(); in.readInt();
            int w = in.readInt(), h = in.readInt(), s = o.inSampleSize;
            return new Bitmap((w+s-1)/s, (h+s-1)/s);
        } catch (IOException e) { return null; }
    }
}
