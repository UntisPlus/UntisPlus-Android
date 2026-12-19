# UntisPlus

An Android client for the Untis timetable system — a hard fork of [BetterUntis](https://github.com/SapuSeven/BetterUntis) with its own identity (`com.deelabs.untisplus`), so it can be installed and used **side-by-side** with the original BetterUntis app.

## Features

- Modern, Material 3 interface built with Jetpack Compose
- Fast timetable loading with smart caching
- Multiple separate accounts/profiles
- RoomFinder to quickly find free rooms
- Info Center for events, contact hours, messages and own absences
- Own-absence management with reasons and excuse status
- Parents' Day appointments and teacher substitution requests
- Class management features for teachers (absence checking, lesson topic editing, ...)
- Account settings with change password, password reset and in-app support contact
- Break notifications and auto-mute during lessons
- Home screen widgets

## Installation

<p align="left">
  <a href="https://github.com/UntisPlus/UntisPlus-Android/releases/latest/download/UntisPlus.apk">
    <img alt="Download on GitHub" src="https://img.shields.io/badge/Download-GitHub-181717?style=for-the-badge&logo=github&logoColor=white" height="50">
  </a>
  <a href="https://f-droid.org/en/packages/com.deelabs.untisplus/">
    <img alt="Get it on F-Droid" src="https://img.shields.io/badge/Get%20it%20on-F--Droid-1976D2?style=for-the-badge&logo=f-droid&logoColor=white" height="50">
  </a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/UntisPlus/UntisPlus-Android">
    <img alt="Get it on Obtainium" src="https://img.shields.io/badge/Get%20it%20on-Obtainium-3558A8?style=for-the-badge&logo=android&logoColor=white" height="50">
  </a>
</p>

**Direct download (always the latest release):**

```text
https://github.com/UntisPlus/UntisPlus-Android/releases/latest/download/UntisPlus.apk
```

The GitHub release installs the signed release APK. For automatic updates, add the repo to [Obtainium](https://obtainium.imranr.dev/) (`UntisPlus/UntisPlus-Android`) or install via F-Droid once the listing is live.

## Building

Requirements: Android Studio or the command line with Java 21; the Gradle build pins both the daemon JVM and the project toolchain to Java 21, and the F-Droid recipe installs JDK 21 explicitly.

```sh
./gradlew assembleDebug           # fully FOSS build (no proprietary dependencies)
```

Debug builds use the application id suffix `.debug`, so debug and release builds install alongside each other too.

Run unit tests:

```sh
./gradlew :app:testDebugUnitTest
```

## Verify downloads

Release APKs are signed with the following keys. Obtainium and other stores show the signing certificate of installed apps — it should match one of these SHA-256 fingerprints:

| Channel | Certificate | SHA-256 |
|---|---|---|
| Release (`com.deelabs.untisplus`) | `CN=UntisPlus, O=deelabs, C=DE` | `1fb668f186c26fbb48675e24ecbad508ff450d28158dc80066f48617316727bb` |
| Debug (`.debug` app id) | `CN=UntisPlus Debug, O=deelabs, C=DE` | `90356be8bb6c85cb8650edc701dbe7979094bbfd27e74c0d4d487cd486aa2ff5` |

The fingerprints are also stamped into every GitHub release's notes automatically.

## Contact

- Email: [info@deelabs.tech](mailto:info@deelabs.tech)
- Issue tracker: this repository's issues page

## Credits & License

UntisPlus is based on the excellent work of the BetterUntis project by SapuSeven and its contributors. All credit for the original design and implementation goes there.

Licensed under the [GNU General Public License v3.0](LICENSE).
