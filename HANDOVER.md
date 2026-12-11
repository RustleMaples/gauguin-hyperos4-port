# Gauguin HyperOS 4 (`vermeer` → `gauguin`) Porting Handover

> **Rule**: Update this file before every `git push` so PC and Tablet Agents stay 100% synced.
> **Last Updated**: 2026-12-11 21:33 (+08:00)

## 1. Current Status
- **Phase**: Repository & CI pipeline initialized (formal porting scheduled for **2026-12-12 10:00 +08:00**).
- **Base ROM**: User-prepared verified `gauguin` HyperOS 4 port (reusing `vendor`, `odm`, VINTF/HIDL/SELinux layer — no need for stock `V14.0.2.0.SJSCNXM` as primary base).
- **Donor ROM**: Redmi K70 (`vermeer`) HyperOS 4 Stable.
- **Kernel**: `RustleMaples/android_kernel_xiaomi_gauguin` @ `fb5ca72be` (confirmed working on device with Mi Turbo Charge + `zstd` 6GB ZRAM + `swappiness=140`).

## 2. Next Steps (2026-12-12 10:00)
- [ ] Inspect partition layout, dynamic partition sizes, and `device_features/gauguin.xml` from the base port ROM.
- [ ] Prepare accessible direct download URLs (or staging links) for `base_rom_url` and `port_rom_url`.
- [ ] Extract `core-jars-for-tablet.zip` via `port_hyperos4.yml` (`extract_core_jars_only=true`) if smali inspection is needed.
- [ ] Run first full CI build and verify EROFS + `lpmake` `super` packaging succeeds.
- [ ] Flash & test on `gauguin`, capture `logcat` / `dmesg` for any SELinux or framework issues.

## 3. Changelog
| Time (+08:00) | Action | Notes |
| :--- | :--- | :--- |
| 2026-12-11 21:33 | Initialized `gauguin-hyperos4-port` | Created `AGENTS.md`, `HANDOVER.md`, `.gitattributes`, `config/`, `overlays/`, `scripts/`, and `.github/workflows/port_hyperos4.yml`. |
