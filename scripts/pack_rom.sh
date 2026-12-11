#!/usr/bin/env bash
set -euo pipefail

# Repack staged rootfs partitions into EROFS images, validate Non-A/B super.img sizing,
# build sparse super.img via lpmake when available, and split into 1900m 7z volumes.

WORK_DIR="${1:?Usage: $0 <work_dir> <repo_dir>}"
REPO_DIR="${2:?Missing repo_dir}"

source "$REPO_DIR/config/device.env"

STAGE_ROOT="$WORK_DIR/stage/rootfs"
STAGE_IMG="$WORK_DIR/stage/images"
OUT_DIR="$WORK_DIR/out"
mkdir -p "$STAGE_IMG" "$OUT_DIR"

echo "=== 1. Repack PORT partitions ($PORT_PARTITIONS) as $FS_TYPE ==="
for p in $PORT_PARTITIONS; do
  if [ -d "$STAGE_ROOT/$p" ]; then
    echo "Packing ${p}.img (EROFS lz4hc,9)..."
    sudo mkfs.erofs -zlz4hc,9 -T 1230768000 "$STAGE_IMG/${p}.img" "$STAGE_ROOT/$p"
    sudo chown "$(id -u):$(id -g)" "$STAGE_IMG/${p}.img"
  fi
done

echo "=== 2. Validate Non-A/B super partition budget ($SUPER_SIZE bytes) ==="
ALL_PARTS="$BASE_PARTITIONS $PORT_PARTITIONS"
TOTAL_BYTES=0
LPMAKE_ARGS=(
  --metadata-size "$SUPER_META_SIZE"
  --super-name super
  --metadata-slots "$SUPER_META_SLOTS"
  --device "super:$SUPER_SIZE"
  --group "${SUPER_GROUP}:${SUPER_SIZE}"
  --sparse
)

for p in $ALL_PARTS; do
  img="$STAGE_IMG/${p}.img"
  if [ -f "$img" ]; then
    sz=$(stat -c %s "$img")
    TOTAL_BYTES=$((TOTAL_BYTES + sz))
    echo "  $p: $sz bytes ($((sz / 1048576)) MiB)"
    LPMAKE_ARGS+=(--partition "${p}:readonly:${sz}:${SUPER_GROUP}" --image "${p}=${img}")
  else
    echo "  WARNING: missing $img"
  fi
done

MAX_PAYLOAD=$((SUPER_SIZE - 4194304))
echo "Total dynamic partitions: $TOTAL_BYTES bytes (limit: $MAX_PAYLOAD bytes)"
if [ "$TOTAL_BYTES" -gt "$MAX_PAYLOAD" ]; then
  echo "ERROR: Total partition size exceeds super capacity! Expand debloat.list."
  exit 1
fi

if command -v lpmake >/dev/null 2>&1; then
  echo "=== 3. Building Non-A/B sparse super.img via lpmake ==="
  lpmake "${LPMAKE_ARGS[@]}" --output "$STAGE_IMG/super.img"
  ls -lh "$STAGE_IMG/super.img"
  echo "=== 4. Archive & split super.img into 1900m 7z volumes ==="
  7z a -t7z -mx=1 -v1900m "$OUT_DIR/gauguin-HyperOS4-K70Port-super.7z" "$STAGE_IMG/super.img"
else
  echo "=== 3. lpmake not found in PATH; archiving individual partition images ==="
  7z a -t7z -mx=1 -v1900m "$OUT_DIR/gauguin-HyperOS4-K70Port-parts.7z" "$STAGE_IMG/"*.img
fi

ls -lh "$OUT_DIR"
