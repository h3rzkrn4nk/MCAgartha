#!/usr/bin/env bash
# A fresh isolated world, report, and full server log under run/validation/ per invocation.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
exec python3 "$ROOT/tools/validate_seed.py" "$@"
