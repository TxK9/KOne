#!/usr/bin/env python3
"""Run focused production-source checks and print one current-run JSON summary."""
from __future__ import annotations

import argparse
from contextlib import contextmanager
from datetime import datetime, timezone
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

SOURCE = Path(__file__).resolve().parents[1]
ANDROID = SOURCE / "android"
RUNTIME = SOURCE.parent / "runtime"
TEST_TASK = ":app:testOtherDebugUnitTest"
REPORTS = ANDROID / "app/build/test-results/testOtherDebugUnitTest"
TARGET = "emulator-5580"
AVD = "kone_visual_api35"
APP = "cc.txwd.kone"
MAIN = "io.nekohasekai.sfa.compose.MainActivity"
RUNNER = "androidx.test.runner.AndroidJUnitRunner"
INSTRUMENT_CLASS = "io.nekohasekai.sfa.FullAppFlowTest"
INSTRUMENT_METHODS = {
    "unboundLaunchShowsTheRealActivationGate",
    "incompleteInviteIsRejectedLocallyWithoutAClaimConnection",
    "recreatingTheActivityDropsUnsavedInputAndTransientErrors",
}
SCOPES = {
    "endpoint": ("io.nekohasekai.sfa.managed.ManagedEndpointTest",),
    "feedback": (
        "io.nekohasekai.sfa.feedback.FeedbackSubmissionTest",
        "io.nekohasekai.sfa.feedback.FeedbackDraftTest",
        "io.nekohasekai.sfa.feedback.FeedbackImageTest",
        "io.nekohasekai.sfa.feedback.FeedbackApiTest",
    ),
    "activation": (
        "io.nekohasekai.sfa.managed.ActivationFlowTest",
        "io.nekohasekai.sfa.managed.ManagedClaimCancellationTest",
    ),
    "crash": (
        "io.nekohasekai.sfa.bg.CrashReportPersistenceTest",
        "io.nekohasekai.sfa.bg.CrashReportRedactionTest",
        "io.nekohasekai.sfa.bg.DiagnosticTextTest",
        "io.nekohasekai.sfa.bg.DiagnosticArchiveTest",
    ),
    "ordinary": (),
    "full-app": (),
}


class CheckError(RuntimeError):
    pass


def now():
    return datetime.now(timezone.utc).isoformat()


def short(text, limit=1400):
    return "\n".join(text.strip().splitlines()[:12])[:limit]


def empty_counts():
    return {"tests": 0, "failures": 0, "errors": 0, "skips": 0, "failure_details": []}


