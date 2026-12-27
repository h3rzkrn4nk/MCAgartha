#!/usr/bin/env bash
set -euo pipefail

usage() {
    echo "Usage: $0 <release-folder>" >&2
    echo "Packages the version from gradle.properties: major.minor.patch.index-stage-channel." >&2
    echo "Channels: p=private, d=public GitHub development, prs=public pre-release test build, r=official stable, s=general snapshot." >&2
    echo "Copies the public Agartha JAR, source code, tools, and release documentation (README, player wiki," >&2
    echo "magic system guide, and this version's release notes)." >&2
}

if [[ $# -ne 1 ]]; then
    usage
    exit 2
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DESTINATION="$1"
MINECRAFT_VERSION="$(sed -n 's/^minecraft_version=//p' "$ROOT/gradle.properties" | tr -d '\r')"
MOD_VERSION="$(sed -n 's/^mod_version=//p' "$ROOT/gradle.properties" | tr -d '\r')"
RELEASE_NUMBER="$(sed -n 's/^release_number=//p' "$ROOT/gradle.properties" | tr -d '\r')"
RELEASE_STAGE="$(sed -n 's/^release_stage=//p' "$ROOT/gradle.properties" | tr -d '\r')"
RELEASE_CHANNEL="$(sed -n 's/^release_channel=//p' "$ROOT/gradle.properties" | tr -d '\r')"

if [[ -z "$MINECRAFT_VERSION" || -z "$MOD_VERSION" ]]; then
    echo "Error: gradle.properties must define minecraft_version and mod_version." >&2
    exit 1
fi
if [[ -z "$RELEASE_NUMBER" || -z "$RELEASE_STAGE" || -z "$RELEASE_CHANNEL" ]]; then
    echo "Error: gradle.properties must define release_number, release_stage, and release_channel." >&2
    exit 1
fi
if [[ ! "$RELEASE_NUMBER" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    echo "Error: Invalid release_number '$RELEASE_NUMBER'; expected major.minor.patch.index." >&2
    exit 1
fi
case "$RELEASE_STAGE" in
    alpha|beta|full) ;;
    *)
        echo "Error: Invalid release_stage '$RELEASE_STAGE'; expected alpha, beta, or full." >&2
        exit 1
        ;;
esac
case "$RELEASE_CHANNEL" in
    p|d|prs|r|s) ;;
    *)
        echo "Error: Invalid release_channel '$RELEASE_CHANNEL'; expected p, d, prs, r, or s." >&2
        exit 1
        ;;
esac

JAR_VERSION="${RELEASE_NUMBER}-${RELEASE_STAGE}-${RELEASE_CHANNEL}"
NOTES_VERSION="$RELEASE_NUMBER"
NOTES_STAGE_VERSION="$JAR_VERSION"
NOTES_PLAIN_VERSION="$(printf '%s' "$RELEASE_NUMBER" | sed -E 's/^([0-9]+\.[0-9]+\.[0-9]+)\.[0-9]+$/\1/')"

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
mkdir -p "$DESTINATION/docs/magic" "$DESTINATION/docs/releases"
# The player wiki, with its pictures. Its pages link only to each other and to documents packaged here.
tar -C "$ROOT/docs" --exclude='.DS_Store' -cf - wiki | tar -C "$DESTINATION/docs" -xf -
# The same wiki for https://moddedmc.wiki, which reads it from the public repository, and the workflow that publishes it.
tar -C "$ROOT" --exclude='.DS_Store' -cf - docs/moddedmc-wiki .github/workflows/deploy-wiki.yml | tar -C "$DESTINATION" -xf -
# The workflow that publishes docs/wiki as the public repository's GitHub wiki, with tools/github_wiki.py.
tar -C "$ROOT" -cf - .github/workflows/publish-github-wiki.yml | tar -C "$DESTINATION" -xf -
cp "$ROOT/docs/magic/Vril Magic System.md" "$DESTINATION/docs/magic/"
NOTES_FILE=""
# Minecraft-specific backport notes ("Release Notes 1.1.0.0 - 1.21.1.md") win over the main target's.
for candidate in \
    "$ROOT/docs/releases/Release Notes $NOTES_STAGE_VERSION - $MINECRAFT_VERSION.md" \
    "$ROOT/docs/releases/Release Notes $NOTES_VERSION - $MINECRAFT_VERSION.md" \
    "$ROOT/docs/releases/Release Notes $NOTES_PLAIN_VERSION - $MINECRAFT_VERSION.md" \
    "$ROOT/docs/releases/Release Notes $NOTES_STAGE_VERSION.md" \
    "$ROOT/docs/releases/Release Notes $NOTES_VERSION.md" \
    "$ROOT/docs/releases/Release Notes $NOTES_PLAIN_VERSION.md"; do
    if [[ -f "$candidate" ]]; then
        NOTES_FILE="$candidate"
        break
    fi
done
if [[ -n "$NOTES_FILE" ]]; then
    cp "$NOTES_FILE" "$DESTINATION/docs/releases/"
