#!/usr/bin/env bash
# Update test on the emulator: install version N, create app data, install N+1 over it
# (same signing key, like a real update) and check the data is still there and the app starts.
set -euo pipefail
PKG=com.seventeenpi.debug
ACT=com.seventeenpi.MainActivity
APK=app/build/outputs/apk/debug

./gradlew -q :app:assembleDebug -PversionCodeOverride=1000
cp "$(ls $APK/*.apk | head -1)" /tmp/v1000.apk
./gradlew -q :app:assembleDebug -PversionCodeOverride=1001
cp "$(ls $APK/*.apk | head -1)" /tmp/v1001.apk

adb uninstall $PKG >/dev/null 2>&1 || true
adb install /tmp/v1000.apk
adb shell am start -W -n $PKG/$ACT >/dev/null
sleep 6
# App data the way the app keeps it: settings (DataStore), databases, files.
adb shell run-as $PKG sh -c 'mkdir -p files && echo keep-me-17pi > files/update-marker.txt'
adb shell run-as $PKG sh -c 'mkdir -p files/datastore && ls files/datastore' || true
before=$(adb shell run-as $PKG sh -c 'find files databases shared_prefs -type f 2>/dev/null | sort' | tr -d '\r')
echo "Data before update:"; echo "$before"
adb shell am force-stop $PKG

adb logcat -c
adb install -r /tmp/v1001.apk
code=$(adb shell dumpsys package $PKG | grep -o 'versionCode=[0-9]*' | head -1 | tr -d '\r')
echo "Installed after update: $code"
[ "$code" = "versionCode=1001" ] || { echo "UPDATE TEST FAILED: update not installed"; exit 1; }

marker=$(adb shell run-as $PKG cat files/update-marker.txt | tr -d '\r')
[ "$marker" = "keep-me-17pi" ] || { echo "UPDATE TEST FAILED: app data lost"; exit 1; }
after=$(adb shell run-as $PKG sh -c 'find files databases shared_prefs -type f 2>/dev/null | sort' | tr -d '\r')
missing=$(comm -23 <(echo "$before") <(echo "$after"))
[ -z "$missing" ] || { echo "UPDATE TEST FAILED: files lost:"; echo "$missing"; exit 1; }

adb shell am start -W -n $PKG/$ACT >/dev/null
sleep 6
if adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime.*$PKG" ; then echo "UPDATE TEST FAILED: app crashed after update"; exit 1; fi
pid=$(adb shell pidof $PKG | tr -d '\r')
[ -n "$pid" ] || { echo "UPDATE TEST FAILED: app not running after update"; exit 1; }
echo "UPDATE TEST OK: data kept ($(echo "$after" | grep -c .) files), versionCode 1000 -> 1001, app starts"
adb uninstall $PKG >/dev/null 2>&1 || true