@contextmanager
def build_slot():
    RUNTIME.mkdir(parents=True, exist_ok=True)
    path = RUNTIME / "android-build.lock"
    with path.open("a+") as handle:
        try:
            fcntl.flock(handle.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as error:
            raise CheckError("Another Android check owns runtime/android-build.lock; retry when it finishes.") from error
        try:
            handle.seek(0)
            handle.truncate()
            json.dump({"pid": os.getpid(), "source": str(SOURCE), "started_at": now()}, handle)
            handle.flush()
            yield
        finally:
            # Keep the inode so simultaneous callers cannot lock different files.
            fcntl.flock(handle.fileno(), fcntl.LOCK_UN)


def profile_environment():
    profile_path = RUNTIME / "host-local.json"
    if not profile_path.is_file():
        raise CheckError("Missing runtime/host-local.json; configure the existing JDK and SDK first.")
    profile = json.loads(profile_path.read_text())
    java = Path(profile["java_home"])
    sdk = Path(profile["shared_sdk"])
    if not (java / "bin/java").is_file() or not (sdk / "platform-tools/adb").is_file():
        raise CheckError("The configured JDK or Android SDK is unavailable.")
    env = os.environ.copy()
    # Host checks use the ordinary debug identity, without loading signing inputs.
    for key in ("LOCAL_PROPERTIES", "KONE_SIGNING", "ORG_GRADLE_PROJECT_koneVisualPreview"):
        env.pop(key, None)
    env.update(JAVA_HOME=str(java), ANDROID_HOME=str(sdk),
               ANDROID_NDK_HOME=str(sdk / "ndk" / profile["ndk_version"]))
    return profile, env


def gradle_command(area, online=False):
    command = [str(ANDROID / "gradlew")]
    if area == "full-app":
        command += [":app:assembleOtherDebug", ":app:assembleOtherDebugAndroidTest"]
        command += ["-PknineVisualTests=false"]
    else:
        # Rerun only Test, keeping its compilation/resource dependencies incremental.
        command += [TEST_TASK, "--rerun"]
        for name in SCOPES[area]:
            command += ["--tests", name]
        if area not in ("ordinary", "endpoint"):
            command += ["-PknineVisualTests=true"]
        else:
            command += ["-PknineVisualTests=false"]
    command += ["-PkoneEdition=share", "-PkoneVisualPreview=false", "--daemon", "--build-cache",
                "--no-configuration-cache", "--max-workers=2", "--console=plain",
                "-Dorg.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8"]
    if not online:
        command += ["--offline"]
    return command


def source_state():
    head = subprocess.run(["git", "-C", str(SOURCE), "rev-parse", "HEAD"],
                          capture_output=True, text=True, check=True).stdout.strip()
    dirty = subprocess.run(["git", "-C", str(SOURCE), "status", "--porcelain"],
                           capture_output=True, text=True, check=True).stdout.strip()
    diff = subprocess.run(["git", "-C", str(SOURCE), "diff", "--binary", "HEAD"],
                          capture_output=True, check=True).stdout
    inputs = ["android/app/build.gradle.kts", "tools/android_checks.py",
              "android/app/src/main/java/io/nekohasekai/sfa/managed/ManagedEndpoint.kt",
              "android/app/src/test/java/io/nekohasekai/sfa/managed/ManagedEndpointTest.kt",
              "android/app/src/androidTestOther/java/io/nekohasekai/sfa/FullAppFlowTest.kt"]
    return {"source_head": head, "worktree_dirty": bool(dirty),
            "tracked_diff_sha256": hashlib.sha256(diff).hexdigest(),
            "workflow_inputs_sha256": {name: hashlib.sha256((SOURCE / name).read_bytes()).hexdigest()
                                       for name in inputs if (SOURCE / name).is_file()}}


def junit_results(area, started_ns, archive):
    result = empty_counts()
    result.update(report_files=0, ignored_old_reports=0, report_errors=[], missing_classes=[])
    expected = set(SCOPES[area])
    seen = set()
    for path in sorted(REPORTS.glob("TEST-*.xml")):
        if path.stat().st_mtime_ns < started_ns:
            result["ignored_old_reports"] += 1
            continue
        try:
            root = ET.parse(path).getroot()
            suites = [root] if root.tag == "testsuite" else list(root.iter("testsuite"))
            relevant = [suite for suite in suites if not expected or suite.get("name") in expected]
            if not relevant:
                continue
            # Gradle generates the suite timestamp when the selected task executes.
            if any(not suite.get("timestamp") for suite in relevant):
                raise ValueError("Missing current test-suite timestamp")
            archive.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, archive / path.name)
            result["report_files"] += 1
            for suite in relevant:
                name = suite.get("name", "")
                seen.add(name)
                cases = suite.findall("testcase")
                if int(suite.get("tests", len(cases))) != len(cases):
                    raise ValueError("Test-case count differs from suite total")
                for case in cases:
                    result["tests"] += 1
                    failed = case.find("failure")
                    error = case.find("error")
                    result["failures"] += failed is not None
                    result["errors"] += error is not None
                    result["skips"] += case.find("skipped") is not None
                    issue = failed if failed is not None else error
                    if issue is not None and len(result["failure_details"]) < 8:
                        result["failure_details"].append({
                            "name": case.get("classname", name) + "#" + case.get("name", "unknown"),
                            "stack": short((issue.get("message", "") + "\n" + (issue.text or "")))})
        except (ET.ParseError, ValueError, OSError) as error:
            result["report_errors"].append(path.name + ": " + short(str(error), 200))
    result["missing_classes"] = sorted(expected - seen)
    return result


