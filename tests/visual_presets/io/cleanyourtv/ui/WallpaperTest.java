package io.cleanyourtv.ui;
import android.content.Context;
import android.graphics.*;
import java.io.*;
public final class WallpaperTest {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    // Synthetic IHDRs: test production preflight and sampling, not Android's PNG codec.
    static void header(File dir, String name, int w, int h) throws IOException {
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(new File(dir, name)))) {
            out.writeLong(0x89504e470d0a1a0aL); out.writeInt(13); out.writeInt(0x49484452);
            out.writeInt(w); out.writeInt(h);
        }
    }
    public static void main(String[] args) throws Exception {
        Context c = new Context(new File(args[0]));
        Prefs.init(c); File dir = TvConfig.dir(c); dir.mkdirs();
        header(dir, "one.png", 2560, 1200); header(dir, "huge.png", 100000, 100000);
        HomeWallpaper w = new HomeWallpaper();
        w.open(c, 1920, 1080); check(!w.draw(new Canvas(), 0) && BitmapFactory.decodes == 0, "off");
        Prefs.setWallpaper(true); Prefs.setWallpaperPictures("one.png,huge.png");
        Prefs.setWallpaperRotate(true); Prefs.setWallpaperFit("fit");
        int version = Prefs.version;
        w.open(c, 1920, 1080); w.open(c, 1920, 1080);
        Canvas out = new Canvas();
        for (int i=0; i<20; i++) check(w.draw(out, 0), "valid");
        check(out.bitmap.getAllocationByteCount()==1280*600*4 && BitmapFactory.decodes==1, "bounded single decode");
        check(out.color==0x99000000 && out.dest.left>=0 && out.dest.right<=1920 && out.dest.top>0 && out.dest.bottom<1080, "dim and fit");
        check(Prefs.wallpaperIndex()==0, "no rotation while visible");
        w.close(); w.close();
        check(Prefs.wallpaperIndex()==1 && Prefs.version==version && !w.active(), "one quiet rotation and release");
        w.open(c,1920,1080); check(!w.active() && BitmapFactory.decodes==1, "oversized preflight");
        w.close(); check(Prefs.wallpaperIndex()==0 && Prefs.version==version, "wrap");
        Prefs.setWallpaperRotate(false); Prefs.setWallpaperPictures("missing.png");
        w.open(c,1920,1080); w.close(); w.open(c,1920,1080);
        check(!w.active() && BitmapFactory.decodes==1, "missing and repeated failure skip decode");
        Prefs.setWallpaperPictures("../one.png"); w.open(c,1920,1080);
        check(!w.active() && BitmapFactory.decodes==1, "leaf only");
        Prefs.setWallpaperIndex(1); check(Prefs.version>version, "explicit change uses settings path");
        System.out.println("PASS wallpaper");
    }
}
class TvConfig { static File dir(Context c) { return new File(c.getFilesDir(), "pushed"); } }
