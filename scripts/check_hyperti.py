"""Read-only acceptance checks for the B7 build on gauguin."""
import re
import subprocess
import sys
import time

serial = sys.argv[1]
def shell(command):
    return subprocess.check_output(["adb", "-s", serial, "shell", command],
                                   encoding="utf-8", errors="replace").strip()

if shell("getprop ro.product.device") not in ("gauguin", "gauguinpro"):
    raise SystemExit("Device mismatch")
checks = {
    "boot": ("getprop sys.boot_completed", "1"),
    "Settings": ("sha256sum /system_ext/priv-app/Settings/Settings.apk",
                 "a31616f78363f142a6b56af3722a76f270d149ba0c2ed6f57756aff7fcd81cbc"),
    "profiles": ("sha256sum /system_ext/framework/miui-services.jar",
                 "ec96f855bb3788f24a3bdbf5bf75c92ce5ba449761f3f921241503b8826737d6"),
    "phone": ("service check phone", "Service phone: found"),
    "Bluetooth": ("service check bluetooth_manager", "Service bluetooth_manager: found"),
    "NFC after unlock": ("service check nfc", "Service nfc: found"),
    "KProfiles": ("settings get secure gauguin_kp_actual", "[0-3]"),
}
first = shell("pidof ATFWD-daemon")
start = time.monotonic()
fail = []
for label, (command, expected) in checks.items():
    if not re.fullmatch(expected + r"(?:  /.*)?", shell(command)):
        fail.append(label)
print("Profiles", shell("settings get secure gauguin_status").splitlines()[0])
print("SystemUI", shell("dumpsys gfxinfo com.android.systemui | grep -m 1 'Janky frames:'"))
time.sleep(max(0, 12 - (time.monotonic() - start)))
if not first or shell("pidof ATFWD-daemon") != first:
    fail.append("ATFWD PID")
if fail:
    raise SystemExit("Check failed for " + ", ".join(fail))
print("B7 runtime checks passed")
