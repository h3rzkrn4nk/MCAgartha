#!/usr/bin/env bash
set -euo pipefail

usage() {
    echo "Usage: $0 <release-folder>" >&2
    echo "Copies the public Agartha JAR, source code, tools, and release documentation (README, benchmark history," >&2
    echo "magic system guide, and this version's release notes)." >&2
}

if [[ $# -ne 1 ]]; then
    usage
    exit 2
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$1"
MINECRAFT_VERSION="$(sed -n 's/^minecraft_version=//p' "$ROOT/gradle.properties")"
MOD_VERSION="$(sed -n 's/^mod_version=//p' "$ROOT/gradle.properties")"
# The jar is named after release_version when set (alpha-0.2.2-dev), else mod_version (build.gradle).
RELEASE_VERSION="$(sed -n 's/^release_version=//p' "$ROOT/gradle.properties")"
JAR_VERSION="${RELEASE_VERSION:-$MOD_VERSION}"
# Release notes are named by the plain number: "docs/releases/Release Notes 0.2.2.md" for 0.2.2-alpha-dev.
NOTES_VERSION="$(printf '%s' "$MOD_VERSION" | grep -oE '^[0-9]+\.[0-9]+\.[0-9]+')"

mkdir -p "$DESTINATION"

mapfile -t JARS < <(find "$ROOT/build/libs" -maxdepth 1 -type f \
    -name "agartha-${MINECRAFT_VERSION}-${JAR_VERSION}.jar" -print 2>/dev/null | sort)

if [[ ${#JARS[@]} -eq 0 ]]; then
    echo "Error: No Agartha $MINECRAFT_VERSION $JAR_VERSION mod JAR found in build/libs/." >&2
    echo "Run ./gradlew clean build first." >&2
    exit 1
fi

if [[ ${#JARS[@]} -gt 1 ]]; then
    echo "Error: Multiple Agartha mod JARs found:" >&2
    printf '  %s\n' "${JARS[@]}" >&2
    echo "Clean build/libs or move older JARs before packaging." >&2
    exit 1
fi

cp "$ROOT/README.md" "$DESTINATION/"
# Documents keep their docs/ subfolders, so the README's and changelog's links still resolve.
mkdir -p "$DESTINATION/docs/testing" "$DESTINATION/docs/general" "$DESTINATION/docs/releases"
cp "$ROOT/docs/testing/Benchmark History.md" "$DESTINATION/docs/testing/"
cp "$ROOT/docs/general/Vril Magic System.md" "$DESTINATION/docs/general/"
if [[ -n "$NOTES_VERSION" && -f "$ROOT/docs/releases/Release Notes $NOTES_VERSION.md" ]]; then
    cp "$ROOT/docs/releases/Release Notes $NOTES_VERSION.md" "$DESTINATION/docs/releases/"
else
    echo "Warning: no docs/releases/Release Notes $NOTES_VERSION.md to copy." >&2
fi

mkdir -p "$DESTINATION/src"
tar -C "$ROOT" --exclude='.DS_Store' --exclude='__pycache__' --exclude='*.pyc' \
    -cf - src | tar -C "$DESTINATION" -xf -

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

JAR_NAME="$(basename "${JARS[0]}")"
cp "${JARS[0]}" "$DESTINATION/$JAR_NAME"

(cd "$DESTINATION" && sha256sum "$JAR_NAME" > "$JAR_NAME.sha256")
printf 'Packaged %s into %s\n' "$JAR_NAME" "$DESTINATION"
