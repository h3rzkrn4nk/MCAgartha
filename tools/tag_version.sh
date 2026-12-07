#!/usr/bin/env bash
set -euo pipefail

usage() {
    cat >&2 <<'EOF'
Usage: tools/tag_version.sh [--push] [--remote origin]

Creates one immutable exact build tag for the current gradle.properties build:
  vMAJOR.MINOR.PATCH.INDEX-STAGE-CHANNEL

Use --push to push the exact tag.
EOF
}

PUSH=false
REMOTE="origin"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --push) PUSH=true ;;
        --remote)
            [[ $# -ge 2 ]] || { usage; exit 2; }
            REMOTE="$2"
            shift
            ;;
        -h|--help) usage; exit 0 ;;
        *) usage; exit 2 ;;
    esac
    shift
done

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

RELEASE_NUMBER="$(sed -n 's/^release_number=//p' gradle.properties)"
RELEASE_STAGE="$(sed -n 's/^release_stage=//p' gradle.properties)"
RELEASE_CHANNEL="$(sed -n 's/^release_channel=//p' gradle.properties)"

if [[ ! "$RELEASE_NUMBER" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Error: invalid release_number '$RELEASE_NUMBER'" >&2
    exit 1
fi
case "$RELEASE_STAGE" in alpha|beta|full) ;; *) echo "Error: invalid release_stage '$RELEASE_STAGE'" >&2; exit 1 ;; esac
case "$RELEASE_CHANNEL" in p|d|prs|r|s) ;; *) echo "Error: invalid release_channel '$RELEASE_CHANNEL'" >&2; exit 1 ;; esac

COMMIT="$(git rev-parse HEAD)"
EXACT_TAG="v${RELEASE_NUMBER}-${RELEASE_STAGE}-${RELEASE_CHANNEL}"

if git rev-parse -q --verify "refs/tags/$EXACT_TAG" >/dev/null; then
    EXISTING="$(git rev-list -n 1 "$EXACT_TAG")"
    if [[ "$EXISTING" != "$COMMIT" ]]; then
        echo "Error: exact tag $EXACT_TAG already points to $EXISTING, not HEAD $COMMIT" >&2
        exit 1
    fi
    echo "Exact tag $EXACT_TAG already points to HEAD"
else
    git tag -a "$EXACT_TAG" -m "Agartha $RELEASE_NUMBER-$RELEASE_STAGE-$RELEASE_CHANNEL"
    echo "Created exact tag $EXACT_TAG"
fi

if [[ "$PUSH" == true ]]; then
    git push "$REMOTE" "refs/tags/$EXACT_TAG"
fi
