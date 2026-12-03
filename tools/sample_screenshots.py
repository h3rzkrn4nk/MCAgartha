#!/usr/bin/env python3
"""Capture reproducible Agartha worldgen screenshots with three isolated clients."""

import argparse
import os
from pathlib import Path
import random
import secrets
import shutil
import struct
import subprocess
import tempfile
import zipfile
import zlib


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_INSTANCE = Path.home() / ".local/share/PrismLauncher/instances/26.1.2/minecraft"
MODES = ("vanilla", "shaders", "dh-shaders")
LOD_DISTANCE = 20
# Biome, phase, search origin X/Z, clock ticks, height above the surface, yaw, pitch.
SCENE_GROUPS = (
    (
        ("frostspire_ranges", "sunrise", -3008, -6016, 23300, 9, -35, 5),
        ("auroral_den", "sunrise", -3008, -6016, 23300, 9, 20, 7),
        ("frost_heath", "sunrise", -3008, -6016, 23300, 8, 65, 6),
    ),
    (
        ("inland_jagged_peaks", "midday", 4864, -352, 6000, 12, 100, 8),
        ("cloudbreak_highlands", "midday", 4864, -352, 6000, 12, 120, 8),
        ("alpine_meadows", "midday", 4864, -352, 6000, 9, 40, 7),
    ),
    (
        ("verdant_canopy", "morning", 928, -704, 3000, 7, 35, 9),
        ("tropics", "morning", 928, -704, 3000, 7, 70, 8),
        ("lush_forest", "morning", 928, -704, 3000, 6, 25, 8),
    ),
    (
        ("tropics_cliffs", "afternoon", -480, -9056, 9000, 12, 135, 9),
        ("sunlit_shallows", "afternoon", -480, -9056, 9000, 9, 135, 7),
        ("reefstrand", "afternoon", -480, -9056, 9000, 9, 135, 7),
        ("snowy_cliffs", "afternoon", -480, -9056, 9000, 12, 150, 8),
    ),
    (
        ("volcano", "dusk", 621, -551, 11700, 18, 40, 12),
        ("canyon", "dusk", 621, -551, 11700, 15, 40, 11),
        ("ember_basin", "dusk", 621, -551, 11700, 10, 40, 8),
    ),
    (
        ("hot_springs", "morning", -3808, 4096, 2500, 6, -85, 6),
        ("sadistic_swamp", "morning", -3808, 4096, 2500, 6, -70, 6),
        ("sadistic_swamp_hills", "morning", -3808, 4096, 2500, 7, -85, 6),
    ),
    (
        ("crystal_highlands", "twilight", 1952, 2848, 12600, 9, -120, 7),
        ("mistwood", "twilight", 1952, 2848, 12600, 6, -120, 6),
        ("mystic_grove", "twilight", 1952, 2848, 12600, 6, -100, 6),
    ),
    (
        ("dreaming_expanse", "midnight", 9888, 5664, 18000, 7, 15, 6),
        ("ominous_woods", "midnight", 9888, 5664, 18000, 6, 30, 6),
    ),
)
SCENES = {scene[0]: scene for group in SCENE_GROUPS for scene in group}


def choose_scenes(seed, only):
    if only:
        return [[SCENES[only]]]
    rng = random.Random(seed)
    return [rng.sample(group, len(group)) for group in SCENE_GROUPS]


def find_input(folder, pattern):
    candidates = sorted(folder.glob(pattern))
    if len(candidates) != 1:
        raise ValueError(f"Expected one {pattern} in {folder}, found {len(candidates)}")
    return candidates[0]


def profile_assets(instance, shaderpack, modes):
    assets = {}
    if set(modes) - {"vanilla"}:
        mods = instance / "mods"
        shaderpack = shaderpack or find_input(instance / "shaderpacks", "ComplementaryReimagined*.zip")
        if "reimagined" not in shaderpack.name.lower():
            raise ValueError("Select a Complementary Reimagined shaderpack ZIP")
        with zipfile.ZipFile(shaderpack) as archive:
            if not any(name.startswith("shaders/") for name in archive.namelist()):
                raise ValueError(f"No shaders/ directory in {shaderpack}")
        assets["pack"] = shaderpack
        assets["iris"] = find_input(mods, "iris-neoforge-*.jar")
        assets["sodium"] = find_input(mods, "sodium-neoforge-*.jar")
        if "dh-shaders" in modes:
            assets["dh"] = find_input(mods, "DistantHorizons-*.jar")
    return assets


