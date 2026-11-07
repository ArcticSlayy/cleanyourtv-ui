# Current-main correctness integration contract

This is a local, unaccepted component for UNION integration, not device/publication approval. The base is
`ac630eab894116b3d509d5569ba61b93cbaf1f75`. Its writer owns only `wt-current-correctness`; the sibling custom UI,
SmartTube and diagnostics writer owns `wt-current-upgrade`. Neither branch is modified by the other's writer.
The frozen commit/tree and source/APK hashes are in the owner's ignored `work/current-correctness/REPORT.md` and
`RESULTS.json`. Do not add those work outputs or any APK/key/private configuration to a commit.

## Overlap and merge order

Production changes are confined to `launcher-ui/app/src/io/cleanyourtv/ui/Images.java`, `TvConfig.java` and the minimal
`Prefs.java` batch/effect seam. Prefs/TvConfig are known custom-feature overlap points; treat all three as deliberate
UNION review surfaces, never a choose-ours/choose-theirs resolution. Start with this correctness implementation, then
port the custom settings/getters and prevalidation into it. Keep the current main cache protections, not an old
snapshot's fetch implementation. Do not revert new main keys, language support, or serialized settings names.

## Artwork identity invariant

`Images.fetch` uses `sha256-` plus lowercase SHA-256 hex over **the exact input URL string's UTF-8 bytes**. Preserve
query order, case, escapes and Unicode: no normalization, URL hashCode, truncation or filename sanitization. It does
not log the URL/key, does not disable disk downloads/reuse, and never trusts or migrates weak legacy hash/length
entries without identity evidence. Legacy entries are left for normal TTL/budget pruning. This is a one-time cold
network-art cache; offline first access cannot use those unidentified old entries. Pushed private PNGs, package and
provider sources, and the separate CustomTiles store are untouched (that store is not made collision-safe here).

Retain unsolicited 206/Content-Range rejection, declared-length and null-decoder rejection, stale/offline fallback,
same-directory atomic temp promotion, prune/store exclusion on DISK_LOCK rather than the foreground init monitor,
and immediate/delayed RAM trim. Do not advertise complete encoded-image validation: the existing decoder can accept
a self-consistent but incomplete encoded body. Do not conflate host ImageIO with native Android BitmapFactory.

## Config transaction invariant and extension seam

`apply` reads a bounded snapshot, checks the **unchanged legacy** `String.valueOf(text.hashCode()) + ":" + text.length()`
stamp, parses one JSON object, prevalidates/serializes the complete candidate, stages all optional files with rollback
copies, promotes the files, then calls `Prefs.commitConfig` once with the settings delta **and stamp**. Only successful
commit increments Prefs.version, invalidates the local button read cache and invokes post-commit language/screensaver
effects. Missing/unreadable input and validation rejection retain settings, files, effective language/screensaver,
version and stamp. Rejected input can be corrected/retried; unchanged applied input never overwrites later TV edits,
even after temporary file absence.

`Candidate.settings` is a private `Map<String,Object>` of serialized **String/Boolean** values in the existing settings
namespace. `Candidate.buttons` is the validated button delta, merged over existing choices only after all validation.
The only settings mutation entry point for config is `Prefs.commitConfig`. The pre-parser depth guard uses Android's own
nonrecursive JSONTokener lexer (including comment/unquoted-literal handling), not an approximate quote counter; raw
NUL input is refused because nextClean uses that value as an end-of-input sentinel. Do not insert any Prefs setter,
SharedPreferences editor, setLanguage/Ui.applyLanguage, setScreensaverStyle/system write, writeKeys or live-file write
inside `validate`, a helper it calls, or before it returns. Adding to a candidate map is safe even if a later field
rejects it: that entire uncommitted candidate is discarded. Optional validation warnings are fixed strings, never
config text, dynamic property names, actions, API tokens, parser exception messages or paths.

Known wrong JSON types reject the complete candidate, including string booleans and malformed nested values. Typed
but semantically unsupported optional entries are skipped as documented in launcher-ui/README.md. Both shelf aliases
are checked even when shelf wins. Global limits are 1 MiB UTF-8, 64 nesting levels, 1,024 entries/container and
8,192 UTF-16 units/string or key. Do not add an extension that bypasses those bounds or throws an uncaught Error;
validPackage uses linear constant-stack validation because the previous repeated regex can overflow on dot-heavy input.

### Custom keys: actual old public types, not invented helpers

