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
- `Images.java` is unchanged from this base. The separately owned disk-key and existing TvConfig
  validation corrections are intentionally **not** implemented here. TvConfig changes here only
  preserve the accepted optional glow/Sports contract. The lead must integrate that frozen lane
  serially and rerun the gates.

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

From the repository root, with JDK 17–21 and an Android platform jar available:

```bash
python3 -m unittest discover -s tests -p test_ui_polish.py -v
python3 -m unittest discover -s tests -p test_current_upgrade.py -v
python3 -m unittest discover -s tests -p test_api_diagnostics.py -v
python3 -m unittest discover -s tests -p test_artwork_cache.py -v
RELEASE=1 bash launcher-ui/build.sh
```

The UI harness retains all 25 prior cases. Its constructor-bypassing boundary fixtures were
adapted to current resource IDs, matrix bitmap drawing and the upstream runtime currency/clock
API, without removing assertions. The trailer/Sports and diagnostic controls exercise production
methods, not copied selection/state logic. Diagnostics remove the UI harness's Recs fake and run
the actual Recs class, using a controlled executor and loopback HTTP. Android layout/raster/GPU,
real PackageManager visibility and physical remote behavior are **not** established by these tests.
The pinned JSON jar is test-only, not an APK dependency.

Full-root unittest results must be compared against the clean baseline by exact failure/error
identity. Inherited documentation/dependency/Windows harness failures must not be hidden by a
focused pass or counted as behavioral TDD RED. Exact commands, exits, counts, hashes and the
comparison are retained in the ignored per-checkout `work/current-upgrade/` report.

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
