#!/usr/bin/env bash
set -euo pipefail

# Merge BASE (gauguin vendor/odm/mi_ext) + PORT (K70 vermeer system/system_ext/product),
# copy VNDK v30 APEX (and drop unused v31-v33), ensure SELinux 30.0.cil mappings,
# apply 6GB debloat, gauguinpro device_features/displayconfig/props, and export core JARs.
# Works both on GitHub Actions (from .img files) and locally in WSL (with pre-extracted rootfs).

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

  if command -v fsck.erofs >/dev/null 2>&1 && fsck.erofs --extract="$dst/$part" --xattrs --preserve --force --overwrite "$img" >/dev/null 2>&1; then
    echo "Extracted EROFS via fsck.erofs: $part"
  elif command -v extract.erofs >/dev/null 2>&1 && extract.erofs -i "$img" -o "$dst" -x >/dev/null 2>&1; then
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

echo "=== 1. Prepare BASE rootfs ($BASE_PARTITIONS + system/system_ext/product refs) ==="
mkdir -p "$WORK_DIR/base/rootfs"
for p in $BASE_PARTITIONS system system_ext product; do
  if [ -d "$WORK_DIR/base/rootfs/$p" ] && [ "$(ls -A "$WORK_DIR/base/rootfs/$p" 2>/dev/null)" ]; then
    continue
  fi
  for cand in "$BASE_IMG/${p}.img" "$BASE_IMG/${p}_a.img"; do
    if [ -f "$cand" ]; then
      if [[ " $BASE_PARTITIONS " == *" $p "* ]]; then
        cp -f "$cand" "$STAGE_IMG/${p}.img"
      fi
      extract_fs "$cand" "$WORK_DIR/base/rootfs"
      break
    fi
  done
done

echo "=== 2. Prepare PORT rootfs ($PORT_PARTITIONS) ==="
mkdir -p "$WORK_DIR/port/rootfs"
for p in $PORT_PARTITIONS; do
  if [ -d "$WORK_DIR/port/rootfs/$p" ] && [ "$(ls -A "$WORK_DIR/port/rootfs/$p" 2>/dev/null)" ]; then
    continue
  fi
  for cand in "$PORT_IMG/${p}.img" "$PORT_IMG/${p}_a.img"; do
    if [ -f "$cand" ]; then
      extract_fs "$cand" "$WORK_DIR/port/rootfs"
      break
    fi
  done
done

if [ "${INPLACE_PORT_ROOTFS:-false}" = "true" ]; then
  echo "Using in-place WORK_DIR/port/rootfs as staging tree (disk-saving mode)."
  TARGET_ROOT="$WORK_DIR/port/rootfs"
else
  for p in $BASE_PARTITIONS; do
    if [ -d "$WORK_DIR/base/rootfs/$p" ]; then
      sudo rm -rf "$STAGE_ROOT/$p"
      sudo cp -a --preserve=all "$WORK_DIR/base/rootfs/$p" "$STAGE_ROOT/$p"
    fi
  done
  for p in $PORT_PARTITIONS; do
    if [ -d "$WORK_DIR/port/rootfs/$p" ]; then
      sudo rm -rf "$STAGE_ROOT/$p"
      sudo cp -a --preserve=all "$WORK_DIR/port/rootfs/$p" "$STAGE_ROOT/$p"
    fi
  done
  TARGET_ROOT="$STAGE_ROOT"
fi

echo "=== 3. Export core JARs/APKs for tablet inspection ==="
CORE_DIR="$WORK_DIR/core_jars"
mkdir -p "$CORE_DIR"
for f in   "$TARGET_ROOT/system/system/framework/framework.jar"   "$TARGET_ROOT/system/system/framework/services.jar"   "$TARGET_ROOT/system_ext/framework/miui-services.jar"   "$TARGET_ROOT/product/priv-app/MiuiSystemUI/MiuiSystemUI.apk"   "$TARGET_ROOT/product/app/MiuiSystemUI/MiuiSystemUI.apk"; do
  [ -f "$f" ] && cp -f "$f" "$CORE_DIR/"