def configure_profile(profile, mode, assets):
    (profile / "options.txt").write_text(
        "renderDistance:12\nsimulationDistance:6\npauseOnLostFocus:false\n"
        "fullscreen:false\nfov:-0.125\nonboardAccessibility:false\ntutorialStep:none\n"
        "renderClouds:false\n", encoding="utf-8"
    )
    if mode == "vanilla":
        return
    mods = profile / "mods"
    mods.mkdir()
    for key in ("iris", "sodium", "dh") if mode == "dh-shaders" else ("iris", "sodium"):
        shutil.copy2(assets[key], mods)
    pack = assets["pack"]
    (profile / "shaderpacks").mkdir()
    shutil.copy2(pack, profile / "shaderpacks")
    (profile / "shaderpacks" / f"{pack.name}.txt").write_text("CLOUD_STYLE_DEFINE=0\n", encoding="utf-8")
    (profile / "config").mkdir()
    (profile / "config/iris.properties").write_text(
        f"enableShaders=true\ndisableUpdateMessage=true\nshaderPack={pack.name}\n", encoding="utf-8"
    )
    if mode == "dh-shaders":
        (profile / "config/DistantHorizons.toml").write_text(
            '_version = 5\n'
            '[common.worldGenerator]\n'
            'generatorPlan = "CHUNKS_ONLY"\n'
            'chunkGeneratorMode = "INTERNAL_SERVER"\n'
            'showGenerationProgress = "DISABLED"\n'
            '[client.advanced.graphics.genericRendering]\n'
            'enableCloudRendering = false\n'
            '[client.advanced.graphics.quality]\n'
            f'lodChunkRenderDistanceRadius = {LOD_DISTANCE}\n',
            encoding="utf-8",
        )


def capture_profile(profile, mode, assets, jobs, timeout):
    command = [str(ROOT / "gradlew"), "--console=plain", "runClient"]
    env = {**os.environ, "AGARTHA_SCREENSHOT_JOB": str(profile)}
    log = profile / "launch.log"
    print(f"Capturing {len(jobs)} {mode} views; client log: {log}", flush=True)
    with log.open("w", encoding="utf-8") as output:
        subprocess.run(command, cwd=ROOT, env=env, stdout=output, stderr=subprocess.STDOUT,
                       timeout=timeout, check=True)
    if not (profile / "complete").is_file():
        raise ValueError(f"{mode} client exited before finishing")
    options = (profile / "options.txt").read_text(encoding="utf-8").splitlines()
    if 'renderClouds:"false"' not in options:
        raise ValueError(f"{mode} client did not keep vanilla clouds disabled")
    client_log = (profile / "logs/latest.log").read_text(encoding="utf-8", errors="replace")
    if mode != "vanilla" and f"Using shaderpack: {assets['pack'].name}" not in client_log:
        raise ValueError("Iris did not report loading Complementary Reimagined")
    if mode == "dh-shaders" and "Distant Horizons client Initialized" not in client_log:
        raise ValueError("Distant Horizons did not initialize")
    captures = []
    for alternatives in jobs:
        paths = [profile / f"{name}.png" for name in alternatives if (profile / f"{name}.png").is_file()]
        if len(paths) != 1:
            raise ValueError(f"Expected one capture from {', '.join(alternatives)}")
        path, = paths
        with path.open("rb") as image:
            header = image.read(24)
        if len(header) != 24 or header[:8] != b"\x89PNG\r\n\x1a\n" or min(struct.unpack(">II", header[16:24])) < 720:
            raise ValueError(f"Missing or undersized framebuffer capture: {path}")
        captures.append(path)
    return captures


def add_seed_metadata(path, seed):
    png = path.read_bytes()
    if png[-8:-4] != b"IEND":
        raise ValueError(f"Incomplete screenshot: {path}")
    text = b"tEXtWorld seed\0" + str(seed).encode("ascii")
    chunk = struct.pack(">I", len(text) - 4) + text + struct.pack(">I", zlib.crc32(text))
    path.write_bytes(png[:-12] + chunk + png[-12:])


