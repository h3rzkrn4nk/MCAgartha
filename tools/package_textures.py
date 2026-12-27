#!/usr/bin/env python3
"""Packs every Agartha texture for editing, and puts the edited ones back.

  package_textures.py                 writes build/texture-pack/Agartha-Textures-<version>.zip (and the same unpacked)
  package_textures.py --apply FOLDER  copies the textures changed in an unpacked pack or a zip back into the mod
  package_textures.py --apply FOLDER --dry-run   only lists them

The pack is a working resource pack: put it in resourcepacks/ to see the edits in the game without a build.
"""
import argparse, io, json, shutil, sys, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT/"src/main/resources"
OUT = ROOT/"build/texture-pack"
MOD = Path("assets/agartha")
# What a model needs to find its textures; language files, shaders and particle lists stay in the mod.
FOLDERS = ["textures", "models", "blockstates", "items", "equipment"]
# Resource pack format per Minecraft version (version.json, pack_version.resource_major).
FORMATS = {"26.1.2": 84, "1.21.1": 34}


def properties():
    lines = (ROOT/"gradle.properties").read_text().splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def contents():
    """Every file of the pack: path in the pack -> bytes."""
    files = {}
    for folder in FOLDERS:
        for path in sorted((RESOURCES/MOD/folder).rglob("*")):
            if path.is_file() and path.name != ".DS_Store":
                files[path.relative_to(RESOURCES).as_posix()] = path.read_bytes()
    for path in sorted((RESOURCES/"assets/minecraft").rglob("*")):
        if path.is_file() and path.name != ".DS_Store":
            files[path.relative_to(RESOURCES).as_posix()] = path.read_bytes()
    rows = []
    textures = [Path(name) for name in files if name.startswith(f"{MOD}/textures/entity/") and name.endswith(".png")]
    base = RESOURCES/MOD/"geckolib"
    for model in sorted((base/"models").rglob("*.json")):
        inside = model.relative_to(base/"models/entity")
        # Blockbench tells the two formats apart by these endings.
        target = Path("blockbench")/inside.parent/model.stem
        files[f"{target}.geo.json"] = model.read_bytes()
        animation = base/"animations/entity"/inside
        if animation.exists():
            files[f"{target}.animation.json"] = animation.read_bytes()
        # Its own texture and any variants of it, from the folder of the same name.
        others = {m.stem for m in (base/"models").rglob("*.json")} - {model.stem}
        found = [t for t in textures if t.parent.name == inside.parent.name
                 and (t.stem == model.stem or t.stem.startswith(model.stem + "_") and not any(t.stem == o or t.stem.startswith(o + "_") for o in others if len(o) > len(model.stem)))]
        if model.stem == "humanoid":
            found = [t for t in textures if t.parent.name == "npc"]
        rows.append((f"{target}.geo.json", animation.exists(), found))
    return files, rows


def readme(version, minecraft, files, rows):
    count = {}
    for name in files:
        if name.endswith(".png") and name.startswith(f"{MOD}/textures/"):
            part = name.split("/")[3]
            count[part] = count.get(part, 0) + 1
    what = {"block": "Blocks", "item": "Items", "entity": "Creatures, people, bosses, boats, chests and worn gear", "gui": "Screens",
            "particle": "Particles", "environment": "Sky, far shore and Maw seams", "mob_effect": "Effect icons", "misc": "Overlays, glows and shadows"}
    lines = [f"Agartha textures {version}, for Minecraft {minecraft}", "",
             "EDIT", "",
             "Unpack the zip first. Every texture is a PNG under assets/agartha/textures, in the mod's own folders:", ""]
    for part in sorted(count, key=lambda p: -count[p]):
        lines.append(f"  {part + '/':<14}{count[part]:>5}  {what.get(part, 'Mod icon' if part.startswith('icon') else '')}".rstrip())
    lines += ["",
              "Keep each file's name, place and size. A .png.mcmeta beside a texture is its animation: the frames are stacked",
              "downward in the PNG.", "",
              "BLOCKBENCH", "",
              "  Blocks and items: File > Open Model, then a file under assets/agartha/models. Its textures load by themselves.",
              "  Creatures, bosses and vehicles: File > Open Model, then a .geo.json under blockbench/. Drag the texture listed",
              "  below onto the model. To see it move, import the .animation.json beside it in the Animate tab.",
              "  Save the texture (Ctrl+S on the texture itself), not the model.",
              "  What has no model here (the Hollow King, the Avatar, chests, worn gear) is shaped in the mod's code:",
              "  paint its PNG directly.", "",
              "SEE IT IN THE GAME", "",
              "This folder is also a resource pack. Put it (or a zip of what is inside it) in the game's resourcepacks folder,",
              "turn it on, and press F3+T after each change.", "",
              "PUT IT BACK IN THE MOD", "",
              "  python3 tools/package_textures.py --apply <this folder> --dry-run   lists what you changed",
              "  python3 tools/package_textures.py --apply <this folder>             copies it into the mod", "",
              "Some textures are drawn by scripts in dev/generators and dev/asset-generators; running such a script again",
              "replaces your version.", "",
              "MODELS AND THEIR TEXTURES (under assets/agartha/textures/entity)", ""]
    for model, animated, found in rows:
        names = ", ".join(t.relative_to(MOD/"textures/entity").as_posix() for t in found) or "see the mod's code"
        lines.append(f"  {model.removeprefix('blockbench/')}: {names}" + ("" if animated else " (no animations)"))
    return "\n".join(lines) + "\n"


