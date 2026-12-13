# KOne development handoff

This branch contains the source listed in `README.md`. Inspect its current build
files, version metadata, and tests before changing behavior. Historical records
apply to their original artifacts and are not current acceptance results.

Use English development documentation and default UI labels; preserve release localization hooks. Preserve functional identifiers,
protocol fields, detection aliases, upstream attribution, and license notices.
Inspect concurrent changes before writing and avoid replacing unrelated edits.

Language changes are reviewed independently from feature changes. Do not import
uncommitted functionality, replace the native core, change signing identity,
clear application data, or modify active network settings to complete translation.

Use the Android Gradle wrapper with the SDK, JDK, and AAR inputs required by this
branch's build files. A development signature cannot replace an installation
using a different signing identity. Never uninstall to bypass that mismatch.

Record the exact checks executed and their limits. Compilation, unit tests,
rendering, installation, live networking, update recovery, and visual acceptance
are separate evidence levels. Obtain deployment and billing authorization before
creating public services or paid infrastructure.

## Development and release languages

Repository documentation, comments, default display resources and development
conversations use English. The Linux workspace uses an English locale. These
choices do not restrict the release client's language. Retain the original
client language packs and language selection, stable resource keys, formatting
placeholders and protocol fields. Translation resources may contain their target
languages. Missing translations fall back to English. Keep development and design
notes in English. Do not replace business identifiers, country recognition aliases
or external user data merely to translate a label.

Only explicitly shared project files belong in this repository. Keep private
conversations, local device information, credentials, signing material, personal
images and unrelated notes outside it. English text alone is not anonymity or
a restriction on the provider's account and network metadata.

## Restored core sources (2026-11-28)

The root `.gitignore` rules `**/build/` and `**/device/` had excluded five core
files from the initial export: `core/cmd/internal/build/main.go` and the four
files in `core/transport/device/`. They are restored from upstream sing-box
commit `c992297988288565a24a6d36e2cf4d77cb835fcd`. Each file's SHA-256 matches
its `SNAPSHOT.json` entry, and the paths are re-included in `.gitignore`. With
them, `go build ./cmd/sing-box` succeeds in `core/` (Go 1.25.5). No other
non-translation file listed in `SNAPSHOT.json` is missing.

## Unit tests in restricted cloud sessions

Some cloud network policies refuse `jitpack.io`, `api.xposed.info` and the
Sonatype snapshot repository, so `./gradlew testOtherDebugUnitTest` cannot
resolve the Android dependency graph. In that case, `tools/jvm-unit-harness/run.sh`
copies the pure-JVM sources and their tests into a plain Kotlin JVM project and
runs them using only Maven Central (`org.json` and ZXing core). Since 2026-12-04 it
covered 17 of the 18 unit-test classes; since 2026-12-10 it covers 18 of 19 (89 tests): paired-profile import, country
grouping, exit-IP parsing, the QRS fountain codec, QR frame buffering and image
decoding, and the theme geometry and palette policies. `QRCodeGeneratorTest` is
excluded because `QRCodeGenerator` imports Android graphics and Compose. A JVM
stand-in for `android.util.Base64` lives in `stub/`; its decoder follows Android in
accepting missing padding, but it is not a byte-for-byte copy of the platform
class. A test whose source gains an Android import must leave the harness list.
This gives unit-test evidence only. It is not an Android compile, so changes to
Android-bound files still need a full Gradle build.

## Translation checks

`python3 android/config/translations/check_translations.py` compares every locale
under `android/app/src/main/res` with the English defaults. It reports missing
keys, stale keys and format placeholder differences. Simplified (`zh-rCN`) and
Traditional (`zh-rTW`) Chinese must be complete. Other upstream locales fall back
to English for KOne-specific strings and are reported only. The check uses only
the Python standard library and does not need the Android SDK.

A cloud workspace whose network policy blocks `jitpack.io` and the Sonatype
snapshot repository cannot resolve all Gradle dependencies. There, only
resource-level checks such as this script and `aapt2 compile` are available.
Those checks are not compilation or unit-test evidence.

## Consolidated scheduled-run work (2026-12-03)

