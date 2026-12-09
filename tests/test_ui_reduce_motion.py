"""Reduce motion: static integration, independent of Java/Android runtime."""
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "launcher-ui/app"
SRC = APP / "src/io/cleanyourtv/ui"


def read(name):
    return (SRC / name).read_text(encoding="utf-8")


class ReduceMotionSource(unittest.TestCase):
    def test_one_read_for_all_frame_springs(self):
        home = read("HomeView.java")
        frame = home.split("public void doFrame(long frameTimeNanos) {")[1].split("private void wake()")[0]
        self.assertEqual(frame.count("Prefs.reduceMotion()"), 1)
        for name in ("tileFocus", "statusFocus", "topFocus", "cardFocus", "watchFocus", "drawerFocus", "gridFocus"):
            self.assertIn(f"step({name}, dt, reduceMotion)", frame)
        for name in ("heroFocus", "drawer", "sheet", "scroll"):
            self.assertIn(f"{name}.step(dt, reduceMotion)", frame)
        self.assertIn("step(tileSlide, dt, reduceMotion) | step(topSlide, dt, reduceMotion)", home)
        self.assertIn("moveLift.step(dt, reduceMotion)", home)
        self.assertIn("for (Spring s : springs) moving |= s.step(dt, reduceMotion);", home)
        self.assertNotIn("Prefs", read("Spring.java"))
        prefs = read("Prefs.java")
        self.assertIn("if (motionVersion != current)", prefs)
        self.assertIn('motionReduced = sp().getBoolean("reduceMotion", false);', prefs)
        reload = prefs.split("static void reload() {")[1].split("\n    }")[0]
        self.assertIn("motionVersion = -1;", reload)

    def test_cached_localized_home_setting(self):
        settings = read("SettingsActivity.java")
        rows = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+_ROWS?) = (\d+)", settings)}
        labels = settings.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("motionLabel"), rows["MOTION_ROW"])
        self.assertEqual(rows["MOTION_ROW"], rows["PRESETS_ROW"] + 1)
        self.assertEqual(rows["COIN_ROWS"], rows["WALLPAPER_ROW"] + 1)
        self.assertLessEqual(len(adds), int(re.search(r"new Spring\[(\d+)\]", settings)[1]))
        self.assertIn("v[MOTION_ROW] = motionValue;", settings)
        self.assertIn("return motionSummary;", settings)
        cache = settings.split("private void refreshMotionText() {")[1].split("\n        }")[0]
        self.assertIn("motionTextVersion == Prefs.version && Ui.language.equals(motionLanguage)", cache)
        self.assertIn('motionSummary = motionLabel + ", " + motionValue;', cache)
        toggle = settings.split("case MOTION_ROW:")[1].split("case NOW_PLAYING_ROW:")[0]
        self.assertIn("Prefs.setReduceMotion(!Prefs.reduceMotion());", toggle)
        self.assertIn("return;", toggle)
        self.assertIn("moving |= pop[i].step(dt, reduceMotion);", settings)
        self.assertIn("if (!reduceMotion) skySeconds += dt;", settings)
        for locale in ("values", "values-pt", "values-uk"):
            xml = ElementTree.parse(APP / "res" / locale / "strings.xml")
            self.assertTrue(xml.find("string[@name='reduce_motion']").text)

    def test_reduced_motion_preserves_state_and_skips_transitions(self):
        home = read("HomeView.java")
        self.assertIn("wiggle = reduceMotion ? 0 :", home)
        self.assertIn("float t = Prefs.reduceMotion() ? 1 : Ui.clamp((up - nightAt)", home)
        self.assertIn("float t = Prefs.reduceMotion() ? 1 : Ui.clamp((up - start)", home)
        self.assertIn("float a = Prefs.reduceMotion() ? 1 : Math.min", home)
        dream = read("DreamView.java")
        self.assertIn("float u = Prefs.reduceMotion() ? 0 :", dream)
        self.assertIn("float t = Prefs.reduceMotion() ? 1 : Ui.clamp(elapsed", dream)
        self.assertIn("float out = Prefs.reduceMotion() ? 0 :", dream)
        self.assertIn("float t = Prefs.reduceMotion() ? 0 : (up - startedAt)", dream)
        self.assertIn("incoming != null && (Prefs.reduceMotion() ||", dream)


if __name__ == "__main__":
    unittest.main()
