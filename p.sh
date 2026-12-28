#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="${VOXELITH_ROOT:-$HOME/voxelith}"
cd "$ROOT"

JAVA="app/src/main/java/dev/voxelith/launcher/GameActivity.kt"
BRIDGE="app/src/main/java/com/movtery/zalithlauncher/bridge/ZLBridge.java"
VM="app/src/main/java/com/oracle/dalvik/VMLauncher.java"
MANIFEST="app/src/main/AndroidManifest.xml"
BUILD="app/build.gradle"

STAMP="$(date +%Y%m%d_%H%M%S)"
BACKUP="voxelith-full-patch-backup-$STAMP"
mkdir -p "$BACKUP"

backup() {
  local f="$1"
  mkdir -p "$BACKUP/$(dirname "$f")"
  cp -a "$f" "$BACKUP/$f"
}

for f in "$JAVA" "$BRIDGE" "$VM" "$MANIFEST" "$BUILD"; do
  [ -f "$f" ] || { echo "[FAIL] Missing: $f"; exit 1; }
  backup "$f"
done

rollback() {
  echo
  echo "[FAIL] Patch failed. Restoring backup..."
  for f in "$JAVA" "$BRIDGE" "$VM" "$MANIFEST" "$BUILD"; do
    cp -af "$BACKUP/$f" "$f"
  done
  echo "[OK] Restored: $BACKUP"
}
trap rollback ERR

cp -a "$JAVA" "$BACKUP/GameActivity.before.patch.kt"

python3 - "$JAVA" <<'PY'
from pathlib import Path
import re, sys
p=Path(sys.argv[1])
s=p.read_text()

# 1. Keep Prefs initialization.
if 'Prefs.init(this)' not in s:
    s=s.replace('super.onCreate(savedInstanceState)\n', 'super.onCreate(savedInstanceState)\n\n        Prefs.init(this)\n', 1)

# 2. Restore VM/application bridge values, but DO NOT call setLdLibraryPath().
s=s.replace('''            // Native VM/application bridge is not initialized yet.\n            // Keep these disabled until JNI_OnLoad has registered the\n            // Android VM inside pojav_environ.\n            env["DALVIK_JAVAVM"] = "0"\n            env["DALVIK_APPLICATION"] = "0"\n\n            uiStatus("ENV B/D: VM bridges skipped")\n            log("DALVIK_JAVAVM=0")\n            log("DALVIK_APPLICATION=0")''', '''            // Pojav/Zalith native launcher needs the current Android VM and\n            // Application object in its environment before launchJVM().\n            val javaVm = ZLBridge.getJavaVMPointer()\n            if (javaVm == 0L) {\n                throw IllegalStateException("getJavaVMPointer() returned 0")\n            }\n            val applicationObject = ZLBridge.jObjectToString(applicationContext)\n            env["DALVIK_JAVAVM"] = javaVm.toString()\n            env["DALVIK_APPLICATION"] = applicationObject\n            log("DALVIK_JAVAVM=$javaVm")\n            log("DALVIK_APPLICATION=$applicationObject")''')

# 3. Keep setenv, but never reintroduce the known crashing native linker call.
if 'ZLBridge.setLdLibraryPath(libraryPath)' in s:
    s=s.replace('ZLBridge.setLdLibraryPath(libraryPath)', '/* intentionally omitted: Java-side LD_LIBRARY_PATH is already set */')

# 4. Restore native renderer dlopen from the old ZL2-compatible block.
old='''            /*\n             * TEMPORARY DIAGNOSTIC:\n             * GL4ES native dlopen intentionally skipped.\n             * rendererPath is preserved because later launch code uses it.\n             */\n            log("RENDERER_DLOPEN_SKIPPED")\n            log("========== RENDERER TEST END ==========")'''
new='''            if (!ZLBridge.dlopen(rendererPath)) {\n                throw IllegalStateException("renderer dlopen failed: $rendererPath")\n            }\n            log("RENDERER_DLOPEN_OK=$rendererPath")\n            log("========== RENDERER TEST END ==========")'''
s=s.replace(old,new)

