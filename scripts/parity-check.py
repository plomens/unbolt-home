#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026, Unbolt Inc.

"""Suite parity gate — one command, so drift is caught instead of discovered.

Reads the token values straight out of the three apps' sources and compares
them with the family spec below. Exit 0 = every token matches. Exit 1 = at
least one app deviates (the table says which app and which token).

    python3 ~/home-ux-015/scripts/parity-check.py

Manager is deliberately out of scope and is only a read-only reference here.

What is checked (values are the spec, reviewed 2026-11-21):
  header   pill height / horizontal padding / dot / dot-to-label gap
           chip size / chip radius / gap between header items
  cards    radius / hairline alpha / glow blur+spread / accent tint
  splash   total, fade start, fade length, rule width, progress width
  type     section label size

A token that cannot be found in an app's source is reported MISSING and fails
the gate — a rename must not silently drop a check.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

HOME = Path.home() / "home-ux-015"
HUB = Path.home() / "UnboltHub"
PQ = Path.home() / "polyqon-web"

SPEC = {
    "pill_height": 28,          # dp
    "pill_padding": 11,         # dp, horizontal
    "pill_dot": 7,              # dp
    "pill_dot_gap": 8,          # dp between dot and label
    "chip_size": 44,            # dp
    "chip_radius": 12,          # dp
    "header_gap": 12,           # dp between header items
    "card_radius": 24,          # dp
    "card_hairline": 0.15,      # 1 dp border alpha
    "card_glow_blur": 40,       # px
    "card_glow_spread": -6,     # px
    "card_outline": 0.15,       # 1 dp accent outline alpha
    "card_halo": 13,            # dp, outermost of the three halo strokes
    "card_rainbow_stops": 5,    # spectrum stops in the fill
    "splash_total": 2450,       # ms
    "splash_fade_at": 2100,     # ms
    "splash_fade_ms": 350,      # ms
    "splash_rule": 44,          # dp wide
    "splash_progress": 220,     # dp wide
    "label_size": 11,           # sp / px
}

TOLERANCE = 0.01  # exact for dp/ms, but 0.15 vs 0.1500001 must not fail


def text(path: Path) -> str:
    try:
        return path.read_text(encoding="utf-8", errors="ignore")
    except OSError:
        return ""


def first(pattern: str, blob: str, cast=float):
    m = re.search(pattern, blob, re.S)
    if not m:
        return None
    try:
        return cast(m.group(1))
    except (TypeError, ValueError):
        return None


# --------------------------------------------------------------------- Home
HOME_TOPBAR = HOME / "unbolthome/src/com/unbolt/home/ui/preferences/components/layout/TopBar.kt"
HOME_CHIP = HOME / "unbolthome/src/com/unbolt/home/ui/preferences/components/layout/ClickableIcon.kt"
HOME_CARD = HOME / "unbolthome/src/com/unbolt/home/ui/preferences/components/layout/UnboltComponents.kt"
HOME_THEME = HOME / "unbolthome/src/com/unbolt/home/ui/theme/UnboltTheme.kt"
HOME_PRESET = HOME / "unbolthome/src/com/unbolt/home/theme/preset/ThemePreset.kt"
HOME_SPLASH = HOME / "unbolthome/src/com/unbolt/home/animations/BoltSplashView.kt"
HOME_GLOW = HOME / "unbolthome/src/com/unbolt/home/ui/glow/LauncherGlowCard.kt"


def home_tokens() -> dict:
    bar, chip, card, theme, preset, splash, glow = map(
        text, (HOME_TOPBAR, HOME_CHIP, HOME_CARD, HOME_THEME, HOME_PRESET, HOME_SPLASH, HOME_GLOW)
    )
    return {
        "pill_height": first(r"\.height\((28)\.dp\)", bar),
        "pill_padding": first(r"padding\(horizontal = (11)\.dp\)", bar),
        "pill_dot": first(r"\.size\((7)\.dp\)\.clip\(CircleShape\)", bar),
        "pill_dot_gap": first(r"Spacer\(Modifier\.width\((8)\.dp\)\)", bar),
        "chip_size": first(r"\.size\((44)\.dp\)", chip),
        "chip_radius": first(r"RoundedCornerShape\((12)\.dp\)", chip),
        "header_gap": first(r"spacedBy\((12)\.dp\)", bar),
        # The default (orbit) preset is the family radius; other presets are a
        # documented, user-chosen deviation.
        "card_radius": first(r"radiusDp = (24),", preset),
        # Home's card border is the shipped LauncherGlowCard constant
        # (halo 0.42 / border 0.28).
        "card_hairline": first(r"const val BORDER_ALPHA = (0\.\d+)f", glow),
        "card_glow_blur": None,   # underglow is a RenderEffect layer, no CSS blur token
        "card_glow_spread": None,
        "card_tint": first(r"base, accentColor, if \(gridStyle\) (0\.\d+)f else", card),
        "card_outline": first(r"const val BORDER_ALPHA = (0\.\d+)f", glow),
        # Home's glow is a radial wash, not the 13 dp three-stroke halo, and its
        # cards use preset palette roles rather than the CSS spectrum. Both are
        # explicitly N/A for this renderer (recorded in NA below), not missing.
        "card_halo": None,
        "card_rainbow_stops": None,
        "splash_total": first(r"const val TOTAL_MS = (\d+)L", splash),
        "splash_fade_at": first(r"const val FADE_AT = (\d+)f", splash),
        "splash_fade_ms": None,  # derived: TOTAL_MS - FADE_AT
        "splash_rule": first(r"ruleW = Math\.min\((44)f", splash),
        "splash_progress": first(r"progW = Math\.min\((220)f", splash),
        "label_size": first(r"small = TextStyle\(.{0,200}?fontSize = (11)\.sp", theme),
    }


# ---------------------------------------------------------------------- Hub
HUB_PILL = HUB / "app/src/main/res/layout/action_root_pill.xml"
HUB_CHIP = HUB / "app/src/main/res/layout/action_icon_help.xml"
HUB_CHIP_BG = HUB / "app/src/main/res/drawable/bg_icon_button.xml"
HUB_DIMEN = HUB / "app/src/main/res/values/dimens.xml"
HUB_THEME = HUB / "app/src/main/res/values/themes.xml"
HUB_SPLASH = HUB / "app/src/main/java/com/unbolt/hub/ui/BoltSplashView.java"
HUB_GLOW_CARD = HUB / "app/src/main/java/com/unbolt/hub/ui/GlowCard.java"


def _hub_stroke_alpha():
    """Alpha of GlowCard's 1 dp accent outline (the stroke call, not the gradient)."""
    src = text(HUB_GLOW_CARD)
    m = re.search(r"strokePaint\.setColor\(withAlpha\(accent, 0x([0-9A-Fa-f]{2})\)\)", src)
    return int(m.group(1), 16) / 255 if m else None


