package android.graphics;

import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

public final class BitmapFactory {
    public static final class Options { public Bitmap.Config inPreferredConfig; }
    public static Bitmap decodeStream(InputStream in) {
        try {
            BufferedImage image = ImageIO.read(in);
            return image == null ? null : new Bitmap(image);
        } catch (IOException e) { return null; }
    }
    public static Bitmap decodeFile(String file, Options options) {
        try (InputStream in = new FileInputStream(file)) { return decodeStream(in); }
        catch (IOException e) { return null; }
    }
}