def instrumentation_results(text, process_exit):
    """Count terminal per-test statuses, never the adb exit code or an 'OK' string alone."""
    result = empty_counts()
    result.update(runner_errors=[], instrumentation_code=None, reported_tests=None, cases=[])
    fields, last_key, terminal = {}, None, set()
    for line in text.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            key, sep, value = line[len("INSTRUMENTATION_STATUS: "):].partition("=")
            if sep:
                fields[key] = value
                last_key = key
        elif line.startswith("INSTRUMENTATION_STATUS_CODE:"):
            try:
                code = int(line.split(":", 1)[1].strip())
                if "numtests" in fields:
                    result["reported_tests"] = int(fields["numtests"])
                if code in (0, -1, -2, -3, -4):
                    identity = (fields.get("class"), fields.get("test"))
                    if identity[0] != INSTRUMENT_CLASS or not identity[1]:
                        result["runner_errors"].append("Terminal status has no selected class/test identity")
                    elif identity in terminal:
                        result["runner_errors"].append("Duplicate terminal test status")
                    else:
                        terminal.add(identity)
                        result["tests"] += 1
                        result["errors"] += code == -1
                        result["failures"] += code == -2
                        result["skips"] += code in (-3, -4)
                        result["cases"].append({"name": identity[1], "status_code": code})
                        if code in (-1, -2) and len(result["failure_details"]) < 8:
                            result["failure_details"].append({"name": "#".join(identity),
                                "stack": short(fields.get("stack", fields.get("stream", "")))})
                elif code not in (1, 2):
                    result["runner_errors"].append("Unexpected instrumentation status " + str(code))
            except ValueError:
                result["runner_errors"].append("Malformed instrumentation status")
            fields, last_key = {}, None
        elif line.startswith("INSTRUMENTATION_CODE:"):
            try:
                result["instrumentation_code"] = int(line.split(":", 1)[1].strip())
            except ValueError:
                result["runner_errors"].append("Malformed final instrumentation code")
            last_key = None
        elif line.startswith(("INSTRUMENTATION_FAILED", "INSTRUMENTATION_ABORTED")):
            result["runner_errors"].append(short(line, 200))
            last_key = None
        elif line.startswith("INSTRUMENTATION_RESULT:"):
            if "shortMsg=" in line or "longMsg=" in line:
                result["runner_errors"].append(short(line, 200))
            last_key = None
        elif last_key is not None:
            fields[last_key] += "\n" + line
    if process_exit != 0:
        result["runner_errors"].append("adb instrument process exited " + str(process_exit))
    if result["instrumentation_code"] != -1:
        result["runner_errors"].append("Runner did not finish with INSTRUMENTATION_CODE -1")
    if result["reported_tests"] is not None and result["reported_tests"] != result["tests"]:
        result["runner_errors"].append("Reported test count differs from terminal status count")
    expected = {(INSTRUMENT_CLASS, method) for method in INSTRUMENT_METHODS}
    if terminal != expected:
        result["runner_errors"].append("The full-app run must finish all three selected flow methods")
    if result["reported_tests"] != len(INSTRUMENT_METHODS):
        result["runner_errors"].append("The full-app runner must report exactly three tests")
    return result


def owned_emulator(adb, env, log, allow_start=False):
    command = [str(adb), "-s", TARGET, "emu", "avd", "name"]
    response = subprocess.run(command, capture_output=True, env=env, timeout=20)
    if response.returncode != 0 and allow_start:
        startup = subprocess.run([sys.executable, str(SOURCE / "tools/android_visual.py"), "start", "--visible"],
                                 env=env, stdout=log, stderr=subprocess.STDOUT, timeout=200)
        if startup.returncode:
            raise CheckError("The owned emulator could not start; inspect the local full-app log.")
        response = subprocess.run(command, capture_output=True, env=env, timeout=20)
    if response.returncode or response.stdout.decode(errors="replace").splitlines()[:1] != [AVD]:
        raise CheckError("Refusing device access: emulator-5580 must be the kone_visual_api35 AVD.")


