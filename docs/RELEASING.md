# Releasing UntisPlus

The GitHub release and the F-Droid recipe share one version number. Keep them in
sync in the same commit; `.github/workflows/deploy.yml` fails if they disagree.

## 1. Bump the version

1. Set `versionNameValue` in `app/build.gradle.kts` (for example `v1.6.0`).
   `deriveVersionCode()` computes the version code: stable releases use
   `major * 1_000_000 + minor * 10_000 + patch * 100 + 99`.
2. Update `fdroid/version.txt` to the same `versionName` and `versionCode`.
3. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and the
   matching `de-DE` file.
4. Update the release notes in `docs/play/` and, when the F-Droid pin changes,
   `fdroid/metadata/com.deelabs.untisplus.yml`.

## 2. Verify

```sh
./scripts/check-foss.sh
./gradlew :app:testDebugUnitTest
```

For the F-Droid metadata, from an `fdroiddata` checkout or a temporary
`metadata/` directory with the current `config/categories.yml` and
`config/antiFeatures.yml`:

```sh
fdroid readmeta
fdroid lint com.deelabs.untisplus
fdroid checkupdates com.deelabs.untisplus
```

## 3. Publish the GitHub release

Merge `dev` into `master` (fast-forward is preferred). A push to `master`
triggers `.github/workflows/deploy.yml`, which:

- checks that `fdroid/version.txt` matches the Gradle version,
- refuses to overwrite an existing release from a normal master push,
- runs unit tests, builds the signed APK/AAB and uploads `UntisPlus.apk`,
- creates the `vX.Y.Z` tag on the release commit, prepends the Fastlane
  changelog, and appends the signing certificate fingerprints to the release
  notes.

Use `workflow_dispatch` only to rebuild an existing version; it is allowed to
replace the APK asset. If the tag already exists and the version has not
changed, bump the version first.

## 4. Update the F-Droid pin

After the release commit exists, set `Builds[0].commit` to that commit (or the
release tag commit) and `CurrentVersion`/`CurrentVersionCode` in
`fdroid/metadata/com.deelabs.untisplus.yml`. Re-run the F-Droid checks above,
then update `fdroid/README.md` and `fdroid/MERGE_REQUEST.md` with the new pin and
version. Copy the metadata into the `fdroiddata` fork and open/refresh the merge
request.

## 5. Check the artifacts

- Download `UntisPlus.apk` from the GitHub release and confirm
  `versionName`/`versionCode`.
- Compare its signing certificate with the fingerprints in the release notes
  and `README.md`.
- Optionally install it with `adb install -r UntisPlus.apk`.
