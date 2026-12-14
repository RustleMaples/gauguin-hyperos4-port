# Gauguin HyperOS 4 (`vermeer` → `gauguin`) Porting Handover

> **Rule**: Update this file before every `git push` so PC and Tablet Agents stay 100% synced.
> **Last Updated**: 2026-12-12 22:42 (+08:00)

## 1. Current Status
- Batch 3.1 candidate only. GAUGUIN_BT_NATIVE=1 with the verified Batch 3 services tree in BATCH2_STAGE. Factory com.android.bt app directory receives privileged scan flags. No APEX replacement. Disable gauguin_bt_layout before testing after flash approval. Verify Bluetooth grant list, discovery and audio. Rollback via Batch 3 and module.
- Batch 3 flashed and booted. Bluetooth restored on device with standalone KernelSU module gauguin_bt_layout. Batch 3 image alone still needs this fix. Disable the module and reboot to revert. Check APK and APEX hashes again after ROM updates. Keep Batch 2.1 for rollback. Enable GAUGUIN_BATCH3=1 with BATCH2_STAGE, sign Settings separately. BluetoothExtension moved to priv-app under the existing OEM grants. QTI radio query returns HAL_VERSION_UNKNOWN if phone service is absent for com.qti.phone. Test cold boot, SIM, data, calls, Bluetooth and nearby devices. Kprofiles mode 0 disables intervention.
- Baseline on Batch 2.1 before SystemUI speed-profile compilation. Three wake cycles, NotificationShade 273 unique frame tokens, 113 buffer stuffing flags, 2 GPU deadline flags. Repeat scripts/wake_baseline.py after reboot.
- Previous Batch 2.1 flashed and booted. kp_mode reads 2. Engine reports idle with no rules.  Keep prior Batch 2 for rollback. Verify More settings entry, rule wizard, idle status, kp_mode label and readback on device. Settings-v21.apk signed with the existing debug key. To integrate the signed build run stage_kprofiles.py with rootfs and signed APK paths from the stage directory.
- **Phase**: Batch 2 (native `Settings.apk` "进阶设置" + `GauguinProfiles` in `system_server` + `framework.jar` Douyin `OPPO PBAM00` spoof + `miui-services.jar` preload block + `miui-framework.jar` 3rd-party theme unlock) signed, integrated into WSL rootfs (with `oat` cleaned & `u:object_r:system_file:s0`), and repacked into `super-k70-OS4.0.2.0-gauguin.img` (`6,152,856,916` bytes / `5.73 GiB`, sparse `0xed26ff3a`). Flashed 2026-12-12 19:04 (+08:00). Boot completed. Active kernel `eebed131b`, `lz4` 6 GB, `mi_metis` 4.0, addon v1.5.
- **Verified Device Baseline (from live phone)**:
  - `ro.product.vendor.device = gauguinpro`, `ro.vndk.version = 30`, `ro.sf.lcd_density = 440`.
  - Non-A/B `super` size: `9126805504` bytes (8.5 GiB), `metadata_size = 65536`, `slots = 2`, group `qti_dynamic_partitions`.
  - 6 EROFS dynamic partitions: `vendor`, `odm`, `mi_ext`, `system`, `system_ext`, `product`.
  - Base port relies on `/mi_ext` overlayfs (`device_features/gauguinpro.xml`, `displayconfig/`, `vintf/`, `init/`, `overlay/`, `framework/`).
- **Ported/Archived Overlays in Repo**:
  - `overlays/device_features/gauguinpro.xml` (26 KB)
  - `overlays/displayconfig/display_id_*.xml` (3 panel XMLs)
  - `overlays/selinux_mapping_30/{system,system_ext,product}/30.0{.compat,}.cil` (5 CIL mapping files)
  - `docs/base_mi_ext_inventory.txt` (full `/mi_ext` tree + `/mi_ext/etc/build.prop`)
- **Automated Core Porting Pipeline (`scripts/port_vermeer_to_gauguin.sh`)**:
  - Copies `com.android.vndk.v30.apex` (109 MB) from BASE `system_ext/apex/` into PORT `system_ext/apex/`.
  - Ensures SELinux `30.0.cil` & `30.0.compat.cil` exist in `system`, `system_ext`, and `product` (BASE first, repo fallback).
  - Preserves `compatibility_matrix.device.xml` fallback, replaces `vermeer.xml` with `gauguinpro.xml`, injects `displayconfig`, applies 6GB debloat + `custom.prop`, and keeps BASE `vendor`/`odm`/`mi_ext`.
