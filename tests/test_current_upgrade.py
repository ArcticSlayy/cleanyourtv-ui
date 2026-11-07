"""Composed production routes; framework fakes do not prove Android rendering."""
import os
from pathlib import Path
import unittest
import test_ui_polish as harness

class CurrentUpgrade(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        harness.UiPolishBehavior.setUpClass()
        cls.java = harness.UiPolishBehavior.java
        cls.cp = harness.UiPolishBehavior.cp
        javac = str(Path(os.environ['JAVA_HOME']) / 'bin/javac')
        harness.UiPolishBehavior.command([javac, '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp,
            '-d', str(harness.WORK / 'runtime'), str(harness.FIXTURES / 'CurrentUpgradeTest.java')])

    def behavior(self, name):
        output = harness.UiPolishBehavior.command([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.CurrentUpgradeTest', name, str(harness.WORK / name)])
        self.assertIn('PASS ' + name, output)

    def test_sports_rtl_layout(self):
        self.behavior('sports_rtl')

    def test_explicit_smarttube_selection(self):
        self.behavior('trailer_explicit')

    def test_unavailable_player_fallback(self):
        self.behavior('trailer_unavailable')

    def test_youtube_discovery_deterministic(self):
        self.behavior('trailer_discovery')

    def test_automatic_and_empty_handler(self):
        self.behavior('trailer_automatic')

    def test_native_player_picker(self):
        self.behavior('trailer_settings')

    def test_sports_click_rechecks_target(self):
        self.behavior('sports_recheck')

if __name__ == '__main__':
    unittest.main()
