# Optional Home polish

These options belong to `io.cleanyourtv.ui` in `launcher-ui/`, not the reference `launcher/`.
No Home-key mapping, input mapping, stock launcher, installer, permission or service is changed.

## Focus glow

**Home Settings → Focus glow** is a persistent On/Off switch, initially **Off**. The halo follows
existing focus springs on shelf tiles, recommendation cards and the All Apps grid; it does not
start another animation. Off adds no glow draw calls or mask allocations. On uses lazily allocated,
bounded cached alpha masks; these still consume memory and drawing time. Pixel/GPU performance
and clipping require real-TV checks. The original shadows, logos and theme behavior remain.

The color follows package brand metadata or already loaded artwork, never an app's display name.
A vivid custom background wins; otherwise a successfully loaded `custom:<package>` logo may
override the canonical brand color. Missing or failed custom sources retain the canonical brand
fallback. Unknown app logos and recommendation software reductions use a bounded 16×16 sample,
cached as a color on the loaded item/backdrop. Hardware/recycled/transparent/monochrome art is
handled safely; no per-frame extraction, GPU readback, network request or extra retained artwork
bitmap cache is added. The neutral fallback is not a universal cyan halo.

## Sports shortcuts

**Home Settings → Sports shortcut** is persistent and initially **Off**. On adds a clearly labeled
**Sports** entry after Shows, or above the clock when no TMDB key is configured. It opens a native,
dark, remote-focusable screen with English labels and a Back to Home button. System Back also
returns normally. It does not fetch anything, autoplay, promise streams or show invented scores
or schedules. Existing Home/TV/Dish key handling is unchanged.

Without a custom list it offers installed/launchable Peacock, Prime Video, SmartTube and Stremio
apps. Missing apps and unavailable/disconnected passthrough inputs are omitted; the empty screen
explains why and keeps Back available. Each click rechecks the target. A Stremio card opens Stremio
itself, **not** an unsupported sports-catalog deep link. Provider content, language, login,
subscriptions and availability remain the provider's responsibility.

## Optional config.json keys

These use the existing apply-once `config.json` mechanism. They are not build-time properties.
New keys are optional; omitting them preserves the user's current choices. Changes on the TV win
until a different configuration is applied, as with existing keys.

| Key | Type | Default / meaning |
| --- | --- | --- |
| `focus_glow` | JSON boolean | `false` |
| `show_sports` | JSON boolean | `false` |
| `sports_items` | Array of objects | Generic installed-app shortcuts until first configured |

Strings such as `"false"`, numbers, objects and null are **not** accepted as booleans. Every
`sports_items` entry requires a nonblank string `label` (at most 48 UTF-16 code units, no control or
bidi-override/isolate characters) and a string `action`. At most 12 entries are accepted; actions cannot
repeat. `[]` deliberately leaves the hub empty. An invalid list rejects the whole configuration,
preserving every prior choice, file, system effect, preference version and apply-once stamp.

Only package names and `input:<TV input ID>` actions validated by the existing `TvConfig` rules
are accepted. Routing reuses `RemoteKeys.intent`. No URLs, arbitrary intents, shell commands,
`tmdb:` links or Home/settings actions are accepted. Inputs must be registered, connected
passthrough inputs with a resolvable handler.

Example (merge with your current configuration; do not replace unrelated settings or buttons):

```json
{
  "focus_glow": false,
  "show_sports": true,
  "sports_items": [
    {"label": "Peacock", "action": "com.peacocktv.peacockandroid"},
    {"label": "Stremio", "action": "com.stremio.one"}
  ]
}
```

Dish/HDMI is deliberately not preconfigured. Obtain the exact input ID through your normal,
authorized device-maintenance procedure; set that as the action without changing the physical
remote's existing mapping. Never publish private input identifiers or account-bearing stream URLs.
The serial correctness integration stages these custom values with all other settings before
applying anything; no live Prefs setters run during validation. Omission does not write defaults.
The unchanged legacy apply-once stamp preserves later TV edits. Caught persistence failures attempt
bounded rollback, not crash/power-loss or concurrent-edit atomicity. The one-time network-art cold
cache and exact remaining limits are documented in [Current-upstream offline integration](CURRENT-UPGRADE.md).

## Stationary overlays

The Home drawer and All Apps sheet no longer count as busy merely because they are visible.
They retain the existing one-second delayed clock callback. Active springs, scroll, reorder,
background/hero/night fades and pending toast work retain vsync scheduling. Existing input,
data, accessibility and lifecycle wakeups are preserved. This is a scheduling change, not a
claim of measured on-TV frame-rate, memory or playback improvement.

## Host verification

The current-upstream preservation and additional trailer/diagnostic checks are documented in
[Current-upstream offline integration](CURRENT-UPGRADE.md). Celsius/Fahrenheit and Auto/Dark/Light
are existing choices, not additions in this port. The build target remains SDK 34.

With JDK 17+ and an Android SDK platform available:

```bash
export JAVA_HOME="<JDK path>"
export ANDROID_HOME="<SDK path>"
python3 -m unittest discover -s tests -p test_ui_polish.py -v
python3 tests/run_current_integration.py
RELEASE=1 bash launcher-ui/build.sh
```

The Python unittest runner compiles the actual Java production files against `android.jar` with
public synthetic build defaults. It never reads private `config.properties` or generated
`Config.java`. It then runs production preferences, config validation, settings rows, Sports
routing/hub/navigation, glow drawing and `HomeView.doFrame` against small Android boundary
fakes. View allocation bypasses framework constructors so the production methods can run on the
host; this does **not** emulate Android layout, pixels, package visibility or a real remote.

The tests use a pinned, SHA-256-checked `org.json` JVM jar (20240303), downloaded once to the ignored
`work/ui-polish-tests/lib/` cache. Android already supplies `org.json`; no dependency is added to
the APK. Test source and boundary fakes are in `tests/ui_polish/`; no `.github/workflows` changes.

Before installation: verify the APK with SDK `apksigner verify --verbose --print-certs` and
`zipalign -c -v -p 4`, independently review the exact source and artifact, and confirm signing-key
compatibility with the installed build. Then separately check both toggles, all D-pad edges,
TalkBack, back/resume, stationary overlays/clock, app/input launches, and the physical TV/Dish
button and stock Home recovery. A host build is not visual or playback acceptance.
