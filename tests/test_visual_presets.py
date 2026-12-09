"""Visual presets: actual session/Prefs model and static native-dialog integration checks."""
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "launcher-ui/app/src/io/cleanyourtv/ui"

def read(name):
    return (SRC / name).read_text(encoding="utf-8")

class VisualPresetsSource(unittest.TestCase):
    def test_home_entry(self):
        settings = read("SettingsActivity.java")
        rows = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+_ROWS?) = (\d+)", settings)}
        labels = settings.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("Strings.get(R.string.visual_presets)"), rows["PRESETS_ROW"])
        self.assertEqual(rows["PRESETS_ROW"], rows["REMOTE_HELP_ROW"] + 1)
        self.assertLessEqual(len(adds), int(re.search(r"new Spring\[(\d+)\]", settings)[1]))
        self.assertIn('v[PRESETS_ROW] = "›";', settings)
        self.assertIn("if (row == REMOTE_HELP_ROW || row == PRESETS_ROW) return labels[row];", settings)
        self.assertIn("if (focus == REMOTE_HELP_ROW || focus == PRESETS_ROW || focus == WALLPAPER_ROW || focus == SPORTS_ROW || focus == settingLabels().length - 1) return;", settings)
        route = settings.split("screen == HOME_SETTINGS && focus == PRESETS_ROW) {")[1].split("} else")[0]
        self.assertIn("new VisualPresets(activity, this::invalidate)", route)
        pause = settings.split("void onPause() {")[1].split("super.onPause();")[0]
        self.assertIn("visualPresets.close();", pause)

    def test_local_preview_and_explicit_apply(self):
        dialog = read("VisualPresets.java")
        self.assertEqual(dialog.count("session.apply()"), 1)
        self.assertIn(".setPositiveButton(Strings.get(R.string.apply), (d, which) -> { session.apply();", dialog)
        self.assertIn(".setOnCancelListener(d -> cancelPreview())", dialog)
        self.assertIn("isNight(System.currentTimeMillis(), session.theme())", dialog)
        self.assertIn("return isNight(now, Prefs.theme());", read("HomeData.java"))
        self.assertIn("halo.drawPreview(canvas, card, 18 * k, k, session.glow());", dialog)
        self.assertEqual(set(re.findall(r"Prefs\.(set\w+)\(", read("VisualLookSession.java"))), {"setTheme", "setFocusGlow"})

class WallpaperSource(unittest.TestCase):
    def test_override_and_rotation(self):
        home = read("HomeView.java")
        self.assertIn("if (wallpaper.draw(c, Ui.clamp(drawer.value), nightTarget)) return;", home)
        self.assertIn("if (wallpaper.active() || b == bgTo) return;", home)
        self.assertIn("bgFrom = bgTo = null;", home)
        self.assertIn("wallpaper.close();", home.split("void pause() {")[1])
        wallpaper = read("HomeWallpaper.java")
        draw = wallpaper.split("boolean draw(Canvas")[1].split("void close()")[0]
        self.assertNotIn("decode", draw)
        self.assertNotIn("Prefs.", draw)
        self.assertIn("Prefs.advanceWallpaperIndex(", wallpaper)
        self.assertIn("WALLPAPER_ROW = 17, SPORTS_ROW = 18, COIN_ROWS = 19", read("SettingsActivity.java"))


class PictureSlidesSource(unittest.TestCase):
    def test_style_and_clock_integration(self):
        settings, dream = read("SettingsActivity.java"), read("DreamView.java")
        self.assertIn('STYLES = {"photos", "aurora", "pictures", "google"}', settings)
        self.assertIn('style.equals("pictures") ? Strings.get(R.string.personal_pictures)', settings)
        self.assertIn("new DreamView(c, Prefs.screensaverStyle())", read("Screensaver.java"))
        draw = dream.split("protected void onDraw(Canvas canvas)")[1].split("if (running) advance(up);")[0]
        self.assertIn("if (pictures.draw(canvas, up)) drawCorner(canvas, 1);", draw)
        self.assertIn("else drawFallback(canvas, up, 1);", draw)
        self.assertIn("if (pictures != null) return null;", dream.split("private Recs.Pick watchable()")[1])
        self.assertIn("if (pictures != null) pictures.stop();", dream)

    def test_worker_and_shared_decoder(self):
        slides = read("PictureSlides.java")
        self.assertIn("worker.execute(() -> {", slides)
        self.assertIn("HomeWallpaper.decode(HomeWallpaper.pictureFile(", slides)
        self.assertIn("current = null;  // one picture only", slides)
        self.assertIn("current = incoming = null;", slides)
        self.assertIn("gen != generation", slides)
        self.assertNotIn("decode(", slides.split("boolean draw(Canvas")[1])
        prefs = read("Prefs.java")
        self.assertIn('"dreamPictures", Context.MODE_MULTI_PROCESS', prefs)
        self.assertNotIn("version++", prefs.split("static void rememberDreamPicture(")[1].split("static int wallpaperDim()")[0])


class VisualPresetsBehavior(unittest.TestCase):
    def test_session_and_real_prefs(self):
        self.behavior("VisualPresetsTest", "PASS visual presets")

    def test_reduce_motion_and_real_prefs(self):
        self.behavior("ReduceMotionTest", "PASS reduce motion")

    def test_wallpaper_and_real_prefs(self):
        self.behavior("WallpaperTest", "PASS wallpaper")

    def test_picture_slides_and_real_prefs(self):
        self.behavior("PictureSlidesTest", "PASS picture slides")

    def behavior(self, main, expected):
        home = os.environ.get("JAVA_HOME")
        javac = str(Path(home) / "bin/javac") if home else shutil.which("javac")
        java = str(Path(home) / "bin/java") if home else shutil.which("java")
        if not javac or not java:
            self.skipTest("requires JDK")
        sources = sorted((ROOT / "tests/visual_presets").rglob("*.java"))
        sources += [ROOT / "tests/remote_health/android/content" / n for n in ("ComponentName.java", "ContentResolver.java")]
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([javac, "-encoding", "UTF-8", "-d", out, str(SRC / "Prefs.java"),
                                    str(SRC / "VisualLookSession.java"), str(SRC / "Spring.java"), str(SRC / "HomeWallpaper.java"),
                                    str(SRC / "PictureSlides.java"), *map(str, sources)],
                                   capture_output=True, text=True, timeout=60)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([java, "-cp", out, "io.cleanyourtv.ui." + main, out],
                                 capture_output=True, text=True, timeout=60)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn(expected, run.stdout)

if __name__ == "__main__": unittest.main()
