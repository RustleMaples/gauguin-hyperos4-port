# AGENTS.md — Gauguin HyperOS 4 Porting Workspace Rules

This repository coordinates **PC (Windows/WSL)** and **Xiaomi Tablet (Termux)** AI Agents via GitHub.

## 1. Device & Baseline Specs
- **Target Device**: Redmi Note 9 Pro 5G (`gauguin`), Qualcomm SM7225 (Snapdragon 750G / `lito`), ARM64, **Non-A/B**, `1080x2400`, `440 dpi`, **6GB RAM**, `EROFS` dynamic partitions inside `super`.
- **Vendor Baseline**: Android 12 (`V14.0.2.0.SJSCNXM` base) + Android 12→17 VINTF/HIDL/SELinux compatibility layer from the existing verified `gauguin` HyperOS 4 port.
- **Donor ROM**: Redmi K70 (`vermeer`) HyperOS 4 Stable (Android 17 / `V816`).
- **Kernel Source**: `RustleMaples/android_kernel_xiaomi_gauguin` (branch `hyperos4-bakasu`, `fb5ca72be`+, includes Mi Turbo Charge fix, default `zstd` 6GB ZRAM, Kprofiles, Adreno Idler, `millet`, `metis`, BakaSU Manual Hook + AnyKernel3 v1.1 addon).
- **Recovery**: Skyward Recovery (`RustleMaples/skyward-diting`, branch `gauguin`, Non-A/B + EROFS `super` support).

## 2. Hard Rules (Both PC & Tablet Agents MUST Obey)
1. **NEVER commit unpacked ROM partitions, `.img`, `.bin`, `.zip`, `.7z`, or >50MB binaries to Git.** Only scripts, configs, text patches, small overlays, and workflows belong in Git.
2. **Line Endings**: Keep all scripts/configs in **Unix LF (`\n`)** (`.gitattributes` enforces this).
3. **Dual-Device Handover Protocol**:
   - **Before starting work**: Run `git pull --rebase` and read `AGENTS.md` + `HANDOVER.md`.
   - **Before ending work**: Update `HANDOVER.md` with what changed, CI run links/errors, and next steps, then `git add <files>`, `git commit`, `git push`.
4. **CI Artifact Strategy**:
   - GitHub Actions frees ~60GB on Ubuntu runners, downloads base/donor ROMs via `aria2c`, ports `vermeer` → `gauguin`, packs EROFS `super`/flashable zip, splits output into `1900m` 7z volumes (`<2 GiB` Release limit), and uploads `core-jars-for-tablet.zip` (`framework.jar`, `services.jar`, `miui-services.jar`, `MiuiSystemUI.apk`) for lightweight tablet inspection.

## 3. Phone Debugging Quick Reference
- Wireless ADB: `192.168.1.183:5555` (device serial `639a0846`)
- Temporary boot test: `fastboot boot` (safe); permanent flash: confirm with user first.
