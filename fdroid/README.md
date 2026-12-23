# F-Droid submission

Copy `metadata/com.deelabs.untisplus.yml` to `metadata/com.deelabs.untisplus.yml` in an `fdroiddata` fork, then run the usual checks before opening the merge request:

```sh
fdroid readmeta
fdroid lint com.deelabs.untisplus
fdroid checkupdates com.deelabs.untisplus   # verifies UpdateCheckData against the git tags
fdroid build com.deelabs.untisplus:1060099  # full verification build (needs the Android SDK)
```

Install the tooling with `python3 -m pip install fdroidserver` (validated with 2.4.6). A standalone `metadata/` directory also needs `fdroiddata`'s `config/categories.yml`, `config/antiFeatures.yml` and their icon files for `fdroid lint`.

The metadata is written in canonical `fdroid rewritemeta` form and was validated with fdroidserver 2.4.6 (plus the current `fdroiddata` `config/categories.yml` and `config/antiFeatures.yml`).

The pinned build commit is `7729f3ce93ea79beb31a99d48693d797b505fa60` (tag `v1.6.0`): the parity release with own-absence editing, Parents' Day, teacher substitution requests, account/password flows and rights-driven gating. It still has the QR export, revived widgets, API 36 targeting, the public privacy policy, and the Fastlane text and changelogs in `fastlane/metadata/android/`. The icon and feature graphic were drawn locally for UntisPlus; phone screenshots were captured manually from the installed app after the account switch, then resized and given an UntisPlus header overlay. Locale text and historical changelogs derive from BetterUntis and were rebranded.

Auto-update is enabled via `UpdateCheckMode: Tags` and `UpdateCheckData` reading `fdroid/version.txt`. When cutting a release tag, update `fdroid/version.txt` in the same commit and keep it in sync with `versionNameValue` and `deriveVersionCode()` in `app/build.gradle.kts`. The GitHub release workflow now fails if those values disagree. See `docs/RELEASING.md` for the full release checklist.

The `Tracking` anti-feature was removed starting with v1.7.0 because the default login route is
now official-direct WebUntis and GitHub update checks are manual only; `NonFreeNet` remains because
the Untis service itself is not libre. The optional developer proxy is disclosed in `PRIVACY.md`.

### Reproducible builds

F-Droid recipes set `SOURCE_DATE_EPOCH` from the pinned commit's timestamp, use deterministic
archives (`isPreserveFileTimestamps = false`, `isReproducibleFileOrder = true`) and disable Gradle's
configuration cache. To verify locally with `fdroidserver` and `gradlew-fdroid` installed:

```sh
fdroid lint com.deelabs.untisplus
fdroid rewritemeta com.deelabs.untisplus   # should produce no diff
fdroid build --test --no-refresh --skip-scan com.deelabs.untisplus:<versionCode>
```

