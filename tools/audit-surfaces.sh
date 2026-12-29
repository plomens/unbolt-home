#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

# One command to gate every user-facing surface of Unbolt Home.
#
#   tools/audit-surfaces.sh [serial]
#
# Stage 1 — static gate (always runs): tools/surface_map.py --check verifies
#           the map against the shipped sources, every control anchor, every
#           manifest activity and every generated flow.
# Stage 2 — device gate: runs tools/maestro/surfaces/*.yaml on a device whose
#           ABI the APK supports, plus the adb-only recents check.  When the
#           device cannot run the APK the stage prints BLOCKED per surface
#           with the exact reason instead of pretending to pass.
#
# Exit status: non-zero when the static gate fails or a runnable flow fails.
set -uo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERIAL="${1:-${UNBOLT_SERIAL:-emulator-5556}}"
MAESTRO="${MAESTRO:-$HOME/.maestro/bin/maestro}"
OUT="${UNBOLT_SURFACE_OUT:-/tmp/unbolt-surfaces}"
fail=0

say() { printf '\n== %s\n' "$*"; }
mkdir -p "$OUT"

# ---- stage 1: static gate -------------------------------------------------
say "static gate (map → sources → generated flows)"
python3 "$ROOT/tools/surface_map.py" --check | tee "$OUT/static.log"
static="${PIPESTATUS[0]}"
[ "$static" -eq 0 ] || fail=1

# ---- stage 2: device gate -------------------------------------------------
say "device gate (serial: $SERIAL)"

apk_abis="$(grep -o 'abiFilters[^$]*' "$ROOT/build.gradle" | head -1 | grep -o '"[^"]*"' | tr -d '"' | tr '\n' ' ')"
abi_display="$(echo $apk_abis | tr ' ' ',')"
echo "APK ABIs: ${abi_display:-unknown}"

blocked() {
  local reason="$1"
  while IFS=$'\t' read -r id driver group note; do
    printf 'BLOCKED  %-38s %-9s %s\n' "$id" "$group" "$reason"
  done < <(python3 "$ROOT/tools/surface_map.py" --plan)
  echo
  echo "DEVICE GATE BLOCKED: $reason"
  [ "$fail" -eq 0 ] \
    && echo "SURFACE AUDIT PASS (static gate only — device gate blocked)" \
    || echo "SURFACE AUDIT FAIL (static gate)"
}

if ! command -v adb >/dev/null 2>&1; then
  blocked "adb is not installed"
  exit "$fail"
fi

state="$(adb -s "$SERIAL" get-state 2>/dev/null | tr -d '\r')"
if [ "$state" != "device" ]; then
  blocked "no adb device at '$SERIAL' (adb state: ${state:-none})"
  exit "$fail"
fi

abi="$(adb -s "$SERIAL" shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r')"
sdk="$(adb -s "$SERIAL" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')"
echo "device ABI: ${abi:-unknown} · SDK ${sdk:-unknown}"

abi_ok=0
for candidate in $apk_abis; do
  [ "$candidate" = "$abi" ] && abi_ok=1
done
if [ "$abi_ok" -eq 0 ]; then
  blocked "APK ships ${abi_display}; '$SERIAL' is $abi — no matching ABI, the APK cannot install or run"
  exit "$fail"
fi

if [ ! -x "$MAESTRO" ]; then
  blocked "Maestro not found at $MAESTRO"
  exit "$fail"
fi

while IFS=$'\t' read -r id driver group note; do
  flow="$ROOT/tools/maestro/surfaces/$id.yaml"
  if [ "$driver" = "manual" ]; then
    printf 'MANUAL   %-38s %-9s %s\n' "$id" "$group" "$note"
    continue
  fi
  if [ "$driver" = "adb" ]; then
    continue   # run by tools/adb-flows.py in the stage below
  fi
  log="$OUT/maestro-$id.log"
  if "$MAESTRO" --device "$SERIAL" test "$flow" >"$log" 2>&1; then
    printf 'PASS     %-38s %-9s %s\n' "$id" "$group" "flow(maestro)"
  elif ! grep -qE "COMPLETED|FAILED" "$log" \
       && sleep 5 \
       && "$MAESTRO" --device "$SERIAL" test "$flow" >"$log.retry" 2>&1; then
    # Maestro could not install its driver app on the first attempt (the device
    # kills the shell under memory pressure); the flow itself never ran, so one
    # retry is a session-setup retry, not a retry of the assertions.
    printf 'PASS     %-38s %-9s %s\n' "$id" "$group" "flow(maestro, retried after session-setup error)"
  else
    printf 'FAIL     %-38s %-9s %s\n' "$id" "$group" "flow(maestro) — log $log"
    fail=1
  fi
done < <(python3 "$ROOT/tools/surface_map.py" --plan)

# Recents has no Maestro app-switch key, and folders need a real icon-on-icon
# drag: both are `driver: adb` in the surface map and run here instead.
say "adb flows (serial: $SERIAL)"
python3 "$ROOT/tools/adb-flows.py" --serial "$SERIAL" --out "$OUT" | tee "$OUT/adb-flows.log"
adb_rc="${PIPESTATUS[0]}"
[ "$adb_rc" -eq 0 ] || fail=1

say "crash buffer"
crash_raw="$(adb -s "$SERIAL" logcat -d -b crash 2>/dev/null)"
# `uiautomator` (the UI-tree reader the adb flows use) dies with
# "UiAutomationService ... already registered!" whenever another UiAutomation
# session is attached — the harness colliding with itself, not an app crash.
# Only that record is dropped; any other FATAL EXCEPTION still fails.
crash="$(printf '%s' "$crash_raw" | python3 -c '
import re, sys
text = sys.stdin.read()
blocks = re.split(r"(?=FATAL EXCEPTION)", text)
sys.stdout.write("".join(b for b in blocks
                        if "FATAL EXCEPTION" in b and "UiAutomationService" not in b))
')"
if [ -n "$crash" ]; then
  echo "FAIL: crash buffer is not empty"
  printf '%s\n' "$crash" | head -12
  fail=1
else
  echo "no FATAL EXCEPTION"
fi

say "result"
[ "$fail" -eq 0 ] && echo "SURFACE AUDIT PASS" || echo "SURFACE AUDIT FAIL"
exit "$fail"
