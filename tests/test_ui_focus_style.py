"""Opt-in focus palette, shared by Canvas and View-based controls."""
import json
import re
import unittest
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "launcher-ui"
APP = UI / "app"
SRC = APP / "src/io/cleanyourtv/ui"


def read(name):
    return (SRC / name).read_text(encoding="utf-8")


class FocusStyleSource(unittest.TestCase):
    def test_solid_default_and_invalid_config_ignored(self):
        prefs = read("Prefs.java")
        self.assertIn('sp().getString("focusStyle", "solid")', prefs)
        self.assertIn('return validFocusStyle(v) ? v : "solid";', prefs)
        self.assertIn('return "solid".equals(v) || "glass".equals(v);', prefs)
        setter = prefs.split("static void setFocusStyle(String v) {")[1].split("\n    }")[0]
        self.assertLess(setter.index("if (!validFocusStyle(v)) return;"), setter.index('put("focusStyle", v);'))
        self.assertIn('glassFocus = "glass".equals(v);', setter)
        self.assertEqual(prefs.count('glassFocus = "glass".equals(focusStyle());'), 2)  # init and reload
        cfg = read("TvConfig.java")
        self.assertIn('if (o.has("focus_style"))', cfg)
        self.assertIn('String style = o.optString("focus_style");', cfg)
        self.assertIn('if (Prefs.validFocusStyle(style)) Prefs.setFocusStyle(style);', cfg)
        self.assertEqual(json.loads((UI / "config.example.json").read_text(encoding="utf-8"))["focus_style"], "solid")

    def test_focus_precedes_coins_without_reindexing(self):
        settings = read("SettingsActivity.java")
        self.assertIn("COIN_ROWS = 19;", settings)
        self.assertIn("FOCUS_ROW = DRAWING_ROW + 1, FIRST_COIN_ROW = FOCUS_ROW + 1", settings)
        labels = settings.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("Strings.get(R.string.focus_style)"), 21)
        self.assertEqual(adds.index('"Bitcoin"'), 22)
        self.assertEqual(int(re.search(r"new Spring\[(\d+)\]", settings)[1]), len(adds))
        self.assertIn("v[FOCUS_ROW] = Strings.get(Prefs.glassFocus ? R.string.focus_glass : R.string.focus_solid);", settings)
        self.assertIn('case FOCUS_ROW: Prefs.setFocusStyle(Prefs.glassFocus ? "solid" : "glass"); return;', settings)
        for locale in ("values", "values-pt", "values-uk"):
            strings = ElementTree.parse(APP / "res" / locale / "strings.xml")
            for name in ("focus_style", "focus_solid", "focus_glass"):
                self.assertTrue(strings.find(f"string[@name='{name}']").text, locale)

    def test_shared_glass_palette_and_focused_text(self):
        ui = read("Ui.java")
        self.assertIn("GLASS_FOCUS_FILL = 0x38FFFFFF", ui)
        self.assertIn("GLASS_FOCUS_RIM = 0xB3FFFFFF", ui)
        self.assertIn("return Prefs.glassFocus ? GLASS_FOCUS_FILL : solid;", ui)
        # All of the foreground RGB bits become white, preserving only the original alpha.
        self.assertIn("return Prefs.glassFocus ? (solid | 0x00FFFFFF) : solid;", ui)
        self.assertIn("return 2 * c.getResources().getDisplayMetrics().density;", ui)
        self.assertIn("alpha(focusFill(solid), f)", ui)
        self.assertIn("alpha(GLASS_FOCUS_RIM, f)", ui)
        home = read("HomeView.java")
        self.assertEqual(home.count("Ui.drawFocus("), 3)  # tabs, top buttons, drawer
        self.assertNotRegex(home, r"blend\([^;]*, (?:L_)?INK, (?:f|focus)\)")
        self.assertEqual(home.count("Ui.focusText("), 3)
        settings = read("SettingsActivity.java")
        self.assertIn("Ui.drawFocus(getContext(), c, tmp, r, white, 0xFFF5F5F7, f);", settings)
        self.assertIn("b = Ui.focusText(b);", settings)
        self.assertNotIn("blend(", settings)
        tvui = read("TvUi.java")
        self.assertIn("round(Ui.focusFill(INK), radius)", tvui)
        self.assertIn("d.setStroke(Math.round(Ui.focusStroke(c)), Ui.GLASS_FOCUS_RIM);", tvui)
        action = tvui.split("private void paint() {")[1].split("\n        }")[0]
        self.assertIn("f ? focus(getContext(), 40 * k)", action)
        self.assertEqual(action.count("Ui.focusText(0xFF14161A)"), 2)
        for name in ("TvUi.java", "ExploreActivity.java", "ServicesActivity.java", "SportsActivity.java"):
            self.assertNotRegex(read(name), r"(?:has|focused|f) \? (?:0xFF14161A|0x9914161A|0x99141616|TvUi\.BG) :", name)


if __name__ == "__main__":
    unittest.main()
