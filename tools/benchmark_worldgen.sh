#!/usr/bin/env bash
# Clientless benchmark; see --help. All worlds and raw evidence stay under run/validation.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
exec python3 "$ROOT/tools/benchmark_worldgen.py" "$@"
