#!/usr/bin/env bash
# Launch a disposable OpenGL client and require both mechanics and live checks to pass.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
if [[ $# -gt 0 ]]; then
    mkdir -p "$1"
    check_dir="$(cd "$1" && pwd)"
else
    check_dir="$(mktemp -d "$PWD/build/climbing-live-XXXXXX")"
fi
if [[ -e "$check_dir/saves/climbing_live_check" ]]; then
    echo "Use a fresh output directory; an existing test world is present." >&2
    exit 2
fi
printf 'Climbing test artifacts: %s\n' "$check_dir"
AGARTHA_CLIMBING_CHECK="$check_dir" ./gradlew runClient --console=plain > "$check_dir/launcher.log" 2>&1
python3 - "$check_dir" <<'PY'
import json
from pathlib import Path
import sys
out = Path(sys.argv[1])
print((out / 'results.txt').read_text())
report = json.loads((out / 'mechanics.json').read_text())
if not report.get('ok') or (out / 'status.txt').read_text().strip() != 'PASS':
    raise SystemExit('Climbing validation failed; inspect ' + str(out))
print('PASS: mechanics suite and live client')
PY
