# Outage schedule widget (DTEK KREM, group 2.1)

Android home-screen widget showing today's and tomorrow's power outage schedule for
DTEK KREM (Kyiv region), group 2.1. Works on **Android 6.0+** (minSdk 23).

- Hours without power for each day, plus a 24-hour colored timeline
  (green = power, red = off, yellow = possible outage, grey = not published) with a "now" marker.
- Refreshes in the background every ~30 min when online; tap the widget to refresh now.
- 4×2 cells, Ukrainian UI (dates like "Сьогодні · ср, 07 жовтня").
- Plain Java, no libraries; APK is tiny.

## Build

Needs JDK 17 and the Android SDK (platform 35). Either open the folder in Android Studio and
press Run, or from the command line with `JAVA_HOME` pointing at a JDK 17 and `local.properties`
(git-ignored) containing `sdk.dir=<path to your Android SDK>`:

```sh
gradlew assembleDebug      # APK: app/build/outputs/apk/debug/app-debug.apk
gradlew assembleRelease    # signed APK: app/build/outputs/apk/release/app-release.apk
gradlew test               # unit tests
```

Install the APK on the phone (allow "unknown sources"), then long-press the home screen →
Віджети → **Графік світла**.

## Release signing key

Release APKs are signed with a keystore kept outside the project. Create `keystore.properties`
(git-ignored) in the project root:

```properties
storeFile=<absolute path to the .jks file>
storePassword=...
keyAlias=...
keyPassword=...
```

Without it, `assembleRelease` produces an unsigned APK. **Back up the keystore and its passwords.**
Android only installs an update signed with the same key, so if they are lost, every phone has to uninstall
the app before it can get a newer version. Never commit or share them.

Debug builds use a different (debug) key, so a debug APK and a release APK can't update each other.

## Updates (GitHub Releases, no server)

The app checks the latest release of the public GitHub repo set in `Config.UPDATE_REPO` (`"owner/name"`;
empty turns updates off) once a day and from the button on the app screen. When there is a newer version,
the widget shows a yellow "Доступне оновлення" line, and the app screen offers to install it: it downloads
the APK, checks its size, SHA-256, package name and version, and hands it to Android's installer, which asks
the user to confirm (and the first time on Android 8+, to allow installing apps from this app).

To publish a new version:

1. In `app/build.gradle`, raise `versionCode` by 1 and set `versionName` (e.g. `'1.4'`).
2. `gradlew assembleRelease`
3. On GitHub: Releases → Draft a new release → tag `v1.4` (`v` + versionName) → attach
   `app/build/outputs/apk/release/app-release.apk` → Publish (not as a pre-release or draft: those are skipped).

The repo has to be public, but it can hold nothing except releases.

## Changing the group or region

Edit `app/src/main/java/ua/outage/widget/Config.java`: `GROUP` / `GROUP_LABEL`, and the region file
name in `SOURCE_URLS`.

## Data source and Android 6

DTEK's site blocks scripts, so the app reads the unofficial mirror
[uapowerguardkit/outage-data-ua](https://github.com/uapowerguardkit/outage-data-ua). The widget shows when DTEK
last changed the schedule; check the [official page](https://www.dtek-krem.com.ua/ua/shutdowns) before
planning around it.

`raw.githubusercontent.com` uses a Let's Encrypt certificate (ISRG Root X1), which Android 6.0–7.0 don't
trust. The app bundles the ISRG roots (`res/raw`) and trusts them in addition to the system CAs (see `Tls.java`).
If GitHub fails, it falls back to jsDelivr, which can lag behind by hours.

On Android 6+ the system may delay background refreshes while the phone is idle (Doze); some
manufacturers' battery savers delay them further. Tapping the widget refreshes as soon as the phone is online.
