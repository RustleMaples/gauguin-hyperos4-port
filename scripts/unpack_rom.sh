#!/usr/bin/env bash
set -euo pipefail

# Unpack a HyperOS ROM zip (payload.bin, super.img.zst, super.img, or raw *.img)
ROLE="${1:?Usage: $0 <base|port> <rom.zip> <out_dir>}"
ROM_ZIP="${2:?Missing rom.zip}"
OUT_DIR="${3:?Missing out_dir}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IMG_DIR="$OUT_DIR/images"
ROOT_DIR="$OUT_DIR/rootfs"
TMP_ZIP="$OUT_DIR/zip_tmp"
mkdir -p "$IMG_DIR" "$ROOT_DIR" "$TMP_ZIP"

unpack_super_img() {
  local sup="$1"
  if command -v lpunpack >/dev/null 2>&1; then
    simg2img "$sup" "$TMP_ZIP/super.raw.img" || cp "$sup" "$TMP_ZIP/super.raw.img"
    lpunpack "$TMP_ZIP/super.raw.img" "$IMG_DIR"
  else
    python3 "$SCRIPT_DIR/unpack_super.py" "$sup" "$IMG_DIR"
  fi
}

echo "[$ROLE] Inspecting archive: $ROM_ZIP"
7z x -y "$ROM_ZIP" -o"$TMP_ZIP" >/dev/null

if [ -f "$TMP_ZIP/payload.bin" ]; then
  echo "[$ROLE] Extracting payload.bin..."
  payload-dumper-go -o "$IMG_DIR" "$TMP_ZIP/payload.bin"
elif [ -f "$TMP_ZIP/super.img.zst" ]; then
  echo "[$ROLE] Decompressing super.img.zst..."
  zstd -d -f --rm "$TMP_ZIP/super.img.zst" -o "$TMP_ZIP/super.img"
  unpack_super_img "$TMP_ZIP/super.img"
elif [ -f "$TMP_ZIP/super.img" ]; then
  echo "[$ROLE] Unpacking super.img..."
  unpack_super_img "$TMP_ZIP/super.img"
elif ls "$TMP_ZIP"/images/super.img* >/dev/null 2>&1; then
  echo "[$ROLE] Found images/super.img..."
  if [ -f "$TMP_ZIP/images/super.img.zst" ]; then
    zstd -d -f --rm "$TMP_ZIP/images/super.img.zst" -o "$TMP_ZIP/images/super.img"
  fi
  unpack_super_img "$TMP_ZIP/images/super.img"
else
  echo "[$ROLE] Checking for raw *.img..."
  find "$TMP_ZIP" -maxdepth 2 -name "*.img" -exec mv -t "$IMG_DIR" {} +
fi

rm -rf "$TMP_ZIP"

echo "[$ROLE] Extracted images:"
ls -lh "$IMG_DIR"
