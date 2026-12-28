#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="$HOME/voxelith"
ZL="$HOME/voxelith-work/renderers/ZalithLauncher2/ZalithLauncher/src/main/jni"

echo "=== 1. Native API ==="

grep -q 'Java_com_oracle_dalvik_VMLauncher_launchJVM' "$ZL/jre_launcher.c"
echo "[OK] VMLauncher.launchJVM"

grep -q 'Java_com_movtery_zalithlauncher_bridge_ZLBridge_setupBridgeWindow' "$ZL/egl_bridge.c"
echo "[OK] setupBridgeWindow"

grep -q 'Java_com_movtery_zalithlauncher_bridge_ZLBridge_setLdLibraryPath' "$ZL/utils.c"
echo "[OK] setLdLibraryPath"

grep -q 'Java_com_movtery_zalithlauncher_bridge_ZLBridge_chdir' "$ZL/utils.c"
echo "[OK] chdir"

echo
echo "=== 2. VMLauncher.java ==="

mkdir -p "$ROOT/app/src/main/java/com/oracle/dalvik"

cat > "$ROOT/app/src/main/java/com/oracle/dalvik/VMLauncher.java" <<'JAVA'
package com.oracle.dalvik;

public final class VMLauncher {
    private VMLauncher() {}

    public static native int launchJVM(String[] args);
}
JAVA

echo "[OK] VMLauncher.java"

echo
echo "=== 3. ZLBridge logging ==="

ZLBRIDGE="$ROOT/app/src/main/java/com/movtery/zalithlauncher/bridge/ZLBridge.java"

if [ ! -f "$ZLBRIDGE" ]; then
    echo "[ERROR] ZLBridge.java отсутствует"
    exit 1
fi

cp "$ZLBRIDGE" "$ZLBRIDGE.backup"

python3 - "$ZLBRIDGE" <<'PY2'
from pathlib import Path
import sys

p = Path(sys.argv[1])
s = p.read_text()

if "VoxelithJNI" in s:
    print("[OK] VoxelithJNI logging already exists")
    raise SystemExit

old = """static {
        NativeLibraryLoader.loadExitHookLib();
        NativeLibraryLoader.loadPojavLib();
        NativeLibraryLoader.loadPojavAWTLib();
    }"""

new = """static {
        android.util.Log.i("VoxelithJNI", "loading exithook");
        NativeLibraryLoader.loadExitHookLib();

        android.util.Log.i("VoxelithJNI", "loading pojavexec");
        NativeLibraryLoader.loadPojavLib();

        android.util.Log.i("VoxelithJNI", "loading pojavexec_awt");
        NativeLibraryLoader.loadPojavAWTLib();

        android.util.Log.i("VoxelithJNI", "native libraries loaded");
    }"""

if old not in s:
    print("[WARN] Статический блок отличается от ожидаемого.")
    print("Файл сохранён в backup, ничего в нём не меняем.")
    raise SystemExit(0)

p.write_text(s.replace(old, new))
print("[OK] VoxelithJNI logging added")
PY2

echo
echo "=== 4. Native libraries ==="

for f in \
    libbytehook.so \
    libdriver_helper.so \
    libexithook.so \
    libpojavexec.so \
    libpojavexec_awt.so
do
    test -f "$ROOT/app/src/main/jniLibs/arm64-v8a/$f"
    echo "[OK] $f"
done

echo
echo "=== 5. Native symbol ==="

if command -v readelf >/dev/null 2>&1; then
    readelf -Ws \
        "$ROOT/app/src/main/jniLibs/arm64-v8a/libpojavexec.so" 2>/dev/null |
        grep 'Java_com_oracle_dalvik_VMLauncher_launchJVM' &&
        echo "[OK] JNI symbol exported" ||
        echo "[WARN] readelf не нашёл symbol"
fi

echo
echo "=== 6. LaunchService backup ==="

cp \
    "$ROOT/app/src/main/java/dev/voxelith/launcher/LaunchService.kt" \
    "$ROOT/LaunchService.before-native-jvm.kt"

echo "[OK] LaunchService backup"

echo
echo "================================"
echo " PREPARE NATIVE JVM: OK"
echo "================================"
