#!/usr/bin/env bash
# Dedicated CI emulator only. Never change a connected physical phone's radios.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
test -e /dev/kvm
sudo setfacl -m "u:$(id -un):rw" /dev/kvm
image='system-images;android-35;default;x86_64'
sdkmanager --install emulator "$image"
avdmanager create avd --name lingo_ci --package "$image" --device pixel_6 <<<no
emulator @lingo_ci -port 5560 -no-window -gpu swiftshader_indirect -no-audio -no-snapshot -no-boot-anim > /tmp/lingo-emulator.log 2>&1 &
emu=$!
export ANDROID_SERIAL=emulator-5560
trap 'tail -20 /tmp/lingo-emulator.log; kill "$emu" 2>/dev/null || true' EXIT
timeout 240 adb wait-for-device
for attempt in {1..120}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
test "$(adb shell settings get global airplane_mode_on | tr -d '\r')" = 1
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
runner=io.generalpawz.lingo.qa.test/androidx.test.runner.AndroidJUnitRunner
for language in en de; do
    for phase in write read; do
        adb shell am force-stop io.generalpawz.lingo.qa
        adb shell am instrument -w -e class io.generalpawz.lingo.RestartTest -e phase "$phase" -e language "$language" "$runner" | tee /tmp/restart.log
        grep -q '^OK (1 test)' /tmp/restart.log
    done
    adb shell am instrument -w -e language "$language" "$runner" | tee /tmp/lingo-suite.log
    grep -Eq '^OK \([1-9][0-9]+ tests\)' /tmp/lingo-suite.log
    test "$(adb shell settings get global airplane_mode_on | tr -d '\r')" = 1
done