# 5. Restore setupBridgeWindow immediately before JVM launch preparation.
old='''            uiStatus("4/5 bridge SKIPPED")\n            log("========== BRIDGE TEST ==========")\n            log("SETUP_BRIDGE_WINDOW_SKIPPED")\n            log("SURFACE=$surface")\n            log("========== BRIDGE TEST END ==========")'''
new='''            uiStatus("4/5 setupBridgeWindow...")\n            ZLBridge.setupBridgeWindow(surface)\n            uiStatus("4/5 bridge OK")\n            log("========== BRIDGE TEST ==========")\n            log("SETUP_BRIDGE_WINDOW_OK")\n            log("SURFACE=$surface")\n            log("========== BRIDGE TEST END ==========")'''
s=s.replace(old,new)

# 6. Surface lifecycle: don't repeatedly re-enter native setup, but release on destroy.
s=s.replace('''        // Bridge window is intentionally disabled while JVM launch is being\n        // stabilized. Calling setupBridgeWindow here can re-enter native\n        // GLFW/Surface code from the Android UI callback.\n        if (launched) {\n            log("SURFACE_CHANGED bridge skipped ${width}x${height}")\n        }''', '''        if (launched) {\n            log("SURFACE_CHANGED ${width}x${height}")\n        }''')
s=s.replace('''        // Keep native bridge disabled until JVM/GLFW startup is stable.\n        log("SURFACE_DESTROYED bridge release skipped")''', '''        runCatching {\n            ZLBridge.releaseBridgeWindow()\n            log("SURFACE_DESTROYED bridge released")\n        }.onFailure {\n            log("SURFACE_RELEASE_FAILED=${it.stackTraceToString()}")\n        }''')

# 7. Don't use the old diagnostic sleep right before native launch.
s=s.replace('''            Thread.sleep(5000)\n\n            /*\n             * Pojav/ZL2 launch order.''', '''            /*\n             * Pojav/ZL2 launch order.''')

p.write_text(s)
PY

# Verify the resulting source has the intended launch invariants.
grep -q 'DALVIK_JAVAVM.*javaVm' "$JAVA" || { echo '[FAIL] DALVIK_JAVAVM patch missing'; exit 1; }
grep -q 'ZLBridge.dlopen(rendererPath)' "$JAVA" || { echo '[FAIL] renderer dlopen patch missing'; exit 1; }
grep -q 'ZLBridge.setupBridgeWindow(surface)' "$JAVA" || { echo '[FAIL] setupBridgeWindow patch missing'; exit 1; }
grep -q 'code = ZLBridge.launchJVM(argv)' "$JAVA" || { echo '[FAIL] launchJVM call missing'; exit 1; }

# Ensure the obsolete crashing linker call is absent.
if grep -q 'ZLBridge.setLdLibraryPath(libraryPath)' "$JAVA"; then
  echo '[FAIL] setLdLibraryPath call still present'
  exit 1
fi

echo '[OK] Java/native launch patch applied'

echo

echo '=== Native library source check ==='
FOUND_NATIVE=0
for d in \
  "$HOME/voxelith-work/renderers/ZalithLauncher2/ZalithLauncher/src/main/jni" \
  "$ROOT/../voxelith-work/renderers/ZalithLauncher2/ZalithLauncher/src/main/jni"; do
  if [ -d "$d" ]; then
    echo "[OK] Native source: $d"
    FOUND_NATIVE=1
    find "$d" -maxdepth 2 -type f \( -name '*.c' -o -name '*.cpp' -o -name '*.h' \) | sort | sed 's#^#  #'
    break
  fi
done
if [ "$FOUND_NATIVE" = 0 ]; then
  echo '[WARN] Zalith native source tree not found.'
  echo '       Java patch is still valid, but native rebuild cannot be performed here.'
fi

echo
echo '=== Build check ==='
if [ -x ./gradlew ]; then
  ./gradlew :app:compileDebugKotlin --no-daemon
else
  echo '[WARN] ./gradlew not found; skipping Gradle build.'
fi

trap - ERR

echo
echo '=== DONE ==='
echo "Backup: $ROOT/$BACKUP"
echo "Patched: $ROOT/$JAVA"

