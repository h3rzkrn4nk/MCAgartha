#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
if [[ $# -gt 0 ]]; then mkdir -p "$1"; check_dir="$(cd "$1" && pwd)";
else check_dir="$(mktemp -d "$PWD/build/climbing-axes-XXXXXX")"; fi
if [[ -e "$check_dir/saves/worn_climbing_tools_check" ]]; then echo 'Use a fresh output directory.' >&2; exit 2; fi
printf 'Isolated climbing axes artifacts: %s\n' "$check_dir"
AGARTHA_AXES_FEATURE_CHECK="$check_dir" ./gradlew runClient -PwithCurios=true --console=plain > "$check_dir/launcher.log" 2>&1
cat "$check_dir/results.txt"
[[ "$(cat "$check_dir/status.txt")" == PASS ]]