done
if [ "$(ls -A "$CORE_DIR")" ]; then
  (cd "$CORE_DIR" && zip -r9 "$OUT_DIR/core-jars-for-tablet.zip" ./* >/dev/null)
fi

if [ "${EXTRACT_CORE_JARS_ONLY:-false}" = "true" ]; then
  echo "EXTRACT_CORE_JARS_ONLY=true; stopping after core jar export."
  exit 0
fi

echo "=== 4. Port VNDK v${VNDK_VERSION:-30} APEX & drop unused v31-v33 ==="
VNDK_APEX="com.android.vndk.v${VNDK_VERSION:-30}.apex"
PORT_APEX_DIR="$TARGET_ROOT/system_ext/apex"
BASE_APEX_SRC="$WORK_DIR/base/rootfs/system_ext/apex/$VNDK_APEX"
if [ ! -f "$PORT_APEX_DIR/$VNDK_APEX" ]; then
  if [ -f "$BASE_APEX_SRC" ]; then
    echo "Copying $VNDK_APEX from BASE system_ext/apex..."
    sudo mkdir -p "$PORT_APEX_DIR"
    sudo cp -a --preserve=all "$BASE_APEX_SRC" "$PORT_APEX_DIR/$VNDK_APEX"
  else
    echo "ERROR: $VNDK_APEX missing in both PORT and BASE system_ext/apex!"
    exit 1
  fi
fi
for old_v in 31 32 33; do
  if [ -f "$PORT_APEX_DIR/com.android.vndk.v${old_v}.apex" ]; then
    echo "Removing unused com.android.vndk.v${old_v}.apex..."
    sudo rm -f "$PORT_APEX_DIR/com.android.vndk.v${old_v}.apex"
  fi
done

echo "=== 5. Ensure SELinux ${VNDK_VERSION:-30}.0 CIL mappings ==="
ensure_selinux_map() {
  local part_name="$1"
  local target_dir="$2"
  local base_dir="$3"
  local overlay_dir="$REPO_DIR/overlays/selinux_mapping_30/$part_name"

  sudo mkdir -p "$target_dir"
  for fname in "${VNDK_VERSION:-30}.0.cil" "${VNDK_VERSION:-30}.0.compat.cil"; do
    if [ ! -f "$target_dir/$fname" ]; then
      if [ -f "$base_dir/$fname" ]; then
        echo "Copying $part_name SELinux mapping from BASE: $fname"
        sudo cp -a --preserve=all "$base_dir/$fname" "$target_dir/$fname"
      elif [ -f "$overlay_dir/$fname" ]; then
        echo "Copying $part_name SELinux mapping from repo overlay: $fname"
        sudo cp -f "$overlay_dir/$fname" "$target_dir/$fname"
        sudo chmod 0644 "$target_dir/$fname"
      fi
    fi
  done
}

ensure_selinux_map "system"   "$TARGET_ROOT/system/system/etc/selinux/mapping"   "$WORK_DIR/base/rootfs/system/system/etc/selinux/mapping"
ensure_selinux_map "system_ext"   "$TARGET_ROOT/system_ext/etc/selinux/mapping"   "$WORK_DIR/base/rootfs/system_ext/etc/selinux/mapping"
ensure_selinux_map "product"   "$TARGET_ROOT/product/etc/selinux/mapping"   "$WORK_DIR/base/rootfs/product/etc/selinux/mapping"

echo "=== 6. Check VINTF compatibility matrix ==="
if [ -f "$WORK_DIR/base/rootfs/system/system/etc/vintf/compatibility_matrix.device.xml" ] &&    [ ! -f "$TARGET_ROOT/system/system/etc/vintf/compatibility_matrix.device.xml" ]; then
  echo "Copying compatibility_matrix.device.xml from BASE system..."
  sudo cp -a --preserve=all     "$WORK_DIR/base/rootfs/system/system/etc/vintf/compatibility_matrix.device.xml"     "$TARGET_ROOT/system/system/etc/vintf/compatibility_matrix.device.xml"
fi

echo "=== 7. Apply 6GB debloat list ==="
if [ "${DEBLOAT_6GB:-true}" = "true" ] && [ -f "$REPO_DIR/config/debloat.list" ]; then
  while IFS= read -r line || [ -n "$line" ]; do
    line="${line%%#*}"
    line="$(echo "$line" | xargs)"
    [ -z "$line" ] && continue
    if [ -e "$TARGET_ROOT/$line" ]; then
      echo "Removing: $line"
      sudo rm -rf "$TARGET_ROOT/$line"
    fi
  done < "$REPO_DIR/config/debloat.list"
fi

echo "=== 8. Apply gauguinpro device_features, displayconfig & custom.prop ==="
if ls "$REPO_DIR/overlays/device_features/"*.xml >/dev/null 2>&1; then
  FEAT_DIR="$TARGET_ROOT/product/etc/device_features"
  sudo mkdir -p "$FEAT_DIR"
  sudo rm -f "$FEAT_DIR/vermeer.xml"
  sudo cp -f "$REPO_DIR/overlays/device_features/"*.xml "$FEAT_DIR/"
  sudo chmod 0644 "$FEAT_DIR/"*.xml
fi

if ls "$REPO_DIR/overlays/displayconfig/"*.xml >/dev/null 2>&1; then
  DC_DIR="$TARGET_ROOT/product/etc/displayconfig"
  sudo mkdir -p "$DC_DIR"
  sudo cp -f "$REPO_DIR/overlays/displayconfig/"*.xml "$DC_DIR/"
  sudo chmod 0644 "$DC_DIR/"*.xml
fi

if [ -f "$REPO_DIR/overlays/prop/custom.prop" ] && [ -f "$TARGET_ROOT/product/etc/build.prop" ]; then
  if ! grep -q "ro.product.mod_device=gauguin" "$TARGET_ROOT/product/etc/build.prop"; then
    {
      echo ""
      cat "$REPO_DIR/overlays/prop/custom.prop"
    } | sudo tee -a "$TARGET_ROOT/product/etc/build.prop" >/dev/null
  fi
fi

echo "=== 8b. Clean base mi_ext (remove old port traces & fix version props) ==="
MI_EXT_ROOT="$WORK_DIR/base/rootfs/mi_ext"
if [ -d "$MI_EXT_ROOT" ]; then
  sudo rm -rf "$MI_EXT_ROOT/product/overlay/AdvancedSettingsOverlay_hyper2_bywohu_huajigou.apk" \
              "$MI_EXT_ROOT/product/overlay/SettingsRroDeviceTypeOverlay.apk" \
              "$MI_EXT_ROOT/product/overlay/FixBug_pearl.apk" \
              "$MI_EXT_ROOT/product/app/MSA" \
              "$MI_EXT_ROOT/product/app/AnalyticsCore" \
              "$MI_EXT_ROOT/product/data-app/MIGalleryLockscreen" \
              "$MI_EXT_ROOT/product/data-app/MIUINewHome_Removable"
  if [ -f "$MI_EXT_ROOT/etc/build.prop" ]; then
    sudo python3 - "$MI_EXT_ROOT/etc/build.prop" <<'PY'
import os, sys
p = sys.argv[1]
try:
    xattr = os.getxattr(p, "security.selinux")
except OSError:
    xattr = None
with open(p, "r", encoding="utf-8") as f:
    s = f.read()
s = s.replace("OS4.0.5.0.XJSCNXM", "OS4.0.2.0.XNKCNXM")
s = s.replace("#version by huajigou", "#version by RustleMaples (K70 vermeer -> gauguinpro)")
s = s.replace("20261025_cbranch_vndk30", "20261212_k70_vndk30")
s = s.replace("#byhuajigou", "#by RustleMaples")
with open(p, "w", encoding="utf-8", newline="\n") as f:
    f.write(s)
os.setxattr(p, "security.selinux", xattr if xattr else b"u:object_r:system_file:s0\x00")
PY
  fi
fi

echo "=== 8c. Patch VINTF compatibility (sepolicy 30.0, VNDK 30, kernel 4.19) ==="
sudo python3 - "$TARGET_ROOT" "$WORK_DIR/base/rootfs" <<'PY'
import os, sys
target_root, base_root = sys.argv[1], sys.argv[2]

def patch_xml(path, marker, insertion, check_str, default_xattr):
    if not os.path.isfile(path):
        return
    try:
        xattr = os.getxattr(path, "security.selinux")
    except OSError:
        xattr = None
    with open(path, "r", encoding="utf-8") as f:
        s = f.read()
    if check_str not in s and marker in s:
        s = s.replace(marker, insertion, 1)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(s)
    os.setxattr(path, "security.selinux", xattr if xattr else default_xattr)

patch_xml(
    f"{target_root}/system/system/etc/vintf/compatibility_matrix.device.xml",
    "<sepolicy-version>31.0</sepolicy-version>",
    "<sepolicy-version>30.0</sepolicy-version>\n        <sepolicy-version>31.0</sepolicy-version>",
    "<sepolicy-version>30.0</sepolicy-version>",
    b"u:object_r:system_file:s0\x00",
)
patch_xml(
    f"{target_root}/system/system/etc/vintf/compatibility_matrix.7.xml",
    "</compatibility-matrix>",
    '    <kernel version="4.19.0" level="7"/>\n</compatibility-matrix>',
    '<kernel version="4.19.0" level="7"/>',
    b"u:object_r:system_file:s0\x00",
)
patch_xml(
    f"{target_root}/system_ext/etc/vintf/manifest.xml",
    "    <vendor-ndk>\n        <version>31</version>",
    "    <vendor-ndk>\n        <version>30</version>\n    </vendor-ndk>\n    <vendor-ndk>\n        <version>31</version>",
    "<version>30</version>",
    b"u:object_r:system_file:s0\x00",
)
patch_xml(
    f"{base_root}/vendor/etc/vintf/manifest.xml",
    "</manifest>",
    '    <kernel target-level="7"/>\n</manifest>',
    '<kernel target-level="7"/>',
    b"u:object_r:vendor_configs_file:s0\x00",
)
PY

if [[ "${GAUGUIN_BATCH4:-0}" == 1 ]]; then
    sudo python3 "$REPO_DIR/scripts/stage_atfwd.py" "$WORK_DIR/base/rootfs/vendor"
    if [[ -d "$STAGE_ROOT/vendor" ]]; then sudo python3 "$REPO_DIR/scripts/stage_atfwd.py" "$STAGE_ROOT/vendor"; fi
fi

if [[ -n "${CLOCK_GLASS_STAGE:-}" ]]; then
    bash "$REPO_DIR/scripts/stage_clock.sh" "$TARGET_ROOT" "$CLOCK_GLASS_STAGE"
fi

if [[ -n "${BATCH2_STAGE:-}" ]]; then
    (
        scripts=$(realpath "$REPO_DIR/scripts")
        root=$(realpath "$TARGET_ROOT")
        cd "$BATCH2_STAGE"
        export PYTHONDONTWRITEBYTECODE=1
        python3 "$scripts/batch2.py" "$root" miui-services miui-framework Settings framework
        python3 "$scripts/build_page.py"
        if [[ "${GAUGUIN_BATCH3:-0}" == 1 ]]; then
            python3 "$scripts/batch3.py" "$root" radio bluetooth
        fi
        python3 "$scripts/install_batch2.py" "$root"
        python3 "$scripts/stage_kprofiles.py" "$root"
        echo "Sign and integrate $PWD/Settings-unsigned.apk separately."
    )
fi

if [[ "${GAUGUIN_BT_NATIVE:-0}" == 1 ]]; then
    (
        scripts=$(realpath "$REPO_DIR/scripts")
        root=$(realpath "$TARGET_ROOT")
        cd "${BATCH2_STAGE:?Set the verified Batch 3 stage directory}"
        python3 -B "$scripts/bt_native.py" "$root"
    )
fi

echo "=== 9. Summary sizes ==="
du -sh "$WORK_DIR/base/rootfs/vendor" "$WORK_DIR/base/rootfs/odm" "$WORK_DIR/base/rootfs/mi_ext"        "$TARGET_ROOT/system" "$TARGET_ROOT/system_ext" "$TARGET_ROOT/product" 2>/dev/null || true
