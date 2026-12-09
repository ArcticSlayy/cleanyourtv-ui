"""The optional Stremio button: pure detail-URI rules plus launcher wiring."""
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "launcher-ui/app"
SRC = APP / "src/io/cleanyourtv/ui"


class StremioSource(unittest.TestCase):
    def test_opt_in_and_manifest_visibility(self):
        prefs = (SRC / "Prefs.java").read_text(encoding="utf-8")
        self.assertIn('getBoolean("stremioButton", false)', prefs)
        links = (SRC / "DeepLinks.java").read_text(encoding="utf-8")
        self.assertIn("if (!Prefs.stremioButton()) return false;", links)
        self.assertIn("getPackageInfo(STREMIO, 0)", links)
        self.assertIn("if (!open(c, STREMIO, url))", links)
        queries = ElementTree.parse(APP / "AndroidManifest.xml").getroot().find("queries")
        packages = {p.attrib["{http://schemas.android.com/apk/res/android}name"] for p in queries.findall("package")}
        self.assertIn("com.stremio.one", packages)

    def test_title_and_episode_wiring(self):
        detail = (SRC / "DetailActivity.java").read_text(encoding="utf-8")
        self.assertIn('externalIds.optString("imdb_id", null)', detail)
        self.assertLess(detail.index("actions.addView(stremioButton)"), detail.index("actions.addView(primaryButton)"))
        self.assertIn("initialFocus = actions.getChildAt(0);", detail)
        self.assertIn("if (stremioButton == null && !keyPressed", detail)
        episodes = (SRC / "EpisodeList.java").read_text(encoding="utf-8")
        self.assertIn("StremioUris.episode(stremioImdb, season, number)", episodes)
        self.assertIn("if (!hasProviders && stremioUrl == null)", episodes)

    def test_switch_precedes_coins_and_does_not_reindex_preferences(self):
        settings = (SRC / "SettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn("COIN_ROWS = 19;", settings)
        self.assertIn("STREMIO_ROW = COIN_ROWS, DRAWING_ROW = STREMIO_ROW + 1, FOCUS_ROW = DRAWING_ROW + 1, FIRST_COIN_ROW = FOCUS_ROW + 1", settings)
        self.assertLess(settings.index("l.add(Strings.get(R.string.stremio_button))"), settings.index('l.add("Bitcoin")'))
        self.assertIn("Prefs.setCoin(focus - FIRST_COIN_ROW", settings)
        self.assertIn("i >= FIRST_COIN_ROW && i < labels.length - 1", settings)
        for locale in ("values", "values-pt", "values-uk"):
            strings = ElementTree.parse(APP / "res" / locale / "strings.xml").getroot()
            for name in ("stremio_button", "open_in_stremio"):
                self.assertIsNotNone(strings.find(f"string[@name='{name}']"), locale)


class StremioUriBehavior(unittest.TestCase):
    def test_detail_uris(self):
        home = os.environ.get("JAVA_HOME")
        javac = str(Path(home) / "bin/javac") if home else shutil.which("javac")
        java = str(Path(home) / "bin/java") if home else shutil.which("java")
        if not javac or not java:
            self.skipTest("needs a JDK (JAVA_HOME or javac and java)")
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([javac, "-encoding", "UTF-8", "-d", out, str(SRC / "StremioUris.java"),
                                    str(ROOT / "tests/stremio/StremioUrisTest.java")],
                                   capture_output=True, text=True, timeout=120)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([java, "-ea", "-cp", out, "io.cleanyourtv.ui.StremioUrisTest"],
                                 capture_output=True, text=True, timeout=120)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn("StremioUris: OK", run.stdout)
