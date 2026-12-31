#!/usr/bin/env bash
# Installs a generated backend app on the emulator and waits for its own health check.
apk="$1"
adb install -r "$apk" || exit 1
adb logcat -c
adb shell am start -n com.webapp.smoke/app.webshell.runtime.MainActivity >/dev/null
for i in $(seq 1 45); do
  log="$(adb logcat -d -s WebAppServer:V AndroidRuntime:E)"
  if grep -q "SELFTEST 200" <<<"$log" && grep -qE "TESTS 2/2" <<<"$log"; then grep -E "SELFTEST|TESTS" <<<"$log" | tail -2; exit 0; fi
  sleep 2
done
echo "::error::backend did not answer%0A$(grep -E 'TEST|WebAppServer|Caused|Exception|Error' <<<"$log" | head -14 | cut -c32-220 | tr '\n' '~')"
exit 1