def write():
    props = properties()
    version, minecraft = props["mod_version"], props["minecraft_version"]
    if minecraft not in FORMATS:
        sys.exit(f"Add the resource pack format of Minecraft {minecraft} to FORMATS.")
    files, rows = contents()
    pack = FORMATS[minecraft]
    files["pack.mcmeta"] = (json.dumps({"pack": {"description": f"Agartha textures {version}", "pack_format": pack, **({"min_format": pack, "max_format": pack} if pack > 64 else {})}}, indent=2) + "\n").encode()
    files["pack.png"] = (RESOURCES/MOD/"textures/icons/icon.png").read_bytes()
    files["README.txt"] = readme(version, minecraft, files, rows).encode()
    name = f"Agartha-Textures-{version}"
    folder = OUT/name
    # Never throw away edits that were not put back yet.
    if folder.exists() and changed(folder):
        sys.exit(f"{folder} holds textures that differ from the mod's. Apply them (--apply) or move the folder away first.")
    if folder.exists():
        shutil.rmtree(folder)
    for path, data in files.items():
        (folder/path).parent.mkdir(parents=True, exist_ok=True)
        (folder/path).write_bytes(data)
    with zipfile.ZipFile(OUT/f"{name}.zip", "w") as archive:
        for path in sorted(files):
            info = zipfile.ZipInfo(path, (2026, 1, 1, 0, 0, 0))
            info.external_attr = 0o644 << 16
            # PNGs are compressed already.
            info.compress_type = zipfile.ZIP_STORED if path.endswith(".png") else zipfile.ZIP_DEFLATED
            archive.writestr(info, files[path])
    pngs = sum(path.endswith(".png") for path in files)
    print(f"{pngs - 1} textures, {len(rows)} creature models, {len(files)} files")
    print(OUT/f"{name}.zip", f"({(OUT/f'{name}.zip').stat().st_size/1e6:.0f} MB)")


def edited(source):
    """The textures and animation files in a folder or zip: path in the mod -> bytes."""
    if source.is_dir():
        root = next((p.parent for p in [source/"assets", *source.glob("*/assets")] if p.is_dir()), None)
        if root is None:
            sys.exit(f"No assets folder in {source}.")
        return {p.relative_to(root).as_posix(): p.read_bytes() for p in (root/"assets").rglob("*") if p.is_file() and wanted(p.name)}
    with zipfile.ZipFile(source) as archive:
        out = {}
        for name in archive.namelist():
            at = name.find("assets/")
            if at >= 0 and ".." not in name and wanted(name):
                out[name[at:]] = archive.read(name)
        return out


def wanted(name):
    return name.endswith((".png", ".png.mcmeta")) and not Path(name).name.startswith("._")


def changed(source):
    return {name: data for name, data in edited(source).items()
            if not (RESOURCES/name).is_file() or (RESOURCES/name).read_bytes() != data}


def png_size(data):
    return (int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")) if data[:8] == b"\x89PNG\r\n\x1a\n" else None


def apply(source, dry):
    copied = 0
    for name, data in sorted(changed(source).items()):
        target = RESOURCES/name
        if not target.is_file():
            print("skipped, the mod has no such texture:", name)
            continue
        if name.endswith(".png"):
            size, before = png_size(data), png_size(target.read_bytes())
            if size is None:
                print("skipped, not a PNG:", name)
                continue
            if size != before:
                print(f"note: {name} was {before[0]}x{before[1]} and is now {size[0]}x{size[1]}")
        print("would copy:" if dry else "copied:", name)
        if not dry:
            target.write_bytes(data)
        copied += 1
    print(f"{copied} changed texture{'' if copied == 1 else 's'}{' (nothing written)' if dry else ''}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--apply", type=Path, metavar="FOLDER", help="put the edited textures of this pack back into the mod")
    parser.add_argument("--dry-run", action="store_true", help="with --apply: only list what would change")
    arguments = parser.parse_args()
    if arguments.apply:
        apply(arguments.apply, arguments.dry_run)
    else:
        write()
