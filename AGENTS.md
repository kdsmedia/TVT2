# AGENTS.md

Repository notes for automated agents working on TVT (Android TV launcher).

## Project shape

- Single Gradle module `:app`, Kotlin only, package `com.altomedia.tvtindo`.
- AGP 9.x with **built-in Kotlin support**: do not add `org.jetbrains.kotlin.android`.
  The Kotlin toolchain comes from AGP itself.
- Versions are centralised in `gradle/libs.versions.toml`; reference them through
  `libs.*` accessors instead of hardcoding versions in build scripts.
- `MainActivity` is the whole UI: D-pad focus handling, app grid, shortcuts,
  banner picker. Preferences live in `data/datastore/SettingsPreferences.kt`.
- Portuguese/Brazilian identifiers (`carregarGradeDeApps`, `abrirApp`, ...) are
  intentional; keep naming consistent with the surrounding code.

## Build and verify

The Android SDK is not installed by default. `scripts/build_release.sh`
bootstraps JDK 21 + SDK (`/opt/android-sdk`, platform 37.0, build-tools 37.0.0)
and builds release artifacts into `ALTOMEDIA/release/` (tracked in git on purpose).

```bash
# One-time local setup
printf 'sdk.dir=/opt/android-sdk\n' > local.properties
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64

./gradlew --no-daemon assembleDebug      # fastest compile check
./gradlew --no-daemon assembleRelease    # R8 + resource shrinking + lintVital
./gradlew --no-daemon testDebugUnitTest  # JVM unit tests
./gradlew --no-daemon lintDebug          # full lint, SARIF in app/build/reports
```

Release signing is optional. `keystore.properties` (gitignored) supplies
`storeFile`/`storePassword`/`keyAlias`/`keyPassword`; without it the build emits
`app-release-unsigned.apk` instead of failing.

## OTA updates

`data/ota/` implements the in-app updater:

- `OtaUpdateManager` reads `https://api.github.com/repos/<OTA_REPOSITORY>/releases/latest`
  with `HttpURLConnection` + `org.json` (no OkHttp/Gson dependency). It picks the first
  asset ending in `.apk`.
- `isNewerVersion(remote, local)` compares semver against `BuildConfig.VERSION_NAME`;
  it is covered by `OtaVersionTest`.
- `MainActivity.iniciarOta()` polls on every `STARTED` (throttled to one call per hour)
  and every 6 hours while running, then shows the update dialog.
- `OtaInstaller` downloads through `DownloadManager` into
  `getExternalFilesDir(DIRECTORY_DOWNLOADS)` and hands the APK to the system installer via
  `FileProvider` (`${applicationId}.fileprovider`, paths in `res/xml/file_paths.xml`).
- Requires `REQUEST_INSTALL_PACKAGES`; silent install is impossible unless the app is
  device owner, so the system confirmation dialog always appears.
- `OTA_REPOSITORY` is a `buildConfigField` in `app/build.gradle.kts`; `buildConfig` must
  stay enabled because the updater reads `VERSION_NAME` from it.
- Releasing: bump `versionCode`/`versionName`, run `./scripts/build_release.sh`, push, then
  create a GitHub Release tagged `vX.Y.Z` with the APK attached as an asset. No tag bump or
  no `.apk` asset means no popup ever appears.
- The release AAB is named `TVT-vX.Y.Z-playstore.aab` on purpose: an `.aab` cannot be
  installed on a device and Android reports it as "invalid package" when opened.
- `uses-feature android.software.leanback` must stay `required="false"`, otherwise the APK
  is rejected on generic TV boxes that do not report the leanback feature.
- `GITHUB_TOKEN` in this environment only has read access to `kdsmedia/TVT2`; the token in
  the git credential store (`~/.git-credentials`) has admin and is the one to use for
  release API calls.

## Things to watch out for

- Layout uses two fixed `1080dp` screens inside a `ScrollView`. Scroll offsets
  must be derived from view positions (`appsScreen.top`), never hardcoded pixels.
- Every `startActivity`/`launch` call must tolerate `ActivityNotFoundException`:
  TV boxes frequently lack Settings sub-screens, DocumentsUI and installers.
- Use `androidx.appcompat.app.AlertDialog`, not the framework one, so the
  Material3 theme resolves correctly.
- `ALTOMEDIA/ALTOMEDIA.jks` is a committed release keystore. Treat it as
  compromised; rotate before publishing under a new identity.
- No emulator is available in CI containers (no `/dev/kvm`), so verification is
  limited to build, lint and unit tests.