- **Kernel**: `RustleMaples/android_kernel_xiaomi_gauguin` @ `fb5ca72be` (Mi Turbo Charge + `zstd` 6GB ZRAM + `swappiness=140`).

## 2. Next Steps
- Set CLOCK_GLASS_STAGE to a fresh directory outside rootfs and APKTOOL_JAR to Apktool 2.11.1 for optional unsigned builds and product capability props. Matching MIUI signing required before integration. No new super. Confirm before flashing.
- [ ] Provide `base_rom_url` (verified `gauguin` HyperOS 4 port) and `port_rom_url` (K70 `vermeer` Stable).
- [ ] Inspect/diff base `mi_ext` vs K70 `mi_ext` (decide what to keep in `mi_ext` vs pull from K70).
- [ ] Wire `lpmake` binary (from `otatools`) into `.github/workflows/port_hyperos4.yml`.
- [ ] Extract `core-jars-for-tablet.zip` via `port_hyperos4.yml` (`extract_core_jars_only=true`) if smali inspection is needed.
- [ ] Run first full CI build, flash & capture `logcat` / `dmesg` on `gauguin`.

## 3. Changelog
| Time (+08:00) | Action | Notes |
| :--- | :--- | :--- |
| 2026-12-11 21:33 | Initialized `gauguin-hyperos4-port` (`0febce13f`) | Created `AGENTS.md`, `HANDOVER.md`, `.gitattributes`, `config/`, `overlays/`, `scripts/`, and `.github/workflows/port_hyperos4.yml`. |
| 2026-12-11 21:40 | Foundational porting prep (`a6a5ce0c7`) | Pulled `gauguinpro.xml` & full `/mi_ext` inventory; updated `device.env` (`9126805504`, `qti_dynamic_partitions`, `VNDK=30`) and `pack_rom.sh` (`lpmake`). |
| 2026-12-11 21:48 | Implemented VNDK v30 APEX + SELinux 30.0 + displayconfig porting steps | Pulled 5 SELinux `30.0` CIL mappings & 3 `displayconfig` XMLs into `overlays/`; upgraded `port_vermeer_to_gauguin.sh` to copy `com.android.vndk.v30.apex`, ensure `30.0.cil` mappings, check VINTF `compatibility_matrix.device.xml`, and inject `displayconfig`. |
| 2026-12-11 21:55 | Unpacked base port ROM (`super.img.zst`) locally & added CI `zstd` support | Stream-extracted `gauguin-ota_image_OS4.0.5.0.XJSCNXM-17.0-Stable_2610fix-2in1.zip` into `port_work/base/images/` (`mi_ext`, `odm`, `product`, `system`, `system_ext`, `vendor`); added `scripts/unpack_super.py`, `super.img.zst` handling in `unpack_rom.sh`, and `zstd`/`python3` in `port_hyperos4.yml`. |
| 2026-12-12 10:50 | First K70 `OS4.0.2.0.XNKCNXM` merge & 6GB debloat | Unpacked K70 `system`/`system_ext`/`product`/`mi_ext` into WSL; verified VINTF matches 100%, added `v30.apex` (dropped `v31`–`v33`), injected 5 SELinux `30.0` CIL mappings, applied 27-item `debloat.list` (`product` 5.7G → 4.0G), applied `gauguinpro.xml` + `displayconfig` + `custom.prop`, and exported `core-jars-for-tablet.zip` (42M). |
| 2026-12-12 11:55 | First boot verified & cleaned base `mi_ext` | Verified first boot to desktop on `639a0846` with `/data` intact (`sys.boot_completed=1`); removed old port `AdvancedSettingsOverlay_hyper2_bywohu_huajigou.apk`, `MSA`, `AnalyticsCore`, `MIGalleryLockscreen`, `MIUINewHome_Removable` from base `mi_ext` and updated `/mi_ext/etc/build.prop` (`OS4.0.2.0.XNKCNXM`), synced into `scripts/port_vermeer_to_gauguin.sh`, and repacked `super-k70-OS4.0.2.0-gauguin.img` (`6,224,618,836` bytes). |
| 2026-12-12 12:12 | Fixed VINTF compatibility & OEM popup (`Vendor interface is incompatible`) | Patched 4 VINTF XMLs (`sepolicy 30.0` in `compatibility_matrix.device.xml`, `kernel 4.19.0 level 7` in `compatibility_matrix.7.xml`, `vendor-ndk 30` in `system_ext/etc/vintf/manifest.xml`, `kernel target-level="7"` in `vendor/etc/vintf/manifest.xml`); verified live via `post-fs-data.sh` bind mounts (`VintfObject::checkCompatibility? GOOD`, `OEM_WARNING=NONE`) and baked into `scripts/port_vermeer_to_gauguin.sh` (step 8c). |
| 2026-12-12 13:20 | Batch 1 ("官改精炼版 v1") & full `huajigou` cleanup | Removed `SettingsRroDeviceTypeOverlay.apk` & `FixBug_pearl.apk` from `mi_ext`, added `MiTrustService`/`MIUIGuardProvider`/`MIUIgreenguard` to `debloat.list`, enabled `support_speaker_clean`/`support_true_color`/`support_haptic_music`/`support_high_precision_location`/`support_new_silentmode`/`gallery_support_video_compress`/`support_local_ocr` in `gauguinpro.xml`, disabled `ramdump` & AI preload + enabled charge acceleration & `gps.lpp=2` in `custom.prop`, and repacked `super-k70-OS4.0.2.0-gauguin.img` (`6,173,766,996` bytes). |
| 2026-12-12 15:03 | Clock staging | Rebuilt 19 AOD and 6 SystemUI methods under /root/clock-stage. ZIP checks passed. Global setting 0 on phone. Stock services, APKs and oat retained. |
| 2026-12-12 15:35 | CorePatch + signed clock glass integration | Patched `services.jar` (`PackageManagerServiceUtils` 9 methods via `scripts/patch_services_corepatch.py`), aligned & signed `MIUIAod.apk` & `MiuiSystemUI.apk` (v3), installed into WSL rootfs (cleaned `oat`), and repacked `super-k70-OS4.0.2.0-gauguin.img` (`6,155,437,396` bytes / `5.73 GiB`). |
| 2026-12-12 17:45 | Batch 2 | Patched framework, miui-services and miui-framework in WSL. Repeated packaging yielded identical digests. No device runtime tests or flash. |
| 2026-12-12 18:04 | Profile engine | Replaced polling with TaskStackListener and screen/power broadcasts. Rebuilt miui-services and unsigned Settings. Static checks passed. Device tests pending. |
| 2026-12-12 18:26 | Batch 2 signed & repacked | Aligned & v3-signed `Settings.apk` (`118,376,698` bytes), installed signed `Settings.apk` + `framework-patched.jar` + `miui-services-patched.jar` + `miui-framework-patched.jar` into WSL rootfs (cleaned `oat`/`.fsv_meta`), and repacked `super-k70-OS4.0.2.0-gauguin.img` (`6,152,856,916` bytes / `5.73 GiB`, sparse `3aff26ed`). |
| 2026-12-12 19:06 | Batch 2 super flashed | All nine writes succeeded. Boot completed, Settings and SystemUI running. Early com.qti.phone crashes until phone service registered. Check calls and data. |
| 2026-12-12 19:53 | Batch 2.1 | Six partitions total 6152617984 bytes. Checked 110 sparse chunks and partition table checksum. No flash. |
| 2026-12-12 20:25 | Glass refresh experiment | CLOCK_GLASS_REFRESH=1 during clock staging rebinds glass on visible frames once per window reveal. Only classes3.dex changed. Signed glass-refresh.apk verified. ADB update rejected due to duplicate wallpaper permission with AOD. No deployment or fix confirmed. |
| 2026-12-12 21:24 | Batch 3 | 6152701268 bytes, 6152441856 logical, verified sparse framing and primary LP checksums. No kernel or GPU changes. |
| 2026-12-12 21:35 | Batch 3 flash | 9 writes OK, boot complete, SIM 1 loaded, LTE. No QTI crash observed. Xiaomi extension grant verified. Android Bluetooth process crashed on enable, restored OFF. Wake trace 477 Shade frames, 112 buffer stuffing, 2 GPU deadline. SystemUI verify. |
| 2026-12-12 22:08 | Bluetooth audit | Both base and donor bt APEX contain app/Bluetooth, same APK signer. Shared UID 1002. Role present, 22 requested allowlisted permissions lack explicit grants including MANAGE_USERS. Run scripts/check_bluetooth.py 639a0846. No new deployment. |
| 2026-12-12 22:26 | Bluetooth restored | Stock signed Bluetooth.apk mounted as priv-app at boot. OFF/ON passed, ON after full reboot, 0 missing listed grants and 0 crashes. Discovery started. No pairing or audio test. |
| 2026-12-12 22:42 | Native BT candidate | 110 chunks, 6152441856 logical bytes. Full system readback OK. SHA256 198fee7dd930b7831f5c31b49d80769a10115e8c4351c7352c0ad284fc8c0e85. ART device only, SystemUI speed-profile and Home Lite speed. |


