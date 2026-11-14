# CleanYourTV UI: build, install and configure

One APK serves every TV. Nothing about a TV is built into it: the TMDB key, the city, the language, the shelf and the
remote's buttons come afterwards, from a `config.json` pushed over ADB or from Settings on the TV. The original
CleanYourTV launcher works the same way (its `config.json` lies over `config.xml`), and this one reads that launcher's
`dock_apps`, `hidden_apps` and `app_keys` too, so a theme's `config.json` can be pushed as is.

There are two ways to get it on a TV. Either way, debloat the TV first with
[CleanYourTV's Quick start](https://github.com/Gathin23/cleanyourtv#quick-start) or keep it as it is: the home screen works on both.

## Reduce motion

Settings → Reduce motion is Off by default and independent of Visual presets. On snaps Home/Settings focus springs to their selected state (the highlight remains visible), skips Home crossfades/night/toast transitions and reorder wiggle, and skips screensaver fades/pan/zoom and sky movement. Turn it off to restore motion without restarting. It does not select a different preset, change colors or replace artwork.

No open-on-start, network-wait, wake launch or boot-to-Live-TV precedence is implemented in this batch. Optional startup destinations (including HDMI/Dish) are deferred to separate research; this batch never changes the person's selected input.

## Home wallpaper

Push PNG pictures using the existing `launcher-ui/config.sh --file picture.png` route, then Settings → Home wallpaper → Picture. No photo-library/storage permission is used. The picker lists up to five pushed PNGs in name order; `wallpaper_pictures` can instead specify an ordered selection. The short submenu provides On/Off, Picture, Dim (40/60/80%), Scaling (Fill crops centrally; Fit letterboxes without stretching), Next picture and optional Rotate on Home open. Rotation advances only between actual visible Home visits; no timer, wake work, service or network. Main Settings indexes 0–9 are unchanged; the list scrolls rather than shrinking rows.

The default is Off: the inherited Home background (its existing day/night gradient and recommendation-art path) is unchanged. Although the brief calls this aurora, this revision's Home uses that gradient/art route; the screensaver still has aurora. A loaded personal picture uses the existing white night typography over a dim scrim for legibility without rewriting the saved theme or glow. Missing, corrupt, unreadable or oversized pictures fall back to the inherited background with value-free diagnostics; a failed file is not retried until its name/size/mtime or display dimensions change. Empty/invalid picture lists render the inherited background.

Only one sampled bitmap is owned by Home. PNG signature/IHDR, file size (16 MiB), source dimensions (8192 each / 32 megapixels), and sampled allocation (at most 1920×1080×4 bytes) are bounded before decode. Decode occurs on explicit Home open or display size change, never drawing/frame callbacks. On change, Off or pause the owner drops its bitmap reference; it does not eagerly recycle a bitmap potentially referenced by a queued RenderThread frame. Android frees that storage when outstanding rendering references are released. No full-resolution original, blur, secondary bitmap or background worker is retained. Host tests do not establish TV appearance, codec behavior or performance.

## From the release APK

You need ADB (Android's platform-tools) on a computer on the same Wi-Fi as the TV, and the TV with **Network debugging**
on (Settings → Device Preferences → About → press OK on **Build** seven times → Developer options).

1. Download `CleanYourTV-UI-<version>.apk` from the [releases](https://github.com/matheus-caldeira/cleanyourtv-ui/releases)
   and check it against the `.sha256` beside it.
2. Install it and make it Home:
   ```bash
   adb connect 192.168.1.50
   adb install -r CleanYourTV-UI-1.1.0.apk
   adb shell cmd package set-home-activity --user 0 io.cleanyourtv.ui/.HomeActivity
   adb shell input keyevent KEYCODE_HOME
   ```
   Your stock launcher stays installed and enabled. Accept "Allow USB debugging?" on the TV the first time.
3. Give it this TV's settings, either on the TV (Settings → Home Settings, and TMDB account to type the key), or all at
   once with a `config.json` (below):
   ```bash
   adb push config.json /data/local/tmp/cyt-ui-config.json
   adb shell 'content write --uri content://io.cleanyourtv.ui.config/config.json < /data/local/tmp/cyt-ui-config.json && rm /data/local/tmp/cyt-ui-config.json'
   adb shell input keyevent KEYCODE_HOME
   ```
4. Optional, the screensaver and the remote's app buttons from inside any app:
   ```bash
   adb shell settings put secure screensaver_components io.cleanyourtv.ui/.Screensaver   # Android 11: .ScreensaverAlone
   adb shell settings put secure enabled_accessibility_services io.cleanyourtv.ui/.RemoteKeyService
   adb shell settings put secure accessibility_enabled 1
   ```
   The second command replaces any accessibility service already on: check
   `adb shell settings get secure enabled_accessibility_services` first and join them with `:`.
   For "Google Photos" under Settings → Screensaver (Google TV's own screensaver, which must stay enabled), let the app
   switch the screensaver: `adb shell pm grant io.cleanyourtv.ui android.permission.WRITE_SECURE_SETTINGS`.
5. Switch Network debugging off again on the TV when you are done: port 5555 is plaintext.

With a clone of this repository, `build-and-install.sh` does steps 2 to 4 with the same safeguards as CleanYourTV's
(it checks Android's version, starts the new Home before touching the old one, and rolls back when Home does not land):

```bash
TV_HOST=192.168.1.50 APK=~/Downloads/CleanYourTV-UI-1.1.0.apk CONFIG=my-config.json KEY_SERVICE=1 launcher-ui/build-and-install.sh
```

A release APK and one you built yourself are signed with different keys: to switch between them, uninstall first
(`adb uninstall io.cleanyourtv.ui`), which also clears the settings made on the TV.

## From the clone

JDK 17 and the Android SDK (build-tools 34+, platform android-34); no Gradle. `tools/` needs its venv
(`python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt`).

```bash
TV_HOST=192.168.1.50 CONFIG=my-config.json KEY_SERVICE=1 launcher-ui/build-and-install.sh
```

| Build | Command | What goes inside |
|---|---|---|
| Personal | `launcher-ui/build.sh` | `config.properties` as the first values (copied from `config.example.properties` the first time), signed with `cleanyourtv-ui.keystore`, created once |
| Release | `RELEASE=1 launcher-ui/build.sh` | Nothing about a TV. `VERSION_NAME`, `VERSION_CODE` and `KEYSTORE` (with `KEYSTORE_PASS`, `KEY_ALIAS`, `KEY_PASS`) as in the script's header |

A personal build still takes `config.json`, and what it sets wins over `config.properties`. The release workflow,
[`release-ui.yml`](../.github/workflows/release-ui.yml), builds the release APK when a `ui-v1.2.0` tag is pushed.

Changing settings later, with the clone:

```bash
TV_HOST=192.168.1.50 launcher-ui/config.sh my-config.json
TV_HOST=192.168.1.50 launcher-ui/config.sh --remote examples/tcl-55c725/remote.json
TV_HOST=192.168.1.50 launcher-ui/config.sh --theme themes/aurora my-config.json
TV_HOST=192.168.1.50 launcher-ui/config.sh --file tomato.png      # a logo for app_tiles
TV_HOST=192.168.1.50 launcher-ui/config.sh --reset
```

## Remote help (read-only)

Settings → **Remote help** observes this app's accessibility enrollment once per opening. It distinguishes
Accessibility off, helper enrolled, helper not enrolled, and unavailable observations. Enrollment does **not** prove
the separate remote helper is running, bound, or handling buttons. Only pressing **Accessibility settings** opens
Android's accessibility page; the dialog never enrolls a service or toggles settings. If that page is unavailable,
it offers manual-navigation guidance. Leaving Settings closes the snapshot; reopen for a fresh observation.
Check the helper there if you want remapping, then test a physical app button. Host tests do not establish actual
TV button behavior, lifecycle, TalkBack, pixels or performance acceptance.

## config.json

Each new file is applied once, the next time Home opens, as if those choices were made on the TV; what is changed on
the TV afterwards wins until the next push. Every key is optional. The complete candidate is validated before any
settings, remote files, language or system screensaver selection are changed. Malformed input, a wrong JSON type
(including strings in place of booleans), or an exceeded limit rejects the whole candidate without advancing its
apply-once stamp. Unknown keys are ignored. [`config.example.json`](config.example.json) has all supported keys.

Correctly typed but unsupported optional values are skipped with a fixed, value-free warning: enum choices, currency,
TMDB key/region, package/button/action/provider/tile entries, and incomplete or out-of-range cities. A remote without
buttons or with an unsupported button entry is skipped as a whole; malformed nested JSON types reject the candidate.
A malformed `sports_items` list is never an optional skip: invalid/duplicate targets or blank/control/bidi labels
reject the complete candidate, including otherwise valid upstream settings. Missing custom keys never write defaults.
A valid empty list is intentional, not a skipped value. `shelf` wins over `dock_apps`; both are validated. `app_keys`
is merged after `buttons`, so its accepted entries win for the same id. Limits are 1 MiB of UTF-8 input, 64 nesting
levels, 1,024 entries per JSON object/array, and 8,192 UTF-16 code units per string/key. Trailing tokens, raw NUL input
and malformed UTF-8 are rejected. Parsing follows Android org.json's dialect, not a complete RFC conformance validator. Logs never contain config values or parser exception operands.

Optional remote files are staged with rollback copies before live-file replacement. One synchronous settings batch
contains the choices and the existing hash/length apply-once stamp; language and best-effort system screensaver
effects run only afterwards. Ordinary caught write failures attempt one rollback; continued write/rollback denial
can leave a partial result and a retained backup, with a fixed warning. This is **not multi-file or power-loss crash
atomicity**, and does not serialize other processes or concurrent TV edits. Missing/unreadable files retain the old
stamp, so temporarily removing and restoring the same file cannot reset later TV edits. Existing legacy stamps are
not migrated or replayed; the legacy fingerprint's collision limitation remains.

See the [integration contract](../docs/ui/INTEGRATION-CONTRACT.md) and
[host transaction tests](../tests/tv_config/README.md) for the exact staging, failure and extension boundaries.

| Key | Value | Notes |
|---|---|---|
| `tmdb_key` | TMDB API key or read access token | Free at themoviedb.org → Settings → API. The picks, Explore and the TMDB sign-in need it. Can also be typed on the TV under TMDB account. |
| `tmdb_region` | `"auto"` or two letters (`"BR"`, `"US"`) | Which titles are on which streaming app. `auto` is the TV's country. |
| `language` | `auto`, `pt`, `en`, `es`, `de`, `ru`, `fr`, `tr`, `he` | `auto` follows the TV. Hebrew (`he`) also mirrors the home screen right to left. |
| `shelf` | list of packages | The apps on the home screen, in order. |
| `dock_apps` | list of packages | CleanYourTV's name for `shelf`, read when `shelf` is absent, so a theme's `config.json` works. |
| `hidden_apps` | list of packages | Apps never shown. |
| `city` | `{ "name", "latitude", "longitude" }` | The weather and the sunset that turns the theme dark. Without a city there is no weather. |
| `wallpaper` | JSON boolean | Personal Home PNG background; absent initially Off, unknown mode Off. |
| `wallpaper_pictures` | array of up to five PNG leaf names | Delivered through existing `config.sh --file`; invalid/empty list falls back. |
| `wallpaper_dim` | 40, 60 or 80 | Black dim percentage, default 60; unknown values use 60. |
| `wallpaper_fit` | `fill` or `fit` | Center crop or letterbox; unknown values use fill. |
| `wallpaper_rotate` | JSON boolean | Rotate only on next Home open; default Off. |
| `theme` | `auto`, `light`, `dark` | `auto` is dark from sunset to sunrise. |
| `focus_glow` | JSON boolean | Optional adaptive focus halo, initially off. See [Optional polish](UI-POLISH.md). |
| `show_sports` | JSON boolean | Optional offline Sports shortcut hub, initially off. |
| `sports_items` | array of `{ "label", "action" }` | Validated app/input shortcuts only; at most 12. See [Optional polish](UI-POLISH.md). |
| `temperature` | `auto`, `C`, `F` | |
| `clock` | `auto`, `24h`, `12h` | |
| `screensaver` | `photos`, `aurora`, `google` | `google` is Google TV's own screensaver (a Google Photos album): it needs dreamx enabled and `adb shell pm grant io.cleanyourtv.ui android.permission.WRITE_SECURE_SETTINGS`, or only the choice is saved. |
| `weather` | `true` / `false` | The weather widget. |
| `show_crypto` | `true` / `false` | The quotes widget (Binance). |
| `currency` | three letters (`USD`, `BRL`, `EUR`, `TRY`) | The quotes' currency. |
| `buttons` | `{ "s395": action, "k4062": action }` | A remote button by scancode (`s`) or keycode (`k`), from `tools/tv.py 'getevent -lt'`. |
| `app_keys` | `["scan:395:com.app", "4062:com.app"]` | CleanYourTV's form of `buttons`; long presses (`hold:`) are skipped. |
| `remote` | the contents of a `remote.json` | The remote's buttons: which are the TV's own and which can be changed. See `examples/tcl-55c725/remote.json`. |
| `providers` | `{ "283": "com.app" }` | A TMDB streaming provider id to the app that opens its titles, or `"off"`. |
| `show_all_providers` | `true` / `false` | Explore shows every provider of the region, not only the installed apps'. |
| `app_tiles` | `{ "com.app": { "logo", "color" } }` | A tile for an app without a banner: an `https://` logo or a PNG pushed with `config.sh --file`, and a `#RRGGBB` colour. |

A button's action is a package, `input:<TV input id>`, `live`, `settings`, `home`, `tmdb:explore`, `tmdb:watchlist`,
or `""` for what the button did before.

## Network artwork cache compatibility

Network posters, backdrops and title logos now use the SHA-256 of the exact URL's UTF-8 bytes for disk identity.
There is no URL normalization. Old hash/length entries cannot establish which URL produced them and are never trusted
or migrated. This causes a **one-time cold network-art cache**: first access needs a successful download, including
when an old unverified entry is available offline. Old files are left for normal TTL/budget pruning. Once repopulated,
same-URL disk reuse and usable stale/offline fallback continue as before. Package/provider sources, pushed private PNGs,
and the separate custom-tile artwork store are unaffected; this is not a rewrite of those caches.

## More

- [Optional polish](UI-POLISH.md): adaptive focus glow, Sports shortcuts and settled overlays.
- [Current-upstream offline integration](CURRENT-UPGRADE.md): trailer selection, safe picks diagnostics, tests and acceptance gates.
- [`docs/ui/DESIGN.md`](../docs/ui/DESIGN.md): the design of the home screen.
- [`docs/ui/TMDB.md`](../docs/ui/TMDB.md): what the app uses from TMDB's API, and what comes next.
- [CleanYourTV UI's site](https://matheus-caldeira.github.io/cleanyourtv-ui-web/): the same steps, and a form that writes
  `config.json` for you.
