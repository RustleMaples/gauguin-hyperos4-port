"""Patch PackageManagerServiceUtils.smali in apktool-decoded services.jar for CorePatch."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1])
matches = list(root.glob("smali*/com/android/server/pm/PackageManagerServiceUtils.smali"))
if len(matches) != 1:
    raise FileNotFoundError(f"Expected 1 PackageManagerServiceUtils.smali, found {matches}")

path = matches[0]
src = path.read_text(encoding="utf-8")

patches = [
    ("compareSignatures(Landroid/content/pm/SigningDetails;Landroid/content/pm/SigningDetails;)I", "0x0"),
    ("compareSignatureArrays([Landroid/content/pm/Signature;[Landroid/content/pm/Signature;)I", "0x0"),
    ("comparePackageSignatures(Lcom/android/server/pm/PackageSetting;Landroid/content/pm/SigningDetails;)Z", "0x1"),
    ("matchSignaturesCompat(Ljava/lang/String;Lcom/android/server/pm/PackageSignatures;Landroid/content/pm/SigningDetails;)Z", "0x1"),
    ("matchSignatureInSystem(Ljava/lang/String;Landroid/content/pm/SigningDetails;Lcom/android/server/pm/PackageSetting;)Z", "0x1"),
    ("verifySignatures(Lcom/android/server/pm/PackageSetting;Lcom/android/server/pm/SharedUserSetting;Lcom/android/server/pm/PackageSetting;Landroid/content/pm/SigningDetails;ZZZ)Z", "0x0"),
    ("checkDowngrade(JI[Ljava/lang/String;[ILandroid/content/pm/PackageInfoLite;)V", None),
    ("checkDowngrade(Lcom/android/server/pm/PackageSetting;Landroid/content/pm/PackageInfoLite;)V", None),
    ("checkDowngrade(Lcom/android/server/pm/pkg/AndroidPackage;Landroid/content/pm/PackageInfoLite;)V", None),
]

for sig, ret_val in patches:
    pattern = rf"(?ms)^(\.method [^\n]* {re.escape(sig)}\n)(.*?)^\.end method$"
    found = list(re.finditer(pattern, src))
    if len(found) != 1:
        raise ValueError(f"Expected 1 match for {sig}, found {len(found)}")
    m = found[0]
    body = m[2]
    prefix = re.split(r"(?m)^    (?:\.line |:|[a-z])", body, maxsplit=1)[0]
    if ret_val is None:
        prefix = re.sub(r"\.(locals|registers) \d+", ".locals 0", prefix, count=1)
        new_body = "\n    return-void\n.end method"
    else:
        prefix = re.sub(r"\.(locals|registers) \d+", ".locals 1", prefix, count=1)
        new_body = f"\n    const/4 v0, {ret_val}\n    return v0\n.end method"
    replacement = m[1] + prefix.rstrip() + new_body
    src = src[:m.start()] + replacement + src[m.end():]
    print(f"Patched: {sig} -> {ret_val if ret_val is not None else 'void'}")

path.write_text(src, encoding="utf-8", newline="\n")
print("Saved:", path)
