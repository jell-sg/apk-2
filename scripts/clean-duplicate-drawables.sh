#!/usr/bin/env bash
set -euo pipefail

python3 - <<'PYCODE'
from collections import defaultdict
from pathlib import Path
import sys

res_root = Path("app/src/main/res")
if not res_root.is_dir():
    print(f"Android resource directory not found: {res_root}", file=sys.stderr)
    sys.exit(1)

image_extensions = {".png", ".jpg", ".jpeg", ".webp", ".gif"}
preference = {".png": 0, ".webp": 1, ".jpg": 2, ".jpeg": 3, ".gif": 4}
removed = 0

for drawable_dir in sorted(p for p in res_root.iterdir() if p.is_dir() and p.name.startswith("drawable")):
    grouped = defaultdict(list)
    for item in drawable_dir.iterdir():
        if item.is_file() and item.suffix.lower() in image_extensions:
            grouped[item.stem.lower()].append(item)

    for basename, files in grouped.items():
        if len(files) < 2:
            continue
        files.sort(key=lambda p: (preference.get(p.suffix.lower(), 99), p.name.lower()))
        keep = files[0]
        for duplicate in files[1:]:
            duplicate.unlink()
            print(f"Removed stale duplicate drawable: {duplicate} (kept {keep.name})")
            removed += 1

    # Verify each resource basename is unique within this Android qualifier folder.
    audit = defaultdict(list)
    for item in drawable_dir.iterdir():
        if item.is_file() and item.suffix.lower() in image_extensions:
            audit[item.stem.lower()].append(item.name)
    duplicates = {name: names for name, names in audit.items() if len(names) > 1}
    if duplicates:
        print(f"Duplicate drawables remain in {drawable_dir}:", file=sys.stderr)
        for name, names in sorted(duplicates.items()):
            print(f"  {name}: {', '.join(sorted(names))}", file=sys.stderr)
        sys.exit(1)

print(f"Drawable cleanup passed. Removed {removed} duplicate image file(s).")
PYCODE