## Batch 3.2 · 2026-12-12

Flashed all nine sparse pieces of super-k70-OS4.0.2.0-gauguin-batch3.2.img. SHA256 d9ae9666a3a1dcfd28b1e1a88d713cc35183aca14a914cd3f483e221b4819da7. Used Batch 3.1 base with system_ext.img built with lz4hc,9 and scripts/replace_bt_system.py. Verified full partition readback in output image. Boot completed, LTE loaded, Bluetooth ON from app/ with layout module disabled and zero missing listed grants. Pairing and audio untested. Two early init child SIGABRT entries remain unexplained.

Native profiles support condition.from and trimCachedChildren [package, delayMs], coalesce foreground callbacks by 100 ms and filter broadcasts. Private backup and conversions stay local. Two rules loaded via both Settings DE preferences and secure gauguin_profile_config. No observed process eviction test. Home Lite speed and SystemUI speed-profile requested successfully on device. Aether remains disabled. No kernel changes.

## Batch 4 · 2026-12-12

Flashed and booted. SHA256 7be502ca1102fe6d638ba67ea04c3ce28d968cfa099706f904bb7696ea95d051. Use GAUGUIN_BATCH4=1 with existing Batch 3 flags. Rebuild vendor and system_ext with lz4hc,9. Pass Batch 3.2 base, vendor.img, system_ext.img and new output to scripts/replace_bt_system.py. Verified both partition payloads and sparse image checksum.

