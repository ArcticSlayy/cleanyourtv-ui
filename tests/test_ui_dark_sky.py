"""Theme "dark" keeps Home and Settings on the night sky instead of the time-of-day palette."""
import pathlib
import unittest

SRC = pathlib.Path(__file__).resolve().parent.parent / "launcher-ui" / "app" / "src" / "io" / "cleanyourtv" / "ui"


class DarkSky(unittest.TestCase):
    def test_dark_theme_uses_night_palette(self):
        for name in ("HomeView.java", "SettingsActivity.java"):
            text = (SRC / name).read_text(encoding="utf-8")
            self.assertIn('if ("dark".equals(Prefs.theme())) Shaders.dream(scene.palette);', text, name)
            self.assertIn("else Shaders.sky(scene.palette, System.currentTimeMillis(), wx.sunrise, wx.sunset);", text, name)


if __name__ == "__main__":
    unittest.main()
