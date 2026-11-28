#!/bin/sh
# Runs the app's pure-JVM unit tests without the Android dependency graph.
# Use it where jitpack.io, api.xposed.info or the Sonatype snapshot repository are
# unreachable; it is unit-test evidence only, not an Android build.
set -e
H=$(cd "$(dirname "$0")" && pwd)
R="$H/../../android/app/src"
rm -rf "$H/src" "$H/tests"
for f in selfuse/PairedProfile.kt compose/screen/dashboard/CountryProfileGrouping.kt; do
    mkdir -p "$H/src/$(dirname "$f")"; cp "$R/main/java/io/nekohasekai/sfa/$f" "$H/src/$f"
done
for f in selfuse/PairedProfileTest.kt compose/screen/dashboard/CountryProfileGroupingTest.kt; do
    mkdir -p "$H/tests/$(dirname "$f")"; cp "$R/test/java/io/nekohasekai/sfa/$f" "$H/tests/$f"
done
exec "$H/../../android/gradlew" --no-daemon -p "$H" test "$@"