else
    echo "Warning: no release notes found for $NOTES_STAGE_VERSION, $NOTES_VERSION, or $NOTES_PLAIN_VERSION." >&2
fi

if [[ -f "$ROOT/docs/planning/port-$MINECRAFT_VERSION-handoff.md" ]]; then
    mkdir -p "$DESTINATION/docs/planning"
    cp "$ROOT/docs/planning/port-$MINECRAFT_VERSION-handoff.md" "$DESTINATION/docs/planning/"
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
    "$ROOT/tools/package_textures.py" \
    "$ROOT/tools/github_wiki.py" \
    "$ROOT/tools/feature_order.py" \
    "$ROOT/tools/sample_screenshots.py" \
    "$ROOT/tools/compress_screenshots.py" \
    "$ROOT/tools/tag_version.sh" \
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

for document in LICENSE LICENSE.txt COPYING NOTICE CONTRIBUTING.md; do
    if [[ -f "$ROOT/$document" ]]; then
        cp "$ROOT/$document" "$DESTINATION/"
    fi
done

case "$RELEASE_CHANNEL" in
    p)
        for CHANGELOG_FILE in CHANGELOG_p.md CHANGELOG_d.md CHANGELOG_r.md; do
            if [[ -f "$ROOT/$CHANGELOG_FILE" ]]; then cp "$ROOT/$CHANGELOG_FILE" "$DESTINATION/$CHANGELOG_FILE"; fi
        done
        ;;
    d|s)
        for CHANGELOG_FILE in CHANGELOG_d.md CHANGELOG_r.md; do
            if [[ -f "$ROOT/$CHANGELOG_FILE" ]]; then cp "$ROOT/$CHANGELOG_FILE" "$DESTINATION/$CHANGELOG_FILE"; fi
        done
        ;;
    prs|r)
        for CHANGELOG_FILE in CHANGELOG_r.md CHANGELOG_d.md; do
            if [[ -f "$ROOT/$CHANGELOG_FILE" ]]; then cp "$ROOT/$CHANGELOG_FILE" "$DESTINATION/$CHANGELOG_FILE"; fi
        done
        ;;
esac

# Include current climbing validation and the build scripts needed by source consumers.
for document in climbing-live-validation.md worn-climbing-tools.md; do
    if [[ -f "$ROOT/docs/testing/$document" ]]; then
        mkdir -p "$DESTINATION/docs/testing"
        cp "$ROOT/docs/testing/$document" "$DESTINATION/docs/testing/"
    fi
done
for script in validate_climbing_live.sh compare_climbing_live.py validate_climbing_axes.sh; do
    if [[ -f "$ROOT/tools/$script" ]]; then cp "$ROOT/tools/$script" "$DESTINATION/tools/"; fi
done
if [[ -f "$ROOT/gradle/tuning.gradle" ]]; then cp "$ROOT/gradle/tuning.gradle" "$DESTINATION/gradle/"; fi
cp "$ROOT/CHANGELOG.md" "$DESTINATION/"
cp "$ROOT/docs/releases/Release Notes 2.2.1.0-beta-s.md" "$ROOT/docs/releases/Release Notes 3.0.0.0-full-prs.md" "$DESTINATION/docs/releases/"
# The mod icon in the sizes the download sites ask for.
tar -C "$ROOT/docs" --exclude='.DS_Store' -cf - icon | tar -C "$DESTINATION/docs" -xf -

JAR_NAME="$(basename "${JARS[0]}")"
cp "${JARS[0]}" "$DESTINATION/$JAR_NAME"

(cd "$DESTINATION" && sha256sum "$JAR_NAME" > "$JAR_NAME.sha256")
JAR_SHA256="$(sha256sum "$DESTINATION/$JAR_NAME" | awk '{print $1}')"
PRIVATE_COMMIT="$(git -C "$ROOT" rev-parse HEAD 2>/dev/null || printf 'unknown')"
PRIVATE_BRANCH="$(git -C "$ROOT" branch --show-current 2>/dev/null || printf 'unknown')"
{
    printf 'version=%s\n' "$JAR_VERSION"
    printf 'minecraft=%s\n' "$MINECRAFT_VERSION"
    printf 'stage=%s\n' "$RELEASE_STAGE"
    printf 'channel=%s\n' "$RELEASE_CHANNEL"
    printf 'jar=%s\n' "$JAR_NAME"
    printf 'jar_sha256=%s\n' "$JAR_SHA256"
    printf 'private_commit=%s\n' "$PRIVATE_COMMIT"
    printf 'private_branch=%s\n' "$PRIVATE_BRANCH"
    if [[ -n "$(git -C "$ROOT" status --porcelain)" ]]; then
        printf 'working_tree_dirty=true\n'
    else
        printf 'working_tree_dirty=false\n'
    fi
} > "$DESTINATION/release-manifest.txt"
printf 'Packaged %s into %s\n' "$JAR_NAME" "$DESTINATION"