ATFWD previously exited every 5 seconds on gettid. Added only gettid to its policy. Stable PID observed after reboot, no bind mount. LTE loaded, Bluetooth on with zero missing grants. SystemUI speed-profile confirmed. Three active profiles and screen-off dispatch observed. Settings adds clipboard JSON arrays, app chooser, history and experimental KProfiles automation, default manual. Conditions minBattery (percent) and maxTemp (battery Celsius) sampled at event time. delayMs up to one hour, superseded by next matching event type. No CPU pinning or LMKD changes. Check for overlapping automation before enabling auto mode.

Open items include two early init child aborts, physical peripheral tests, comparative power and frame traces, full Thanox compatibility. No lockscreen changes.

NFC framework service appeared after first unlock. Camera reports eight devices, sensor service reports 39 sensors and GPS provider is present. Screen relocked before page interaction. The default launcher is com.miui.home. Compilation returned success without a visible dexopt status for this package.

## HyperTi 4.0 Titanium Edition · 2026-12-13

Batch 4 base with system_ext rebuilt and verified. HyperTi-4.0-gauguin-super.img SHA256 60a8b72735c51611358999e96f907675f362cb2631cd603090b2a5c6f57425ec. Nine fastboot writes completed. MiuiVersionCard uses GauguinPage.brand after stock blur setup. Verified on device in light mode with original OS build visible. Added confirmed rule deletion and event-driven thermal, battery and saver updates for adaptive KProfiles. Seven entries loaded after boot. LTE and NFC service present. Bluetooth configured off with all requested listed grants present.

Previous boot had 8h10 screen off with 6m20 awake and 975 mAh reported drain. Attribution incomplete. ATFWD PID unchanged overnight. Early init child aborts still reproduced. Remaining scope includes full Thanox parity, game thread scheduling, frame and energy comparisons, dark theme and physical peripheral tests.

## HyperTi B7 candidate · 2026-12-13

