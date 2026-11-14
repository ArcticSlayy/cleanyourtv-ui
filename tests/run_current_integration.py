"""Serial, credential-free host gate for the complete offline launcher-ui candidate.

Run at the repo root with JAVA_HOME and ANDROID_HOME set:
    python3 tests/run_current_integration.py
First-run pinned public test prerequisites only:
    python3 tests/run_current_integration.py --bootstrap-public-json
No Android/TV rendering or deployment is performed. Do not parallelize the UI harnesses.
"""
import argparse
import collections
import hashlib
import importlib
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
MODULES = ('test_ui_polish', 'test_current_upgrade', 'test_api_diagnostics',
           'test_artwork_cache', 'test_tv_config_transaction', 'test_ui_config_keys', 'test_error_privacy',
           'test_remote_health', 'test_visual_presets')


def require(ok, message):
    if not ok:
        raise RuntimeError(message)


def flatten(suite):
    for test in suite:
        if isinstance(test, unittest.TestSuite):
            yield from flatten(test)
        else:
            yield test


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--bootstrap-public-json', action='store_true')
    parser.add_argument('--report', type=Path, default=ROOT / 'work/current-integration/focused-latest.json')
    args = parser.parse_args()
    require(Path.cwd().resolve() == ROOT, 'Run from this repository root')
    require(not os.environ.get('CLEANYOURTV_PRODUCTION_SRC'), 'Final gate refuses source overrides')
    java = os.environ.get('JAVA_HOME')
    sdk = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
    require(bool(java and sdk), 'Set JAVA_HOME and ANDROID_HOME before running the complete gate')
    java, sdk = str(java), str(sdk)
    print('Python gate interpreter: ' + sys.executable + ' / ' + sys.version.split()[0], flush=True)
    work = Path(os.environ.get('CLEANYOURTV_TEST_WORK', ROOT / 'work/current-integration')).resolve()
    require(work.is_relative_to(ROOT / 'work'), 'Test work must stay in this checkout ignored work directory')
    tmp = work / 'tmp'
    home = tmp / 'home'
    home.mkdir(parents=True, exist_ok=True)
    env = {k: os.environ[k] for k in ('PATH', 'SystemRoot', 'WINDIR', 'COMSPEC', 'PATHEXT', 'SystemDrive',
                                    'NUMBER_OF_PROCESSORS', 'PROCESSOR_ARCHITECTURE') if k in os.environ}
    env.update(JAVA_HOME=java, ANDROID_HOME=sdk, TEMP=str(tmp), TMP=str(tmp), TMPDIR=str(tmp), HOME=str(home),
               USERPROFILE=str(home), APPDATA=str(home / 'AppData/Roaming'), LOCALAPPDATA=str(home / 'AppData/Local'),
               PYTHONUTF8='1', PYTHONIOENCODING='utf-8', MSYS_NO_PATHCONV='1')
    if 'CLEANYOURTV_TEST_WORK' in os.environ:
        env['CLEANYOURTV_TEST_WORK'] = str(work)
    os.environ.clear()
    os.environ.update(env)
    tempfile.tempdir = str(tmp)
    sys.path.insert(0, str(ROOT / 'tests'))
    modules = [importlib.import_module(name) for name in MODULES]
    for name, module in zip(MODULES, modules):
        require(Path(str(module.__file__)).resolve() == ROOT / 'tests' / (name + '.py'), 'Test import origin mismatch')
    allowed = {'https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar'}
    config_module = modules[4]
    allowed.update('https://raw.githubusercontent.com/google/j2objc/' + config_module.JSON_COMMIT
                   + '/jre_emul/android/platform/libcore/json/src/main/java/org/json/' + name
                   for name in config_module.JSON_HASHES)
    urlopen = urllib.request.urlopen

    def public_prerequisite_only(url, *a, **kw):
        address = url.full_url if isinstance(url, urllib.request.Request) else str(url)
        require(args.bootstrap_public_json and address in allowed,
                'External Python network disabled; bootstrap the pinned public test prerequisites explicitly')
        return urlopen(url, *a, **kw)

    urllib.request.urlopen = public_prerequisite_only
    source_before = {p.relative_to(ROOT).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
                     for p in sorted((ROOT / 'launcher-ui/app/src').rglob('*.java'))}
    suite = unittest.TestSuite(unittest.defaultTestLoader.loadTestsFromModule(module) for module in modules)
    identities = [test.id() for test in flatten(suite)]
    require(bool(identities) and len(set(identities)) == len(identities), 'Empty or duplicate focused population')
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    source_after = {p.relative_to(ROOT).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
                    for p in sorted((ROOT / 'launcher-ui/app/src').rglob('*.java'))}
    require(source_before == source_after, 'Production source drifted during the focused gate')
    report = dict(collected=len(identities), tests=result.testsRun, failures=len(result.failures), errors=len(result.errors),
                  skipped=len(result.skipped), module_populations=dict(collections.Counter(i.split('.')[0] for i in identities)),
                  failure_ids=[t.id() for t, _ in result.failures], error_ids=[t.id() for t, _ in result.errors],
                  skip_entries=[dict(id=t.id(), reason=reason) for t, reason in result.skipped], identities=identities,
                  security_manager_supported=dict(artwork=getattr(modules[3].ArtworkCache, 'security_manager', None),
                                                  config=getattr(modules[4].TvConfigProduction, 'security_manager', None)),
                  source_sha256=source_before, cwd=str(ROOT), python=sys.version, executable=sys.executable,
                  bootstrap_public_json=args.bootstrap_public_json, production_source_override=False,
                  boundary='Actual Java production; fake Android edges and host ImageIO/filesystem; loopback requests; no TV')
    require(args.report.resolve().is_relative_to(ROOT / 'work'), 'Report must stay in this checkout ignored work directory')
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_bytes((json.dumps(report, indent=2) + '\n').encode('utf-8'))
    print(json.dumps({k: report[k] for k in ('collected', 'tests', 'failures', 'errors', 'skipped',
                                            'module_populations', 'security_manager_supported')}, indent=2))
    return 0 if result.wasSuccessful() and result.testsRun == len(identities) else 1


if __name__ == '__main__':
    sys.exit(main())
