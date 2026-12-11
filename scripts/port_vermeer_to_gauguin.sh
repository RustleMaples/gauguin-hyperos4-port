#!/usr/bin/env bash
set -euo pipefail

# Merge BASE (gauguin vendor/odm/mi_ext) + PORT (K70 vermeer system/system_ext/product),
# preserve SELinux xattrs/contexts, apply 6GB debloat, overlays, props,
# and export core JARs/APKs for tablet inspection.

WORK_DIR="${1:?Usage: $0 <work_dir> <repo_dir>}"
REPO_DIR="${2:?Missing repo_dir}"

source "$REPO_DIR/config/device.env"

BASE_IMG="$WORK_DIR/base/images"
PORT_IMG="$WORK_DIR/port/images"
STAGE_IMG="$WORK_DIR/stage/images"
STAGE_ROOT="$WORK_DIR/stage/rootfs"
STAGE_CFG="$WORK_DIR/stage/config"
OUT_DIR="$WORK_DIR/out"

mkdir -p "$STAGE_IMG" "$STAGE_ROOT" "$STAGE_CFG" "$OUT_DIR"

extract_fs() {
  local img="$1"
  local dst="$2"
  local part
  part="$(basename "$img" .img)"
  mkdir -p "$dst/$part"

  if command -v extract.erofs >/dev/null 2>&1 && extract.erofs -i "$img" -o "$dst" -x >/dev/null 2>&1; then
    echo "Extracted EROFS via extract.erofs: $part"
  else
    echo "Mounting and preserving xattrs/SELinux contexts for: $part"
    local mnt="$WORK_DIR/mnt_$part"
    mkdir -p "$mnt"
    sudo mount -o ro,loop "$img" "$mnt"
    sudo cp -a --preserve=all "$mnt/." "$dst/$part/"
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

echo "=== 5. Apply gauguinpro device_features & custom.prop ==="
if ls "$REPO_DIR/overlays/device_features/"*.xml >/dev/null 2>&1; then
  for feat_root in "$STAGE_ROOT/product/etc/device_features" "$STAGE_ROOT/mi_ext/product/etc/device_features"; do
    if [ -d "$(dirname "$feat_root")" ]; then
      sudo mkdir -p "$feat_root"
      sudo rm -f "$feat_root/vermeer.xml"
      sudo cp -f "$REPO_DIR/overlays/device_features/"*.xml "$feat_root/"
    fi
  done
fi

if [ -f "$REPO_DIR/overlays/prop/custom.prop" ] && [ -f "$STAGE_ROOT/product/etc/build.prop" ]; then
  {
    echo ""
    cat "$REPO_DIR/overlays/prop/custom.prop"
  } | sudo tee -a "$STAGE_ROOT/product/etc/build.prop" >/dev/null
fi

echo "Port staging completed under $STAGE_ROOT"
