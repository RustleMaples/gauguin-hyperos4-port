"""Read-only acceptance checks for the B9 build on gauguin."""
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
                 "5f09e46f872f520ca473aa8cf2165148cdca1a5dd82cff7bec5b1116a0fcea88"),
    "profiles": ("sha256sum /system_ext/framework/miui-services.jar",
                 "d21877c3e4b556f48b1b3c9e305113d79a01dd3c28cf0bba7d334f4f71bd7b95"),
    "framework": ("sha256sum /system/framework/framework.jar",
                  "64d9c3289af43db6eff198aa51737acf95db39071fa2c0b3653be2d54133df42"),
    "services": ("sha256sum /system/framework/services.jar",
                 "6ae0374ccfdf187ca73c84641fb9dccb7980198222289d1e5a3cedd178c82dc2"),
    "weather_lib": ("sha256sum /system_ext/lib64/libgauguin_weather.so",
                    "4a7ec7cc1a17264f9131d7a46428118facf855e24f54f2555f9454b2ce66fa46"),
    "phone": ("service check phone", "Service phone: found"),
    "Bluetooth": ("service check bluetooth_manager", "Service bluetooth_manager: found"),
    "NFC after unlock": ("service check nfc", "Service nfc: found"),
    "KProfiles": ("settings get secure gauguin_kp_actual", "[0-3]"),
    "AutoKProfiles": ("settings get secure gauguin_auto_kp_actual", "[01]"),
    "WeatherHyper": ("settings get secure gauguin_weather_hyper", "null|0|1"),
    "WeatherApp": ("settings get secure gauguin_weather_app", "null|0|1"),
    "WeatherCity": ("settings get secure gauguin_weather_city", "null|0|1"),
}

first = shell("pidof ATFWD-daemon")
start = time.monotonic()
fail = []
for label, (command, expected) in checks.items():
    if not re.fullmatch(expected + r"(?:  /.*)?", shell(command)):
        fail.append(label)
print("KProfiles:", shell("settings get secure gauguin_kp_actual"),
      "AutoKP:", shell("settings get secure gauguin_auto_kp_actual"))
print("SystemUI", shell("dumpsys gfxinfo com.android.systemui | grep -m 1 'Janky frames:'"))
time.sleep(max(0, 12 - (time.monotonic() - start)))
if not first or shell("pidof ATFWD-daemon") != first:
    fail.append("ATFWD PID")
if fail:
    raise SystemExit("Check failed for " + ", ".join(fail))
print("B9 runtime checks passed")
