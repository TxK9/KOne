# Development log: 2026-12-16

Two changes on `claude/happy-lamport-8rw9vy`. The evidence below applies to this
revision only and is not device, installation or live-network acceptance.

## 1. Restore core source files excluded by ignore rules

The root `.gitignore` private-data rules `**/device/` and `**/build/` also matched
pinned core source packages, so the baseline commit omitted them and the core
did not compile (`protocol/masque`, `protocol/openvpn` and `protocol/openconnect`
import `transport/device`).

Restored from upstream sing-box at the recorded core commit
`c992297988288565a24a6d36e2cf4d77cb835fcd`. Each file's SHA-256 matches its
`SNAPSHOT.json` `copied_files` entry:

| File | SHA-256 |
| --- | --- |
| `core/transport/device/device.go` | `3f1ad0b9…9650` |
| `core/transport/device/stack.go` | `19e99e06…dca2b` |
| `core/transport/device/system.go` | `b1f68d36…7dc8` |
| `core/transport/device/system_stack.go` | `508eae2a…9236` |
| `core/cmd/internal/build/main.go` | `90c4cc57…12c2f3` |

Narrow negations were added to `.gitignore`; the private-data rules are otherwise
unchanged. The remaining manifest differences are the `*.zh.md` core documents
removed by the English documentation baseline and the intentionally omitted
files listed in `SNAPSHOT.json`.

## 2. Harden the paired-profile VLESS link importer

`PairedProfile.fromVlessLink` changes:

- The `#name` fragment is ignored before parsing, so share links with unescaped
  spaces or emoji in their display name no longer fail as invalid links.
- IPv6 literal hosts are passed to the core without brackets.
- A blank `fp` falls back to `chrome`; fingerprints are lowercased and checked
  against the set the pinned core accepts (`common/tls/utls_client.go`).
- `flow` must be empty or `xtls-rprx-vision`; an empty flow is omitted.
- `alpn` is carried into TLS (non-Reality) links.
- `+` in query values stays literal (base64 keys), and malformed percent
  encoding reports `Invalid connection link` instead of a raw decoder error.

New messages `Unsupported TLS fingerprint` and `Unsupported VLESS flow` have
English and zh-CN resources and are mapped in `KoneErrorMessages`.

## Checks executed

- `PairedProfileTest` (7 existing + 8 new cases): 15/15 passed, compiled with
  Kotlin/JVM 21 and `org.json` in a standalone harness that uses the same source
  and test files. This is not the Android Gradle unit-test task.
- Core built with `go build -tags with_utls,with_tailscale,with_gvisor,with_quic,with_clash_api ./cmd/sing-box`.
- `sing-box check` passed for three importer outputs (Reality, IPv6 with a
  Firefox fingerprint, TLS with ALPN and blank `fp`) using the bundled rule sets.
  Negative control: an unknown fingerprint is rejected by `check`.
- `go vet ./transport/device/`, `go test ./experimental/locale/ ./common/tls/` passed.

## Limits

- `./gradlew :app:testOtherDebugUnitTest` could not run in this environment:
  `jitpack.io` and `api.xposed.info` (needed for `de.robv.android.xposed:api`
  and `com.github.jeziellago:compose-markdown`) are blocked by its network
  policy. No APK was built, installed or connected.
- The AAR in `dependencies/` was not rebuilt; the restored files do not change
  the core source the recorded AAR hash refers to.