The read-only accepted-public-source snapshot's old TvConfig, Prefs and SportsConfig establish these mappings:

| Config key | Required JSON type | Settings key/type | Extra validation |
|---|---|---|---|
| `focus_glow` | Boolean, no string coercion | `focusGlow`: Boolean | false is intentional; absent means unchanged |
| `show_sports` | Boolean, no string coercion | `showSports`: Boolean | false is intentional; absent means unchanged |
| `sports_items` | JSONArray | `sportsItems`: String containing array JSON | actual ported SportsConfig.parse(raw) must succeed |

The base component intentionally does **not** add those feature classes, getters, setters or rendering behavior.
After porting the real custom classes, add the following **inside validate, before returning the candidate** (using
its existing local `p` and `o`), not directly to apply's commit/effect path:

```java
bool(p, "focusGlow", bool(o, "focus_glow"));
bool(p, "showSports", bool(o, "show_sports"));
if (o.has("sports_items")) {
    Object raw = o.get("sports_items");
    SportsConfig.parse(raw); // the actual ported validator, not a replacement permissive parser
    p.settings.put("sportsItems", ((JSONArray) raw).toString());
}
```

This uses the actual old SportsConfig contract: at most 12 objects, string `label`/`action`, nonblank label at most
48 code units with controls/bidi overrides/isolate characters disallowed, unique actions, and only existing valid
package/input targets (no arbitrary intents, feeds or invented live guide). `[]` is an intentional empty hub; absence
does not create/reset the saved list. Do not call the old Prefs.setSportsItems/setFocusGlow/setShowSports in validation.
The generic settings batch already serializes these types; add the real UI getters/setters separately for TV editing.
The key-documentation scanner recognizes typed helpers on `o`; update the README table/example and retain its guards.

## Bounded failure guarantee, not crash atomicity

Validation rejection performs no live mutation. Staging can create/remove private temporary files, but live remote and
button files are untouched until all stages exist. Promotion/settings failures attempt reverse-order file restoration
and one affected-key settings restore. Android can publish new preferences in memory even when commit returns false;
the restore accounts for that, including removal of previously absent keys. No language or system screensaver write
is attempted on these failed paths. Failed rollback logs a fixed warning; failed file restoration retains its original
backup, and a failed settings restore marks disk persistence unconfirmed. Continued denial, process death, power loss,
concurrent file/provider/TV edits and cross-process observers can still see partial state. There is no journal/recovery
protocol or cross-process transaction here. System screensaver selection remains best effort after choice persistence:
missing Google screensaver skips that choice; missing secure-settings permission saves the choice without switching
Android, as before. Do not convert optional-effect failure into stamp-driven repeated setting overrides.

Retaining the legacy stamp preserves existing apply-once behavior but retains hash/length collision risk and cannot
identify a stamp previously written by the old partial-apply bug. Do not silently change it to the image SHA-256 format
or replay an unchanged legacy-stamped file. Any later migration needs explicit compatibility tests and limitations.
Provider interrupted-close/acknowledgement/reset redesign is deferred and must not be folded into this merge.

## Required integration checks

1. Keep and run all original artwork tests plus both collision orders, noncollision/same-URL control, long/Unicode/query
   identities, legacy online/offline rejection, stale/partial/short/null, warm init, prune/store exclusion and RAM trim.
2. Run actual TvConfig/Prefs host tests, not a Python reimplementation; retain complete-state snapshots and all positive
   serialization/first-apply/no-op/update controls. SecurityManager unavailable must be an explicit skip, not a pass.
3. Add custom-key controls before committing the UNION: a valid early theme/shelf/remote plus a malformed sports list
   or wrong-type new boolean must leave *every* setting, file, system effect, version and stamp unchanged. Cover wrong
   types late in both key orders, invalid/duplicate targets, empty versus absent lists, all three valid custom values,
   corrected retry, legacy stamp, later TV edits and injected settings/file persistence failures. New default false values
   must not be staged when a key is absent. Capture synthetic token/log canaries in every negative branch.
4. Rebuild the final integrated public-config APK, verify signer/zip alignment/manifest and freeze exact commit/tree/
   source/APK hashes. This component's build/test receipts do not verify conflict resolutions or the UNION artifact.
5. Parent independently reviews/reruns decisive controls. Sony installation/native codec/system preference/physical
   remote and visual acceptance are a separate later authorized window. No push, PR, release, ADB, emulator or card
   completion is authorized by this contract.
