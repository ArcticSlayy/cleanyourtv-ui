"""Custom tile cache identity and value-free error logs."""
import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "launcher-ui/app/src/io/cleanyourtv/ui/CustomTiles.java"


class CustomTileCache(unittest.TestCase):
    def test_logo_uses_full_identity(self):
        source = SOURCE.read_text(encoding="utf-8")
        self.assertIn('diskKey(pkg, source) + ".png"', source)
        self.assertNotIn(".hashCode()", source)

    def test_failed_download_logs_no_values(self):
        source = SOURCE.read_text(encoding="utf-8")
        logo = source.split("static Bitmap logo(", 1)[1].split("\n    }", 1)[0]
        self.assertEqual(re.findall(r"AppLog\.w\((.*)\);", logo), ['"Custom tile logo failed"'])

    def test_colliding_urls_get_distinct_keys(self):
        home = os.environ.get("JAVA_HOME")
        sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
        if not home or not sdk:
            self.skipTest("requires JAVA_HOME and ANDROID_HOME")
        jars = list((Path(sdk) / "platforms").glob("android-*/android.jar"))
        self.assertTrue(jars, "Android platform jar missing")
        android = max(jars, key=lambda p: tuple(int(n) for n in re.findall(r"\d+", p.parent.name)))
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([str(Path(home) / "bin/javac"), "-nowarn", "-encoding", "UTF-8",
                                    "-cp", str(android), "-d", out, str(SOURCE),
                                    str(ROOT / "tests/custom_tiles/CustomTilesTest.java")],
                                   capture_output=True, text=True, timeout=60)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([str(Path(home) / "bin/java"), "-cp", os.pathsep.join([out, str(android)]),
                                  "io.cleanyourtv.ui.CustomTilesTest"], capture_output=True, text=True, timeout=60)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn("PASS custom tile identity", run.stdout)


if __name__ == "__main__":
    unittest.main()
