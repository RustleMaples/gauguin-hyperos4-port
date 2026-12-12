"""Patch apktool -r output for vermeer OS4.0.2.0.XNKCNXM."""
from pathlib import Path
import re
import sys

ctx = "Landroid/content/Context;"
common = "Lcom/miui/keyguard/editor/data/bean/CommonConfig;"
blur = [f"isBackgroundBlurEnabled({ctx})I", f"supportBackgroundBlur({ctx})Z"]
advance = f"supportAdvanceVisualEffect({ctx})Z"
ui = blur + [advance, f"isGlassEffectEnable({ctx})Z"]
mode = "supportBlurMode1000()Z"
vertical = ["deviceBlurEnabled()Z", "supportAdvanceVisualEffect()Z"]
full = "clock/utils/DeviceConfig"
text = "lockscreeninfo/VerticalTextViewUtils"
editor = "keyguard/editor/viewmodel/EditFragmentViewModel$Companion"
plans = {
    "MIUIAod": {
        full: ui + [mode] + [n + "()Z" for n in (
            "checkDeviceSupportBackgroundBlur", "supportGlassEffect",
            "supportDiffEffectAndGradientEffect", "supportDiffEffect",
            "supportGradientEffect", "supportGlowEffect")],
        "clock/tiny/utils/DeviceConfig": blur + [mode],
        text: vertical + [mode],
        editor: [f"needFallbackToSolid(I{ctx})Z", f"shouldDisableGlassEffect(I{common})Z"],
    },
    "MiuiSystemUI": {full: ui, text: vertical},
}

root = Path(sys.argv[1])
changes = {}
for cls, signatures in plans[root.name].items():
    path, = root.glob(f"smali*/com/miui/{cls}.smali")
    src = path.read_text()
    for sig in signatures:
        pattern = rf"(?ms)^(\.method [^\n]* {re.escape(sig)}\n)(.*?)^\.end method$"
        match, = re.finditer(pattern, src)
        body = match[2]
        if not re.search(r"(?m)^\s*\.(locals|registers) \d+", body):
            raise ValueError(sig)
        # Retain parameter and method metadata before the first instruction.
        prefix = re.split(r"(?m)^    (?:\.line |:|[a-z])", body, maxsplit=1)[0]
        prefix = re.sub(r"\.(locals|registers) \d+", ".locals 1", prefix, count=1)
        replacement = (match[1] + prefix.rstrip() +
                       f"\n    const/4 v0, 0x{int(cls != editor)}\n    return v0\n.end method")
        src = src[:match.start()] + replacement + src[match.end():]
    changes[path] = src
    print(path, len(signatures))
for path, src in changes.items():
    path.write_text(src)
