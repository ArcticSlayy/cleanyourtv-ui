"""Actual Recs/preferences/settings, with Android boundaries and loopback-only HTTP."""
import os
from pathlib import Path
import shutil
import unittest
import test_ui_polish as harness

class ApiDiagnostics(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        harness.UiPolishBehavior.setUpClass()
        cls.java = harness.UiPolishBehavior.java
        cls.work = Path(os.environ.get('CLEANYOURTV_TEST_WORK', harness.ROOT / 'work')) / 'api-diagnostics'
        cls.runtime = cls.work / 'runtime'
        if cls.runtime.exists():
            shutil.rmtree(cls.runtime)
        shutil.copytree(harness.WORK / 'runtime', cls.runtime)
        # Use the production Recs and Pick, NOT the UI harness's recommendation-service fake.
        for p in (cls.runtime / 'io/cleanyourtv/ui').glob('Recs*.class'):
            p.unlink()
        cls.cp = os.pathsep.join([str(cls.runtime), *harness.UiPolishBehavior.cp.split(os.pathsep)[1:]])
        javac = str(Path(os.environ['JAVA_HOME']) / 'bin/javac')
        harness.UiPolishBehavior.command([javac, '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp,
            '-d', str(cls.runtime), str(harness.FIXTURES / 'DiagnosticsTest.java')])

    def behavior(self, name):
        output = harness.UiPolishBehavior.command([self.java, '-ea', '-cp', self.cp,
            'io.cleanyourtv.ui.DiagnosticsTest', name, str(self.work / name)])
        self.assertIn('PASS ' + name, output)

    def test_missing_key_is_not_fetching(self):
        self.behavior('missing_key')

    def test_request_and_cached_states(self):
        self.behavior('status_states')

    def test_request_exception_never_exposes_credentials(self):
        self.behavior('request_failure')

    def test_http_failure_reasons(self):
        self.behavior('http_failures')

    def test_bounded_user_retry_and_cache_recovery(self):
        self.behavior('retry_recovery')

    def test_native_settings_diagnostics_and_retry(self):
        self.behavior('settings_retry')

if __name__ == '__main__':
    unittest.main()
