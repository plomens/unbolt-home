#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

# Build Unbolt Home at minSdk 26 inside a hard memory budget.
#
# Why this exists: the plain `./gradlew assembleDebug` at minSdk 26 died with
# "java.lang.OutOfMemoryError: GC overhead limit exceeded" and had already
# pushed the desktop close to a swap storm. A Gradle build of 4,061 sources
# must never be allowed to take the whole machine down, so:
#   * the whole build runs in a systemd scope with MemoryMax — if it exceeds
#     the budget the kernel kills the build's own cgroup, not the session;
#   * the Kotlin daemon gets a bounded heap instead of the 4g in
#     gradle.properties;
#   * workers are serialised.
set -uo pipefail
cd "$(dirname "$0")"

BUDGET="${UNBOLT_BUILD_BUDGET:-7G}"
LOG="$HOME/home8-build.log"

export TMPDIR="$HOME/tmp-build"
export GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx3g\ -XX:MaxMetaspaceSize=768m -Dorg.gradle.workers.max=1"
# The project compiles with `jdkRelease` (Java 21) — a JDK 17 javac fails with
# "error: invalid source release: 21" in :animationlib. JDK 21 is installed here.
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"

echo "== minSdk: $(grep -m1 'minSdk =' build.gradle | tr -d ' ') =="
echo "== budget: $BUDGET   log: $LOG =="

systemd-run --user --scope --collect \
    -p MemoryMax="$BUDGET" -p MemorySwapMax=2G -p MemoryHigh="$BUDGET" \
    --unit="unbolt-home-build-$$" \
    bash -c "cd '$PWD' && exec ./gradlew assembleDebug --no-daemon --offline \
        --no-configuration-cache --max-workers=1 \
        -Dorg.gradle.jvmargs='-Xmx${UNBOLT_GRADLE_HEAP:-10g} -XX:MaxMetaspaceSize=1g' \
        -Pkotlin.compiler.execution.strategy=in-process \
        -Dkotlin.daemon.jvmargs='-Xmx${UNBOLT_KOTLIN_HEAP:-5g} -XX:MaxMetaspaceSize=1g' \
        -Dorg.gradle.workers.max=1" >"$LOG" 2>&1

rc=$?
echo "== exit=$rc  (log: $LOG) =="
if [ $rc -ne 0 ]; then
    grep -nE "^e: |OutOfMemory|What went wrong|error:|Execution failed|Killed" "$LOG" | head -20
else
    tail -4 "$LOG"
    ls -l --time-style=+%H:%M app/build/outputs/apk/debug/*.apk 2>/dev/null
fi
exit $rc
