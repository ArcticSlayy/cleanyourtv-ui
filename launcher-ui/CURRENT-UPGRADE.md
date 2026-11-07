# Current-upstream offline integration

**UNACCEPTED development checkpoint — not installed, not a Sony release candidate.**
This is a preservation/refinement of the native `io.cleanyourtv.ui` app, not a redesign or a
change to the reference `launcher/`. The primary surface is a 10-foot, remote-operated TV.
The approved dark/Auto identity, optional depth/glass, readable focus and adaptive halo remain.
No TV or emulator was accessed and there are no claimed Android/TV screenshots.

## Source reconciliation

Base: `ac630eab894116b3d509d5569ba61b93cbaf1f75`.
Accepted public polish was reconciled with three-way source merges against public comparison
`af3c1b7f8317f21ded1cb6cab9d07ad771e611ec`, not copied over current files wholesale.
The supplied public snapshot pins 111 launcher inputs and 51 test inputs; its original source
manifest pin is `2dafea4809d11773d8fa4571b39df28dafd3f07899e4e4eba0e2205394b85e67`.

- [Optional polish](UI-POLISH.md): adaptive glow on shelf, All Apps and recommendation cards;
  strict opt-in preferences/configuration; offline Sports shortcuts; settled overlay scheduling.
- Current upstream logo padding/crop, settled-logo redraw, transparent-fringe correction,
  protected image-cache promotion, delayed memory trimming, clock/aurora screensaver, units,
  region/currency/clock settings, runtime TMDB configuration, settings export and optional Google
  screensaver are retained. Celsius/Fahrenheit and Auto/Dark/Light are **not new features**.
- Conflicts were composed, not resolved by choosing an old whole file: current recommendation
  paging plus seven top focus targets; Hebrew navigation/mirroring including Sports; current
  clock row plus glow/Sports rows; all current languages; `dock_apps` plus the optional polish keys;
  all current screensaver and preference reload logic plus the opt-ins. Home Settings has enough
  focus springs and bounded-height rows for the currency-dependent list.
- The serial UNION incorporates custom checkpoint `7ccf46781ffd233a3631937f8da448283ad4c2f7`
  and correctness checkpoint `b38c374fbd18757bec28049eaf04048ec5a43d68`. Both component commits
  remain ancestors. Prefs retains all custom getters, persistent opt-ins and the trailer choice,
  alongside the correctness batch/effect seam. TvConfig uses the complete correctness pipeline;
  custom values are staged only in its candidate map through the real SportsConfig validator.

## Cache identity and whole-config application

Network-art disk names use SHA-256 over the **exact URL string's UTF-8 bytes**: no normalization
or ambiguous legacy-key migration. Old hash/length entries are left for ordinary TTL/budget prune.
This means a **one-time cold network-art cache**: an offline first access cannot reuse those old
unidentified entries. Once populated, same-URL reuse and usable stale/offline fallback remain.
Pushed PNGs, package/provider artwork and the separate custom-tile store are not changed.
Partial/range, declared-length and decoder-null rejection, last-good retention, atomic promotion,
DISK_LOCK exclusion, nonblocking warm init and delayed RAM trim are preserved. Host ImageIO does
not establish Android codec equivalence or complete encoded-image validation.

