#!/usr/bin/env bash
set -euo pipefail

usage() {
    echo "Usage: $0 <release-folder>" >&2
    echo "Copies source code, build files, tools and release documentation into the release folder." >&2
    echo "The current Minecraft/version JAR and SHA-256 checksum go in its releases/ subfolder." >&2
}

if [[ $# -ne 1 ]]; then
    usage
    exit 2
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$1"
MINECRAFT_VERSION="$(sed -n 's/^minecraft_version=//p' "$ROOT/gradle.properties" | tr -d '\r')"
MOD_VERSION="$(sed -n 's/^mod_version=//p' "$ROOT/gradle.properties" | tr -d '\r')"
# build.gradle names the JAR after release_version when set, otherwise mod_version.
RELEASE_VERSION="$(sed -n 's/^release_version=//p' "$ROOT/gradle.properties" | tr -d '\r')"
JAR_VERSION="${RELEASE_VERSION:-$MOD_VERSION}"
NOTES_VERSION="$(printf '%s' "$MOD_VERSION" | sed -nE 's/^([0-9]+\.[0-9]+\.[0-9]+).*/\1/p')"

if [[ -z "$DESTINATION" || -z "$MINECRAFT_VERSION" || -z "$JAR_VERSION" || -z "$NOTES_VERSION" ]]; then
    echo "Error: A destination, Minecraft version and mod release version are required." >&2
    exit 1
fi

# Prefer Minecraft-specific backport notes; keep generic notes working for the main target.
RELEASE_NOTES="$ROOT/docs/releases/Release Notes $NOTES_VERSION - $MINECRAFT_VERSION.md"
if [[ ! -f "$RELEASE_NOTES" ]]; then
    RELEASE_NOTES="$ROOT/docs/releases/Release Notes $NOTES_VERSION.md"
fi
if [[ ! -f "$RELEASE_NOTES" ]]; then
    echo "Error: No release notes found for $MINECRAFT_VERSION $JAR_VERSION." >&2
    exit 1
fi

# An exact filename excludes sources JARs and builds for other Minecraft versions.
JAR_NAME="agartha-${MINECRAFT_VERSION}-${JAR_VERSION}.jar"
JAR="$ROOT/build/libs/$JAR_NAME"
if [[ ! -f "$JAR" ]]; then
    echo "Error: No $JAR_NAME found in build/libs/." >&2
    echo "Run ./gradlew build first." >&2
    exit 1
fi

if command -v sha256sum >/dev/null 2>&1; then
    CHECKSUM_COMMAND=(sha256sum)
elif command -v shasum >/dev/null 2>&1; then
    CHECKSUM_COMMAND=(shasum -a 256)
else
    echo "Error: sha256sum or shasum is required." >&2
    exit 1
fi
if ! command -v rsync >/dev/null 2>&1; then
    echo "Error: rsync is required to synchronize exported source files." >&2
    exit 1
fi

# Resolve existing symlink components before checking whether the destination overlaps the source.
# --delete below applies only to the exported src/ tree; unrelated release files are preserved.
DESTINATION="$(python3 -c 'import os, sys; print(os.path.realpath(os.path.expanduser(sys.argv[1])))' "$DESTINATION")"
case "$DESTINATION/" in
    "$ROOT/"*) echo "Error: The release folder must be outside the source workspace." >&2; exit 1 ;;
esac
case "$ROOT/" in
    "$DESTINATION/"*) echo "Error: The release folder must not contain the source workspace." >&2; exit 1 ;;
esac

mkdir -p "$DESTINATION"
cp "$ROOT/README.md" "$DESTINATION/"
# Keep documentation paths intact for the README, changelog and release-note links.
mkdir -p "$DESTINATION/docs/testing" "$DESTINATION/docs/general" "$DESTINATION/docs/releases"
cp "$ROOT/docs/testing/Benchmark History.md" "$DESTINATION/docs/testing/"
cp "$ROOT/docs/general/Vril Magic System.md" "$DESTINATION/docs/general/"
cp "$ROOT/docs/releases/"*.md "$DESTINATION/docs/releases/"
if [[ -f "$ROOT/docs/planning/port-$MINECRAFT_VERSION-handoff.md" ]]; then
    mkdir -p "$DESTINATION/docs/planning"
    cp "$ROOT/docs/planning/port-$MINECRAFT_VERSION-handoff.md" "$DESTINATION/docs/planning/"
fi

mkdir -p "$DESTINATION/src"
rsync -a --delete --exclude='.DS_Store' --exclude='__pycache__' --exclude='*.pyc' \
    "$ROOT/src/" "$DESTINATION/src/"

mkdir -p "$DESTINATION/tools"
cp -a \
    "$ROOT/tools/validate_seed.py" \
    "$ROOT/tools/validate_seed.sh" \
    "$ROOT/tools/benchmark_worldgen.py" \
    "$ROOT/tools/benchmark_worldgen.sh" \
    "$ROOT/tools/test_benchmark_worldgen.py" \
    "$ROOT/tools/package_release.sh" \
    "$ROOT/tools/feature_order.py" \
    "$ROOT/tools/sample_screenshots.py" \
    "$ROOT/tools/compress_screenshots.py" \
    "$DESTINATION/tools/"
if [[ -f "$ROOT/tools/port_to_1_21_1.py" ]]; then
    cp -a "$ROOT/tools/port_to_1_21_1.py" "$DESTINATION/tools/"
fi
mkdir -p "$DESTINATION/dev/generators"
cp -a \
    "$ROOT/dev/generators/generate_recipe_advancements.py" \
    "$ROOT/dev/generators/generate_polar_compass.py" \
    "$DESTINATION/dev/generators/"
mkdir -p "$DESTINATION/tools/lod-instance"
cp -a \
    "$ROOT/tools/lod-instance/sync" \
    "$ROOT/tools/lod-instance/lod-instance.lock" \
    "$DESTINATION/tools/lod-instance/"

mkdir -p "$DESTINATION/gradle/wrapper"
cp "$ROOT/build.gradle" "$ROOT/settings.gradle" "$ROOT/gradle.properties" \
    "$ROOT/gradlew" "$ROOT/gradlew.bat" "$DESTINATION/"
cp -a "$ROOT/gradle/wrapper/." "$DESTINATION/gradle/wrapper/"

for document in LICENSE LICENSE.txt COPYING NOTICE CHANGELOG.md CONTRIBUTING.md; do
    if [[ -f "$ROOT/$document" ]]; then
        cp "$ROOT/$document" "$DESTINATION/"
    fi
done

mkdir -p "$DESTINATION/releases"
cp "$JAR" "$DESTINATION/releases/$JAR_NAME"
(cd "$DESTINATION/releases" && "${CHECKSUM_COMMAND[@]}" "$JAR_NAME" > "$JAR_NAME.sha256")
printf 'Packaged %s into %s\nRelease notes: %s\n' \
    "$JAR_NAME" "$DESTINATION/releases" "$(basename "$RELEASE_NOTES")"
