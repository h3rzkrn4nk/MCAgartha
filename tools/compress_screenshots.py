#!/usr/bin/env python3
"""Shrink PNG screenshots to just under a size limit, keeping them as PNGs.

Each file is first saved without an unused alpha channel (lossless). If it is
still over the limit, it is scaled down with Lanczos resampling to the largest
size that fits, found by binary search. Colours are never reduced, so shader
sky gradients do not band. Files keep their names; originals are copied to a
backup folder before anything is overwritten.

    tools/compress_screenshots.py SampleScreenshots/
    tools/compress_screenshots.py shot1.png shot2.png --max-mb 1.5 --dry-run

Requires Pillow (pip install Pillow).
"""

import argparse
import io
import shutil
import sys
import time
from pathlib import Path

try:
    from PIL import Image
except ImportError:
    sys.exit("Pillow is required: pip install Pillow")


def encode(image):
    buffer = io.BytesIO()
    image.save(buffer, "PNG", optimize=True)
    return buffer.getvalue()


def drop_unused_alpha(image):
    if image.mode == "RGBA" and image.getchannel("A").getextrema() == (255, 255):
        return image.convert("RGB")
    if image.mode not in ("RGB", "RGBA", "L", "LA"):
        return image.convert("RGBA" if "A" in image.getbands() else "RGB")
    return image


def compress(image, max_bytes, min_bytes, min_scale, steps):
    """Return (bytes, size) of the largest version that fits under max_bytes."""
    data = encode(image)
    if len(data) <= max_bytes:
        return data, image.size
    width, height = image.size
    low, high, best = min_scale, 1.0, None
    for _ in range(steps):
        scale = (low + high) / 2
        size = (max(1, round(width * scale)), max(1, round(height * scale)))
        candidate = encode(image.resize(size, Image.LANCZOS))
        if len(candidate) <= max_bytes:
            best, low = (candidate, size), scale
            if len(candidate) >= min_bytes:
                break
        else:
            high = scale
    if best is None:
        size = (max(1, round(width * min_scale)), max(1, round(height * min_scale)))
        candidate = encode(image.resize(size, Image.LANCZOS))
        if len(candidate) > max_bytes:
            return None, size
        best = (candidate, size)
    return best


def collect(paths):
    files = []
    for path in paths:
        path = Path(path)
        if path.is_dir():
            files += sorted(p for p in path.iterdir() if p.suffix.lower() == ".png")
        elif path.suffix.lower() == ".png":
            files.append(path)
        else:
            print(f"skipping {path}: not a PNG or folder", file=sys.stderr)
    return files


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("paths", nargs="+", help="PNG files or folders of PNGs")
    parser.add_argument("--max-mb", type=float, default=1.95,
                        help="largest allowed file size in MB (10^6 bytes); default 1.95")
    parser.add_argument("--slack-mb", type=float, default=0.10,
                        help="stop searching once within this much under the limit; default 0.10")
    parser.add_argument("--min-scale", type=float, default=0.3,
                        help="never scale below this fraction of the original size; default 0.3")
    parser.add_argument("--backup-dir", type=Path,
                        help="where originals are copied (default: <folder>-originals-<timestamp> next to the folder)")
    parser.add_argument("--no-backup", action="store_true", help="overwrite without keeping originals")
    parser.add_argument("--dry-run", action="store_true", help="report results without writing anything")
    args = parser.parse_args()

    max_bytes = int(args.max_mb * 1_000_000)
    min_bytes = max_bytes - int(args.slack_mb * 1_000_000)
    files = collect(args.paths)
    if not files:
        sys.exit("no PNG files found")

    backup = None
    if not args.dry_run and not args.no_backup:
        folder = files[0].parent.resolve()
        backup = args.backup_dir or folder.with_name(f"{folder.name}-originals-{time.strftime('%Y%m%d-%H%M%S')}")

    total_before = total_after = 0
    failed = written = 0
    for path in files:
        before = path.stat().st_size
        with Image.open(path) as source:
            source.load()
            original_size = source.size
            image = drop_unused_alpha(source)
        data, size = compress(image, max_bytes, min_bytes, args.min_scale, steps=12)
        if data is None:
            failed += 1
            print(f"{path.name:45s} {before / 1e6:5.2f} MB  cannot fit under {args.max_mb} MB "
                  f"at {args.min_scale:.0%} scale; left unchanged")
            total_before += before
            total_after += before
            continue
        if len(data) >= before and size == original_size:
            data = None  # already as small as it gets; keep the original bytes
        after = before if data is None else len(data)
        total_before += before
        total_after += after
        note = "unchanged" if data is None else ("full size" if size == original_size else "scaled")
        print(f"{path.name:45s} {before / 1e6:5.2f} -> {after / 1e6:5.2f} MB  "
              f"{size[0]}x{size[1]}  {note}")
        if data is None or args.dry_run:
            continue
        if backup:
            backup.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, backup / path.name)
        written += 1
        temporary = path.with_suffix(".png.tmp")
        temporary.write_bytes(data)
        temporary.replace(path)

    print(f"\n{len(files)} files: {total_before / 1e6:.1f} MB -> {total_after / 1e6:.1f} MB"
          + (" (dry run, nothing written)" if args.dry_run else "")
          + (f"; originals in {backup}" if backup and written else ""))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
