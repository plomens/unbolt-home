#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

# Branding guard for Unbolt Home.
#
# Fails if a user-visible resource still carries the upstream UnboltHome brand.
# Internal package names (com.unbolt.home.*) and GPL headers are intentionally
# allowed; this checks strings, translations and public URLs only.
set -euo pipefail
cd "$(dirname "$0")/.."

fail=0

# 1. Any strings.xml (default or locale) with the upstream brand.
bad_strings=$(grep -rIl --include='strings.xml' -E '<string[^>]*>[^<]*(UnboltHome|unbolthome\.app|UnboltHomeLauncher)' \
  unbolthome/res res unbolthome/res-unbolt 2>/dev/null || true)
if [ -n "$bad_strings" ]; then
  echo "FAIL: upstream brand in string resources:"
  echo "$bad_strings"
  fail=1
fi

# 2. Public upstream URLs in source or resources (About links, updater, docs).
bad_urls=$(grep -rInE 'unbolthome\.app|t\.me/(unbolthome|lccommunity)|github\.com/UnboltHomeLauncher|opencollective\.com/unbolthome|crowdin\.com/unbolthome|x\.com/unbolthomeapp' \
  unbolthome/src res unbolthome/res 2>/dev/null || true)
if [ -n "$bad_urls" ]; then
  echo "FAIL: upstream URL in source/resources:"
  echo "$bad_urls"
  fail=1
fi

# 3. Hard-coded user-visible brand in Kotlin string literals (log tags excluded).
bad_literals=$(grep -rInE '"UnboltHome[ _]' unbolthome/src res 2>/dev/null || true)
if [ -n "$bad_literals" ]; then
  echo "FAIL: upstream brand in a string literal:"
  echo "$bad_literals"
  fail=1
fi

# 4. Build-time resValue must not reintroduce the upstream brand.
bad_resvalue=$(grep -nE 'resValue\("string", "derived_app_name", "UnboltHome' build.gradle 2>/dev/null || true)
if [ -n "$bad_resvalue" ]; then
  echo "FAIL: upstream brand in build.gradle resValue:"
  echo "$bad_resvalue"
  fail=1
fi

if [ "$fail" -ne 0 ]; then
  echo
  echo "Rebrand the strings/URLs above before shipping."
  exit 1
fi

echo "branding OK: no user-visible UnboltHome strings or URLs"
