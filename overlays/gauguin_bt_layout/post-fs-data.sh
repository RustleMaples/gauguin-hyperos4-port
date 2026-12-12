#!/system/bin/sh
set -eu
export PATH=/system/bin:/system/xbin
exec >"${0%/*}/boot.log" 2>&1
case "$(getprop ro.product.vendor.device)" in gauguin|gauguinpro) ;; *) exit 0 ;; esac
[ "$(getprop ro.build.version.incremental)" = OS4.0.2.0.XNKCNXM ] || exit 0
src=/apex/com.android.bt
tmp=/mnt/gauguin-bt-layout
[ -d "$src/app" ] && [ ! -e "$src/priv-app" ] || exit 0
[ "$(sha256sum /system/apex/com.android.bt.apex | cut -d' ' -f1)" = 5e6b39c9b65f69fb9cc079e4b59a3410dc0d56876c40a62721dcc5511ab561b7 ] || exit 0
[ "$(sha256sum "$src"/app/*/Bluetooth.apk | cut -d' ' -f1)" = 63c452dc15a76bf49c874ee390c012aa482883461a01cd2c7442854b6326fe0c ]
mkdir "$tmp"
mount -t tmpfs -o mode=0755 tmpfs "$tmp"
chcon u:object_r:system_file:s0 "$tmp"
for d in etc javalib lib64 priv-app; do
 mkdir "$tmp/$d"
 orig=$d
 if [ "$d" = priv-app ];then orig=app;fi
 mount --bind "$src/$orig" "$tmp/$d"
done
touch "$tmp/apex_manifest.pb"
mount --bind "$src/apex_manifest.pb" "$tmp/apex_manifest.pb"
mount -o remount,ro "$tmp"
ls -lZ "$tmp"
mount --rbind "$tmp" "$src"
echo "Bluetooth layout active"
