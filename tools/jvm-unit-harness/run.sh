#!/bin/sh
# Runs the app's pure-JVM unit tests without the Android dependency graph.
# Use it where jitpack.io, api.xposed.info or the Sonatype snapshot repository are
# unreachable; it is unit-test evidence only, not an Android build.
set -e
H=$(cd "$(dirname "$0")" && pwd)
R="$H/../../android/app/src"
rm -rf "$H/src" "$H/tests"
# Main sources with no Android or Compose imports (android.util.Base64 is stubbed).
for f in \
    selfuse/PairedProfile.kt \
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
exec "$H/../../android/gradlew" --no-daemon -p "$H" test "$@"