All known config fields, including `focus_glow`, `show_sports` and `sports_items`, are typed,
bounded and serialized before live mutation. The custom booleans must be JSON booleans; the list
must pass actual SportsConfig parsing (12 items, labels up to 48 UTF-16 units, no blank/control/
bidi-control labels or duplicate/unsupported actions). A malformed custom field or a late upstream
field rejects **the whole candidate**, retaining every setting, optional file, effective language/
screensaver, preference version and stamp. Omitted custom fields do not stage defaults; `[]` is
intentional. The global 1 MiB/64-depth/1,024-entry/8,192-unit limits and Android nonrecursive lexer
guard apply to custom and unknown values too. See the [config contract](README.md#configjson).

Optional remote/button files are staged with rollback copies, then preferences and the **unchanged
legacy hash/length stamp** are saved in one synchronous batch. Language/screensaver effects occur
only after success. Corrected files can retry. Unchanged applied or legacy-stamped files never
replay over later TV edits, even across temporary absence. Legacy stamp collision/old partial-apply
ambiguity remains; provider close/ack/reset behavior is not redesigned.

Ordinary caught file/settings failures attempt reverse file rollback and one affected-key restore,
including removal of previously absent keys. Android commit(false) can already have changed memory.
Persistent denial can leave partial state, a retained backup or unconfirmed disk persistence, with
fixed warnings. This is **not crash/power-loss/multi-file atomicity**, cross-process visibility or
protection against concurrent TV/provider edits. Optional secure screensaver selection remains best
effort after saving the choice. See the [integration contract](../docs/ui/INTEGRATION-CONTRACT.md)
and [transaction regressions](../tests/tv_config/README.md).

## Trailer player

The four-file change from public PR 32 was read and diffed at pinned head
`0f2706be5111d68492bac7eb4de597ffda63369e` (base is the source base above), then integrated.
Settings → Services → Movie & TV Trailers offers **Automatic** and visible YouTube-specific
handlers. Comparing watch-URL handlers with ordinary HTTPS handlers excludes general browsers;
these are PackageManager queries, not network probes. Duplicate packages are removed, ordering
is deterministic, and Android app labels are retained.

An explicit SmartTube pick persists and wins when it still resolves. Playback rechecks that the
pick is a discovered YouTube-specific handler and resolves the actual watch intent. Automatic
prefers resolvable official YouTube, then another supported handler. A missing/unresolvable
selection falls back; a plain ACTION_VIEW fallback and a truthful no-handler message remain.
No discovery/picker action autoplays or opens an external app. The author's TCL test is not
acceptance evidence for this checkpoint. Android package visibility, per-app intent behavior and
physical Back/task behavior still require a separately authorized TV test.

## Recommendation diagnostics

The existing Settings recommendations footer now uses actual in-process Recs state, not an old
raw-error file or the mere presence of a key. It distinguishes:

- missing key;
- no request yet;
- an actual queued/in-progress refresh;
- failed request (with fixed key-rejected/rate-limit/general-failure reasons);
- retained **stale cached picks**, preserving their list and failure times;
- cached results whose last refresh succeeded, without claiming current Internet connectivity.

Settings → **Refresh picks** invokes one existing refresh pipeline. It is single-flight and
limited to one accepted user-triggered refresh per elapsed minute. It can bypass the existing
failure backoff deliberately; repeated presses cannot queue work, and it creates no timer or
background retry loop. The existing automatic backoff remains. Missing keys never queue requests.
No DNS cure, account workflow or network-setting action is offered.

Status persistence, displayed copy and recommendation failure logs use allowlisted states, not
exception messages, response bodies, keys, bearer tokens or credential-bearing URLs. This is
scoped to the recommendation/picks pipeline, not a new universal diagnostics subsystem for all
weather, account, image and Explore operations. Synthetic credential canaries test the scoped
failure boundary. Status reads alone perform no network request.

## Reproducible host checks

From the repository root, with Python 3.9+ (the final receipt uses 3.11), JDK 17–21 and an Android
platform jar available in `JAVA_HOME` / `ANDROID_HOME`:

```bash
python3 tests/run_current_integration.py
```

This committed one-command gate runs the six populations **serially**, checks nonempty/unique test
identities, reports actual SecurityManager support/skips and refuses source overrides. It clears
inherited credentials, isolates home/temp under ignored work, and blocks external Python downloads
by default. If the hash-pinned public JSON test prerequisites are missing, bootstrap just those once
with `python3 tests/run_current_integration.py --bootstrap-public-json`, then rerun without the flag.
It writes `work/current-integration/focused-latest.json`; use `--report` to retain a separate receipt.
No production dependency is added. Individual equivalent suite invocations are:

```bash
python3 -m unittest discover -s tests -p test_ui_polish.py -v
python3 -m unittest discover -s tests -p test_current_upgrade.py -v
python3 -m unittest discover -s tests -p test_api_diagnostics.py -v
python3 -m unittest discover -s tests -p test_artwork_cache.py -v
python3 -m unittest discover -s tests -p test_tv_config_transaction.py -v
python3 -m unittest discover -s tests -p test_ui_config_keys.py -v
RELEASE=1 bash launcher-ui/build.sh
```

The UI harness retains all 25 prior cases. Its constructor-bypassing boundary fixtures were
adapted to current resource IDs, matrix bitmap drawing and the upstream runtime currency/clock
API, without removing assertions. The trailer/Sports and diagnostic controls exercise production
methods, not copied selection/state logic. Diagnostics remove the UI harness's Recs fake and run
the actual Recs class, using a controlled executor and loopback HTTP. Android layout/raster/GPU,
real PackageManager visibility and physical remote behavior are **not** established by these tests.
The transaction harness compiles actual TvConfig, Prefs and SportsConfig together against pinned
Android org.json source, rather than a Sports fake or Python transaction copy. Mixed-config
regressions cover both field orders, invalid targets/labels/limits, all opt-ins, empty/absent,
late upstream rejection, corrected retry, legacy stamps/later edits and injected file/settings
failures, checking complete-state retention and synthetic credential canaries. No prior UI/cache
test was removed. The pinned JSON jar/source are test-only, not APK dependencies.

Full-root unittest results must be compared against the clean baseline by exact failure/error
identity. Inherited documentation/dependency/Windows harness failures must not be hidden by a
focused pass or counted as behavioral TDD RED. Exact commands, exits, counts, hashes and the
comparison are retained in the ignored per-checkout `work/current-integration/` report; frozen
component receipts remain untouched in `work/current-upgrade/`. This candidate is not a claim
that the inherited non-green full-root suite is green or that old failures are acceptable forever.

## Release and render gates

The actual build retains **target SDK 34 / min SDK 28**. Do not lower the target to evade migration
issues. Before any installation, test Android 14 package/intent visibility, activity/task/Back
behavior, optional screensaver selection and accessibility/focus on the exact signed artifact.
Google Photos remains optional; this change does not enable/grant/re-enable dreamx.

A `RELEASE=1` build reads no personal properties and uses no configured APK or external signer.
The locally generated development signer is not signing continuity with the installed TV build.
Verify with SDK apksigner and zipalign, retain the APK/source hash, and obtain independent source
and artifact review. Panel rendering, halo strength/clipping, legibility, TalkBack, every D-pad
edge, all themes, stationary overlays/clock, Back/resume, installed/removed apps and connected/
disconnected inputs are **UNRUN on Android/TV**. Physical Home/Dish/HDMI recovery and playback
acceptance are also UNRUN. Home ownership, remote filters/bindings, accessibility configuration,
Stremio sources/add-ons, permissions and services are unchanged.

No publication, installation, device access or acceptance is authorized by this checkpoint.
