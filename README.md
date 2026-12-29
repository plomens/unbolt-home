# Unbolt Home

An unofficial, GPL-3.0-or-later fork of **Lawnchair 16** (which is based on AOSP
Launcher3), rebranded and extended for the Unbolt ecosystem. It is not affiliated
with Lawnchair, Google, or Samsung.

- **Source:** <https://codeberg.org/getbacktoyahroots/unbolt-home>
- **Licence:** GPL-3.0-or-later (`LICENSE` and `COPYING`); upstream Apache-2.0 notices are kept in `LICENSE.txt` and `NOTICE`.
- **Package:** `com.unbolt.home` (rebranded from the upstream package; user-facing name is Unbolt Home).
- **Min SDK:** 26 · **target SDK:** 35 (36 for Play) · **compile SDK:** 37 (minor API 2)
- **Current build:** 0.21.69 (versionCode `1600216900`).

## What the fork adds

- One UI-style home screen preset, dock and page-indicator controls.
- PolyQon bridge: reads the active PolyQon palette and tints launcher accents.
- Unbolt branding, About links, and a source/licence link in About.
- Replaced GPL-2.0-only `fuzzywuzzy` with an in-tree Apache-2.0 matcher.

## Build

```sh
./gradlew :assembleHomeWithQuickstepUnboltRelease
```

Signing is configured with the release keystore via `keystore.properties` (never
committed). See `docs/fdroid/README.md` for the F-Droid build recipe.

## Licence

GPL-3.0-or-later — full text in `LICENSE`, with an identical `COPYING` for
tools that look for that name. `NOTICE` lists every third-party component with
its licence and copyright holder, plus the trademark terms.

The fork is mixed-licence by design: Unbolt Home's own code is
GPL-3.0-or-later, while the derived launcher core keeps its upstream
Apache-2.0 terms in `LICENSE.txt`. The app states the same under
More → About.

## Upstream attribution

Lawnchair 16-dev — <https://github.com/LawnchairLauncher/lawnchair>
Copyright 2024, Lawnchair and contributors, Apache-2.0.

AOSP Launcher3 — Copyright 2005-2024, The Android Open Source Project, Apache-2.0.


## Brand and trademark

"Unbolt", "Unbolt Home", "Unbolt Hub", "PolyQon", "RootForge", "Orbit", the
bolt mark and the UNBOLT INC. wordmark are trademarks of Unbolt Inc. The
open-source licence above covers the **code only** — it grants no rights to
these names or logos. Forks and derivatives must use their own name, logo and
branding, and must not present themselves as official Unbolt builds.

See `BRAND-POLICY.md` for the full policy.