Combined Batch 5–7 image HyperTi-4.0-B7-super.img, SHA256 24add51320ace265f10d0956fafe628d4eaf2ac4c7dde32d54c31cd3c3ee812e. Base is the first HyperTi build. Replaced system_ext with 838230016-byte EROFS and verified full sparse partition readback. No flash. Run python scripts/check_hyperti.py SERIAL after first unlock. Before deployment the old build fails both new binary hashes as expected.

Game mode attempts priority -2 for up to four normal priority game threads, restores on exit or thermal fallback. No CPU affinity changes. Added battery and temperature wizard conditions, action validation for imports, delayed exit handling and pending cleanup cancellation on return. Title scales up to 150%. Personal imports remain local. Test rendering, game priorities, hardware and overnight drain after deployment. Two early init SIGABRT entries remain unexplained. Original Thanox expressions are not interpreted.

## HyperTi B7 revision · 2026-12-13 09:15

Supersedes previous candidate. Flashed all nine pieces of HyperTi-4.0-B7-super.img SHA256 d531fffb64b5b1d0dc19a84311157ca3667aa0be5f9034027479e621f94b8263. Both installed binary hashes verified. LTE, NFC service, Bluetooth ON with listed grants and stable ATFWD PID. No observed Xiaomi Bluetooth crash after switching from Batch 2. Android framework enumerated 8 cameras and 39 sensors. Existing user policy 1 republished after the config lost its four adaptive rules. Recheck after mode changes. Seven entries loaded and kp_mode 1. Two early init aborts remain.

MIUIX mode dropdown. Balanced samples /proc/stat every three seconds while interactive with 65/35 percent thresholds. Game attempts taskset on two eligible threads with full masks. Permissions and actual game performance unverified. B7 Perfetto trace 8 seconds USB powered. Do not use the Batch 2 trace for power comparisons. No clock modifications. Still need physical tests and full legacy rule compatibility.

## HyperTi B7 · 2026-12-13 09:40

Current B7 image SHA256 e0c50fceca6595e2550ac9510bfe8a701e21c1d73bd929f3456213ddffc722d4 supersedes d531fffb. All nine pieces flashed. Both installed hashes match. The server reads gauguin_auto directly and drops stale generated rules. Manual and saver switch verified 7 to 3 to 7 entries. LTE, Bluetooth ON and stable ATFWD. Added location and NFC actions and cleanup history. Extra templates disabled by default. Exit templates trigger on foreground changes.

Before this flash the NFC shell command crashed NQNfcNci twice due to missing NfcShellCommand. Use dumpsys nfc only. No NFC tag or headset available. Camera2 probe reported error 4 on both cameras, GPS timed out and location was restored off. Early init aborts persist. No claim of energy or gaming gains.

Post-unlock checks passed for installed hashes, NFC service, Bluetooth ON, LTE and seven entries. Stock camera preview produced 49 frames on camera 3. Camera 1 connected briefly without verified frames. GPS remains off after test. No captured images or coordinates retained.

## 2026-12-13 · HyperTi B7 平板接手

