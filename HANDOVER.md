# Gauguin HyperOS 4 (`vermeer` → `gauguin`) Porting Handover

> **Rule**: Update this file before every `git push` so PC and Tablet Agents stay 100% synced.
> **Last Updated**: 2026-12-11 21:40 (+08:00)

## 1. Current Status
- **Phase**: Foundational porting prep completed (formal porting starts **2026-12-12 10:00 +08:00**).
- **Verified Device Baseline (from live phone)**:
  - `ro.product.vendor.device = gauguinpro`, `ro.vndk.version = 30`, `ro.sf.lcd_density = 440`.
  - Non-A/B `super` size: `9126805504` bytes (8.5 GiB), `metadata_size = 65536`, `slots = 2`, group `qti_dynamic_partitions`.
  - 6 EROFS dynamic partitions: `vendor`, `odm`, `mi_ext`, `system`, `system_ext`, `product`.
  - Base port relies heavily on `/mi_ext` overlayfs (`device_features/gauguinpro.xml`, `displayconfig/`, `vintf/`, `init/`, `overlay/`, `framework/`).
- **Captured Artifacts in Repo**:
  - `overlays/device_features/gauguinpro.xml` (26,053 bytes)
  - `docs/base_mi_ext_inventory.txt` (21,830 bytes, full `/mi_ext` tree + `/mi_ext/etc/build.prop`)
- **Kernel**: `RustleMaples/android_kernel_xiaomi_gauguin` @ `fb5ca72be` (Mi Turbo Charge + `zstd` 6GB ZRAM + `swappiness=140`).

## 2. Next Steps (2026-12-12 10:00)
- [ ] Provide `base_rom_url` (verified `gauguin` HyperOS 4 port) and `port_rom_url` (K70 `vermeer` Stable).
- [ ] Inspect/diff base `mi_ext` vs K70 `mi_ext` (decide what to keep in `mi_ext` vs replace from K70 `product`/`system_ext`).
- [ ] Wire `lpmake` binary (from `otatools`) into `.github/workflows/port_hyperos4.yml` + preserve `fs_config` / `file_contexts`.
- [ ] Extract `core-jars-for-tablet.zip` via `port_hyperos4.yml` (`extract_core_jars_only=true`) if smali inspection is needed.
- [ ] Run first full CI build, flash & capture `logcat` / `dmesg` on `gauguin`.

## 3. Changelog
| Time (+08:00) | Action | Notes |
| :--- | :--- | :--- |
| 2026-12-11 21:33 | Initialized `gauguin-hyperos4-port` (`0febce13f`) | Created `AGENTS.md`, `HANDOVER.md`, `.gitattributes`, `config/`, `overlays/`, `scripts/`, and `.github/workflows/port_hyperos4.yml`. |
| 2026-12-11 21:40 | Foundational porting prep | Pulled `gauguinpro.xml` & full `/mi_ext` inventory from live phone; updated `config/device.env` with exact `super` geometry (`9126805504`, `qti_dynamic_partitions`, `VNDK=30`, `gauguinpro`); upgraded `port_vermeer_to_gauguin.sh` (xattr preservation + `mi_ext` features) and `pack_rom.sh` (size budget check + Non-A/B `lpmake` `super.img`). |
