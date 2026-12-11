#!/usr/bin/env bash
set -euo pipefail

# Merge BASE (gauguin vendor/odm) + PORT (K70 vermeer system/system_ext/product/mi_ext),
# apply 6GB debloat, overlays, props, and export core JARs/APKs for tablet inspection.

WORK_DIR="${1:?Usage: $0 <work_dir> <repo_dir>}"
REPO_DIR="${2:?Missing repo_dir}"

source "$REPO_DIR/config/device.env"

BASE_IMG="$WORK_DIR/base/images"
PORT_IMG="$WORK_DIR/port/images"
STAGE_IMG="$WORK_DIR/stage/images"
STAGE_ROOT="$WORK_DIR/stage/rootfs"
OUT_DIR="$WORK_DIR/out"

mkdir -p "$STAGE_IMG" "$STAGE_ROOT" "$OUT_DIR"

extract_fs() {
  local img="$1"
  local dst="$2"
  local part
  part="$(basename "$img" .img)"
  mkdir -p "$dst/$part"

  if extract.erofs -i "$img" -o "$dst" -x >/dev/null 2>&1; then
    echo "Extracted EROFS: $part"
  else
    echo "Fallback mount/copy for ext4/raw: $part"
    local mnt="$WORK_DIR/mnt_$part"
    mkdir -p "$mnt"
    sudo mount -o ro,loop "$img" "$mnt"
    sudo cp -a "$mnt/." "$dst/$part/"
    sudo umount "$mnt"
    rmdir "$mnt"
  fi
}

echo "=== 1. Extract BASE partitions ($BASE_PARTITIONS) ==="
for p in $BASE_PARTITIONS; do
  for cand in "$BASE_IMG/${p}.img" "$BASE_IMG/${p}_a.img"; do
    if [ -f "$cand" ]; then
      cp -f "$cand" "$STAGE_IMG/${p}.img"
      extract_fs "$cand" "$STAGE_ROOT"
      break
    fi
  done
done

echo "=== 2. Extract PORT partitions ($PORT_PARTITIONS) ==="
for p in $PORT_PARTITIONS; do
  for cand in "$PORT_IMG/${p}.img" "$PORT_IMG/${p}_a.img"; do
    if [ -f "$cand" ]; then
      extract_fs "$cand" "$STAGE_ROOT"
      break
    fi
  done
done

echo "=== 3. Export core JARs/APKs for tablet inspection ==="
CORE_DIR="$WORK_DIR/core_jars"
mkdir -p "$CORE_DIR"
for f in   "$STAGE_ROOT/system/system/framework/framework.jar"   "$STAGE_ROOT/system/system/framework/services.jar"   "$STAGE_ROOT/system_ext/framework/miui-services.jar"   "$STAGE_ROOT/product/priv-app/MiuiSystemUI/MiuiSystemUI.apk"   "$STAGE_ROOT/product/app/MiuiSystemUI/MiuiSystemUI.apk"; do
  [ -f "$f" ] && cp -f "$f" "$CORE_DIR/"
done
if [ "$(ls -A "$CORE_DIR")" ]; then
  (cd "$CORE_DIR" && zip -r9 "$OUT_DIR/core-jars-for-tablet.zip" ./*)
fi

if [ "${EXTRACT_CORE_JARS_ONLY:-false}" = "true" ]; then
  echo "EXTRACT_CORE_JARS_ONLY=true; stopping after core jar export."
  exit 0
fi

echo "=== 4. Apply 6GB debloat list ==="
if [ "${DEBLOAT_6GB:-true}" = "true" ] && [ -f "$REPO_DIR/config/debloat.list" ]; then
  while IFS= read -r line || [ -n "$line" ]; do
    line="${line%%#*}"
    line="$(echo "$line" | xargs)"
    [ -z "$line" ] && continue
    if [ -e "$STAGE_ROOT/$line" ]; then
      echo "Removing: $line"
      sudo rm -rf "$STAGE_ROOT/$line"
    fi
  done < "$REPO_DIR/config/debloat.list"
fi

echo "=== 5. Apply gauguin device_features & custom.prop ==="
if ls "$REPO_DIR/overlays/device_features/"*.xml >/dev/null 2>&1; then
  FEAT_DIR="$STAGE_ROOT/product/etc/device_features"
  mkdir -p "$FEAT_DIR"
  rm -f "$FEAT_DIR/vermeer.xml"
  cp -f "$REPO_DIR/overlays/device_features/"*.xml "$FEAT_DIR/"
fi

if [ -f "$REPO_DIR/overlays/prop/custom.prop" ] && [ -f "$STAGE_ROOT/product/etc/build.prop" ]; then
  echo "" >> "$STAGE_ROOT/product/etc/build.prop"
  cat "$REPO_DIR/overlays/prop/custom.prop" >> "$STAGE_ROOT/product/etc/build.prop"
fi

echo "Port staging completed under $STAGE_ROOT"