手机仍运行 eebed131b。内核 hyperos4-bakasu 分支已推送 [7cdda3994](https://github.com/RustleMaples/android_kernel_xiaomi_gauguin/commit/7cdda3994f80bc92d39be22560fe98a8de31d48b)。[Actions #64](https://github.com/RustleMaples/android_kernel_xiaomi_gauguin/actions/runs/49056311140) 交接时正在编译，成功后工作流自动发布 [Release](https://github.com/RustleMaples/android_kernel_xiaomi_gauguin/releases/tag/bakasu-64-7cdda39)。先核对结果和 SHA。未刷机，后续写分区须再次确认。

- 输入加速转省电时保留旧定时回收，避免最低频率残留。按共享调频策略刷新，8 核在线时每轮从 8 次降至 2 次。KProfiles 读取统一快照。降低充电调试日志频率，未改充电参数、ZRAM 或 mi_metis。USB 下曾出现约 2500 轮重复 AICL 日志，仍须排查实际重复工作。验证切档后频率回落、Perfetto 帧时间、离电待机和充电稳定性。
- 本轮 ROM 只写交接。全局 HWUI 优先 Vulkan，不混用应用白名单。抖音识图绿条、酷安和 B 站闪黑偶发。酷安确认 Skia Vulkan，样本未见 GPU fault。先固定调度和负载，分别测试全局 Vulkan 与 OpenGL，再单独排查局部重绘和纹理优化。未切换渲染器。
- 平板离线快照 f8b124f，先拉取 Port main。Aether OptExt 1127 保持禁用，历史 eBPF 已工作，勿与 Ti 游戏绑核叠加。新内核性能及功耗尚无实测结论。

## 2026-12-13 · HyperTi B8 平板优化打包
- **内核验证**：`gauguin-kernel` `hyperos4-bakasu` Run `#65`（commit `2d537aaedf68375049d852aaabf0e8a0536fa12a`，`gauguin-HyperOS4-BakaSU-bakasu-65-2d537aa.zip`）已刷入实机验证：`uname -r`=`4.19.325-cip137-st21-perf-g2d537aaedf68-dirty`，`batt_verify`/`charge_pump_master` 正常、充电与背光刷屏消除、GPU 频压及 `scene-daemon`/`aether-optext` 均未改。
- **B8 镜像产出**：基于未改动回滚底包 `/sdcard/AntigravityWorkspace/HyperTi-B7-f8b124f/images/HyperTi-4.0-B7-super.img`（SHA256 `e0c50fceca6595e2550ac9510bfe8a701e21c1d73bd929f3456213ddffc722d4`），使用 `scripts/splice_super.py` 生成 `/root/HyperTi-4.0-B8-super.img`（`6,152,713,544` B，SHA256 `104b1e0fbcb364bbf02d4260397b091feff0cd30a8a74a92ff2d0737a5af0562`，`check_gauguin_super.py` 通过）。
- **`system_ext.img`**（`838,295,552` / `838,819,840` B，SHA256 `dd02e5b49c4cc27d517c0d35dba14e68fdbf3a724eb03d4153f5bbc4c4ae12a4`，`fsck.erofs` 与 `0` 元数据差异通过）：
  - 修复 `GauguinProfiles.java` 5 项缺陷并仅重编 `miui-services.jar` `classes3.dex`（`30,460` B，4 字节对齐），新 `miui-services.jar` SHA256 `7601be42ce0ae4a95b7afd1650a96aa854f92237509c06c56491da7ef4d5024d`。
  - 修复 `GauguinPage.java` `gauguin_kp_request` `"2:"` 覆盖逻辑（仅同步 Git，因无私签密钥保持 `Settings.apk` `d6e17dae...` 原样未改）。
- **`vendor.img`**（`957,878,272` / `959,074,304` B，SHA256 `f4b9f4082d5bc63a582c5f333aee844acb2bbd0caa2777c784ad553a52362c29`，`fsck.erofs` 与 `0` 元数据差异通过）：
  - `etc/gps.conf` 切换中国 NTP（`ntp.ntsc.ac.cn`/`ntp.aliyun.com`/`cn.pool.ntp.org`）、修复 `XTRA_CA_PATH=/system/etc/security/cacerts` 并启用 `SUPL_HOST=supl.qxwz.com` / `SUPL_PORT=7275`。
  - `etc/selinux/vendor_sepolicy.cil` 新增 `system_suspend_server` 读取 `vendor_sysfs_battery_supply`（dir/file）与 `system_server_30_0` 读取 `vendor_display_notch_prop_30_0`（file）规则；实机 `/system/bin/secilc -m -M true -G -N -c 31` 编译回读 CIL 通过（`SECILC_RC=0`，`1,599,230` B）。
- **`product.img`**（`3,082,235,904` / `3,084,775,424` B，SHA256 `e1b203e01d576df1d5992f41e1c32307dede3563710937711f2ca69796aaf452`）：因 `mkfs.erofs 1.7.1 --tar=f` 在 >2 GiB 归档会损坏 `/etc/NOTICE.xml.gz`，改用目录模式 `-zlz4hc,9 --file-contexts` 重打包，移除 `etc/init/init.miui.opconfig.rc` 并置 `persist.sys.hwui.enable_texture_optimize=false`（`ro.hwui.use_vulkan` 保持不变），通过 `fsck.erofs -p`、全流 `--extract` 及 `1,668` 条目属性/上下文审计。
- **待刷写**：尚未刷入设备，等待用户连接 USB 数据线后确认 `fastboot flash super /root/HyperTi-4.0-B8-super.img`。

## 2026-12-14 · HyperTi B9 + 内核 Run #67
- **内核与 Addon v1.8（已刷入实机验证）**：`gauguin-kernel` `hyperos4-bakasu` Run `#67`（commit `4ccaef240148179474f060eaf98feadd01930c58`，`gauguin-HyperOS4-BakaSU-bakasu-67-4ccaef2.zip`）与 Addon `v1.8`（`versionCode=180`）已刷入 `192.168.1.9:5555`：`uname -a`=`4.19.325-cip137-st21-perf-g4ccaef240148-dirty`，USB PD `enter_state_snk_ready()` 与 `smb1398` `default_irq_handler()` 去重防 `uevent` 风暴（5s 内 `uevent_seqnum` 差值为 0），补全 `sysfs_rtc`/`sysfs_power` SELinux 策略、`auto_kprofiles` 标签与持久化，并调整 `adreno_idler`（`idlewait=5`）、`display`/`touch` `uclamp.min`（`12`/`15`）、`schedutil`/`rtg_boost_freq` 与内存水位（`watermark_scale_factor=75`、`extra_free_kbytes=16384`）。
- **B9 镜像产出（基于 `HyperTi-4.0-B8-super.img` 增量合成，保留全部 B8 `vendor`/`product`/`odm`/`mi_ext` 修改）**：
  - `/root/HyperTi-4.0-B9-super.img`：SHA256 `be43863c2b1056cfa2d5b93ba3d18f0d6a081a13f19bd9fb0ddb887dfa05cf78`，`check_gauguin_super.py` 校验通过（`3aff26ed 110`）。
  - **`system.img`**（`952,946,688` / `953,716,736` B，SHA256 `c2cb685603a8edffff623acd0b4b87f6d18cdfbdcd9151a3cca260345bab1559`，`fsck.erofs` 与 `4,787` 条目 `0` 元数据差异）：
    - `system/framework/framework.jar`（SHA256 `64d9c3289af43db6eff198aa51737acf95db39071fa2c0b3653be2d54133df42`）：更新 `GauguinNative.smali`（新增 `nativePatchWeather(JIIII)I` 及 `com.miui.weather2` 启动挂载 `GauguinWeather.start(ctx)`），合入 `GauguinWeather*.smali`。
    - `system/framework/services.jar`（SHA256 `6ae0374ccfdf187ca73c84641fb9dccb7980198222289d1e5a3cedd178c82dc2`）：确认 CorePatch 完整，移除 `OomAdjuster.smali`（`MCF config get fail or close, restore aosp strategy`）与 `UltraFrameworkServiceFactory.smali`（`can not get AppResCtlPolicyService before AMS create`）两条高频冗余日志（保留原控制流与返回值）。
    - 更新 `etc/selinux/plat_file_contexts` 与 `etc/init/gauguin-kprofiles.rc`，同步为 `/sys/module/kprofiles/parameters/auto_kprofiles` 赋予 `u:object_r:sysfs_power:s0` 与 `root:system 0660`。
  - **`system_ext.img`**（`838,262,784` / `838,819,840` B，SHA256 `d6ad5ecea50933ef1e15aafc03a1e575741699dc9638ae09a06d45896fb02ae4`，`fsck.erofs` 与 `3,658` 条目 `0` 元数据差异）：
    - 新增原生 `lib64/libgauguin_weather.so`（`67,704` B，`0644`，`u:object_r:system_lib_file:s0`，SHA256 `4a7ec7cc1a17264f9131d7a46428118facf855e24f54f2555f9454b2ce66fa46`，`-nostdlib` 零 `NEEDED`/零 `UND`；离线测试 `libhyper_opengl.so` 补丁 36 处含 6 个 `DeviceUtils` 符号及 `15` 条规则、`libapp.so` 补丁 `3` 个城市上限 `0xf11ff81f` + `7` 条特效规则共 11 处）。
    - `framework/miui-services.jar`（SHA256 `d21877c3e4b556f48b1b3c9e305113d79a01dd3c28cf0bba7d334f4f71bd7b95`）：移除整套 TiEngine，仅保留精简版 `GauguinProfiles`（`kp_mode` 与 `auto_kprofiles` sysfs 桥接，仅重编 `classes3.dex` `6,156` B）。
    - `priv-app/Settings/Settings.apk`（SHA256 `5f09e46f872f520ca473aa8cf2165148cdca1a5dd82cff7bec5b1116a0fcea88`）：重组 `GauguinPage`（`classes13.dex` `11,296` B）为 3 组 8 项（系统功能 3 项、天气增强 3 项、内核调度 2 项），`zipalign -p 4` 并以 v1+v2+v3 签名验签通过。
- **工作区与待刷写**：按用户要求保留 `/root/b9-work/` 下全部解包与中间目录（`base-imgs`、`rootfs`、`apk-work`、`dex-stage`、`out`）。`HyperTi-4.0-B9-super.img` 已于 2026-12-14 刷机通过 `check_hyperti.py` 验收，实机排查发现 `com.miui.weather2` 由原生孵化器 `/system_ext/bin/hyos_spawner` 拉起而不走 `framework.jar`，故顺延合入 B9.1。

## 2026-12-14 · HyperTi B9.1（`hyos_spawner` 原生天象补丁 + 属性联动）
- **实机验证记录（已卸载 `com.miui.weather2.mods`）**：
  - 将扩展后的 `libgauguin_weather.so` 与注入 `DT_NEEDED` 的 `hyos_spawner` 通过无 `nosuid` 的 `/mnt/gauguin_live` `tmpfs` 绑定挂载替换到 `639a0846` 实机：`usap64`（`hyos_spawner`）正常启动并加载 `libgauguin_weather.so`；冷启动 `com.miui.weather2/.ActivityWeatherMain` 时按 `persist.sys.gauguin_weather=7` 输出 `patched libapp.so: 11 (flags=7)` 与 `patched libhyper_opengl.so: 36 (flags=7)`，切 `0` 时输出 `0 (flags=0)`，零崩溃、无 `WeatherMods` 刷屏、无新 SELinux AVC 拒绝；`com.miui.home` 等进程正常从新 `usap64` 派生。
- **B9.1 增量镜像（基于 `/root/HyperTi-4.0-B9-super.img`，仅更新 `system_ext.img`）**：
  - `/root/HyperTi-4.0-B9.1-super.img`：SHA256 `f2d2066082af98af513a9c4169ab48aa1d784e63fc8cb9c2c4e712a9997dfbd2`，`check_gauguin_super.py` 通过（`3aff26ed 110`）。
  - **`system_ext.img`**（`838,266,880` / `838,819,840` B，SHA256 `af655430a097871d834f4f779cb7c16c8dc954ce5f07e0d41d867f82b469c1d3`，`fsck.erofs` 与 `3,658` 条目 `0` 元数据差异）：
    - `lib64/libgauguin_weather.so`（`68,752` B，`0644`，`u:object_r:system_lib_file:s0`，SHA256 `c8b26036dbbddd39d274e57bc0f00219a35af4c35e837cb49ad5968f7dc5fcdc`）：保持 `-nostdlib` 零 `NEEDED`/零 `UND`（`-mno-outline-atomics`），在构造器中重定位 `/apex/com.android.runtime/lib64/bionic/libdl.so` GOT 槽位（`__loader_dlopen` / `__loader_android_dlopen_ext`），仅当 `com.miui.weather2` 加载 `libapp.so` / `libhyper_opengl.so` 时读取 `persist.sys.gauguin_weather` 同步一次性补丁并记单条日志。
    - `bin/hyos_spawner`（`176,880` B，`0755`，`root:shell`，`u:object_r:zygote_exec:s0`，SHA256 `def03333a931976c1e731ee205ddf3abf79fa1debb8b911b4033b7c604b3f0dd`）：由 [patch_hyos_spawner.py](scripts/patch_hyos_spawner.py) 利用既有段末零填充前置 `DT_NEEDED: libgauguin_weather.so`。
    - `framework/miui-services.jar`（SHA256 `ba2e2a860db9b566c174e10de2d31a1e64f64d658f43af58442bd544bd62d58c`）：更新 `GauguinProfiles`（`classes3.dex` `7,244` B）监听 `gauguin_weather_hyper` / `gauguin_weather_app` / `gauguin_weather_city` 并实时同步 `persist.sys.gauguin_weather`。
- **工作区与待刷写**：保留 `/root/b9-work/` 下全部目录（含 `out-b91`、`hyos_spawner.orig`、`hyos_spawner_b91`、`bionic-libdl.so`）。B9.1 `super.img` 尚未刷入，等待用户确认执行 `fastboot flash super /root/HyperTi-4.0-B9.1-super.img`。
