#!/usr/bin/env bash
# Extract 10fps frames with ffmpeg, run production on-device MediaPipe pose, pull angle JSON.
set -euo pipefail
cd "$(dirname "$0")/.."
ADB="${ANDROID_HOME:-/home/zirmythen/.local/share/android-sdk}/platform-tools/adb"
APP=com.heracles.coach
GRADLE_JAVA="$HOME/.local/share/mise/installs/java/21.0.13.1+2.0.LTS"

JAVA_HOME="$GRADLE_JAVA" ANDROID_HOME="${ANDROID_HOME:-/home/zirmythen/.local/share/android-sdk}" \
  ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest >/dev/null
$ADB install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
$ADB install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null

$ADB shell "run-as $APP mkdir -p files/validation/out"
$ADB shell "run-as $APP sh -c 'rm -f files/validation/out/*.json'"
$ADB shell "run-as $APP sh -c 'rm -rf files/validation/frames; mkdir -p files/validation/frames'"

for f in videos/*.mp4; do
  [ -e "$f" ] || continue
  name="$(basename "$f" .mp4)"
  mkdir -p "/tmp/opencode/valframes/$name"
  rm -f "/tmp/opencode/valframes/$name"/*.jpg
  ffmpeg -y -v error -i "$f" -vf "fps=10,scale=640:480" -q:v 5 "/tmp/opencode/valframes/$name/%04d.jpg"
  echo "extracted $(ls "/tmp/opencode/valframes/$name"/*.jpg | wc -l) frames for $name"
done
tar -C /tmp/opencode/valframes -cf - . | $ADB shell "run-as $APP sh -c 'cd files/validation/frames && tar -xf -'"
echo "pushed frames into app-private files/validation/frames"

$ADB shell "run-as $APP sh -c 'rm -rf files/validation/videos; mkdir -p files/validation/videos'"
tar -C videos -cf - . | $ADB shell "run-as $APP sh -c 'cd files/validation/videos && tar -xf -'"
echo "pushed videos into app-private files/validation/videos"

$ADB shell am instrument -w \
  -e class com.heracles.coach.VideoValidationInstrumentationTest \
  com.heracles.coach.test/androidx.test.runner.AndroidJUnitRunner

mkdir -p validation/fixtures
for f in videos/*.mp4; do
  [ -e "$f" ] || continue
  name="$(basename "$f" .mp4)"
  $ADB shell "run-as $APP cat files/validation/out/$name.json" > "validation/fixtures/$name.json"
  echo "pulled validation/fixtures/$name.json"
done

$ADB shell am instrument -w \
  -e class com.heracles.coach.VideoReviewInstrumentationTest \
  com.heracles.coach.test/androidx.test.runner.AndroidJUnitRunner
