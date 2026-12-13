<!-- MR title: New app: UntisPlus -->
<!-- Metadata file: metadata/com.deelabs.untisplus.yml -->

## Abstract for new app inclusion

### Summary and screenshots

UntisPlus is an Android client for the Untis timetable system. It is a hard
fork of BetterUntis with its own application ID (`com.deelabs.untisplus`), so
it installs side by side with the original app. It is aimed at students,
parents/guardians and teachers: login with a school account, view the
timetable, and use the role-specific tools the school exposes.

Features include multiple profiles, themes and dark mode, timetable
customisation, a room finder, an Info Center with events, contact hours,
messages and absences, own-absence management with reasons and excuse status,
Parents' Day appointments, teacher substitution requests, teacher class tools
(absence checking, lesson topic editing), break notifications and auto-mute,
home screen widgets, QR-code profile import with an embedded scanner, and
account settings with password change/reset.

Screenshots from the app (also shipped in the repository's Fastlane metadata):

| | |
|:---:|:---:|
| ![Timetable](https://raw.githubusercontent.com/UntisPlus/UntisPlus-Android/v1.6.0/fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Info Center](https://raw.githubusercontent.com/UntisPlus/UntisPlus-Android/v1.6.0/fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) |
| ![Absences](https://raw.githubusercontent.com/UntisPlus/UntisPlus-Android/v1.6.0/fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Settings](https://raw.githubusercontent.com/UntisPlus/UntisPlus-Android/v1.6.0/fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) |

Icon: https://raw.githubusercontent.com/UntisPlus/UntisPlus-Android/v1.6.0/fastlane/metadata/android/en-US/images/icon.png

### Why this app, and unique value

F-Droid already ships BetterUntis (`com.sapuseven.untis`) and the discontinued
OpenUntis (`de.perflyst.untis`). UntisPlus is an actively maintained hard fork
of BetterUntis that adds functions upstream does not provide:

- teacher class tools (absence checking, lesson topic editing)
- parent/guardian views
- own-absence management with reasons and excuse status
- Parents' Day appointment booking
- teacher substitution requests
- RoomFinder, Info Center and home screen widgets
- account/password flows and support contact
- a Material 3 / Jetpack Compose UI and target SDK 36

It keeps the same school/account model as BetterUntis, but users can choose
which endpoint handles their data: the developer-operated proxy (default), the
school's official WebUntis server, a self-hosted UntisPlus proxy, or any
custom endpoint. The proxy API contract is documented in the source tree.

The fork follows the F-Droid fork requirements: fresh application ID, new
name, icon and strings (including translation adjustments), and meaningful
feature differences from the app it is based on. No Untis GmbH or F-Droid
artwork is copied. "Untis" is used descriptively, as in the existing
BetterUntis and OpenUntis packages.

## Checklist

### Policy

- [x] The app complies with the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy).
      It has been developed in public since 2026-08-22, with the first release
      `v1.0.0` on 2026-08-23 and eight tagged releases through `v1.6.0` on
      2026-12-13 (about 3.7 months). The MR template still says six months,
      but the current policy requires at least three months.
- [x] I am the author and maintainer of UntisPlus and I approve its inclusion.
      UntisPlus is an independent hard fork with its own application ID, name,
      icon, strings and substantial feature additions; BetterUntis is credited
      as the fork's origin in the README. No reply link is needed because the
      submitter is the app author.
- [x] The upstream repository contains Fastlane metadata:
      `fastlane/metadata/android/en-US/` with title, short and full
      description, changelog `1060099.txt`, icon (512x512), feature graphic
      (1024x500) and four phone screenshots (1080x1920). German (`de-DE`)
      Fastlane text and changelogs are included as well.

### Docs

- [x] Read [CONTRIBUTING.md](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md).
- [x] The metadata follows the [templates](https://gitlab.com/fdroid/fdroiddata/tree/master/templates).
- [x] Read the [Build Metadata Reference](https://f-droid.org/docs/Build_Metadata_Reference/); the file is valid YAML, uses LF line endings and was validated with fdroidserver 2.4.6 (`readmeta`, `lint`, `rewritemeta`, `checkupdates`).
- [x] Read the [Quick Start Guide](https://f-droid.org/en/docs/Submitting_to-F-Droid_Quick_Start_Guide/).

### Merge Request Setup

- [x] Title follows the "New app: app name" format (`New app: UntisPlus`).
- [x] The fdroiddata fork is public and the branch is not protected.
- [x] No rebase needed; the branch is based on current `master`.
- [x] References RFP issue #4869 (`Closes rfp#4869` below).
- [x] One app only in this MR.

### Metadata

- [x] Metadata is in `metadata/com.deelabs.untisplus.yml`.
- [x] Metadata is valid YAML with LF line endings.
- [x] No summary, description, changelog or images were added to the metadata
      file; those live in the upstream Fastlane folder. The only file in this
      MR is the metadata file.
- [x] Releases are tagged (`v1.6.0`) and auto-update is enabled
      (`UpdateCheckMode: Tags`, `UpdateCheckData` reads `fdroid/version.txt`).
- [x] Issue tracker, `AuthorName` and author contact are present.
- [x] No srclibs or submodules are used.
- [ ] Reproducible builds are not enabled yet. The release is built by the
      project's GitHub Actions workflow with Temurin JDK 21 and SDK 36, but we
      have not verified a reproducible build against F-Droid's buildserver.
      We understand the APK will be signed with F-Droid's key for now and we
      would like to work on reproducible builds after inclusion.
- [x] ABI splits are not needed: the APK is about 6.9 MB and the only native
      libraries are two small AndroidX helpers.
- [x] Only the latest version (`v1.6.0`, versionCode `1060099`) is listed.
- [x] No disabled versions.
- [x] `commit` is the full 40-character hash: `7729f3ce93ea79beb31a99d48693d797b505fa60`.
- [x] Category is the specific `Calendar & Agenda` from `config/categories.yml`.

### Pipeline

- [ ] Pipelines to be checked after opening; all reports will be addressed.

## Notes on the previous issuebot report (RFP #4869)

The report was produced against `v1.4.1-1-gc5c5f0b5`. It has been addressed:

- **Gradle wrapper:** regenerated with the official Gradle 8.13 wrapper JAR
  (SHA-256 `81a82aae...`) and `distributionSha256Sum=20f1b117...` for the
  8.13 binary distribution.
- **Foojay toolchain resolver:** removed; the project builds with JDK 21 and
  the recipe uses the buildserver's default JDK 21.
- **Translation:** there is no public Crowdin project URL. `crowdin.yml` only
  defines the source and output paths. `Translation` therefore points at the
  string resources; we will change it if maintainers prefer another URL.
- **OpenCensus "trackers":** those entries come from the build-only dependency
  graph that the scanner obtains from `help`/verification metadata (Android
  Gradle Plugin, UTP and KSP). They are not on `releaseRuntimeClasspath`, and
  the release APK contains no `io/opencensus` classes. No tracking or
  crash-reporting SDK is shipped.

The metadata declares `NonFreeNet` (the Untis service itself is proprietary)
and `Tracking` (by default credentials and timetable requests are relayed
through the developer-operated proxy, and a `/me` compatibility probe is made
at login). We read the current `Tracking` definition as covering requests to a
data-collecting network service by default, so we declare it. If maintainers
interpret it differently, we are happy to follow their guidance. The privacy
policy is published at https://untisplus.github.io/UntisPlus-Android/privacy/
and linked in the app.

## Build notes

The pinned commit is the `v1.6.0` tag commit. `versionCode` is derived from
`versionName` in Gradle (stable releases add 99), so `v1.6.0` is `1060099`.
The prebuild installs SDK 36 and build-tools 36.0.0 through the buildserver's
bundled `sdkmanager`, and disables Gradle's configuration cache in the build
checkout because fdroidserver runs `clean` and `assembleRelease` as separate
Gradle invocations. The build script calls `git rev-parse`; it ignores errors
and falls back to `unknown`.

Store listing text and images are original for UntisPlus (the icon and feature
graphic were drawn locally, screenshots were captured from the app). Locale
text and historical changelogs derive from BetterUntis and were rebranded;
remaining BetterUntis mentions are attribution for the fork's origin.

Closes rfp#4869

/label ~"New App"
