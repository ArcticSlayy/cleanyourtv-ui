"""Remote help: host-side classifier and source checks, no device or shared fake UI runtime."""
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


class RemoteHelpSource(unittest.TestCase):
    def test_home_row_is_reachable_and_not_a_toggle(self):
        settings = read("SettingsActivity.java")
        rows = dict(re.findall(r"\b([A-Z_]+_ROWS?) = (\d+)", settings))
        labels = settings.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("Strings.get(R.string.remote_help)"), int(rows["REMOTE_HELP_ROW"]))
        self.assertEqual(int(rows["COIN_ROWS"]), int(rows["SPORTS_ROW"]) + 1)
        self.assertLessEqual(len(adds), int(re.search(r"new Spring\[(\d+)\]", settings)[1]))
        self.assertIn("if (row == REMOTE_HELP_ROW || row == PRESETS_ROW) return labels[row];", settings)
        self.assertIn("if (focus == REMOTE_HELP_ROW || focus == PRESETS_ROW || focus == WALLPAPER_ROW || focus == SPORTS_ROW || focus == settingLabels().length - 1) return;", settings)
        self.assertIn("case HOME_SETTINGS: return settingLabels().length;", settings)
        self.assertIn("@Override public void click(int id) { activate(); }", settings)
        route = settings.split("screen == HOME_SETTINGS && focus == REMOTE_HELP_ROW) {")[1].split("} else")[0]
        self.assertIn("activity.remoteHelp = RemoteHelp.show(activity);", route)
        self.assertIn("return;", route)
        self.assertIn("case MAIN: return 9;", settings)

    def test_only_open_reads_and_leaving_dismisses(self):
        settings, help = read("SettingsActivity.java"), read("RemoteHelp.java")
        self.assertEqual(settings.count("RemoteHelp.show("), 1)
        self.assertEqual(help.count("RemoteHealth.read("), 1)
        pause = settings.split("@Override protected void onPause() {")[1].split("super.onPause();")[0]
        self.assertIn("remoteHelp.dismiss();", pause)
        self.assertIn("remoteHelp = null;", pause)
        self.assertEqual(help.count("startActivity("), 1)
        self.assertLess(help.index(".setPositiveButton("), help.index("dialog.dismiss();"))
        self.assertLess(help.index("dialog.dismiss();"), help.index("startActivity("))
        self.assertIn("Settings.ACTION_ACCESSIBILITY_SETTINGS", help)
        self.assertIn("catch (RuntimeException unavailable)", help)
        self.assertIn("R.string.remote_help_settings_unavailable", help)
        self.assertIn(".setNegativeButton(Strings.get(R.string.close), null)", help)
        self.assertNotIn("Settings.Secure.put", read("RemoteHealth.java"))
        self.assertNotIn("Ui.tr(", help)


class RemoteHealthBehavior(unittest.TestCase):
    def test_classifier_and_provider_observations(self):
        home = os.environ.get("JAVA_HOME")
        javac = str(Path(home) / "bin/javac") if home else shutil.which("javac")
        java = str(Path(home) / "bin/java") if home else shutil.which("java")
        if not javac or not java:
            self.skipTest("requires JDK")
        sources = sorted((ROOT / "tests/remote_health").rglob("*.java"))
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([javac, "-encoding", "UTF-8", "-d", out, str(SRC / "RemoteHealth.java"),
                                    *map(str, sources)], capture_output=True, text=True, timeout=60)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([java, "-cp", out, "io.cleanyourtv.ui.RemoteHealthTest"],
                                 capture_output=True, text=True, timeout=60)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn("PASS remote health", run.stdout)


if __name__ == "__main__":
    unittest.main()
