#!/usr/bin/env bash
set -euo pipefail

DRAWABLE_DIR="app/src/main/res/drawable-nodpi"
if [[ ! -d "$DRAWABLE_DIR" ]]; then
  echo "Drawable resource directory not found: $DRAWABLE_DIR" >&2
  exit 1
fi

removed=0
# Older project copies may still contain JPG versions of the same status
# illustrations. Keep the transparent PNG and remove only a JPG with the
# exact same resource basename; unrelated JPG assets are left untouched.
shopt -s nullglob
for jpg in "$DRAWABLE_DIR"/*.jpg "$DRAWABLE_DIR"/*.JPG; do
  base="${jpg%.*}"
  if [[ -f "$base.png" || -f "$base.PNG" ]]; then
    rm -f -- "$jpg"
    echo "Removed stale duplicate drawable: $jpg"
    ((removed+=1))
  fi
done
shopt -u nullglob

# Fail early with a clear message if any resource basename is still repeated
# across image formats in drawable-nodpi.
python3 - "$DRAWABLE_DIR" <<'PY'
from collections import defaultdict
from pathlib import Path
import sys

root = Path(sys.argv[1])
formats = {".png", ".jpg", ".jpeg", ".webp", ".gif"}
seen = defaultdict(list)
for path in root.iterdir():
    if path.is_file() and path.suffix.lower() in formats:
        seen[path.stem.lower()].append(path.name)

duplicates = {name: files for name, files in seen.items() if len(files) > 1}
if duplicates:
    print("Duplicate Android drawable resources remain:", file=sys.stderr)
    for name, files in sorted(duplicates.items()):
        print(f"  {name}: {', '.join(sorted(files))}", file=sys.stderr)
    sys.exit(1)
print("Drawable resource check passed: no duplicate image basenames.")
PY

echo "Drawable cleanup complete; removed $removed stale JPG duplicate(s)."
