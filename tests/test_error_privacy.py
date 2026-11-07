"""Real HomeApps/SettingsActivity/HomeData/AppLog; only Android/transport edges faked.

Synthetic operands are retained in ignored per-case observations, not assertion output.
No source extraction, substitute logger, secrets, device or external HTTP is used.
See tests/error_privacy/README.md for boundaries, replay and remaining acceptance gates.
"""
import os
from pathlib import Path
import shutil
import subprocess
import unittest
import test_ui_polish as harness


class ErrorPrivacy(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        harness.UiPolishBehavior.setUpClass()
        cls.java = harness.UiPolishBehavior.java
        cls.work = Path(os.environ.get('CLEANYOURTV_TEST_WORK', harness.ROOT / 'work')) / 'error-privacy'
        runtime = cls.work / 'runtime'
        if runtime.exists():
            shutil.rmtree(runtime)
        shutil.copytree(harness.WORK / 'runtime', runtime)
        # The exercised city parser, UI catch and logger must all be production classes.
        for pattern in ('HomeData*.class', 'AppLog*.class'):
            for path in (runtime / 'io/cleanyourtv/ui').glob(pattern):
                path.unlink()
        cls.cp = os.pathsep.join([str(runtime), *harness.UiPolishBehavior.cp.split(os.pathsep)[1:]])
        fixtures = harness.ROOT / 'tests/error_privacy'
        javac = str(Path(os.environ['JAVA_HOME']) / 'bin/javac')
        harness.UiPolishBehavior.command([javac, '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp,
            '-d', str(runtime), *map(str, (fixtures / 'runtime').rglob('*.java')),
            str(fixtures / 'ErrorPrivacyTest.java')])

    def behavior(self, name):
        case = self.work / name
        case.mkdir(parents=True, exist_ok=True)
        result = subprocess.run([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.ErrorPrivacyTest', name, str(case)],
            cwd=harness.ROOT, capture_output=True, timeout=40)
        (self.work / (name + '.stdout.log')).write_bytes(result.stdout)
        (self.work / (name + '.stderr.log')).write_bytes(result.stderr)
        output = (result.stdout + result.stderr).decode('utf-8', 'replace')
        self.assertEqual(result.returncode, 0, output)
        self.assertIn('PASS ' + name, output)
        production = harness.ROOT / 'launcher-ui/app/src/io/cleanyourtv/ui'
        self.assertFalse((Path(self.cp.split(os.pathsep)[0]) / 'io/cleanyourtv/ui/AppLog.class').exists())
        self.assertTrue(all((production / (n + '.java')).exists()
                            for n in ('AppLog', 'HomeApps', 'SettingsActivity', 'HomeData')))

    def test_screensaver_runtime_failure_does_not_log_operands(self):
        self.behavior('screensaver_failure')

    def test_screensaver_success_keeps_original_intent(self):
        self.behavior('screensaver_success')

    def test_city_failure_english_ui_logs_and_explicit_recovery(self):
        self.behavior('city_failure_en')

    def test_city_failure_portuguese_ui_logs_and_explicit_recovery(self):
        self.behavior('city_failure_pt')

    def test_city_failure_existing_translation_fallback_and_recovery(self):
        self.behavior('city_failure_de')

    def test_city_success_uses_real_parser_and_picker(self):
        self.behavior('city_success')

    def test_city_empty_is_distinct_from_failure(self):
        self.behavior('city_empty')

    def test_blank_city_search_does_not_make_a_request(self):
        self.behavior('city_blank')

    def test_logo_write_failure_does_not_log_path(self):
        self.behavior('logo_write_failure')

    def test_empty_logo_marker_still_saves(self):
        self.behavior('logo_empty_success')

    def test_launch_missing_activity_does_not_log_operands(self):
        self.behavior('launch_missing')

    def test_launch_security_failure_does_not_log_operands(self):
        self.behavior('launch_denied')

    def test_launch_success_and_missing_target_remain_truthful(self):
        self.behavior('launch_positive')


if __name__ == '__main__':
    unittest.main()
