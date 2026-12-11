#!/usr/bin/env bash
set -euo pipefail

# Repack staged rootfs partitions into EROFS images, build Non-A/B super.img,
# bundle flashable zip, and split into 1900m 7z volumes (<2 GiB GitHub Release cap).

WORK_DIR="${1:?Usage: $0 <work_dir> <repo_dir>}"
REPO_DIR="${2:?Missing repo_dir}"

source "$REPO_DIR/config/device.env"

STAGE_ROOT="$WORK_DIR/stage/rootfs"
STAGE_IMG="$WORK_DIR/stage/images"
OUT_DIR="$WORK_DIR/out"
mkdir -p "$STAGE_IMG" "$OUT_DIR"

echo "=== 1. Repack PORT partitions as $FS_TYPE ==="
for p in $PORT_PARTITIONS; do
  if [ -d "$STAGE_ROOT/$p" ]; then
    echo "Packing $p.img (EROFS lz4hc)..."
    mkfs.erofs -zlz4hc,9 -T 1230768000 "$STAGE_IMG/${p}.img" "$STAGE_ROOT/$p"
  fi
done

echo "=== 2. Build super.img (placeholder sizing — verify exact gauguin super size tomorrow) ==="
# Exact partition group size and fs_config/file_contexts integration will be finalized on 2026-12-12
# once the base port ROM partition table is inspected.
ls -lh "$STAGE_IMG"

echo "=== 3. Archive & split into 1900m 7z volumes ==="
7z a -t7z -mx=1 -v1900m "$OUT_DIR/gauguin-HyperOS4-K70Port.7z" "$STAGE_IMG/"*.img
ls -lh "$OUT_DIR"
