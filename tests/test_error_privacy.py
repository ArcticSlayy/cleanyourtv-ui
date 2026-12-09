"""Error privacy: failure logs and error dialogs carry no user data (search text, cities, URLs, paths, raw exceptions)."""
import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "launcher-ui/app"
SRC = APP / "src/io/cleanyourtv/ui"


def read(name):
    return (SRC / name).read_text(encoding="utf-8")


class ErrorPrivacySource(unittest.TestCase):
    def test_no_raw_exception_messages_in_logs_or_ui(self):
        allowed_get_message = {"NetPicture.java", "Recs.java", "Strings.java"}
        for path in sorted(SRC.glob("*.java")):
            text = path.read_text(encoding="utf-8")
            for line in text.splitlines():
                if "AppLog.w(" in line:
                    self.assertNotIn("getMessage(", line, f"{path.name}: {line.strip()}")
                    if path.name != "RemoteKeys.java":
                        self.assertNotIn(".toString()", line, f"{path.name}: {line.strip()}")
            if path.name not in allowed_get_message:
                self.assertNotIn(".getMessage()", text, path.name)
        for line in read("Recs.java").splitlines():
            if ".getMessage()" in line:
                self.assertIn("Strings.recsError(", line)

    def test_original_error_privacy_sites_use_fixed_categories(self):
        apps = read("HomeApps.java")
        self.assertIn('AppLog.w("app launch failed");', apps)
        self.assertIn('AppLog.w("logo not saved: write failed");', apps)
        self.assertNotIn('AppLog.w("couldn\'t open " + it.label', apps)

        settings = read("SettingsActivity.java")
        self.assertIn("Strings.get(R.string.couldnt_search_now_prefix) + Strings.get(R.string.ok_to_search_again)", settings)
        self.assertIn('AppLog.w("city search unavailable");', settings)
        self.assertIn('AppLog.w("Google screensaver settings unavailable");', settings)
        self.assertIn("Strings.get(R.string.error_prefix) + Strings.recsError(error)", settings)

        for locale in ("values", "values-pt", "values-uk"):
            names = {el.attrib["name"]: (el.text or "")
                     for el in ElementTree.parse(APP / "res" / locale / "strings.xml").getroot()
                     if el.tag == "string"}
            self.assertTrue(names.get("ok_to_search_again"), locale)
            self.assertTrue(names.get("try_again_later"), locale)

    def test_upstream_failure_paths_carry_no_user_data(self):
        lists = read("TmdbLists.java")
        for fixed in ('AppLog.w("tk lists unavailable");', 'AppLog.w("tk sign-out unavailable");',
                      'AppLog.w("tk pending sync failed");', 'AppLog.w("tk seen sync failed");',
                      'putString("tk_error", "TMDB " + e.code)', 'putString("tk_error", "unavailable")',
                      'throw new IOException("invalid response");'):
            self.assertIn(fixed, lists)

        login = read("TmdbLoginActivity.java")
        self.assertIn('st.error.matches("TMDB [0-9]{3}") ? st.error : Strings.get(R.string.try_again_later)', login)
        self.assertIn("Strings.get(R.string.couldnt_connect_prefix) + Strings.error(e)", login)

        watch = read("WatchNext.java")
        self.assertIn('AppLog.w("continue watching app launch failed: " + e.getClass().getSimpleName());', watch)
        self.assertNotIn("it.pkg", re.search(r"static boolean open\(.*?^\s{4}\}", watch, re.S | re.M).group(0).split("catch (ActivityNotFoundException")[2])
        self.assertNotIn("getMessage(", read("WatchArt.java"))
        self.assertNotIn("getMessage(", read("WatchProviders.java"))

        data = read("HomeData.java")
        for fixed in ('AppLog.w("weather: no network callback");', 'AppLog.w("prices unavailable");',
                      'AppLog.w("weather unavailable");'):
            self.assertIn(fixed, data)
        fx_block = data.split("private void refreshFx(")[1].split("private volatile long")[0]
        self.assertNotIn("AppLog", fx_block)
        self.assertIn("R.string.invalid_currency_pair : R.string.duplicate_currency_pair", read("SettingsActivity.java"))

        self.assertIn('AppLog.w("deep link unavailable");', read("DeepLinks.java"))
        self.assertIn('AppLog.w("deep link opened");', read("DeepLinks.java"))
        self.assertNotIn('AppLog.w("deep link -> " + url)', read("DeepLinks.java"))
        self.assertIn('AppLog.w("screensaver: photo unavailable");', read("DreamView.java"))
        self.assertIn('AppLog.w("explore feed unavailable");', read("ExploreActivity.java"))
        self.assertIn('AppLog.w("config.json not applied");', read("TvConfig.java"))
        self.assertIn('AppLog.w("config.json: button skipped");', read("TvConfig.java"))
        self.assertIn('AppLog.w("config.json: app_keys entry skipped");', read("TvConfig.java"))

        for name in ("DetailActivity.java", "EpisodeList.java", "ExploreActivity.java",
                     "GridActivity.java", "PersonActivity.java", "ServicesActivity.java", "TitleMenu.java"):
            self.assertIn("Strings.error(", read(name), name)


class ErrorPrivacyBehavior(unittest.TestCase):
    def test_strings_error_and_recs_error_strip_operands(self):
        home = os.environ.get("JAVA_HOME")
        javac = str(Path(home) / "bin/javac") if home else shutil.which("javac")
        java = str(Path(home) / "bin/java") if home else shutil.which("java")
        if not javac or not java:
            self.skipTest("requires JDK")
        sources = sorted((ROOT / "tests/error_privacy").rglob("*.java"))
        with tempfile.TemporaryDirectory() as out:
            build = subprocess.run([javac, "-encoding", "UTF-8", "-d", out, str(SRC / "Strings.java"),
                                    *map(str, sources)], capture_output=True, text=True, timeout=60)
            self.assertEqual(build.returncode, 0, build.stdout + build.stderr)
            run = subprocess.run([java, "-ea", "-cp", out, "io.cleanyourtv.ui.ErrorPrivacyTest"],
                                 capture_output=True, text=True, timeout=60)
            self.assertEqual(run.returncode, 0, run.stdout + run.stderr)
            self.assertIn("PASS error privacy", run.stdout)


if __name__ == "__main__":
    unittest.main()
