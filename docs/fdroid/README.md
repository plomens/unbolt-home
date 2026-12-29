# Unbolt Home — F-Droid submission pack

Package `com.unbolt.home` · version 0.21.69 (versionCode 1600216900) · updated 2026-12-29.
This is the submission pack for F-Droid; it is not a claim that the app has been accepted.

## Decision: keep the developer signature

Website users install the release APK signed with the Unbolt family certificate
(`CN=PolyQon`, SHA-256 `a8b70790893db34e0088d623d533ee97cda141733c5323d22bb5f2908359ce88`).
F-Droid should verify our build and serve that same signed APK so existing users update in place.

## Source and licence

- Source: <https://codeberg.org/getbacktoyahroots/unbolt-home>
- Tag: `v0.21.69`
- Licence: GPL-3.0-or-later (`COPYING`, `LICENSE`); upstream Apache-2.0 notices stay in
  `LICENSE.txt` and `NOTICE`.
- Fork of Lawnchair 16 / AOSP Launcher3; package renamed to `com.unbolt.home`, distinct
  name and icon, fork explained in the fastlane description.

## Build recipe (unsigned)

```sh
./gradlew :assembleHomeWithQuickstepUnboltRelease -Punsigned --no-build-cache --no-daemon
```

- Flavours: `home`, `withQuickstep`, `unbolt` (fdroiddata `gradle:` list);
  task `assembleHomeWithQuickstepUnboltRelease`; output at
  `build/outputs/apk/homeWithQuickstepUnbolt/release/UnboltHome-0.21.69-release.apk`
  (metadata also matches the default `app/build/outputs/apk/...` auto-detection).
- `-Punsigned` makes the release signing config null even when a keystore is present.
- Without `-Punsigned` and without `keystore.properties`, a release build throws a
  GradleException on purpose (never signs with the debug key).

## Prebuilt libraries

`prebuilts/libs/*.jar` are unmodified AOSP build outputs (framework, SystemUI-statsd,
SystemUI-core, WindowManager-Shell, QuickstepResLib) built from the tagged AOSP releases
listed in `prebuilts/libs/README.md`; they are compile-time dependencies of the Launcher3
fork. They are Apache-2.0 AOSP code, not third-party proprietary binaries. The metadata
carries `scanignore: prebuilts/libs` with this note as justification. The tree is large
(~290 MB); the jars are ~263 MB of it.

## Fastlane metadata

`fastlane/metadata/android/en-US/` holds title, short/full description, 512 px icon,
the changelog for versionCode 1600216900 and 6 real phone screenshots (1080x2400:
workspace, app drawer, long-press menu, settings, tutorial overview, tutorial customize).
The app ships only en / en-GB / en-AU resources, so inherited non-English fastlane
strings were removed.

## Reproducible build — VERIFIED 2026-12-29 (0.21.69, tag `v0.21.69`)

- Two clean `./gradlew :assembleHomeWithQuickstepUnboltRelease -Punsigned --no-daemon
  --no-build-cache` builds from separate clones of tag `v0.21.69` are byte-identical:
  unsigned sha256 `ad298ae29608c4d2ee181d6ebb3edebb225a745025c2835a936b73f6ec7dc860`,
  15,718,049 bytes.
- The website 0.21.69 release APK was rebuilt from this tag (sanitised contact email in
  `AdvancedPreferences.kt`) and signed with the family key (v2+v3):
  sha256 `d92c0b11e049534cbbf1af52e486263b47499e385e4684b2d0592f5522069d6e`,
  15,723,701 bytes, `CN=PolyQon` `a8b70790…ce88`.
- `apksigcopier compare --unsigned` PASS against the clean unsigned build.
- Website APK + `versions.json` / `SHA256SUMS.txt` updated to this hash; `Binaries:`
  enabled in metadata. `fdroid lint` passes. MR not filed yet.

## Local fdroidserver build — PASS 2026-12-29

- `fdroid build --test --skip-scan -v com.unbolt.home:1600216900` PASS (fdroidserver 2.4.6,
  `fdroid-home3.log`): built from tag `v0.21.69` with `gradle -Punsigned
  assembleHomeWithQuickstepUnboltRelease`; output matched the explicit `output:` path.
- `compared built binary to supplied reference binary successfully`; supplied reference
  has allowed signer `a8b70790893db34e0088d623d533ee97cda141733c5323d22bb5f2908359ce88`.
- Full buildserver VM run happens only after an fdroiddata MR is filed.
