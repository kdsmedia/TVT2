#!/usr/bin/env bash
# Build signed (or unsigned) release artifacts for TVT.
set -u

ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT" || exit 1

LOG="${LOG:-/tmp/build_release.log}"
: > "$LOG"

say() { echo "$*" | tee -a "$LOG"; }

VERSION_NAME=$(sed -n 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"\(.*\)".*/\1/p' app/build.gradle.kts | head -1)
VERSION_NAME=${VERSION_NAME:-1.0.0}

say "[1/5] Memeriksa JDK..."
if ! command -v java >/dev/null 2>&1; then
    if command -v apt-get >/dev/null 2>&1; then
        SUDO=""
        if [ "$(id -u)" -ne 0 ] && command -v sudo >/dev/null 2>&1; then
            SUDO="sudo"
        fi
        $SUDO apt-get update -qq >> "$LOG" 2>&1
        $SUDO apt-get install -y -qq openjdk-21-jdk-headless unzip zip >> "$LOG" 2>&1
    else
        say "JDK tidak ditemukan dan apt-get tidak tersedia. Pasang JDK 17+ secara manual."
        exit 1
    fi
fi
if [ -z "${JAVA_HOME:-}" ] && [ -d /usr/lib/jvm/java-21-openjdk-amd64 ]; then
    export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
fi

say "[2/5] Memeriksa Android SDK..."
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin"

if [ ! -d "$ANDROID_HOME/cmdline-tools/latest" ]; then
    SUDO=""
    if [ "$(id -u)" -ne 0 ] && command -v sudo >/dev/null 2>&1; then
        SUDO="sudo"
    fi
    $SUDO mkdir -p "$ANDROID_HOME/cmdline-tools"
    $SUDO chown -R "$(id -u):$(id -g)" "$ANDROID_HOME"
    if [ ! -f /tmp/cmdtools.zip ]; then
        curl -sL --max-time 300 -o /tmp/cmdtools.zip \
            "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    fi
    (cd "$ANDROID_HOME/cmdline-tools" && unzip -q -o /tmp/cmdtools.zip && rm -rf latest && mv cmdline-tools latest)
fi

if [ ! -d "$ANDROID_HOME/platforms/android-37.0" ]; then
    SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
    yes | "$SDKMANAGER" --licenses >> "$LOG" 2>&1 || true
    yes | "$SDKMANAGER" --install "platform-tools" "platforms;android-37.0" "build-tools;37.0.0" >> "$LOG" 2>&1 || true
fi

printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties

if [ -f keystore.properties ]; then
    say "      Keystore: keystore.properties ditemukan, build akan ditandatangani."
else
    say "      PERINGATAN: keystore.properties tidak ada -> APK/AAB tidak ditandatangani."
fi

say "[3/5] Building APK + AAB (unduhan dependensi bisa lama)..."
./gradlew --no-daemon assembleRelease bundleRelease >> "$LOG" 2>&1
RC=$?
if [ "$RC" -ne 0 ]; then
    say "BUILD FAILED rc=$RC"
    tail -80 "$LOG"
    exit "$RC"
fi

say "[4/5] Menyalin artifact..."
mkdir -p ALTOMEDIA/release
APK=$(ls app/build/outputs/apk/release/app-release.apk 2>/dev/null | head -1)
if [ -z "$APK" ]; then
    APK=$(ls app/build/outputs/apk/release/*.apk 2>/dev/null | head -1)
fi
AAB=$(ls app/build/outputs/bundle/release/*.aab 2>/dev/null | head -1)
if [ -n "$APK" ]; then
    cp -v "$APK" "ALTOMEDIA/release/TVT-v${VERSION_NAME}.apk" | tee -a "$LOG"
else
    say "      APK tidak ditemukan di app/build/outputs/apk/release/"
fi
if [ -n "$AAB" ]; then
    cp -v "$AAB" "ALTOMEDIA/release/TVT-v${VERSION_NAME}-playstore.aab" | tee -a "$LOG"
else
    say "      AAB tidak ditemukan di app/build/outputs/bundle/release/"
fi

say "[5/5] Selesai."
ls -la ALTOMEDIA/release/ | tee -a "$LOG"
say "RELEASE BUILD OK"
say "Artifact build tidak di-commit otomatis; unggah manual ke GitHub Releases."
