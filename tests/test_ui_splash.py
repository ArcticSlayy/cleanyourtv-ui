"""The Android 12+ Home theme keeps every base item and matches the splash to the window."""
import unittest
from pathlib import Path
from xml.etree import ElementTree

RES = Path(__file__).resolve().parents[1] / "launcher-ui/app/res"


class HomeSplash(unittest.TestCase):
    def test_splash_matches_home_window(self):
        def theme(folder):
            return ElementTree.parse(RES / folder / "styles.xml").find("style[@name='CleanYourTV.Home']")

        base, v31 = theme("values"), theme("values-v31")
        self.assertEqual(base.attrib, v31.attrib)
        items = {item.attrib["name"]: item.text for item in v31}
        splash = items.pop("android:windowSplashScreenBackground")
        self.assertEqual(splash, items["android:windowBackground"])
        self.assertTrue(splash.startswith("@color/"))
        self.assertEqual(items, {item.attrib["name"]: item.text for item in base})


if __name__ == "__main__":
    unittest.main()
