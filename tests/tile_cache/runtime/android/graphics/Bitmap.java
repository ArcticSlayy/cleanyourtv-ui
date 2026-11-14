package android.graphics;

import java.awt.image.BufferedImage;
import java.io.OutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/** Host codec edge only: real PNG bytes, not Android rasterization acceptance. */
public final class Bitmap {
    public enum Config { ARGB_8888 }
    public enum CompressFormat { PNG }
    final BufferedImage image;
    Bitmap(BufferedImage image) { this.image = image; }
    public static Bitmap createBitmap(int w, int h, Config config) {
        return new Bitmap(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB));
    }
    public static Bitmap createScaledBitmap(Bitmap input, int w, int h, boolean filter) {
        Bitmap result = createBitmap(w, h, Config.ARGB_8888);
        java.awt.Graphics2D g = result.image.createGraphics();
        try { g.drawImage(input.image, 0, 0, w, h, null); } finally { g.dispose(); }
        return result;
    }
    public int getWidth() { return image.getWidth(); }
    public int getHeight() { return image.getHeight(); }
    public int getPixel(int x, int y) { return image.getRGB(x, y); }
    public boolean compress(CompressFormat format, int quality, OutputStream out) {
        try { return ImageIO.write(image, "png", out); }
        catch (IOException e) { return false; }
    }
}
