#!/data/data/com.termux/files/usr/bin/bash
set -e
cd "$(dirname "$0")"; T=$PWD
SR=$HOME/android-sdk/ndk/25.2.9519653/toolchains/llvm/prebuilt/linux-x86_64/sysroot
ZJ=$T/../../reference-sources/ZalithLauncher2/ZalithLauncher/src/main/jni
O=${VX_OUT:-$HOME/vxnative}
rm -rf "$O"; mkdir -p "$O"
CF="--no-default-config --target=aarch64-linux-android24 --sysroot=$SR -fPIC -O2 -w -DANDROID -DADRENO_POSSIBLE -fstack-protector-strong -I$T -I$T/driver_helper -I$T/linkerhook -I$ZJ"
LF="-shared -fuse-ld=lld --unwindlib=none -Wl,--no-undefined -Wl,-z,max-page-size=16384 -Wl,-z,noexecstack"
echo "== libdriver_helper"
clang $CF $LF -Wl,-soname,libdriver_helper.so -o $O/libdriver_helper.so driver_helper/driver_helper.c driver_helper/nsbypass.c -ldl -llog -landroid -lEGL -lGLESv2
echo "== liblinkerhook"
clang $CF -c linkerhook/linkerns.c -o $O/linkerns.o
clang++ $CF -std=c++17 -fno-exceptions -fno-rtti -nostdinc++ -isystem $SR/usr/include/c++/v1 -c linkerhook/linkerhook.cpp -o $O/linkerhook.o
clang++ $CF $LF -nostdlib++ -Wl,-z,global -Wl,-soname,liblinkerhook.so -o $O/liblinkerhook.so $O/linkerhook.o $O/linkerns.o -llog
echo "== libvxturnip"
clang $CF $LF -Wl,-soname,libvxturnip.so -o $O/libvxturnip.so vxturnip.c -L$O -ldriver_helper -llog
chk() { readelf -Ws --dyn-syms "$1" | awk '$7!="UND"{print $8}' | grep -qx "$2" && echo "OK  $2" || { echo "НЕТ $2 в $1"; exit 1; }; }
chk $O/libdriver_helper.so loadTurnipVulkan
chk $O/libdriver_helper.so linker_ns_load
chk $O/liblinkerhook.so linker_hook_set_handles
chk $O/liblinkerhook.so android_dlopen_ext
chk $O/libvxturnip.so Java_dev_voxelith_launcher_runtime_VxTurnip_load
for f in $O/*.so; do echo "-- $(basename $f) $(stat -c %s $f) байт"; readelf -d $f | grep -E 'NEEDED' | sed 's/.*\[//;s/\]//' | tr '\n' ' '; echo; done
echo BUILD_NATIVE_OK
