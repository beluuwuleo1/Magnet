#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
command -v kotlinc >/dev/null || { echo 'Install Kotlin CLI (kotlinc) first.' >&2; exit 1; }
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
src=app/src/main/java/com/aether/app/ui/files
kotlinc "$src/EditorInput.kt" "$src/EditorFileCodec.kt" "$src/QuickOpenRanking.kt" scripts/studio-smoke/StudioSmoke.kt -include-runtime -d "$work/studio.jar"
java -jar "$work/studio.jar"
