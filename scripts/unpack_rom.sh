#!/usr/bin/env bash
set -euo pipefail

# Unpack a HyperOS ROM zip (payload.bin or super.img / *.new.dat.br) into $OUT_DIR/images and $OUT_DIR/rootfs
ROLE="${1:?Usage: $0 <base|port> <rom.zip> <out_dir>}"
ROM_ZIP="${2:?Missing rom.zip}"
OUT_DIR="${3:?Missing out_dir}"

IMG_DIR="$OUT_DIR/images"
ROOT_DIR="$OUT_DIR/rootfs"
TMP_ZIP="$OUT_DIR/zip_tmp"
mkdir -p "$IMG_DIR" "$ROOT_DIR" "$TMP_ZIP"

echo "[$ROLE] Inspecting archive: $ROM_ZIP"
7z x -y "$ROM_ZIP" -o"$TMP_ZIP" >/dev/null

if [ -f "$TMP_ZIP/payload.bin" ]; then
  echo "[$ROLE] Extracting payload.bin..."
  payload-dumper-go -o "$IMG_DIR" "$TMP_ZIP/payload.bin"
elif [ -f "$TMP_ZIP/super.img" ]; then
  echo "[$ROLE] Unpacking super.img..."
  simg2img "$TMP_ZIP/super.img" "$TMP_ZIP/super.raw.img" || cp "$TMP_ZIP/super.img" "$TMP_ZIP/super.raw.img"
  lpunpack "$TMP_ZIP/super.raw.img" "$IMG_DIR"
elif ls "$TMP_ZIP"/images/super.img* >/dev/null 2>&1; then
  echo "[$ROLE] Found images/super.img..."
  simg2img "$TMP_ZIP"/images/super.img "$TMP_ZIP/super.raw.img" || cp "$TMP_ZIP"/images/super.img "$TMP_ZIP/super.raw.img"
  lpunpack "$TMP_ZIP/super.raw.img" "$IMG_DIR"
else
  echo "[$ROLE] Checking for *.new.dat.br / raw *.img..."
  find "$TMP_ZIP" -maxdepth 2 -name "*.img" -exec mv -t "$IMG_DIR" {} +
fi

rm -rf "$TMP_ZIP"

echo "[$ROLE] Extracted images:"
ls -lh "$IMG_DIR"