def previous_captures(output, mode):
    for path in output.glob(f"*_{mode}.png"):
        with path.open("rb") as image:
            image.seek(max(0, path.stat().st_size - 96))
            if b"tEXtWorld seed\0" in image.read():
                yield path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instance", type=Path, default=DEFAULT_INSTANCE,
                        help="Minecraft game directory with NeoForge Iris, Sodium, Distant Horizons and the shaderpack")
    parser.add_argument("--shaderpack", type=Path, help="Override the Complementary Reimagined ZIP")
    parser.add_argument("--output", type=Path, default=ROOT / "SampleScreenshots")
    parser.add_argument("--mode", choices=MODES, action="append", help="Limit to specific modes")
    parser.add_argument("--seed", type=int, action="append", help="Replay one seed per selected mode, in mode order")
    parser.add_argument("--only", choices=SCENES, help="Capture one scene for testing")
    parser.add_argument("--settle", type=int, default=5, help="Stable seconds after regular terrain is ready")
    parser.add_argument("--dh-settle", type=int, default=8, help="Stable seconds after distant terrain is ready")
    parser.add_argument("--timeout", type=int, default=2400, help="Maximum seconds per client")
    parser.add_argument("--overwrite", action="store_true", help="Replace the selected generated sets")
    args = parser.parse_args()
    if min(args.settle, args.dh_settle, args.timeout) < 1:
        parser.error("Wait times and timeout must be positive")
    modes = list(dict.fromkeys(args.mode or MODES))
    if args.seed is not None and (len(args.seed) != len(modes) or any(
            not -(1 << 63) <= seed < (1 << 63) for seed in args.seed)):
        parser.error("--seed requires one signed 64-bit seed per selected mode")
    random_seeds = set()
    while len(random_seeds) < len(modes):
        random_seeds.add(secrets.randbits(64) - (1 << 63))
    seeds = dict(zip(modes, args.seed or random_seeds))
    output = args.output.resolve()
    run_dir = None
    try:
        assets = profile_assets(args.instance.expanduser(), args.shaderpack, modes)
        jobs = {
            mode: [{f"{biome.replace('_', '-')}_{phase}_{mode}": (biome, *settings)
                    for biome, phase, *settings in alternatives}
                   for alternatives in choose_scenes(seeds[mode], args.only)]
            for mode in modes
        }
        for batch in jobs.values():
            for alternatives in batch:
                for name in alternatives:
                    if (output / f"{name}.png").exists() and not args.overwrite:
                        raise ValueError(f"Screenshot already exists: {name}.png (use --overwrite)")
        old_sets = {mode: list(previous_captures(output, mode)) for mode in modes} if args.only is None else {}
        if not args.overwrite and any(old_sets.values()):
            raise ValueError("A generated set already exists for a selected mode (use --overwrite)")
        output.mkdir(parents=True, exist_ok=True)
        (ROOT / "run").mkdir(exist_ok=True)
        run_dir = Path(tempfile.mkdtemp(prefix="sample-screenshots-", dir=ROOT / "run"))
        for mode, batch in jobs.items():
            seed = seeds[mode]
            print(f"{mode} world seed: {seed}", flush=True)
            profile = run_dir / mode
            profile.mkdir()
            configure_profile(profile, mode, assets)
            wait = args.dh_settle if mode == "dh-shaders" else args.settle
            lod_distance = LOD_DISTANCE if mode == "dh-shaders" else 0
            rows = [str(seed), str(wait), str(lod_distance),
                    *("|".join("\t".join(map(str, (name, *settings))) for name, settings in alternatives.items())
                      for alternatives in batch)]
            (profile / "shots.tsv").write_text("\n".join(rows) + "\n", encoding="utf-8")
            captures = capture_profile(profile, mode, assets, batch, args.timeout)
            for source in captures:
                add_seed_metadata(source, seed)
                destination = output / source.name
                if args.overwrite:
                    shutil.copy2(source, destination)
                else:
                    with source.open("rb") as image, destination.open("xb") as target:
                        shutil.copyfileobj(image, target)
            captured_names = {path.name for path in captures}
            superseded = [path for path in old_sets.get(mode, ()) if path.name not in captured_names]
            if superseded:
                archive = Path(tempfile.mkdtemp(prefix="sample-screenshots-superseded-", dir=ROOT / "run"))
                for path in superseded:
                    shutil.move(path, archive / path.name)
        shutil.rmtree(run_dir)
        print(f"Captured {sum(map(len, jobs.values()))} screenshots in {output}")
    except (OSError, ValueError, zipfile.BadZipFile, subprocess.SubprocessError) as error:
        parser.exit(1, f"{error}\n" + (f"Client logs and work files: {run_dir}\n" if run_dir else ""))


if __name__ == "__main__":
    main()
