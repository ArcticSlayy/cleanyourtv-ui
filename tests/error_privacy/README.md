# Error-operand privacy regressions (host only)

This fixture extends the [serial current-integration gate](../run_current_integration.py) and preserves every
original focused test. It executes the actual `HomeApps`, `SettingsActivity.SettingsView`, `HomeData.findCity`
and `AppLog` classes. It is not a copied sanitizer, a static grep gate or a substitute logger.

## Contract

- A failed app launch returns false and emits one fixed diagnostic, without an arbitrary app label or exception.
- A failed logo/empty-marker write remains a failure and emits one fixed diagnostic, without a filesystem path.
- A failed city search exposes an inability message and the existing OK-to-search-again action, never request,
  query, location, URL, token or exception operands. The original translated inability prefix is retained;
  the new fixed action fragment uses the normal `Ui.tr` English fallback for translations not yet provided.
- Google-screensaver settings failure emits one fixed diagnostic without its runtime exception. It does not
  change the selected screensaver, open a replacement screen or queue a retry.
- Ordinary positive launch/search/screensaver routes, a verified-empty city result, a blank query and the
  normal empty-logo marker must still work. Suppressing all behavior or all diagnostics cannot pass.

The city tests exercise Settings activation → native dialog callback → actual search worker → actual
`HomeData.findCity`/parser → posted UI callback → visible setting values/picker. `CountDownLatch` transport
barriers and a blocking UI-task queue make in-flight/completion ordering explicit. Delayed status clearing is
advanced explicitly; there are no arbitrary sleeps or automatic retry loops. The explicit recovery goes
through the same OK/dialog callback and real city parser, with loopback HTTP success.

## Boundaries and evidence

The JVM compiles unchanged production Java against the SDK. Android Activity/ActivityOptions/dialog/text/Handler
edges are host fixtures. The real `AppLog` writes to the existing host `android.util.Log` capture; that is a
logcat-boundary capture, **not live device logcat**. The fixture removes the UI harness's `HomeData` service fake,
so city search runs the production parser and HTTP method. HTTPS requests are intercepted at the URL boundary:
failures throw synthetic canary-bearing IOExceptions; ordinary and empty responses use synthetic loopback HTTP.
The logo fault uses an actual host filesystem obstruction and actual `FileOutputStream` IOException.

Synthetic observations are written to the chosen ignored test-work directory. They are intentionally not
printed in assertion messages or routine reports. No real secret, account, TV data or private configuration is
needed. Native Android lifecycle/intent dispatch, codec/filesystem equivalence, TV pixels, clipping, physical
remote and accessibility behavior still require separately authorized native/device acceptance.

Set `JAVA_HOME` and `ANDROID_HOME`, then run from the repository root:

```sh
CLEANYOURTV_TEST_WORK="$PWD/work/current-hardening/harness" \
  python3 tests/run_current_integration.py --report work/current-hardening/focused-final.json
```

Use the interpreter pinned by the owning task on Windows. The optional `CLEANYOURTV_TEST_WORK` only relocates
host test artifacts and temporary home; it does not override production source. Prepopulate its pinned public
JSON jar/source caches from the existing checksum-verified checkout cache when network bootstrap is not allowed.
The narrow command is `python3 -m unittest discover -s tests -p test_error_privacy.py -v` with the same environment.
Do not parallelize these shared UI compilation harnesses. Evidence for the local correction is in ignored
`work/current-hardening/REPORT.md` and `RESULTS.json`, not in the committed source tree.

## Baselines and remaining gates

See the [config/cache integration contract](../../docs/ui/INTEGRATION-CONTRACT.md) for preserved transaction,
legacy-stamp, partial-response and cache identities. This correction changes only error operands/copy in two
runtime files. It neither approves the combined upgrade nor waives pre-existing full-root test failures.

The manifest/permission baseline is **current upstream and integrated fde9**, not the October accepted public
source snapshot or last TV build. Current upstream declares `WRITE_SECURE_SETTINGS` for the optional Google
screensaver integration; that declaration was absent from the October snapshot (parent baseline comparison).
This correction does not change the manifest. Declaration is not a grant, and no permission grant/system/TV
operation is part of these tests. Do not claim permission identity to the last TV installation. Private signer
continuity, private configuration, native/visual acceptance and any later installation/publication remain
separate review and authorization gates. A public-config development-signed APK is not a Sony install artifact.
