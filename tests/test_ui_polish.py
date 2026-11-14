"""JVM behavior tests for launcher-ui; no device or credentials.

Run with JAVA_HOME and ANDROID_HOME set:
  python3 -m unittest discover -s tests -p test_ui_polish.py -v
Android graphics/framework and app service boundaries (Recs, Scene, HomeData, etc.)
are faked. Production Java is compiled unchanged and exercised by the Java tests,
not source extraction or copied selection logic. Graphics fakes record colors and
work counts; they do not prove Android rasterization, GPU behavior or TV appearance.
"""
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import unittest
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / "tests/ui_polish"
WORK = Path(os.environ.get("CLEANYOURTV_TEST_WORK", ROOT / "work")) / "ui-polish-tests"
JSON_SHA = "3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed"


class UiPolishBehavior(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        java_home = os.environ.get("JAVA_HOME")
        sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
        if not java_home or not sdk:
            raise unittest.SkipTest("JVM behavior tests require JAVA_HOME and ANDROID_HOME")
        javac = str(Path(java_home) / "bin/javac")
        cls.java = str(Path(java_home) / "bin/java")
        android = sorted((Path(sdk) / "platforms").glob("android-*/android.jar"))[-1]
        jar = WORK / "lib/json-20240303.jar"
        jar.parent.mkdir(parents=True, exist_ok=True)
        if not jar.exists():
            jar.write_bytes(urllib.request.urlopen(
                "https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar",
                timeout=30).read())
        if hashlib.sha256(jar.read_bytes()).hexdigest() != JSON_SHA:
            raise AssertionError("test-only JSON jar checksum mismatch")
        prod, runtime = WORK / "production", WORK / "runtime"
        for d in (prod, runtime):
            if d.exists():
                shutil.rmtree(d)
            d.mkdir(parents=True)
        src = list((ROOT / "launcher-ui/app/src").rglob("*.java"))
        src += list((FIXTURES / "compile").rglob("*.java"))
        cls.command([javac, "-nowarn", "-encoding", "UTF-8", "-source", "8", "-target", "8",
                     "-cp", str(android), "-d", str(prod), *map(str, src)])
        cls.cp = os.pathsep.join(map(str, (runtime, prod, jar, android)))
        cls.command([javac, "-nowarn", "-encoding", "UTF-8", "-cp", cls.cp,
                     "-d", str(runtime), *map(str, (FIXTURES / "runtime").rglob("*.java")),
                     str(FIXTURES / "BehaviorTest.java"), str(FIXTURES / "AdaptiveGlowTest.java"), str(FIXTURES / "WallpaperTest.java"), str(FIXTURES / "DiscoveryTest.java")])

    @staticmethod
    def command(args):
        result = subprocess.run(args, cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)
        return result.stdout

    def behavior(self, name):
        output = self.command([self.java, "-ea", "-cp", self.cp, "io.cleanyourtv.ui.BehaviorTest", name,
                               str(WORK / name)])
        self.assertIn("PASS " + name, output)

    def discovery(self, name):
        output = self.command([self.java, '-ea', '-cp', self.cp, 'io.cleanyourtv.ui.DiscoveryTest', name, str(WORK / ('discovery-' + name))])
        self.assertIn('PASS ' + name, output)

    def test_discovery_dual_category(self): self.discovery('dual')
    def test_discovery_standard_system_intent(self): self.discovery('standard')
    def test_discovery_without_banner(self): self.discovery('noart')
    def test_discovery_manifest_visibility(self):
        import xml.etree.ElementTree as ET
        # Repository-owned local XML only; no DTD or external/untrusted document input.
        tree = ET.parse(ROOT / 'launcher-ui/app/AndroidManifest.xml')
        name = '{http://schemas.android.com/apk/res/android}name'
        categories = set()
        for intent in tree.findall('./queries/intent'):
            action, category = intent.find('action'), intent.find('category')
            if action is not None and category is not None and action.get(name) == 'android.intent.action.MAIN':
                categories.add(category.get(name))
        self.assertEqual(categories, {'android.intent.category.LEANBACK_LAUNCHER', 'android.intent.category.LAUNCHER'})
        self.assertNotIn('android.permission.QUERY_ALL_PACKAGES', {p.get(name) for p in tree.findall('./uses-permission')})

    def wallpaper(self, name):
        output = self.command([self.java, '-ea', '-cp', self.cp, 'io.cleanyourtv.ui.WallpaperTest', name, str(WORK / ('wallpaper-' + name))])
        self.assertIn('PASS ' + name, output)

    def test_wallpaper_defaults(self): self.wallpaper('defaults')
    def test_wallpaper_valid(self): self.wallpaper('valid')
    def test_wallpaper_invalid(self): self.wallpaper('invalid')
    def test_wallpaper_release(self): self.wallpaper('release')
    def test_wallpaper_settings(self): self.wallpaper('settings')
    def test_wallpaper_rotation(self): self.wallpaper('rotation')

    def test_reduce_motion(self):
        self.behavior("reduce_motion")

    def test_glow_persistence(self):
        self.behavior("glow_persistence")

    def test_glow_draw(self):
        self.behavior("glow_draw")

    def test_settings_glow(self):
        self.behavior("settings_glow")

    def test_sports_toggle(self):
        self.behavior("sports_toggle")

    def test_sports_config(self):
        self.behavior("sports_config")

    def test_sports_targets(self):
        self.behavior("sports_targets")

    def test_sports_home(self):
        self.behavior("sports_home")

    def test_sports_hub(self):
        self.behavior("sports_hub")

    def test_stationary_overlay(self):
        self.behavior("stationary_overlay")

    def test_frame_wakeups(self):
        self.behavior("frame_wakeups")

    def test_sports_bounds(self):
        self.behavior("sports_bounds")

    def test_settings_city(self):
        self.behavior("settings_city")

    def test_frame_lifecycle(self):
        self.behavior("frame_lifecycle")

    def test_config_glow(self):
        self.behavior("config_glow")

    def adaptive(self, name):
        output = self.command([self.java, "-ea", "-cp", self.cp, "io.cleanyourtv.ui.AdaptiveGlowTest", name,
                               str(WORK / name)])
        self.assertIn("PASS " + name, output)

    def test_adaptive_shelf_brands(self):
        self.adaptive("shelf_brands")

    def test_adaptive_grid_brands(self):
        self.adaptive("grid_brands")

    def test_adaptive_artwork(self):
        self.adaptive("artwork")

    def test_adaptive_safe_artwork(self):
        self.adaptive("safe_artwork")

    def test_adaptive_off_cache(self):
        self.adaptive("off_cache")

    def test_adaptive_custom_precedence(self):
        self.adaptive("custom_precedence")

    def test_adaptive_custom_fallback(self):
        self.adaptive("custom_fallback")

    def test_adaptive_art_cards(self):
        self.adaptive("art_cards")

    def test_adaptive_art_cards_off(self):
        self.adaptive("art_cards_off")

    def test_adaptive_custom_alpha(self):
        self.adaptive("custom_alpha")

    def test_adaptive_idle_on(self):
        self.adaptive("idle_on")


class CustomTileCache(unittest.TestCase):
    """Production CustomTiles, real host PNG/filesystem; fake HTTPS, no network/device."""
    @classmethod
    def setUpClass(cls):
        UiPolishBehavior.setUpClass()
        cls.java = UiPolishBehavior.java
        cls.work = WORK.parent / 'tile-cache-tests'
        runtime = cls.work / 'runtime'
        if runtime.exists():
            shutil.rmtree(runtime)
        shutil.copytree(WORK / 'runtime', runtime)
        cls.cp = os.pathsep.join([str(runtime), *UiPolishBehavior.cp.split(os.pathsep)[1:]])
        fixture = ROOT / 'tests/tile_cache'
        UiPolishBehavior.command([str(Path(os.environ['JAVA_HOME']) / 'bin/javac'),
            '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp, '-d', str(runtime),
            *map(str, (fixture / 'runtime').rglob('*.java')), str(fixture / 'CustomTilesTest.java')])

    def behavior(self, name):
        output = UiPolishBehavior.command([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.CustomTilesTest', name, str(self.work / name)])
        self.assertIn('PASS ' + name, output)

    def test_colliding_https_urls_do_not_return_first_image(self):
        self.behavior('collision')

    def test_changed_url_never_returns_previous_image(self):
        self.behavior('changed')

    def test_identical_identity_reuses_cache(self):
        self.behavior('reuse')

    def test_same_basename_distinct_content_and_package(self):
        self.behavior('basename')

    def test_legacy_entries_ignored_and_left_untouched(self):
        self.behavior('legacy')

    def test_non_url_null_empty_and_fit_unchanged(self):
        self.behavior('semantics')

    def test_download_error_log_is_value_free(self):
        self.behavior('privacy')


if __name__ == "__main__":
    unittest.main()