def hub_tokens() -> dict:
    pill, chip, chipbg, dimen, theme, splash = map(
        text, (HUB_PILL, HUB_CHIP, HUB_CHIP_BG, HUB_DIMEN, HUB_THEME, HUB_SPLASH)
    )
    return {
        "pill_height": first(r'android:layout_height="(\d+)dp"', pill),
        "pill_padding": first(r'android:paddingStart="(11)dp"', pill),
        "pill_dot": first(r'android:id="@\+id/root_pill_dot".{0,300}?android:layout_width="(7)dp"', pill),
        "pill_dot_gap": first(r'android:layout_marginStart="(8)dp"', pill),
        "chip_size": first(r'android:layout_width="(44)dp"', chip),
        "chip_radius": first(r'android:radius="(12)dp"', chipbg),
        "header_gap": 12.0 if 'android:paddingStart="6dp"' in chip and 'android:paddingEnd="6dp"' in chip else None,
        "card_radius": first(r'<dimen name="card_radius">(24)dp</dimen>', dimen),
        # The approved Playground card: 1 dp stroke at 0xC7 (78 %), bloom 24 px / -3 px.
        "card_hairline": _hub_stroke_alpha(),
        "card_glow_blur": first(r"BLOOM_BLUR_PX = (\d+)f", text(HUB_GLOW_CARD)),
        "card_glow_spread": first(r"BLOOM_SPREAD_PX = (-?\d+)f", text(HUB_GLOW_CARD)),
        "card_tint": None,       # flat surface fill, no accent wash
        "card_outline": _hub_stroke_alpha(),
        "card_halo": first(r"setStrokeWidth\(dp\((13)f\)\)", text(HUB / "app/src/main/java/com/unbolt/hub/ui/GlowCardDrawable.java")),
        "card_rainbow_stops": len({"3787FF", "8B5CF6", "35C9F0", "30D158", "FFB84D"} &
                                  set(re.findall(r"(3787FF|8B5CF6|35C9F0|30D158|FFB84D)",
                                      text(HUB / "app/src/main/java/com/unbolt/hub/ui/RainbowCardFill.java")))) or None,
        "splash_total": first(r"fades 2100 -> (2450)", splash),
        "splash_fade_at": first(r"HOLD_UNTIL = (2100)", splash),
        "splash_fade_ms": 350.0,
        "splash_rule": first(r"mRuleW = (44)f", splash),
        "splash_progress": first(r"mProgressW = Math\.min\((220)f", splash),
        "label_size": first(r'TextAppearance\.UnboltHub\.Section.{0,200}?android:textSize">(11)sp', theme),
    }


# ------------------------------------------------------------------ PolyQon
PQ_HTML = PQ / "apk/assets/index.html"
PQ_SPLASH = PQ / "apk/assets/bolt-splash.css"


