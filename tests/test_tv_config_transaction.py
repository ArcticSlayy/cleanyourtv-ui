"""Production TvConfig + Prefs, real files and pinned Android org.json, Android-boundary fakes.

No device/API calls. A one-time test-only public GitHub source bootstrap is cached
under ignored work/; after bootstrap the host suite works offline.
"""
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
FIXTURES = ROOT / 'tests/tv_config'
SECURITY_MANAGER_CASES = {'stage_remote', 'stage_keys', 'promote_remote', 'promote_keys', 'unreadable', 'rollback_denied',
                          'custom_stage_remote', 'custom_stage_keys', 'custom_promote_remote', 'custom_promote_keys'}
PROBE = """public class Probe { public static void main(String[] a) {
    System.setSecurityManager(new SecurityManager() {
        @Override public void checkPermission(java.security.Permission p) {}
    });
    System.setSecurityManager(null);
} }"""
JSON_COMMIT = 'fe173a745c3ef27cd688c29f2ca727cf6a9abf3f'
JSON_HASHES = {
    'JSON.java': 'a2cc5e4bf64bfe3edd73c6a14409f3200640454051d9947ee79f16a2396a19b1',
    'JSONArray.java': 'bd7d6373ac330687b8c8648c4fb53167629889c431675e61d3df93066fa1d761',
    'JSONException.java': '26e10aae9c209dabbc8f15b4156fe9fdc87f5d9d2cb2d2f078b475a61ba0df7d',
    'JSONObject.java': '8d3454a62958369ef5f4811500f773cc348d14fc83d26a696a282399e6ce1b12',
    'JSONStringer.java': 'd25dc33d15cd2a59d7dc58e0c3a0c93fcd1a2a50fe766fa0d8fa1613db263753',
    'JSONTokener.java': '67df1814b5edc674fc8b4894f6a346074b938d92ecee78c9e6c1e4baab735690',
}

class TvConfigProduction(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        home = os.environ.get('JAVA_HOME')
        sdk = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
        if not home or not sdk:
            raise unittest.SkipTest('requires JAVA_HOME and ANDROID_HOME')
        cls.java = str(Path(home) / 'bin/java')
        javac = str(Path(home) / 'bin/javac')
        jars = list((Path(sdk) / 'platforms').glob('android-*/android.jar'))
        if not jars:
            raise AssertionError('Android platform jar missing')
        android = max(jars, key=lambda p: tuple(int(n) for n in re.findall(r'\d+', p.parent.name)))
        work = Path(os.environ.get('CLEANYOURTV_TEST_WORK', ROOT / 'work')) / 'tv-config-tests'
        work.mkdir(parents=True, exist_ok=True)
        sources = work / 'json-source'
        sources.mkdir(exist_ok=True)
        for name, digest in JSON_HASHES.items():
            path = sources / name
            if not path.exists():
                url = f'https://raw.githubusercontent.com/google/j2objc/{JSON_COMMIT}/jre_emul/android/platform/libcore/json/src/main/java/org/json/{name}'
                with urllib.request.urlopen(url, timeout=60) as response:
                    data = response.read()
                if hashlib.sha256(data).hexdigest() != digest:
                    raise AssertionError('Test JSON source hash mismatch')
                path.write_bytes(data)
            if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
                raise AssertionError('Cached test JSON source hash mismatch')
        cls.tmp = tempfile.TemporaryDirectory(dir=work)
        cls.addClassCleanup(cls.tmp.cleanup)
        cls.work = Path(cls.tmp.name)
        prod, runtime, json_classes = (cls.work / n for n in ('production', 'runtime', 'json'))
        for p in (prod, runtime, json_classes): p.mkdir()
        cls.command([javac, '-nowarn', '-encoding', 'UTF-8', '-d', str(json_classes),
                     *map(str, sources.glob('*.java')), *map(str, (FIXTURES / 'json_annotations').rglob('*.java'))])
        src = Path(os.environ.get('CLEANYOURTV_PRODUCTION_SRC', ROOT / 'launcher-ui/app/src/io/cleanyourtv/ui'))
        cls.command([javac, '-nowarn', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
                     '-cp', os.pathsep.join(map(str, (json_classes, android))), '-d', str(prod),
                     str(src / 'TvConfig.java'), str(src / 'Prefs.java'), str(src / 'SportsConfig.java'),
                     *map(str, (FIXTURES / 'compile').rglob('*.java'))])
        cls.cp = os.pathsep.join(map(str, (runtime, prod, json_classes, android)))
        probe = cls.work / 'Probe.java'
        probe.write_text(PROBE, encoding='utf-8')
        cls.security_manager = subprocess.run([cls.java, '-Djava.security.manager=allow', str(probe)], cwd=ROOT,
                                              capture_output=True, timeout=60).returncode == 0
        cls.command([javac, '-nowarn', '-encoding', 'UTF-8', '-cp', cls.cp, '-d', str(runtime),
                     *map(str, (FIXTURES / 'runtime').rglob('*.java')), str(FIXTURES / 'TvConfigTest.java'),
                     str(FIXTURES / 'IntegratedConfigTest.java')])

    @staticmethod
    def command(args):
        result = subprocess.run(args, cwd=ROOT, capture_output=True, text=True, encoding='utf-8', timeout=90)
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)
        return result.stdout

    def behavior(self, name):
        if name in SECURITY_MANAGER_CASES and not self.security_manager:
            self.skipTest('needs a SecurityManager (JDK 17-21)')
        flags = ['-Djava.security.manager=allow'] if self.security_manager else []
        main = 'IntegratedConfigTest' if name.startswith('custom_') else 'TvConfigTest'
        output = self.command([self.java, *flags, '-ea', '-cp', self.cp,
                               'io.cleanyourtv.ui.' + main, name, str(self.work)])
        self.assertIn('PASS ' + name, output)

    def test_rejected_late_field_retains_exact_state_and_retry(self):
        self.behavior('late_rejection')

    def test_negative_logs_do_not_expose_config_operands(self):
        self.behavior('log_rejection')

    def test_first_apply_duplicate_tv_edits_valid_update(self):
        self.behavior('lifecycle')

    def test_custom_malformed_sports_both_field_orders(self):
        self.behavior('custom_malformed_sports_order')

    def test_custom_booleans_require_json_boolean_both_field_orders(self):
        self.behavior('custom_boolean_types')

for _case in ('missing', 'malformed', 'types', 'bounds', 'depth', 'android_lexical_control', 'comment_depth', 'literal_quote_depth', 'nul_depth', 'complete_candidate', 'collection_limit', 'string_limit', 'object_limit', 'utf8', 'quoted_depth', 'long_package', 'serialization', 'optional_skip', 'secure_denied', 'google_missing', 'legacy_stamp', 'empty',
              'settings_false', 'settings_throw', 'absent_file_rollback', 'settings_rollback_false', 'rollback_denied', 'stage_remote', 'stage_keys', 'promote_remote', 'promote_keys', 'unreadable',
              'custom_invalid_targets', 'custom_invalid_labels', 'custom_sports_bounds', 'custom_valid_optins',
              'custom_empty_absent', 'custom_late_upstream_rejection', 'custom_corrected_retry', 'custom_legacy_and_tv_edits',
              'custom_settings_false', 'custom_settings_throw', 'custom_settings_rollback_false', 'custom_absent_keys_rollback',
              'custom_stage_remote', 'custom_stage_keys', 'custom_promote_remote', 'custom_promote_keys'):
    def _test(self, name=_case):
        self.behavior(name)
    setattr(TvConfigProduction, 'test_' + _case, _test)

if __name__ == '__main__':
    unittest.main()
