"""CleanYourTV UI: Home wallpaper decodes off the UI thread and stays warm across visits.

Run from the repository root: python3 -m unittest discover -s tests -p test_ui_wallpaper_async.py -v
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "launcher-ui/app/src/io/cleanyourtv/ui"


def read(name): return (SRC / name).read_text(encoding="utf-8")


def body(text, signature):
    start = text.index(signature)
    return text[start:text.index("\n    }\n", start)]


class HomeWallpaperAsyncTest(unittest.TestCase):
    def test_open_has_no_direct_decode_call(self):
        open_body = body(read("HomeWallpaper.java"), "    void open(Context context, int w, int h) {")
        self.assertIsNone(re.search(r"(?<![A-Za-z0-9_])decode\s*\(", open_body))
        self.assertNotIn("BitmapFactory", open_body)
        self.assertIn("startDecode(", open_body)

    def test_worker_decodes_off_ui_and_posts_back(self):
        text = read("HomeWallpaper.java")
        self.assertIn("Executors.newSingleThreadExecutor(", text)
        start = body(text, "    private void startDecode(File file, String id, boolean forNext) {")
        self.assertIn("WORKER.execute(() -> {", start)
        self.assertLess(start.index("WORKER.execute("), start.index("decode("))
        self.assertIn("handler.post(() -> onDecoded(", start)

    def test_stale_result_check_exists_and_discards_stale_bitmaps(self):
        on_decoded = body(read("HomeWallpaper.java"), "    private void onDecoded(int gen, String id, Bitmap decoded) {")
        self.assertIn("gen != generation", on_decoded)
        self.assertIn("id.equals(wantedIdentity)", on_decoded)
        self.assertIn("id.equals(wantedNextIdentity)", on_decoded)
        self.assertIn("decoded.recycle()", on_decoded)
        self.assertIn("onReady.run();", on_decoded)

    def test_close_keeps_bitmaps_and_draw_skips_black_on_fill(self):
        text = read("HomeWallpaper.java")
        close_body = body(text, "    void close() {")
        self.assertNotIn("releaseAll(", close_body)
        self.assertNotIn("releaseCurrent(", close_body)
        self.assertIn("Prefs.advanceWallpaperIndex(", close_body)
        draw_body = body(text, "    boolean draw(Canvas canvas, float drawer, boolean night) {")
        self.assertIn("if (!fill) canvas.drawColor(0xFF000000);", draw_body)
        self.assertIn("if (prefetchPending) {", draw_body)
        self.assertIn("handler.post(prepareNext);", draw_body)

    def test_home_view_invalidates_and_app_trims_memory(self):
        home = read("HomeView.java")
        self.assertIn("new HomeWallpaper(handler, this::onWallpaperReady)", home)
        self.assertIn("invalidateAll();", body(home, "    private void onWallpaperReady() {"))
        app = read("App.java")
        self.assertIn("HomeWallpaper.trimLoaded(true);", app)
        self.assertIn("HomeWallpaper.trimLoaded(false);", app)
        self.assertIn("onLowMemory()", app)

    def test_static_decode_signature_and_picture_file_boundary_unchanged(self):
        text = read("HomeWallpaper.java")
        self.assertIn("static Bitmap decode(File file, int w, int h) {", text)
        pf = body(text, "    static File pictureFile(Context context, String name) throws IOException {")
        self.assertIn("getCanonicalFile()", pf)
        self.assertIn("if (!root.equals(file.getParentFile())) throw new IOException();", pf)

    def test_scrims_cached_outside_draw_and_night_dim_clamped(self):
        text = read("HomeWallpaper.java")
        draw_body = body(text, "    boolean draw(Canvas canvas, float drawer, boolean night) {")
        self.assertNotIn("new LinearGradient", draw_body)
        self.assertNotIn("new Shader", draw_body)
        self.assertNotIn("new Paint", draw_body)
        self.assertNotIn("Prefs.", draw_body)
        self.assertEqual(draw_body.count("canvas.drawRect("), 2)
        self.assertIn("topScrim", draw_body)
        self.assertIn("bottomScrim", draw_body)
        self.assertIn("Math.min(MAX_DIM, dim + (night ? NIGHT_DIM_BOOST : 0))", draw_body)
        scrims_body = body(text, "    private void updateScrims() {")
        self.assertIn("if (scrimH == viewH) return;", scrims_body)
        self.assertEqual(scrims_body.count("new LinearGradient("), 2)
        home = read("HomeView.java")
        self.assertIn("if (wallpaper.draw(c, Ui.clamp(drawer.value), nightTarget)) return;", home)
        self.assertIn("if (wallpaper.active()) { sky.invalidate(); return; }", body(home, "    private void nightChanged() {"))


if __name__ == "__main__":
    unittest.main()
