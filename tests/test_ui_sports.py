"""Sports shortcut integration: source/resource guards; device behavior is a separate gate."""
import json
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

UI = Path(__file__).resolve().parents[1] / "launcher-ui"
SRC = UI / "app/src/io/cleanyourtv/ui"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def read(name):
    return (SRC / name).read_text(encoding="utf-8")


class SportsSource(unittest.TestCase):
    def test_off_by_default_and_private_entry(self):
        self.assertIn('getBoolean("showSports", false)', read("Prefs.java"))
        self.assertIs(json.loads((UI / "config.example.json").read_text(encoding="utf-8"))["show_sports"], False)
        manifest = ET.parse(UI / "app/AndroidManifest.xml").getroot()
        activity = next(a for a in manifest.findall("application/activity")
                        if a.get(ANDROID + "name") == ".SportsActivity")
        self.assertEqual(activity.get(ANDROID + "exported"), "false")
        self.assertEqual(activity.get(ANDROID + "process"), ":home")
        self.assertFalse(activity.findall("intent-filter"))
        self.assertNotIn("Sports", read("HomeView.java"), "no Sports-only index or navigation path")

    def test_home_top_action_uses_shared_order_and_is_optional(self):
        apps = read("HomeApps.java")
        self.assertIn('TOP_SPORTS = "sports"', apps)
        self.assertIn("TOP_SETTINGS, TOP_SPORTS, TOP_STORE", apps)
        self.assertIn("static final int MAX_TOP = TOP_ALL.size();", apps)
        keys = apps.split("static List<String> topButtonKeys() {")[1].split("\n    }")[0]
        self.assertIn("TOP_ALL.contains(key)", keys)
        self.assertIn("for (String key : TOP_ALL)", keys)
        top = apps.split("static List<Item> topButtons(Context c) {")[1].split("\n    }")[0]
        self.assertIn("for (String key : topButtonKeys())", top)
        sports = top.split("case TOP_SPORTS:")[1].split("break;")[0]
        self.assertIn('if (Prefs.showSports()) items.add(action(SPORTS, key, Strings.get(R.string.sports_button), "live_tv"));', sports)
        launch = apps.split("case SPORTS:")[1].split("break;")[0]
        self.assertIn("if (!Prefs.showSports()) return false;", launch)
        self.assertIn("new ComponentName(a, SportsActivity.class)", launch)
        view = read("HomeView.java")
        for wiring in ("lightButtons.addAll(HomeApps.topButtons(null))", "HomeApps.topButtons(c)",
                       "it = lightButtons.get(topIndex - 3)", "lightButtons.get(i).symbol",
                       "String label = lightButtons.get(i).label", "Math.min(2 + lightButtons.size(), topIndex",
                       "i < 3 + lightButtons.size(); i++) out.add(a11yId(Z_TOP, i))",
                       "if (i >= 3) return label(lightButtons, i - 3)",
                       "Prefs.setTopButtons(VisibleOrder.replace(HomeApps.topButtonKeys(), shown))"):
            self.assertIn(wiring, view)

    def test_settings_entry_and_toggle(self):
        s = read("SettingsActivity.java")
        rows = dict((k, int(v)) for k, v in re.findall(r"\b([A-Z_]+_ROWS?) = (\d+)", s))
        labels = s.split("private String[] settingLabels() {")[1].split("return l.toArray")[0]
        adds = re.findall(r"l\.add\(([^;]*)\);", labels)
        self.assertEqual(adds.index("Strings.get(R.string.sports_title)"), rows["SPORTS_ROW"])
        self.assertEqual(rows["COIN_ROWS"], rows["SPORTS_ROW"] + 1)
        self.assertLessEqual(len(adds), int(re.search(r"new Spring\[(\d+)\]", s)[1]))
        self.assertIn("v[SPORTS_ROW] = onOff(Prefs.showSports());", s)
        self.assertIn("focus == SPORTS_ROW || focus == settingLabels().length - 1) return;", s)
        self.assertIn("focus == SPORTS_ROW) {\n                activity.showSports();", s)
        dialog = s.split("private void showSports() {")[1].split("private void showWallpaper()")[0]
        self.assertIn("Prefs.setShowSports(!Prefs.showSports());", dialog)
        self.assertIn("else if (Prefs.showSports())", dialog)
        self.assertIn("new Intent(this, SportsActivity.class)", dialog)
        self.assertIn("sportsDialog.dismiss(); sportsDialog = null;", s)

    def test_config_validation_precedes_writes(self):
        c = read("TvConfig.java")
        self.assertIn('!(o.get("show_sports") instanceof Boolean)', c)
        validate = c.index('SportsConfig.parse(o.get("sports_items"))')
        for setter in ("Prefs.setShowSports(", "Prefs.setSportsItems("):
            self.assertGreater(c.index(setter), validate)
        model = read("SportsConfig.java")
        for guard in ("raw instanceof JSONArray", "MAX_ITEMS = 12", "array.length() > MAX_ITEMS",
                      "label instanceof String", "action instanceof String", "name.trim().isEmpty()",
                      "name.length() > 48", "p{Cntrl}", "u202A-", "u2066-", "!actions.add(target)",
                      "TvConfig.validPackage(action)", "TvConfig.validAction(action)", "!action.equals(RemoteKeys.NEXT_INPUT)"):
            self.assertIn(guard, model)
        self.assertIn("if (saved != null)", model)
        self.assertIn("catch (JSONException e) { return new ArrayList<>(); }", model)

    def test_targets_filter_recheck_and_launch(self):
        t = read("SportsTargets.java")
        self.assertIn("if (intent(c, item) != null) out.add(item);", t)
        self.assertIn("HomeApps.launchIntent(c.getPackageManager(), item.action)", t)
        self.assertIn("!info.isPassthroughInput()", t)
        self.assertIn("TvInputManager.INPUT_STATE_CONNECTED", t)
        self.assertIn("intent.resolveActivity(c.getPackageManager()) != null", t)
        launch = t.split("static boolean open(")[1]
        self.assertLess(launch.index("Intent intent = intent(c, item)"), launch.index("c.startActivity("))
        self.assertLess(launch.index("c.startActivity("), launch.index("Recent.note("))
        self.assertEqual(re.findall(r'AppLog\.w\(([^;]*)\);', t),
                         ['"sports shortcut unavailable"', '"sports shortcut launch failed"'])

    def test_page_resume_explicit_open_failure_and_localization(self):
        a = read("SportsActivity.java")
        self.assertIn("if (!Prefs.showSports()) { finish(); return; }", a)
        self.assertIn("SportsTargets.available(this)", a)
        self.assertIn("if (!SportsTargets.open(this, item))", a)
        self.assertIn("restore.requestFocus();", a)
        self.assertIn("row.setFocusable(true);", a)
        self.assertIn("if (items.isEmpty())", a)
        self.assertEqual(a.count("SportsTargets.open("), 1)
        self.assertNotIn("startActivity(", a)
        keys = set(re.findall(r"R.string.(sports_\w+)", a + read("SettingsActivity.java") + read("HomeApps.java")))
        for locale in ("values", "values-pt", "values-uk"):
            entries = ET.parse(UI / "app/res" / locale / "strings.xml").getroot()
            self.assertLessEqual(keys, {e.attrib.get("name") for e in entries})