Between 2026-11-16 and 2026-12-02, scheduled cloud runs each branched from `main`
and re-implemented overlapping VLESS import fixes on separate unmerged
`claude/happy-lamport-*` branches. Branch `claude/happy-lamport-3zews5` combines
them: the import hardening and JVM harness from `happy-lamport-ffjhsp`, the
Traditional Chinese pack and translation parity check from `happy-lamport-04qiz0`,
and the `BoxService` ordering from `happy-lamport-q5g2h8`, which reports a blank
profile as an empty configuration before running the paired-profile check.
The `ykhyxm`, `agp8l6`, `ak3eyt` and earlier VLESS branches are subsets of this
work. Start later work from this branch, or merge it into `main` first, rather
than repeating these fixes.

Checks run for this consolidation: `tools/jvm-unit-harness/run.sh` (26 tests
passed), `check_translations.py` (zh-rCN and zh-rTW complete) and
`go build ./cmd/sing-box` in `core/`. No Android Gradle build, installation or
device test was run.

## Consolidation update (2026-12-07)

Runs on 2026-12-04 to 2026-12-06 again started from `main`. Branch
`claude/happy-lamport-700u7e` now contains `happy-lamport-04jeh1` (which includes
`3zews5`) plus the two later branches: `jsluk2` (localized "Unsupported VLESS flow"
error, now also translated for zh-TW) and `2ckhzf` (two- and three-letter country
codes match only in upper case, so "de", "us" or "ca" in a name no longer group it).
Both later branches also re-implemented IPv6 bracket stripping and flow checks;
the existing, stricter `PairedProfile` code and tests were kept instead.

Each scheduled run receives a fresh branch from `main`, so this duplication
recurs until the consolidated branch is merged into `main`. Merging it is the
owner's decision and has not been done by a scheduled run.

Checks run: `tools/jvm-unit-harness/run.sh` 86 tests, 0 failures (one retry after
a Maven Central HTTP 429); `check_translations.py` reports zh-rCN and zh-rTW
complete. No Android Gradle build, installation or device test was run.

## Consolidation update (2026-12-10)

Runs on 2026-12-08 and 2026-12-09 again started from `main`. Branch
`claude/happy-lamport-vay5cy` now contains `happy-lamport-700u7e` plus:

- `8v5c2u`: localized QR scanner, uptime and profile-export text
  (`knine_qr_scan.xml` in English, zh-CN and zh-TW) and `KoneErrorMessagesTest`.
  Where both branches had translated the same zh-TW keys, the consolidated
  wording was kept. Git's auto-merge had appended 44 zh-TW `strings.xml` entries
  a second time; they were removed.
- `k9y6b1`: its IPv6 and non-object-rule fixes were already present in stricter
  form. Its IPv6 SNI fallback assertion became `usesBareIpv6ServerAsSniFallback`.

Also in this update:

- `KoneErrorMessages` mapped "Unsupported VLESS flow" twice. Only the second
  entry (`knine_error_bad_flow`, which names the supported flow) was ever used, so
  the dead entry and the unused `knine_error_flow` string were removed.
- `check_translations.py` now fails when a string name is defined twice in one
  resource directory, which aapt2 would reject.
- The JVM harness runs `KoneErrorMessagesTest`, using a `Context` stub and an
  `R.string` object generated from `values/*.xml` (18 of 19 test classes).

Checks run: `tools/jvm-unit-harness/run.sh` 89 tests, 0 failures; removing one
message mapping makes `KoneErrorMessagesTest` fail as expected.
`check_translations.py` reports zh-rCN and zh-rTW complete with no duplicates,
and fails on a copy of the resources with one duplicated zh-TW entry.
`go build ./cmd/sing-box` succeeds in `core/`. No Android Gradle build,
installation or device test was run (`jitpack.io` is still blocked).

## Consolidation update (2026-12-12)

The 2026-12-11 run (`claude/happy-lamport-myx657`) again started from `main` and
re-implemented the QR scanner, uptime and export localization already present
here from `8v5c2u`, under different resource names. It is recorded as merged with
the `ours` strategy, so its duplicate resources are not imported. Its
`LocalizationParityTest` is not imported either; `check_translations.py` already
covers the same parity checks. Branch `claude/happy-lamport-rcsmbj` continues from
`happy-lamport-vay5cy`.

