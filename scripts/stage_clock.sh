#!/usr/bin/env bash
# Stage unsigned builds outside rootfs for signing. Use Apktool 2.11.1.
set -euo pipefail
root=$(realpath "$1")
out=$(realpath -m "$2")
scripts=$(dirname "$(realpath "$0")")
[[ "$out/" != "$root/"* ]] || exit 1
mkdir -p "$out"
for path in product/priv-app/MIUIAod system_ext/priv-app/MiuiSystemUI; do
    name=${path##*/}
    java -jar "${APKTOOL_JAR:?}" d -r -o "$out/$name" "$root/$path/$name.apk"
    python3 "$scripts/clock_glass.py" "$out/$name"
    if [[ "$name" == MiuiSystemUI && "${CLOCK_GLASS_REFRESH:-0}" == 1 ]]; then
        python3 "$scripts/refresh_glass.py" "$out/$name"
    fi
    java -jar "$APKTOOL_JAR" b "$out/$name" -o "$out/$name-unsigned.apk"
done
python3 - "$root/product/etc/build.prop" <<'PY'
import sys
from pathlib import Path
p = Path(sys.argv[1])
props = {
    "ro.surface_flinger.supports_background_blur": "1",
    "persist.sys.advanced_visual_release": "6",
    "persist.sys.bionic_material_supported": "true",
}
lines = [s for s in p.read_text().splitlines() if s.partition("=")[0].strip() not in props]
lines.extend(f"{k}={v}" for k, v in props.items())
p.write_text("\n".join(lines) + "\n")
PY
echo "Unsigned clock APKs staged in $out. Rootfs still contains stock APKs."