def stop_instrumentation(adb, env, log):
    """Stop only the owned emulator's test and target packages after an interrupted run."""
    owned_emulator(adb, env, log)
    for package in (APP + ".test", APP):
        subprocess.run([str(adb), "-s", TARGET, "shell", "am", "force-stop", package],
                       env=env, stdout=log, stderr=subprocess.STDOUT, check=True, timeout=20)
    deadline = time.monotonic() + 3
    while True:
        running = any(subprocess.run([str(adb), "-s", TARGET, "shell", "pidof", package],
                                     env=env, capture_output=True, timeout=10).stdout.strip()
                      for package in (APP, APP + ".test"))
        if not running:
            return
        if time.monotonic() >= deadline:
            raise CheckError("Could not confirm that interrupted instrumentation stopped")
        time.sleep(0.1)


def full_app(profile, env, run_dir, timeout):
    sdk = Path(profile["shared_sdk"])
    adb = sdk / "platform-tools/adb"
    aapt = sdk / "build-tools" / profile["build_tools_version"] / "aapt"
    app_paths = sorted((ANDROID / "app/build/outputs/apk/other/debug").glob("*arm64-v8a*.apk"))
    test_paths = sorted((ANDROID / "app/build/outputs/apk/androidTest/other/debug").glob("*.apk"))
    chosen = []
    for paths, package in ((app_paths, APP), (test_paths, APP + ".test")):
        matches = []
        for path in paths:
            badging = subprocess.run([str(aapt), "dump", "badging", str(path)],
                                     capture_output=True, text=True, check=True).stdout
            name = re.search(r"^package: name='([^']+)'", badging, re.MULTILINE)
            if name and name.group(1) == package:
                matches.append((path, badging))
        if len(matches) != 1:
            raise CheckError("Expected exactly one freshly built APK for " + package)
        chosen.append(matches[0])
    (app_path, app_badging), (test_path, test_badging) = chosen
    launch = re.search(r"^launchable-activity: name='([^']+)'", app_badging, re.MULTILINE)
    if not launch or launch.group(1) != MAIN:
        raise CheckError("The app APK does not launch the real MainActivity.")
    test_manifest = subprocess.run([str(aapt), "dump", "xmltree", str(test_path), "AndroidManifest.xml"],
                                   capture_output=True, text=True, check=True).stdout
    if not re.search(r'android:targetPackage[^\n]*="' + re.escape(APP) + r'"', test_manifest) or not re.search(r'android:name[^\n]*="' + re.escape(RUNNER) + r'"', test_manifest):
        raise CheckError("The test APK must target cc.txwd.kone with AndroidJUnitRunner.")
    started = time.monotonic()
    log_path = run_dir / "full-app.log"
    active_marker = RUNTIME / "full-app-instrumentation.active"
    with log_path.open("wb") as log:
        owned_emulator(adb, env, log, allow_start=True)
        if active_marker.exists():
            stop_instrumentation(adb, env, log)
            active_marker.unlink()
        for path in (app_path, test_path):
            owned_emulator(adb, env, log)
            installed = subprocess.run([str(adb), "-s", TARGET, "install", "-r", str(path)],
                                       env=env, stdout=log, stderr=subprocess.STDOUT, timeout=120)
            if installed.returncode:
                raise CheckError("APK installation failed; no uninstall or data clearing was attempted.")
        owned_emulator(adb, env, log)
        command = [str(adb), "-s", TARGET, "shell", "am", "instrument", "-w", "-r",
                   "-e", "class", INSTRUMENT_CLASS, APP + ".test/" + RUNNER]
        active_marker.write_text(json.dumps({"class": INSTRUMENT_CLASS, "started_at": now()}))
        try:
            response = subprocess.run(command, env=env, capture_output=True, timeout=timeout)
        except subprocess.TimeoutExpired as error:
            log.write((error.stdout or b"") + b"\n" + (error.stderr or b""))
            stop_instrumentation(adb, env, log)
            active_marker.unlink(missing_ok=True)
            raise CheckError("Instrumentation timed out; partial output is in the current full-app log.") from error
        except KeyboardInterrupt:
            stop_instrumentation(adb, env, log)
            active_marker.unlink(missing_ok=True)
            raise
        raw = response.stdout + b"\n" + response.stderr
        log.write(raw)
        if "INSTRUMENTATION_CODE: -1" not in raw.decode(errors="replace"):
            stop_instrumentation(adb, env, log)
        active_marker.unlink(missing_ok=True)
    result = instrumentation_results(raw.decode(errors="replace"), response.returncode)
    result.update(test_elapsed_seconds=round(time.monotonic() - started, 3),
                  test_log=str(log_path), device_execution=True, apk_paths=[str(app_path), str(test_path)],
                  apk_sha256={path.name: hashlib.sha256(path.read_bytes()).hexdigest()
                              for path in (app_path, test_path)})
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("area", choices=SCOPES)
    parser.add_argument("--online", action="store_true", help="Explicitly allow Gradle to resolve missing dependencies online")
    parser.add_argument("--instrument-timeout", type=int, default=240)
    args = parser.parse_args(argv)
    if args.instrument_timeout <= 0:
        parser.error("--instrument-timeout must be positive")
    started = time.monotonic()
    run_id = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S.%fZ") + "-" + str(os.getpid())
    run_dir = RUNTIME / "android-checks" / run_id
    run_dir.mkdir(parents=True, exist_ok=False)
    summary = {"scope": args.area, "test_mode": "full_app_instrumentation" if args.area == "full-app" else
               ("host_jvm_unit" if args.area in ("ordinary", "endpoint") else "host_robolectric_production_callbacks"),
               "started_at": now(), "online": args.online, "device_execution": False,
               "result": "error", "exit": 2, "gradle_exit": None, "build_elapsed_seconds": 0,
               "test_elapsed_seconds": 0, "run_dir": str(run_dir), **empty_counts()}
    try:
        summary.update(source_state())
        profile, env = profile_environment()
        with build_slot():
            command = gradle_command(args.area, args.online)
            summary["selected_classes"] = list(SCOPES[args.area]) if args.area != "full-app" else [INSTRUMENT_CLASS]
            summary["gradle_log"] = str(run_dir / "gradle.log")
            summary["gradle_command"] = command
            task_started_ns = time.time_ns()
            task_started = time.monotonic()
            with (run_dir / "gradle.log").open("wb") as log:
                process = subprocess.run(command, cwd=ANDROID, env=env, stdout=log, stderr=subprocess.STDOUT)
            summary["gradle_exit"] = process.returncode
            summary["build_elapsed_seconds"] = round(time.monotonic() - task_started, 3)
            if args.area == "full-app":
                if process.returncode:
                    raise CheckError("Full-app build failed; instrumentation was not run.")
                test_started = time.monotonic()
                try:
                    summary.update(full_app(profile, env, run_dir, args.instrument_timeout))
                finally:
                    summary["test_elapsed_seconds"] = round(time.monotonic() - test_started, 3)
            else:
                summary.update(junit_results(args.area, task_started_ns, run_dir / "junit"))
            issues = (summary.get("report_errors", []) or summary.get("missing_classes", []) or summary.get("runner_errors", []))
            passed = (process.returncode == 0 and summary["tests"] > 0 and summary["skips"] == 0 and
                      not summary["failures"] and not summary["errors"] and not issues)
            summary.update(result="passed" if passed else "failed", exit=0 if passed else 1)
    except KeyboardInterrupt:
        summary.update(result="interrupted", exit=130, error="Interrupted; no passing result recorded.")
    except (CheckError, OSError, ValueError, KeyError, subprocess.SubprocessError) as error:
        summary.update(result="error", exit=2, error=short(str(error), 500))
    summary["elapsed_seconds"] = round(time.monotonic() - started, 3)
    summary["finished_at"] = now()
    (run_dir / "summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False))
    print(json.dumps(summary, ensure_ascii=False))
    return summary["exit"]


if __name__ == "__main__":
    raise SystemExit(main())
