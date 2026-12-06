#!/usr/bin/env bash
set -euo pipefail

usage() {
    cat >&2 <<'EOF'
Usage: tools/tag_version.sh [--force-alias] [--push] [--remote origin]

Creates tags for the current gradle.properties build:
  - vMAJOR.MINOR.PATCH.INDEX-STAGE-CHANNEL  (immutable exact build tag)
  - vMAJOR.MINOR                            (major/minor alias)

The alias is moved only with --force-alias. Use --push to push both tags.
EOF
}

FORCE_ALIAS=false
PUSH=false
REMOTE="origin"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --force-alias) FORCE_ALIAS=true ;;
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
MAJOR="$(cut -d. -f1 <<< "$RELEASE_NUMBER")"
MINOR="$(cut -d. -f2 <<< "$RELEASE_NUMBER")"
EXACT_TAG="v${RELEASE_NUMBER}-${RELEASE_STAGE}-${RELEASE_CHANNEL}"
ALIAS_TAG="v${MAJOR}.${MINOR}"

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

if git rev-parse -q --verify "refs/tags/$ALIAS_TAG" >/dev/null; then
    EXISTING="$(git rev-list -n 1 "$ALIAS_TAG")"
    if [[ "$EXISTING" == "$COMMIT" ]]; then
        echo "Alias tag $ALIAS_TAG already points to HEAD"
    elif [[ "$FORCE_ALIAS" == true ]]; then
        git tag -f "$ALIAS_TAG" HEAD
        echo "Moved alias tag $ALIAS_TAG to HEAD"
    else
        echo "Error: alias tag $ALIAS_TAG already exists at $EXISTING; use --force-alias to move it" >&2
        exit 1
    fi
else
    git tag "$ALIAS_TAG" HEAD
    echo "Created alias tag $ALIAS_TAG"
fi

if [[ "$PUSH" == true ]]; then
    git push "$REMOTE" "refs/tags/$EXACT_TAG"
    if [[ "$FORCE_ALIAS" == true ]]; then
        git push --force-with-lease "$REMOTE" "refs/tags/$ALIAS_TAG"
    else
        git push "$REMOTE" "refs/tags/$ALIAS_TAG"
    fi
fi
