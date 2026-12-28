#!/data/data/com.termux/files/usr/bin/bash

ROOT="$HOME/voxelith"

echo "=============================="
echo " Voxelith native launch scan"
echo "=============================="

echo
echo "=== LAUNCHSERVICE ==="
grep -nE \
'ProcessBuilder|pb\.start|Runtime\.getRuntime|start\(|runGame|VMLauncher|ZLBridge|Surface|renderer|javaArgs|cmd' \
"$ROOT/app/src/main/java/dev/voxelith/launcher/LaunchService.kt" 2>/dev/null || true

echo
echo "=== MAIN ACTIVITY ==="
grep -RniE \
'SurfaceView|SurfaceHolder|SurfaceTexture|AndroidView|Game|LaunchService|startService|launch|runGame' \
"$ROOT/app/src/main/java/dev/voxelith/launcher/MainActivity.kt" \
"$ROOT/app/src/main/java/dev/voxelith/launcher"/*.kt \
2>/dev/null | head -250

echo
echo "=== UI SCREENS ==="
grep -RniE \
'SurfaceView|SurfaceHolder|AndroidView|Game|LaunchService|launch|renderer' \
"$ROOT/app/src/main/java/dev/voxelith/launcher/ui" \
2>/dev/null | head -300

echo
echo "=== ZLBRIDGE ==="
grep -nE \
'static|System\.load|NativeLibraryLoader|native |setupBridgeWindow|setLdLibraryPath|setupExitMethod|chdir|dlopen' \
"$ROOT/app/src/main/java/com/movtery/zalithlauncher/bridge/ZLBridge.java" \
2>/dev/null

echo
echo "=== VMLAUNCHER ==="
cat "$ROOT/app/src/main/java/com/oracle/dalvik/VMLauncher.java"

echo
echo "=== NATIVE ZLBRIDGE EXPORTS ==="
grep -RniE \
'Java_com_movtery_zalithlauncher_bridge_ZLBridge_' \
"$HOME/voxelith-work/renderers/ZalithLauncher2/ZalithLauncher/src/main/jni" \
2>/dev/null

echo
echo "=== NATIVE VMLAUNCHER ==="
grep -nE \
'Java_com_oracle_dalvik_VMLauncher_launchJVM|launchJVM\(|convert_to_char_array' \
"$HOME/voxelith-work/renderers/ZalithLauncher2/ZalithLauncher/src/main/jni/jre_launcher.c" \
2>/dev/null

echo
echo "=== PROJECT STRUCTURE ==="
find "$ROOT/app/src/main/java/dev/voxelith/launcher" \
-maxdepth 3 -type f | sort

echo
echo "=============================="
echo " SCAN COMPLETE"
echo "=============================="
