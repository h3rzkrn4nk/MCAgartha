#!/usr/bin/env bash
set -euo pipefail

usage() {
    echo "Usage: $0 <release-folder>" >&2
    echo "Copies the public Agartha JAR, source code, tools, and release documentation (README, benchmark history)." >&2
}

if [[ $# -ne 1 ]]; then
    usage
    exit 2
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$1"
MINECRAFT_VERSION="$(sed -n 's/^minecraft_version=//p' "$ROOT/gradle.properties")"
MOD_VERSION="$(sed -n 's/^mod_version=//p' "$ROOT/gradle.properties")"

mkdir -p "$DESTINATION"

mapfile -t JARS < <(find "$ROOT/build/libs" -maxdepth 1 -type f \
    -name "agartha-${MINECRAFT_VERSION}-${MOD_VERSION}.jar" -print 2>/dev/null | sort)

if [[ ${#JARS[@]} -eq 0 ]]; then
    echo "Error: No Agartha $MINECRAFT_VERSION $MOD_VERSION mod JAR found in build/libs/." >&2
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
mkdir -p "$DESTINATION/docs"
cp "$ROOT/docs/Benchmark History.md" "$DESTINATION/docs/"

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
    "$ROOT/tools/tag_version.sh" \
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
