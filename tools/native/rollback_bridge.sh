#!/data/data/com.termux/files/usr/bin/bash
# Откат замены нативного моста (.bak98): возвращает библиотеки и Kotlin.
cd ~/voxelith || exit 1
J=app/src/main/jniLibs/arm64-v8a; S=app/src/main/java/dev/voxelith/launcher
for n in libpojavexec libexithook libdriver_helper liblinkerhook libbytehook; do cp -f bak/$n.so.bak98 $J/$n.so || exit 1; done
[ -f bak/libvxturnip.so.bak98 ] && cp -f bak/libvxturnip.so.bak98 $J/libvxturnip.so
cp -f bak/GameActivity.kt.bak98 $S/GameActivity.kt && cp -f bak/VxTurnip.kt.bak98 $S/runtime/VxTurnip.kt
echo ROLLBACK_OK: теперь gradle assembleDebug -q
