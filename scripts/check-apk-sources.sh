#!/usr/bin/env bash
set -euo pipefail

# SC-006 Gate: Ensure no upstream link-provider name leaks into APK resources,
# assets, compiled resources.arsc, or classes*.dex bytecode strings.
APK_PATH="${1:-app/build/outputs/apk/debug/app-debug.apk}"

if [[ ! -f "$APK_PATH" ]]; then
  echo "APK not found at $APK_PATH" >&2
  exit 1
fi

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

unzip -qq -o "$APK_PATH" -d "$TMP_DIR"

python3 - "$TMP_DIR" <<'PY'
import os
import re
import sys

root = sys.argv[1]
patterns = [
    "moviejavan",
    "مووی جوان",
    "مووی‌جوان",
]
regex = re.compile("|".join(re.escape(p) for p in patterns), re.IGNORECASE)

def scan_bytes(data: bytes, path: str) -> list[str]:
    hits = []
    # Check UTF-8 text (covers XML, assets, resources.arsc strings, DEX MUTF-8)
    for encoding in ("utf-8", "utf-16le"):
        try:
            text = data.decode(encoding, errors="ignore")
        except Exception:
            continue
        for match in regex.finditer(text):
            hits.append(f"{path} ({encoding}): {match.group(0)}")
    return hits

findings = []
scan_targets = []
for subdir in ("res", "assets"):
    target = os.path.join(root, subdir)
    if os.path.isdir(target):
        for dirpath, _, filenames in os.walk(target):
            for name in filenames:
                scan_targets.append(os.path.join(dirpath, name))

for name in os.listdir(root):
    if name == "resources.arsc" or (name.startswith("classes") and name.endswith(".dex")):
        scan_targets.append(os.path.join(root, name))

for path in sorted(scan_targets):
    if not os.path.isfile(path):
        continue
    # Skip large binary images
    if path.lower().endswith((".png", ".jpg", ".jpeg", ".webp", ".ttf", ".otf")):
        continue
    with open(path, "rb") as f:
        findings.extend(scan_bytes(f.read(), os.path.relpath(path, root)))

if findings:
    print("FAIL [SC-006]: Forbidden provider name found in APK:", file=sys.stderr)
    for item in findings[:20]:
        print(f"  - {item}", file=sys.stderr)
    sys.exit(1)

print(f"PASS [SC-006]: Scanned {len(scan_targets)} APK entries (res, assets, resources.arsc, classes*.dex); no forbidden provider names found.")
PY
