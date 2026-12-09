"""Adaptive glow: feature-local Java sampler/gate tests and integration source checks."""
import json
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "launcher-ui"
SRC = UI / "app/src/io/cleanyourtv/ui"


def read(name):
    return (SRC / name).read_text(encoding="utf-8")


class AdaptiveGlowSource(unittest.TestCase):
    def test_opt_in_and_settings_row(self):
        self.assertIs(json.loads((UI / "config.example.json").read_text(encoding="utf-8"))["focus_glow"], False)
        self.assertIn('sp().getBoolean("focusGlow", false)', read("Prefs.java"))
        self.assertIn('put("focusGlow", on)', read("Prefs.java"))
        config = read("TvConfig.java")
        self.assertIn('o.get("focus_glow") instanceof Boolean', config)
        self.assertIn('if (o.has("focus_glow")) Prefs.setFocusGlow(o.getBoolean("focus_glow"));', config)
        settings = read("SettingsActivity.java")
        rows = {k: int(v) for k, v in re.findall(r"\b([A-Z_]+_ROWS?) = (\d+)", settings)}
        labels = settings.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("Strings.get(R.string.focus_glow)"), rows["GLOW_ROW"])
        self.assertLess(rows["GLOW_ROW"], rows["COIN_ROWS"])
        self.assertLessEqual(len(adds), int(re.search(r"new Spring\[(\d+)\]", settings)[1]))
        self.assertIn("v[GLOW_ROW] = onOff(Prefs.focusGlow());", settings)
        self.assertIn("case GLOW_ROW: Prefs.setFocusGlow(!Prefs.focusGlow());", settings)

    def test_three_home_surfaces_and_cached_legacy_renderer(self):
        home = read("HomeView.java")
        for method, draw in [("drawShelfTile", "focusGlow.draw(c, tmp, r0, f, k, it);"),
                             ("drawCard", "focusGlow.draw(c, cell, r, fc, k, it);"),
                             ("drawLightCard", "focusGlow.draw(c, tmp, r0, f, k, b);")]:
            body = home.split("private void " + method + "(")[1].split("\n    private ")[0]
            self.assertIn(draw, body)
        glow = read("FocusGlow.java")
        self.assertIn("masks.draw(canvas, shape, radius, 24 * scale, tint);", glow)
        self.assertNotIn("Ui.LEGACY", glow)
        self.assertNotIn("Backdrop.GLASS", glow)
        self.assertNotIn("Choreographer", glow)

    def test_owner_accent_precedence_and_cache(self):
        item = read("HomeApps.java").split("int glowColor() {")[1].split("return glowColor;")[0]
        order = ["if (glowColor == 0)", "CustomTiles.color(pkg)", "boolean customLogo = logo != null",
                 "known(pkg)", "GlowColor.from(logo)", "GlowColor.from(tile)", "GlowColor.NEUTRAL"]
        self.assertEqual([item.index(x) for x in order], sorted(item.index(x) for x in order))
        self.assertIn('("custom:" + pkg).equals(key)', item)
        art = read("Backdrop.java").split("int glowColor() {")[1].split("return glowColor;")[0]
        self.assertIn("if (glowColor == 0)", art)
        self.assertIn("GlowColor.fromPixels(frost)", art)
        self.assertNotIn("GlowColor.from(", art)


class AdaptiveGlowBehavior(unittest.TestCase):
    def test_sampler_and_focus_gate(self):
        home = os.environ.get("JAVA_HOME")
        javac = str(Path(home) / "bin/javac") if home else shutil.which("javac")
        java = str(Path(home) / "bin/java") if home else shutil.which("java")
        if not javac or not java:
            self.skipTest("requires JDK")
        sources = sorted((ROOT / "tests/adaptive_glow").rglob("*.java"))
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([javac, "-encoding", "UTF-8", "-d", out, str(SRC / "GlowColor.java"),
                                    str(SRC / "FocusGlow.java"), *map(str, sources)],
                                   capture_output=True, text=True, timeout=60)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([java, "-cp", out, "io.cleanyourtv.ui.AdaptiveGlowTest"],
                                 capture_output=True, text=True, timeout=60)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn("PASS adaptive focus glow", run.stdout)


if __name__ == "__main__":
    unittest.main()
