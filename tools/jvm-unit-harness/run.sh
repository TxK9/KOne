#!/bin/sh
# Runs the app's pure-JVM unit tests without the Android dependency graph.
# Use it where jitpack.io, api.xposed.info or the Sonatype snapshot repository are
# unreachable; it is unit-test evidence only, not an Android build.
set -e
H=$(cd "$(dirname "$0")" && pwd)
R="$H/../../android/app/src"
rm -rf "$H/src" "$H/tests"
# Main sources with no Android or Compose imports (android.util.Base64,
# android.content.Context, AssetManager and R.string are stubbed).
for f in \
    selfuse/PairedProfile.kt \
    selfuse/KoneErrorMessages.kt \
    selfuse/InitialRuleSets.kt \
    compose/util/AnsiSgr.kt \
    qrs/QRSFileFormat.kt \
    compose/screen/dashboard/CountryProfileGrouping.kt \
    compose/screen/dashboard/ExitIpParser.kt \
    qrs/ByteArrayExtensions.kt \
    qrs/LubyCodec.kt \
    qrs/QRSConstants.kt \
    qrs/QRSDecoder.kt \
    qrs/QRSEncoder.kt \
    qrs/SolitonDistribution.kt \
    compose/component/qr/IndexedFrameBuffer.kt \
    compose/screen/qrscan/YPlaneReader.kt \
    compose/screen/qrscan/QRImageDecoder.kt \
    compose/screen/qrscan/QRCodeDecodeAttempt.kt \
    compose/theme/BackdropFraming.kt \
    compose/theme/BrightSceneGeometry.kt \
    compose/theme/BrightWallpaperPolicy.kt \
    compose/theme/KninePalette.kt \
    compose/theme/LightFilmMaterial.kt \
    compose/theme/WallpaperRotation.kt
do
    mkdir -p "$H/src/$(dirname "$f")"; cp "$R/main/java/io/nekohasekai/sfa/$f" "$H/src/$f"
done
for f in \
    selfuse/PairedProfileTest.kt \
    selfuse/KoneErrorMessagesTest.kt \
    selfuse/InitialRuleSetsTest.kt \
    compose/util/AnsiSgrTest.kt \
    qrs/LubyLoopTest.kt \
    qrs/QRSFileFormatTest.kt \
    qrs/QRSFrameValidationTest.kt \
    compose/screen/dashboard/CountryProfileGroupingTest.kt \
    compose/screen/dashboard/ExitIpTest.kt \
    qrs/QRSDecoderTest.kt \
    compose/component/qr/IndexedFrameBufferTest.kt \
    compose/screen/qrscan/YPlaneReaderTest.kt \
    compose/screen/qrscan/QRImageDecoderTest.kt \
    compose/screen/qrscan/QRCodeDecodeAttemptTest.kt \
    compose/theme/BackdropFramingTest.kt \
    compose/theme/BrightSceneGeometryTest.kt \
    compose/theme/BrightConnectedReadingSpaceTest.kt \
    compose/theme/BrightWallpaperPolicyTest.kt \
    compose/theme/InkStabilityTest.kt \
    compose/theme/KninePaletteTest.kt \
    compose/theme/LightFilmMaterialTest.kt \
    compose/theme/WallpaperRotationTest.kt \
    compose/theme/WallpaperThemeTest.kt
do
    mkdir -p "$H/tests/$(dirname "$f")"; cp "$R/test/java/io/nekohasekai/sfa/$f" "$H/tests/$f"
done
# R.string stand-in generated from the default string resources. The IDs are
# arbitrary but unique; tests may compare them only with each other.
mkdir -p "$H/src/io/nekohasekai/sfa"
{
    echo "package io.nekohasekai.sfa"
    echo "object R { object string {"
    grep -ho '<string name="[^"]*"' "$R"/main/res/values/*.xml | sed 's/.*name="//; s/"$//' | sort -u |
        awk '{ printf "    const val %s = %d\n", $1, 2130706432 + NR }'
    echo "} }"
} > "$H/src/io/nekohasekai/sfa/R.kt"
exec "$H/../../android/gradlew" --no-daemon -p "$H" test "$@"
