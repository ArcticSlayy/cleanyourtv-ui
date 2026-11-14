package io.cleanyourtv.ui;

import android.graphics.Bitmap;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import javax.imageio.ImageIO;
import static io.cleanyourtv.ui.BehaviorTest.check;

/** Actual CustomTiles/Prefs/AppLog; only HTTPS and Android codecs/framework are replaced. */
public final class CustomTilesTest {
    static final String PKG = "org.example.tile";
    static final String A = "https://tiles.example/Aa/logo.png";
    static final String B = "https://tiles.example/BB/logo.png";
    static final int RED = 0xffff0000, BLUE = 0xff0000ff;
    static final Map<String, byte[]> replies = new HashMap<>();
    static int requests;
    static String failure;

    static byte[] png(int color, int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) image.setRGB(x, y, color);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
    static File[] files(TestContext c) {
        File[] files = new File(c.getFilesDir(), "tiles").listFiles();
        return files == null ? new File[0] : files;
    }
    static Bitmap load(TestContext c, String pkg, String source, boolean download) {
        Prefs.setTile(pkg, source, "#123456");
        return CustomTiles.logo(c, pkg, download);
    }
    static void pixel(Bitmap bitmap, int color) {
        check(bitmap != null && bitmap.getPixel(0, 0) == color, "must return the requested image's pixels");
    }
    static String key(String pkg, String source) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest((pkg + "\0" + source).getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder("sha256-");
        for (byte b : digest) out.append(String.format(Locale.ROOT, "%02x", b & 255));
        return out + ".png";
    }
    static void collision(TestContext c) throws Exception {
        check(!A.equals(B) && new URI(A).getScheme().equals("https") && new URI(B).getHost() != null,
                "fixtures must be distinct valid HTTPS URLs");
        check((PKG + A).hashCode() == (PKG + B).hashCode(), "must exercise the real legacy Java hash collision");
        pixel(load(c, PKG, A, true), RED);
        Bitmap second = load(c, PKG, B, false);
        if (second != null) {
            check(second.getPixel(0, 0) == RED, "legacy defect returns first image's actual bytes");
            throw new AssertionError("Distinct valid HTTPS URLs share legacy basename " + files(c)[0].getName()
                    + "; second read returned first image's RED pixels without fetching");
        }
        pixel(load(c, PKG, B, true), BLUE);
        check(requests == 2 && files(c).length == 2, "colliding URLs must download separately and keep distinct files");
    }
    static void changed(TestContext c) throws Exception {
        pixel(load(c, PKG, A, true), RED);
        String other = "https://tiles.example/changed.png";
        replies.put(other, png(BLUE, 2, 2));
        check(load(c, PKG, other, false) == null, "changed URL must miss without download");
        pixel(load(c, PKG, other, true), BLUE);
        pixel(load(c, PKG, A, false), RED);
        check(requests == 2, "changing back must reuse that URL's own entry");
    }
    static void reuse(TestContext c) throws Exception {
        pixel(load(c, PKG, A, true), RED);
        byte[] before = Files.readAllBytes(files(c)[0].toPath());
        replies.clear();
        pixel(load(c, PKG, "  " + A + "  ", false), RED);
        pixel(load(c, PKG, A, true), RED);
        check(requests == 1 && files(c).length == 1, "identical trimmed package+URL must reuse cache");
        check(Arrays.equals(before, Files.readAllBytes(files(c)[0].toPath())), "cache hit must not rewrite file");
    }
    static void basename(TestContext c) throws Exception {
        check(new URL(A).getPath().endsWith("/logo.png") && new URL(B).getPath().endsWith("/logo.png"),
                "same-basename fixtures required");
        pixel(load(c, PKG, A, true), RED);
        pixel(load(c, PKG, B, true), BLUE);
        Path a = new File(c.getFilesDir(), "tiles/" + key(PKG, A)).toPath();
        Path b = new File(c.getFilesDir(), "tiles/" + key(PKG, B)).toPath();
        check(!a.equals(b) && Files.isRegularFile(a) && Files.isRegularFile(b), "explicitly separated SHA-256 identities");
        check(!Arrays.equals(Files.readAllBytes(a), Files.readAllBytes(b)), "same URL basename, different actual PNG content");
        pixel(load(c, "org.example.other", A, true), RED);
        check(files(c).length == 3, "package is part of the cache identity");
    }
    static void legacy(TestContext c) throws Exception {
        File dir = new File(c.getFilesDir(), "tiles"); dir.mkdirs();
        Path old = new File(dir, Integer.toHexString((PKG + A).hashCode()) + ".png").toPath();
        byte[] oldBytes = png(BLUE, 2, 2); Files.write(old, oldBytes);
        Path unknown = new File(dir, "caller-owned.png").toPath(); Files.write(unknown, oldBytes);
        check(load(c, PKG, A, false) == null, "untrusted legacy entry must be ignored, not adopted");
        pixel(load(c, PKG, A, true), RED);
        check(Arrays.equals(oldBytes, Files.readAllBytes(old)) && Arrays.equals(oldBytes, Files.readAllBytes(unknown)),
                "legacy and caller-owned data must not be migrated or deleted");
    }
    static void semantics(TestContext c) throws Exception {
        check(CustomTiles.logo(c, PKG, false) == null, "unset tile stays null");
        check(load(c, PKG, "../escape.png", true) == null, "allowedName guard stays in force");
        check(load(c, PKG, "http://tiles.example/logo.png", true) == null, "non-HTTPS is not downloaded");
        File pushed = new File(TvConfig.dir(c), "local.png"); pushed.getParentFile().mkdirs();
        Files.write(pushed.toPath(), png(BLUE, 1280, 640));
        Bitmap local = load(c, PKG, "local.png", false);
        pixel(local, BLUE); check(local.getWidth() == 640 && local.getHeight() == 320, "pushed route retains fit");
        check(requests == 0, "non-URL sources must not fetch");
        Bitmap icon = load(c, PKG, "", false);
        check(icon != null && icon.getWidth() == 384, "empty source retains icon fallback");
        Prefs.setTile(PKG, null, null);
        check(CustomTiles.logo(c, PKG, true) == null, "cleared tile stays null");
    }
    static void privacy(TestContext c) {
        String source = "https://tiles.example/private.png?token=SYNTHETIC_ONLY";
        failure = "synthetic transport failure: " + source;
        android.util.Log.messages.clear();
        check(load(c, PKG, source, true) == null, "failed logo still returns null");
        check(requests == 1 && android.util.Log.messages.size() == 1, "one actual download failure emits one category");
        String message = android.util.Log.messages.get(0);
        check(!message.contains(PKG) && !message.contains(source) && !message.contains(failure)
                && !message.contains("SYNTHETIC_ONLY") && !message.contains("synthetic transport"),
                "tile failure log must not expose package, URL or exception text");
        check(message.equals("Custom tile logo failed"), "fixed value-free category required");
        check(files(c).length == 0, "failure must not create an image cache entry");
    }

    public static void main(String[] args) throws Exception {
        URL.setURLStreamHandlerFactory(protocol -> protocol.equals("https") ? new URLStreamHandler() {
            protected URLConnection openConnection(URL url) {
                return new HttpURLConnection(url) {
                    public void connect() {} public void disconnect() {} public boolean usingProxy() { return false; }
                    public InputStream getInputStream() throws IOException {
                        requests++;
                        if (failure != null) throw new IOException(failure);
                        byte[] bytes = replies.get(url.toString());
                        if (bytes == null) throw new IOException("unconfigured fixture");
                        return new ByteArrayInputStream(bytes);
                    }
                };
            }
        } : null);
        File dir = new File(args[1]);
        BehaviorTest.init(dir); TestContext c = new TestContext(dir);
        replies.put(A, png(RED, 2, 2)); replies.put(B, png(BLUE, 2, 2));
        switch (args[0]) {
            case "collision": collision(c); break;
            case "changed": changed(c); break;
            case "reuse": reuse(c); break;
            case "basename": basename(c); break;
            case "legacy": legacy(c); break;
            case "semantics": semantics(c); break;
            case "privacy": privacy(c); break;
            default: throw new AssertionError("unknown case");
        }
        System.out.println("PASS " + args[0]);
    }
}