The one idea from `myx657` not yet present is ported: `QRImportErrors.controlledMessage`
returns a string resource ID instead of English text. Exception text therefore
cannot reach the scanner UI by construction, and the three English pass-through
entries in `KoneErrorMessages` were removed. `KoneErrorMessagesTest` now checks
that every known VLESS parameter failure keeps its specific message rather than
falling back to the generic one.

Checks run: `tools/jvm-unit-harness/run.sh` 91 tests, 0 failures (retried after a
Maven Central HTTP 429); removing the "Invalid connection port" mapping makes two
`KoneErrorMessagesTest` cases fail as expected. `check_translations.py` reports
zh-rCN and zh-rTW complete. `QRScanViewModel` is Android-bound and was not
compiled; no Android Gradle build, installation or device test was run.

## Consolidation update (2026-12-13)

An earlier consolidation chain, ending at `claude/happy-lamport-mw2540`
(2026-11-15, 34 commits from 2026-10-24 on), was never included in the December
chain, which restarted from `main` on 2026-11-16. Branch
`claude/happy-lamport-p7imzm` continues from `happy-lamport-rcsmbj` and ports the
parts of that chain that were still missing:

- Update checks never offer upstream SFA releases to KOne editions (`43324a4`).
- The log viewer decodes 256-colour SGR sequences through `AnsiSgr` (`d4c518d`).
- Malformed animated QR frames are rejected instead of crashing the scanner,
  QRS file metadata is UTF-8 with a bounds-checked envelope (`QRSFileFormat`),
  the frame loop is sized so the receiver can decode it, and frames are encoded
  off the main thread (`025cb00`, `da571c6`, `1f60767`, `5f4646a`).
- Built-in rule-set installation is serialized and cleans up its temporary file
  (`88a444a`).
- Exit-IP detection retries after 1.5 s and 4 s while a new tunnel comes up
  (`35ea180`); `detectWithRetry` lives in `ExitIpParser.kt` for the JVM harness.
- Country grouping recognises city, airport and Traditional Chinese names, reads
  flag emoji pairwise, and sanitizes custom category names. The current
  `label(key, localLabel, locale)` contract is kept.
- Paired profiles reject an inverted or non-routing Home rule and VLESS
  encryption modes other than `none`; ALPN entries are de-duplicated.

Not ported, because the December chain already covers them under other names:
`PairedProfileMessages` and the `knine_paired.xml` / `knine_qr.xml` resources
(see `KoneErrorMessages` and `knine_qr_scan.xml`), and the chain's own VLESS
parsing changes (the current `PairedProfile` is stricter and better tested).
Also not ported: `PairedProfileStore` (`963c538`), one serialized save path
shared by the import dialog and the debug bootstrap. It touches
`MainActivity`, `PairedProfileDialog` and `PrivateBootstrap`, which cannot be
compiled here; port it with a full Android build. `mw2540` is recorded as merged
with the `ours` strategy so later runs see it as included. The single-commit
branches from 2026-11-16 to 2026-12-02 (`incqze` to `ykhyxm`) contain VLESS,
country-label and QR-localization work already present here.

Checks run: `tools/jvm-unit-harness/run.sh` 140 tests in 23 classes, 0 failures
(the harness now includes `InitialRuleSetsTest`, `AnsiSgrTest`, `LubyLoopTest`,
`QRSFileFormatTest` and `QRSFrameValidationTest`, with `Context.filesDir`,
`Context.assets` and `AssetManager` stubs and kotlinx-coroutines-core 1.11.0).
Removing the invert check or the encryption check makes the new tests fail.
`check_translations.py` reports zh-rCN and zh-rTW complete. Android-bound files
(`QRSDialog`, `QRScanViewModel`, `ExitIpState`, `CountryProfileDeck`, the update
checker and `Vendor`) were not compiled; `jitpack.io` and `api.xposed.info` are
still blocked. No Android Gradle build, installation or device test was run.
