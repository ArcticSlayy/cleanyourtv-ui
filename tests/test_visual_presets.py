"""Actual visual-preset production paths, disk-backed preference boundary; no TV."""
import os
from pathlib import Path
import unittest
import shutil
import test_ui_polish as harness

class VisualPresetsBehavior(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        harness.UiPolishBehavior.setUpClass()
        cls.java, cls.cp = harness.UiPolishBehavior.java, harness.UiPolishBehavior.cp
        sources = list((harness.ROOT / 'tests/visual_presets').rglob('*.java'))
        sources.append(harness.ROOT / 'tests/remote_health/io/cleanyourtv/ui/Symbols.java')
        harness.UiPolishBehavior.command([str(Path(os.environ['JAVA_HOME']) / 'bin/javac'),
            '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp, '-d', str(harness.WORK / 'runtime'), *map(str, sources)])
    def behavior(self, name):
        output = harness.UiPolishBehavior.command([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.VisualPresetsTest', name, str(harness.WORK / ('preset-' + name))])
        self.assertIn('PASS ' + name, output)
    def test_actual_home_data_night_preview_rule(self):
        runtime = harness.WORK / 'preset-night-runtime'
        shutil.rmtree(runtime, ignore_errors=True)
        shutil.copytree(harness.WORK / 'runtime', runtime)
        for name in ('HomeData*.class', 'Shaders*.class'):
            for path in (runtime / 'io/cleanyourtv/ui').glob(name): path.unlink()
        cp = os.pathsep.join([str(runtime), *self.cp.split(os.pathsep)[1:]])
        output = harness.UiPolishBehavior.command([self.java, '-ea', '-cp', cp,
            'io.cleanyourtv.ui.NightPreviewTest', str(harness.WORK / 'preset-night-rule')])
        self.assertIn('PASS night_rule', output)
    def test_apply_allowlist_and_all_other_bytes(self): self.behavior('apply')
    def test_preview_cancel_no_disk_writes(self): self.behavior('cancel')
    def test_restore_captured_values_and_noop(self): self.behavior('restore')
    def test_empty_unknown_and_missing_theme(self): self.behavior('unknown')
    def test_real_preview_render_changes_without_persistence(self): self.behavior('render')
    def test_main_indexes_dpad_spoken_and_layout(self): self.behavior('route')
    def test_explicit_apply_cancel_back_pause(self): self.behavior('dialog')
    def test_existing_prefs_tvconfig_roundtrip(self): self.behavior('roundtrip')

if __name__ == '__main__': unittest.main()
