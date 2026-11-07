# Host config transaction regressions

Run from the repository root with JDK 17–21 in `JAVA_HOME` and an Android SDK in `ANDROID_HOME`:

```sh
python3 -m unittest discover -s tests -p test_tv_config_transaction.py -v
python3 -m unittest discover -s tests -p test_ui_config_keys.py -v
```

The runner compiles **actual TvConfig.java, Prefs.java and SportsConfig.java**, with no extracted methods, fake Sports
validator or Python algorithm copy,
against the SDK Android API. The production Config, Ui, R and AppLog edges have public synthetic compile fixtures;
Android Context/preferences/resources/package-manager/system-settings edges have narrow runtime fakes. Real Java
file reads, UTF-8 decoding, staging, sync, copy and atomic moves run on a temporary host filesystem. Settings commit
failure is injected at the Android preferences boundary, including Android's publish-in-memory-before-false behavior.
Ui records effective language; Settings.Secure records actual selection attempts in the fake. AppLog captures every
line and negative controls check a synthetic TMDB/API-token canary never appears in those lines. No real configuration,
account, device or production API input is used.

Android org.json is **not reimplemented**. Test setup downloads six Apache-2.0 Android JSON sources from the public
Google J2ObjC mirror at commit `fe173a745c3ef27cd688c29f2ca727cf6a9abf3f`, verifies their individual pinned SHA-256 hashes,
and caches them under ignored `work/tv-config-tests/json-source/`. It adds annotation-only stand-ins for the mirror's
Android annotations. Subsequent runs are offline. Source-download failure is a setup error, not a pass or a reason to
silently substitute a different parser. No production dependency or APK payload is added.

Controls cover complete candidate rejection and retry, malformed/trailing JSON, strict booleans and nested types,
invalid optional-entry skips, every existing settings serialization, aliases and button merge precedence, first apply,
empty/no-op/update, exact legacy-stamp preservation across temporary file absence, missing/unreadable config, bounded
bytes/depth/collections/strings, quoted/comment/unquoted-literal nesting-evasion controls and raw NUL, dot-heavy package input, Google screensaver unavailable/permission-denied behavior,
file stage/promotion failures, absent-file rollback, settings false/throw and repeated rollback failure. A denied file
rollback control requires a retained original backup and a fixed warning instead of pretending the result was atomic.

Permission faults use the JDK SecurityManager only to deny real file operations. The runner probes support and skips
those ten cases (six original plus four integrated file controls) if unavailable; JDK 21 with
`-Djava.security.manager=allow` can run them. This is not Android SELinux,
ENOSPC, native codec/framework, multi-process, power-loss or real-TV validation. Preference persistence is a fake
boundary; host files exercise Windows, not Android's filesystem. The unchanged interactive setButton/File.renameTo
path cannot replace an existing file on native Windows; the baseline positive fixture starts without remote files,
while candidate transaction fixtures explicitly exercise replacement through the new staged config path.

`CLEANYOURTV_PRODUCTION_SRC` optionally selects an exact-base Java source directory for paired RED/control execution.
The key-documentation test now recognizes `synchronized apply` and typed prevalidation helpers; its original key/table
and example assertions are unchanged. No original artwork regression was deleted.

See the [integration contract](../../docs/ui/INTEGRATION-CONTRACT.md) before combining custom keys or adding fields.

The committed `IntegratedConfigTest.java` calls the same production apply/commit/parser path for mixed custom and
upstream configs. Both text field orders are exercised with early valid shelf/theme/remote/buttons/language/system
choices followed by malformed Sports or a non-Boolean custom switch. Tests check the complete preferences/files/
effective-language/screensaver/version/stamp snapshot, no preference write on validation rejection, and synthetic
TMDB/bearer/credential-URL canaries. Additional controls cover duplicate and invalid package/input targets, blank/
control/bidi labels, exact 12-item/48-unit boundaries and excess, `[]` versus absent, all three valid opt-ins and false,
late upstream type rejection after valid custom fields, corrected retry, legacy stamps/later TV edits, settings
false/throw/repeated-failure and stage/promotion failure with recovery. Missing custom settings are not default-written.
The inherited 35 transaction cases and all 25 original UI/cache cases remain; no assertion was removed to green a merge.

For the entire serial focused gate, run `python3 tests/run_current_integration.py` at the repo root. See
[the source-linked runner contract](../../launcher-ui/CURRENT-UPGRADE.md#reproducible-host-checks) for prerequisites,
explicit public-only bootstrap and environment isolation. Direct suite commands above retain the caller environment;
use the complete gate for its credential-free allowlist and owned home/temp boundaries.
