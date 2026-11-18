# Android development checks

Run the smallest relevant production-source scope after a change:

```sh
python3 tools/android_checks.py endpoint
python3 tools/android_checks.py feedback
python3 tools/android_checks.py activation
python3 tools/android_checks.py crash
python3 tools/android_checks.py ordinary
python3 tools/android_checks.py full-app
```

The command prints one JSON summary with the source HEAD, workflow input fingerprints, dirty state, scope, execution mode, process exit, elapsed times, test totals and short failure stacks. Full logs, the summary and copies of this run's relevant JUnit XML stay under `../runtime/android-checks/<run-id>/`. There are no step-by-step screenshots. A build error, absent/old report, zero tests, any skipped test, incomplete class coverage or failing instrumentation cannot produce a passing result.

## Scope and evidence

| Scope | What executes | Evidence limit |
| --- | --- | --- |
| `endpoint` | `ManagedEndpointTest` | Fast host-JVM address validation and canonicalization, without an Android process |
| `feedback` | `FeedbackSubmissionTest`, `FeedbackDraftTest`, `FeedbackImageTest`, `FeedbackApiTest` | Real feedback-screen callback, persistence, image processing and API logic with synthetic bindings/transport on the host |
| `activation` | `ActivationFlowTest`, `ManagedClaimCancellationTest` | Real activation content and claim transaction with synthetic requests, bindings and navigation host |
| `crash` | `CrashReportPersistenceTest`, `CrashReportRedactionTest`, `DiagnosticTextTest`, `DiagnosticArchiveTest` | Production crash handler and diagnostic code with synthetic exceptions/files; production Application startup is excluded in the host test |
| `ordinary` | The default `testOtherDebugUnitTest` suite | Host JVM tests; no added Robolectric test source set |
| `full-app` | Build the normal app and test APKs, install on the owned emulator, run `FullAppFlowTest` through AndroidJUnitRunner | Actual full Application/MainActivity execution according to that test's assertions; no claim of physical-phone or live-VPN acceptance |

The feedback, activation and crash scopes enable the existing `knineVisualTests` property solely to compile the legacy-named `src/testVisual` host test source set and Android resources. The selected classes do not capture presentation screenshots. These modes use production screen callbacks and synthetic collaborators; they are labelled host tests, not full-app device tests.

All modes use the normal managed (`koneEdition=share`) app sources, resources and manifest. `koneVisualPreview=false` is explicit so a host/global property cannot accidentally enable the isolated preview manifest or `.visual` package.

## Fast, current results

`../runtime/host-local.json` supplies the existing JDK, SDK, NDK and build-tools paths. The Gradle daemon and local build cache are enabled; the heap is 3 GB, there are two workers and configuration caching is disabled. Gradle dependency resolution defaults to `--offline`. Use `--online` explicitly when the authorized dependency cache needs warming; this does not change production endpoints or request live account credentials. Robolectric SDK runtime artifacts also need their normal local cache.

The selected host Test task uses Gradle's task-specific `--rerun`, so tests execute again while compilation and resource dependencies remain incremental. Only XML from `testOtherDebugUnitTest` written after this invocation began and carrying a suite timestamp is counted. Existing reports are ignored, and the selected named classes must each produce current results. Relevant fresh XML is copied into the run directory before another run can replace it.

Every scope holds the same nonblocking `../runtime/android-build.lock`. A second invocation fails promptly. The lock remains held through collection and, for `full-app`, installation/instrumentation to prevent another invocation from replacing its APKs. The retained lock file records the latest holder; file existence alone does not mean the lock is held. Direct Gradle commands bypass the lock and must be coordinated separately.

## Full-app execution

`full-app` builds only `assembleOtherDebug` and `assembleOtherDebugAndroidTest`; it never invokes `connectedAndroidTest` or lets Gradle discover a physical device. Every adb call explicitly selects `emulator-5580`, and `emu avd name` must return `kone_visual_api35` before installation or instrumentation. If absent, the existing visual tool is used only for `start --visible` to boot that AVD; its build, preview install and review commands are never called.

Before installation, APK metadata must identify `cc.txwd.kone`, the real `io.nekohasekai.sfa.compose.MainActivity`, and a `cc.txwd.kone.test` APK whose instrumentation targets `cc.txwd.kone` through `androidx.test.runner.AndroidJUnitRunner`. Installation uses `-r`; the helper never uninstalls or clears data. It does not read signing inputs.

The instrument command selects only `io.nekohasekai.sfa.FullAppFlowTest`. All three expected methods must finish, the runner must report three tests, and no test may skip. The summary parses terminal test statuses: `0` pass, `-1` error, `-2` failure, `-3` ignored, `-4` assumption skipped. It also validates the final instrumentation code, runner errors and count consistency. An adb process exit of zero by itself cannot pass. `build_elapsed_seconds` includes the Gradle phase; `test_elapsed_seconds` includes emulator readiness, installation and instrumentation. Use `--instrument-timeout 360` to change the default 240-second instrumentation limit.

The initial flows check the real unbound share-app entry, local rejection of an incomplete invite without a loopback claim connection, and Activity recreation. They run the production Application and MainActivity without replacing their content or bypassing activation. Existing bindings or saved service addresses reject the test; no user data is cleared. Functional tests control their Compose clock and advance finite transitions explicitly, so these results do not measure animation cadence or device performance.

An interrupted or timed-out instrumentation run force-stops only the two test-owned packages on the verified emulator and confirms their exit. A retained run marker triggers the same recovery before the next run after a hard interruption. APK digests and each terminal flow outcome are included in the summary.

Official references: [Gradle task-specific rerun](https://docs.gradle.org/current/userguide/command_line_interface.html#sec:rerun_tasks), [Robolectric configuration](https://robolectric.org/configuring/), [Android instrumentation from the command line](https://developer.android.com/studio/test/command-line).