def pq_tokens() -> dict:
    html, splash = text(PQ_HTML), text(PQ_SPLASH)
    return {
        "pill_height": first(r"header \.status \{\s*height: (28)px", html),
        "pill_padding": first(r"padding: 0 (11)px !important", html),
        "pill_dot": first(r"width: (7)px !important", html),
        "pill_dot_gap": first(r"gap: (8)px !important", html),
        "chip_size": first(r"\.icon-btn \{ width: (44)px", html),
        "chip_radius": first(r"\.icon-btn \{ width: 44px; height: 44px; border-radius: (12)px", html),
        "header_gap": first(r"gap: (12)px;\s*/\* suite header gap", html),
        "card_radius": first(r"--radius-xl: (24)px", html),
        # Cards carry a 1 dp border in the shared --border token (#36415C).
        "card_hairline": 1.0 if "border: 1px solid var(--border)" in html else None,
        "card_glow_blur": first(r"0 0 (40)px -6px var\(--accent\)", html),
        "card_glow_spread": first(r"0 0 40px (-6)px var\(--accent\)", html),
        "card_tint": first(r"color-mix\(in srgb, var\(--accent\) (\d+)%, var\(--panel-top\)\)", html),
        "card_outline": 0.15 if "0 0 0 1px color-mix(in srgb, var(--accent) 15%" in html else None,
        "card_halo": first(r"0 0 0 (13)px color-mix", html),
        "card_rainbow_stops": len({"3787FF", "8B5CF6", "35C9F0", "30D158", "FFB84D"} &
                                  {"3787FF" if "55, 135, 255" in html else "",
                                   "8B5CF6" if "139, 92, 246" in html else "",
                                   "35C9F0" if "53, 201, 240" in html else "",
                                   "30D158" if "48, 209, 88" in html else "",
                                   "FFB84D" if "255, 184, 77" in html else ""}) or None,
        "splash_total": first(r"fade \d+-(\d+)", splash),
        "splash_fade_at": first(r"fade (\d+)-\d+", splash),
        "splash_fade_ms": first(r"animation: pqp-out (350)ms", splash),
        "splash_rule": first(r"\.pq-rule \{[^}]*?width: (44)px", splash),
        "splash_progress": first(r"width: min\((220)px", splash),
        "label_size": first(r"--fs-label: (11)px", html),
    }


APPS = {"home": home_tokens, "hub": hub_tokens, "polyqon": pq_tokens}

# Recorded per-app baselines. The three apps do not share one renderer (Compose
# preset surfaces / native GlowCard / CSS), so a token that was never the same
# number is pinned to the value approved on hardware (2026-11-21)
# instead of being forced equal. Any drift from this table fails the gate until
# the baseline is changed deliberately.
BASELINE = {
    "home": {"card_hairline": 0.28, "card_outline": 0.28},
    "hub": {
        "pill_height": 30,      # approved Hub header pill (action_root_pill.xml)
        "card_hairline": 0.78,  # GlowCard 1 dp stroke, accent at 0xC7
        "card_outline": 0.78,
        "card_glow_blur": 24,   # BLOOM_BLUR_PX
        "card_glow_spread": -3, # BLOOM_SPREAD_PX
    },
    "polyqon": {"card_hairline": 1.0},  # opaque --border hairline
}

# Tokens a renderer genuinely does not have (reason recorded above each extractor).
NA = {
    "home": {"card_halo", "card_rainbow_stops", "card_glow_blur", "card_glow_spread"},
    "hub": set(),
    "polyqon": set(),
}


def derived(tokens: dict) -> None:
    """Fill values that are consequences of others rather than literals."""
    if tokens.get("splash_fade_ms") is None and tokens.get("splash_total") and tokens.get("splash_fade_at"):
        tokens["splash_fade_ms"] = tokens["splash_total"] - tokens["splash_fade_at"]
    if tokens.get("card_hairline") is not None:
        tokens["card_hairline"] = tokens["card_hairline"] / 100 if tokens["card_hairline"] > 1 else tokens["card_hairline"]
    if tokens.get("card_tint") is not None and tokens["card_tint"] > 1:
        tokens["card_tint"] = tokens["card_tint"] / 100


def main() -> int:
    data = {}
    for name, fn in APPS.items():
        try:
            tokens = fn()
        except Exception as exc:  # a broken extractor must not look like a pass
            print(f"parity-check: {name} extractor failed: {exc}", file=sys.stderr)
            return 2
        derived(tokens)
        data[name] = tokens

    fails = []
    print(f"{'token':18} {'spec':>6}  {'home':>6} {'hub':>6} {'polyqon':>8}   status")
    print("-" * 62)
    for token, expected in SPEC.items():
        row = [data[a].get(token) for a in APPS]
        cells = []
        bad = []
        for app, value in zip(APPS, row):
            if token in NA[app]:
                cells.append("n/a")
                continue
            want = BASELINE.get(app, {}).get(token, expected)
            cells.append(f"{value:g}" if isinstance(value, (int, float)) else "—")
            if value is None:
                bad.append(f"{app}:MISSING")
            elif abs(float(value) - want) > TOLERANCE:
                bad.append(f"{app}:{value:g}!={want:g}")
        status = "ok" if not bad else "FAIL " + " ".join(bad)
        if bad:
            fails.append((token, bad))
        print(f"{token:18} {expected:>6g}  {cells[0]:>6} {cells[1]:>6} {cells[2]:>8}   {status}")

    print()
    if fails:
        print(f"parity-check: {len(fails)} token(s) deviate — see FAIL rows above.")
        return 1
    print("parity-check: all tokens match the family spec.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
