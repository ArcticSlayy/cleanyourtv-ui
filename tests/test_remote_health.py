"""Actual RemoteHealth/Settings Java; synthetic Android edges, no device or network."""
import os
from pathlib import Path
import unittest
import test_ui_polish as harness


class RemoteHealthBehavior(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        harness.UiPolishBehavior.setUpClass()
        cls.java, cls.cp = harness.UiPolishBehavior.java, harness.UiPolishBehavior.cp
        javac = str(Path(os.environ['JAVA_HOME']) / 'bin/javac')
        sources = list((harness.ROOT / 'tests/remote_health').rglob('*.java'))
        harness.UiPolishBehavior.command([javac, '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp,
            '-d', str(harness.WORK / 'runtime'), *map(str, sources)])

    def behavior(self, name):
        output = harness.UiPolishBehavior.command([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.RemoteHealthTest', name, str(harness.WORK / ('remote-' + name))])
        self.assertIn('PASS ' + name, output)

    def test_full_component(self): self.behavior('full')
    def test_abbreviated_component(self): self.behavior('abbreviated')
    def test_exact_component_only(self): self.behavior('exact')
    def test_master_off(self): self.behavior('off')
    def test_empty_enrollment(self): self.behavior('empty')
    def test_missing_observations(self): self.behavior('missing')
    def test_malformed_master(self): self.behavior('master')
    def test_malformed_components(self): self.behavior('malformed')
    def test_duplicates_and_unrelated(self): self.behavior('duplicates')
    def test_read_once_read_only(self): self.behavior('read')
    def test_denied_and_throwing_reads(self): self.behavior('denied')
    def test_ninth_row_dpad_and_spoken(self): self.behavior('route')
    def test_ninth_row_and_footer_fit(self): self.behavior('layout')
    def test_enabled_is_explicitly_unverified(self): self.behavior('unverified')
    def test_explicit_settings_button_only(self): self.behavior('explicit')
    def test_unavailable_settings_target(self): self.behavior('unavailable')
    def test_denied_settings_start(self): self.behavior('denied_start')
    def test_runtime_settings_start_failure(self): self.behavior('runtime_start')
    def test_close_back_and_reopen_fresh(self): self.behavior('fresh')
    def test_pause_closes_dialog(self): self.behavior('pause')
    def test_portuguese_and_english_fallback(self): self.behavior('locales')
    def test_zero_remote_buttons(self): self.behavior('zero_keys')
    def test_nine_remote_buttons(self): self.behavior('nine_keys')
    def test_scrolling_remote_picker(self): self.behavior('scroll_keys')


if __name__ == '__main__':
    unittest.main()
