#!/usr/bin/env bash
# Build locally in Termux or on a Linux machine with an Android SDK.
set -euo pipefail
cd "$(dirname "$0")"
umask 077
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
# Some SDK archives extract into an extra android-sdk directory.
if [ ! -f "$ANDROID_HOME/platforms/android-37.0/android.jar" ] && [ ! -f "$ANDROID_HOME/platforms/android-37/android.jar" ]; then
  if [ -f "$ANDROID_HOME/android-sdk/platforms/android-37.0/android.jar" ] || [ -f "$ANDROID_HOME/android-sdk/platforms/android-37/android.jar" ]; then
    export ANDROID_HOME="$ANDROID_HOME/android-sdk"
  fi
fi
export ANDROID_SDK_ROOT="$ANDROID_HOME"
for tool in java keytool; do
  command -v "$tool" >/dev/null || { echo "Missing $tool (install JDK 21)" >&2; exit 1; }
done
if [ ! -f "$ANDROID_HOME/platforms/android-37.0/android.jar" ] && [ ! -f "$ANDROID_HOME/platforms/android-37/android.jar" ]; then
  echo "Android SDK platform 37 not found at $ANDROID_HOME. Install the full platform first." >&2
  exit 1
fi
if [ ! -f gradle/wrapper/gradle-wrapper.jar ]; then
  echo "Gradle wrapper jar missing; extract the complete source archive." >&2
  exit 1
fi
# Retain a single local signing key across builds. Never publish this file.
mkdir -p signing-keys
if [ ! -f signing-keys/debug.keystore ]; then
  keytool -genkeypair -keystore signing-keys/debug.keystore -storetype JKS -storepass android \
    -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi
chmod 600 signing-keys/debug.keystore
# Default: quick, non-debuggable release. Opt into R8 shrinking when APK size
# matters more than build latency. Never run clean or debug/test tasks here.
args=(:app:assembleRelease -Pandroid.injected.testOnly=false --build-cache --daemon --stacktrace)
if [ "${AETHER_COMPACT:-0}" != 1 ]; then args+=(-PfastApk); fi
# GPU cannot compile JVM bytecode / Android resources. Keep the CPU pipeline
# incremental, and use the phone's available memory to cap parallel work.
if [ "${AETHER_CONFIG_CACHE:-0}" = 1 ]; then
  args+=(--configuration-cache)
else
  args+=(--no-configuration-cache)
fi
if [ -n "${TERMUX_VERSION:-}" ] || [[ "${PREFIX:-}" == */com.termux/* ]]; then
  aapt=$(command -v aapt2) || { echo "Install the Termux-native aapt2 package first." >&2; exit 1; }
  "$aapt" version
  command -v aidl >/dev/null || { echo "Install the Termux-native aidl package first." >&2; exit 1; }
  # AGP selects SDK build-tools aidl by absolute path, not PATH.
  # Preserve original host binaries so they can be restored.
  shopt -s nullglob
  build_tools=("$ANDROID_HOME"/build-tools/*)
  if [ "${#build_tools[@]}" -eq 0 ]; then
    echo "Install Android SDK build-tools first (36.0.0 was used for the working phone build)." >&2
    exit 1
  fi
  for bt in "${build_tools[@]}"; do
    [ -d "$bt" ] || continue
    for tool in aidl aapt aapt2 zipalign apksigner dexdump; do
      native=$(command -v "$tool" || true)
      [ -n "$native" ] && [ -x "$native" ] || continue
      dest="$bt/$tool"
      if [ -L "$dest" ] && [ "$(readlink "$dest")" = "$native" ]; then continue; fi
      if [ -e "$dest" ] || [ -L "$dest" ]; then
        if [ -e "$dest.orig" ] || [ -L "$dest.orig" ]; then
          echo "Refusing to overwrite an existing backup: $dest.orig" >&2
          exit 1
        fi
        mv "$dest" "$dest.orig"
      fi
      ln -s "$native" "$dest"
    done
  done
  shopt -u nullglob
  # Google's Linux NDK binaries are not Android/Termux executables.
  # Native local inference is omitted for this phone-only build.
  available_kb=$(awk '/^MemAvailable:/ {print $2; exit}' /proc/meminfo 2>/dev/null || true)
  available_kb=${available_kb:-0}
  workers=1
  if [ "$available_kb" -ge 5242880 ]; then workers=2; fi
  workers=${AETHER_WORKERS:-$workers}
  heap=${AETHER_HEAP:-3g}
  case "$workers" in ''|*[!0-9]*) echo "AETHER_WORKERS must be a positive integer" >&2; exit 2;; esac
  if [ "$workers" -lt 1 ]; then echo "AETHER_WORKERS must be positive" >&2; exit 2; fi
  echo "Release: CPU workers=$workers, JVM heap=$heap, compact=${AETHER_COMPACT:-0}"
  args+=("-Pandroid.aapt2FromMavenOverride=$aapt" -PphoneNoNative
    "--max-workers=$workers" -Dorg.gradle.native=false -Dorg.gradle.vfs.watch=false
    "-Dorg.gradle.jvmargs=-Xmx$heap -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8"
    -Pkotlin.compiler.execution.strategy=in-process)
else
  args+=(--parallel)
fi
# Keep OAuth/local settings AND the file timestamp on unchanged builds.
# Gradle's configuration cache treats this file as an input.
if [ ! -f local.properties ] || ! grep -Fxq "sdk.dir=$ANDROID_HOME" local.properties; then
  if [ -f local.properties ]; then
    sed -i '/^[[:space:]]*sdk\.dir[[:space:]]*=/d' local.properties
  fi
  printf '\nsdk.dir=%s\n' "$ANDROID_HOME" >> local.properties
fi
bash gradlew "${args[@]}" 2>&1 | tee build-phone.log
apk=app/build/outputs/apk/release/app-release.apk
test -s "$apk"
mkdir -p dist
cp "$apk" dist/Aether-v3.2.apk
# Termux-native apksigner can be used, or a runnable SDK build-tools version.
signer=$(command -v apksigner || true)
if [ -z "$signer" ]; then
  signer=$(find "$ANDROID_HOME/build-tools" -type f -name apksigner 2>/dev/null | sort -V | tail -1 || true)
fi
if [ -n "$signer" ]; then
  if ! "$signer" verify --min-sdk-version 23 --verbose --print-certs dist/Aether-v3.2.apk > dist/signature-verification.log 2>&1; then
    cat dist/signature-verification.log >&2
    exit 1
  fi
  grep -E '^(Verifies|Verified using v[123] scheme|Number of signers:)' dist/signature-verification.log || true
  echo "Full signature report: dist/signature-verification.log"
else
  echo "WARNING: apksigner unavailable; signature has not been independently checked." >&2
fi
if command -v sha256sum >/dev/null; then
  (cd dist && sha256sum Aether-v3.2.apk > SHA256SUMS.txt)
fi
echo "APK: $PWD/dist/Aether-v3.2.apk"
