package io.cleanyourtv.ui;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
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
        header(dir, "one.png", 2560, 1200); header(dir, "two.png", 1280, 720); header(dir, "huge.png", 100000, 100000);
        Handler h = new Handler(); int[] ready = {0};
        HomeWallpaper w = new HomeWallpaper(h, () -> ready[0]++);
        w.open(c, 1920, 1080); check(!w.draw(new Canvas(), 0) && BitmapFactory.decodes == 0, "off");
        Prefs.setWallpaper(true); Prefs.setWallpaperPictures("one.png,two.png,huge.png");
        Prefs.setWallpaperRotate(true); Prefs.setWallpaperFit("fit");
        int version = Prefs.version;
        w.open(c, 1920, 1080); w.open(c, 1920, 1080);
        check(!w.active() && !w.draw(new Canvas(), 0), "open never decodes synchronously");
        h.result();
        Canvas out = new Canvas();
        for (int i=0; i<20; i++) check(w.draw(out, 0), "valid");
        check(ready[0] == 1 && out.bitmap.getAllocationByteCount()==1280*600*4 && BitmapFactory.decodes==1, "bounded single decode");
        check(out.color==0x99000000 && out.colorDraws==40 && out.dest.left>=0 && out.dest.right<=1920 && out.dest.top>0 && out.dest.bottom<1080, "dim and fit");
        check(Prefs.wallpaperIndex()==0, "no rotation while visible");
        h.result(); h.result(); // post-first-frame prefetch of two.png
        check(BitmapFactory.decodes==2, "prefetched next");
        w.close(); w.close();
        check(Prefs.wallpaperIndex()==1 && Prefs.version==version && !w.active(), "one quiet rotation");
        Prefs.setWallpaperFit("fill"); int v2 = Prefs.version;
        w.open(c, 1920, 1080);
        check(w.active() && BitmapFactory.decodes==2, "next open uses prefetched bitmap immediately");
        Canvas fillOut = new Canvas();
        check(w.draw(fillOut, 0) && fillOut.colorDraws == 1 && fillOut.color == 0x99000000, "fill skips black drawColor");
        h.result(); h.result(); // prefetch huge.png fails preflight without decodeStream
        check(BitmapFactory.decodes==2, "oversized prefetch preflight");
        w.close(); check(Prefs.wallpaperIndex()==2 && Prefs.version==v2, "advance to huge");
        w.open(c, 1920, 1080); check(!w.active() && BitmapFactory.decodes==2, "oversized cached failure");
        w.close(); check(Prefs.wallpaperIndex()==0 && Prefs.version==v2, "wrap");
        w.open(c, 1920, 1080); w.close(); // stale one.png decode discarded after reopen for two.png
        Prefs.setWallpaperRotate(false); Prefs.setWallpaperPictures("two.png");
        w.open(c, 1920, 1080);
        h.result(); check(!w.active(), "stale decode discarded");
        h.result();
        Canvas twoOut = new Canvas();
        check(w.draw(twoOut, 0) && twoOut.bitmap.getHeight() == 720, "current installed after stale");
        int d = BitmapFactory.decodes;
        w.close(); w.open(c, 1920, 1080);
        check(w.active() && BitmapFactory.decodes == d, "kept across visits");
        Prefs.setWallpaperRotate(true); Prefs.setWallpaperPictures("two.png,one.png"); Prefs.setWallpaperIndex(0);
        w.open(c, 1920, 1080); check(w.draw(new Canvas(), 0), "reuse current");
        h.result(); h.result(); // prefetches one.png
        HomeWallpaper.trimLoaded(false); check(w.active(), "moderate trim keeps current");
        w.close(); w.open(c, 1920, 1080); check(!w.active(), "moderate trim dropped next");
        h.result(); check(w.active(), "re-decoded after trim");
        check(w.draw(new Canvas(), 0), "draw before hidden trim");
        h.result(); h.result(); // prefetches two.png
        w.close(); HomeWallpaper.trimLoaded(false); // hidden: drop the old picture, keep the prepared next
        int d3 = BitmapFactory.decodes;
        w.open(c, 1920, 1080); check(w.active() && BitmapFactory.decodes == d3, "hidden trim keeps the next picture");
        HomeWallpaper.trimLoaded(true); check(!w.active(), "severe trim drops current");
        int d2 = BitmapFactory.decodes;
        Prefs.setWallpaperRotate(false); Prefs.setWallpaperPictures("missing.png");
        w.open(c, 1920, 1080); h.result(); w.close(); w.open(c, 1920, 1080);
        check(!w.active() && BitmapFactory.decodes == d2, "missing and repeated failure skip decode");
        Prefs.setWallpaperPictures("../one.png"); w.open(c, 1920, 1080);
        check(!w.active() && BitmapFactory.decodes == d2, "leaf only");
        Prefs.setWallpaperIndex(1); check(Prefs.version>v2, "explicit change uses settings path");
        w.destroy();
        System.out.println("PASS wallpaper");
    }
}
class TvConfig { static File dir(Context c) { return new File(c.getFilesDir(), "pushed"); } }
