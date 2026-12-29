#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

# One command to audit the Unbolt Home APK and drive the device flows.
#
#   tools/audit-launcher.sh [serial]
#
# Stages: build artefact checks -> Android Lint -> Maestro UI flows -> crash log.
# Uses the Gradle daemon (warm builds are ~15 s); never --no-daemon.
set -euo pipefail

SERIAL="${1:-${UNBOLT_SERIAL:?set UNBOLT_SERIAL to the adb serial}}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$(ls -t "$ROOT"/build/outputs/apk/homeWithQuickstepUnbolt/release/*.apk | head -1)"
BT="${BUILD_TOOLS:-$(ls -d /usr/lib/android-sdk/build-tools/* 2>/dev/null | sort -V | tail -1)}"
MAESTRO="${MAESTRO:-$HOME/.maestro/bin/maestro}"
fail=0

say() { printf '\n== %s\n' "$*"; }

say "build (daemon, incremental)"
"$ROOT/gradlew" -p "$ROOT" :assembleHomeWithQuickstepUnboltRelease -q

say "artefact checks"
[ -f "$APK" ] || { echo "missing APK"; exit 1; }
"$BT/apksigner" verify --print-certs "$APK" 2>/dev/null | grep -E "SHA-256 digest|Verifies" | head -2
"$BT/zipalign" -c -v 4 "$APK" >/dev/null && echo "zipalign: OK"
"$BT/aapt2" dump badging "$APK" 2>/dev/null | grep -E "^package" | head -1

say "no foreign launcher branding in strings"
hits=$(/usr/lib/android-sdk/cmdline-tools/latest/bin/apkanalyzer dex packages "$APK" >/dev/null 2>&1; \
       "$BT/aapt2" dump strings "$APK" 2>/dev/null | grep -ci "nova launcher\|hyperion\|lawnchair" || true)
echo "brand hits: $hits"
[ "$hits" -eq 0 ] || { echo "FAIL: foreign branding present"; fail=1; }

say "Android Lint (release)"
if "$ROOT/gradlew" -p "$ROOT" :lintHomeWithQuickstepUnboltRelease -q; then
  echo "lint: OK"
else
  echo "lint: reported issues (see build/reports/lint-results-*.html)"
  fail=1
fi

say "install"
adb -s "$SERIAL" install -r "$APK" >/dev/null && echo "installed"
adb -s "$SERIAL" shell cmd package set-home-activity \
  com.unbolt.home/com.unbolt.home.UnboltHomeLauncher >/dev/null 2>&1 || true

say "Maestro UI flows"
for flow in "$ROOT"/tools/maestro/*.yaml; do
  name=$(basename "$flow")
  if "$MAESTRO" --device "$SERIAL" test "$flow" >/tmp/unbolt-audit/maestro-"$name".log 2>&1; then
    echo "PASS $name"
  else
    echo "FAIL $name (log: /tmp/unbolt-audit/maestro-$name.log)"
    fail=1
  fi
done

say "crash log"
if adb -s "$SERIAL" logcat -d -b crash 2>/dev/null | grep -q "FATAL EXCEPTION"; then
  echo "FAIL: crash buffer is not empty"
  adb -s "$SERIAL" logcat -d -b crash 2>/dev/null | grep -A3 "FATAL EXCEPTION" | head -12
  fail=1
else
  echo "no FATAL EXCEPTION"
fi

say "result"
[ "$fail" -eq 0 ] && echo "AUDIT PASS" || echo "AUDIT FAIL"
exit "$fail"
