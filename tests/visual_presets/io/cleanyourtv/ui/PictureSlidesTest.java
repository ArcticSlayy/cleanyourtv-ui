package io.cleanyourtv.ui;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import java.io.File;
import static io.cleanyourtv.ui.WallpaperTest.*;

public final class PictureSlidesTest {
    static int draws(PictureSlides slides) {
        Canvas c = new Canvas();
        check(slides.draw(c, SystemClock.now) == (c.draws != 0), "fallback");
        return c.draws;
    }
    public static void main(String[] args) throws Exception {
        Context c = new Context(new File(args[0]));
        Prefs.init(c);
        check(Prefs.screensaverStyle().equals("photos"), "default");
        Prefs.setScreensaverStyle("pictures"); check(Prefs.screensaverStyle().equals("pictures"), "style");
        Prefs.setScreensaverStyle("unknown"); check(Prefs.screensaverStyle().equals("photos"), "unknown");
        File dir = TvConfig.dir(c); dir.mkdirs();
        header(dir, "one.png", 2560, 1440); header(dir, "two.png", 1280, 720);
        String list = "missing.png,one.png,two.png";
        Prefs.setWallpaperPictures(list);
        Handler h = new Handler();
        PictureSlides slides = new PictureSlides(c, h, () -> {});
        slides.setSize(1920, 1080);
        int version = Prefs.version;
        slides.start();
        try {
            h.result();
            check(draws(slides) == 1 && Prefs.dreamPictureIndex(list) == 1, "skip missing, first picture");
            h.fire(60_000); h.result();
            check(draws(slides) == 2 && Prefs.dreamPictureIndex(list) == 1, "two during fade");
            h.fire(1500);
            check(draws(slides) == 1 && Prefs.dreamPictureIndex(list) == 2, "one after fade");
            check(Prefs.version == version && Prefs.wallpaperIndex() == 0, "quiet and independent cursor");
            slides.stop(); check(draws(slides) == 0, "stop releases");
            Prefs.setReduceMotion(true);
            slides.start(); h.result();
            check(draws(slides) == 1 && Prefs.dreamPictureIndex(list) == 2, "resume");
            h.fire(60_000); check(draws(slides) == 0, "release before reduced-motion decode");
            h.result(); check(draws(slides) == 1 && Prefs.dreamPictureIndex(list) == 1, "cut and wrap");
            h.fire(60_000); slides.stop(); slides.start();
            h.result(); h.result(); // old completion rejected; new session loads its saved picture
            check(draws(slides) == 1 && Prefs.dreamPictureIndex(list) == 1, "stale load cannot replace resumed picture");
            slides.stop();
            Prefs.setWallpaperPictures("missing.png"); slides.start(); h.result();
            check(draws(slides) == 0, "unreadable fallback");
            slides.stop(); Prefs.setWallpaperPictures(""); slides.start();
            check(draws(slides) == 0, "empty fallback");
        } finally { slides.stop(); }
        System.out.println("PASS picture slides");
    }
}
