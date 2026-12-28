#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ROOT="${VOXELITH_ROOT:-$HOME/voxelith}"
SRC="$ROOT/reference-sources"

cd "$ROOT"

echo "=== Voxelith reference source sync ==="

mkdir -p "$SRC"

clone_or_update() {
    local name="$1"
    local url="$2"

    echo
    echo ">>> $name"

    if [ -d "$SRC/$name/.git" ]; then
        git -C "$SRC/$name" fetch --all --tags --prune
        git -C "$SRC/$name" pull --ff-only || true
    else
        rm -rf "$SRC/$name"
        git clone --recursive "$url" "$SRC/$name"
    fi
}

# PojavLauncher core
clone_or_update \
    "PojavLauncher" \
    "https://github.com/PojavLauncherTeam/PojavLauncher.git"

# Zalith Launcher 2
clone_or_update \
    "ZalithLauncher2" \
    "https://github.com/ZalithLauncher/ZalithLauncher2.git"

# Amethyst / modern Pojav-derived implementation
clone_or_update \
    "Amethyst-Android" \
    "https://github.com/AngelAuraMC/Amethyst-Android.git"

echo
echo "=== repositories ==="

for d in "$SRC"/*; do
    [ -d "$d/.git" ] || continue

    echo
    echo "[$(basename "$d")]"
    git -C "$d" rev-parse --short HEAD
    git -C "$d" log -1 --format='%ci %s'
done

echo
echo "=== locating native/JVM bridge code ==="

grep -RIl \
    -E 'getJavaVMPointer|jObjectToString|launchJVM|pojav_environ|JLI_Launch' \
    "$SRC" \
    --include='*.java' \
    --include='*.kt' \
    --include='*.c' \
    --include='*.cpp' \
    --include='*.h' \
    2>/dev/null \
    | sort > "$SRC/bridge-files.txt" || true

cat "$SRC/bridge-files.txt"

echo
echo "=== locating launch/environment code ==="

grep -RIl \
    -E 'DALVIK_JAVAVM|DALVIK_APPLICATION|LD_LIBRARY_PATH|POJAV_NATIVEDIR|JAVA_HOME|setupBridgeWindow' \
    "$SRC" \
    --include='*.java' \
    --include='*.kt' \
    --include='*.c' \
    --include='*.cpp' \
    --include='*.h' \
    2>/dev/null \
    | sort > "$SRC/launch-files.txt" || true

cat "$SRC/launch-files.txt"

echo
echo "=== locating native sources ==="

find "$SRC" \
    -type f \
    \( \
        -name '*.c' \
        -o -name '*.cc' \
        -o -name '*.cpp' \
        -o -name '*.h' \
        -o -name '*.hpp' \
    \) \
    | grep -Ei \
        'pojav|jre|jvm|bridge|launcher|exit|awt|dlopen|linker' \
    | sort > "$SRC/native-files.txt" || true

cat "$SRC/native-files.txt"

echo
echo "=== creating compact reports ==="

REPORT="$SRC/VOXELITH_PORT_REPORT.txt"

{
    echo "Voxelith Pojav/Zalith/Amethyst port audit"
    echo
    echo "Generated: $(date)"
    echo
    echo "========================================"
    echo "COMMITS"
    echo "========================================"

    for d in "$SRC"/*; do
        [ -d "$d/.git" ] || continue
        echo
        echo "[$(basename "$d")]"
        git -C "$d" rev-parse HEAD
        git -C "$d" log -1 --format='%ci %s'
    done

    echo
    echo "========================================"
    echo "BRIDGE FILES"
    echo "========================================"
    cat "$SRC/bridge-files.txt" 2>/dev/null || true

    echo
    echo "========================================"
    echo "LAUNCH FILES"
    echo "========================================"
    cat "$SRC/launch-files.txt" 2>/dev/null || true

    echo
    echo "========================================"
    echo "NATIVE FILES"
    echo "========================================"
    cat "$SRC/native-files.txt" 2>/dev/null || true

    echo
    echo "========================================"
    echo "LOCAL VOXELITH BRIDGE"
    echo "========================================"

    find "$ROOT/app/src/main/java" \
        -type f \
        \( -name '*.java' -o -name '*.kt' \) \
        -print \
        | grep -Ei \
            'ZLBridge|VMLauncher|GameActivity|LaunchService|RuntimeManager' \
        | sort

    echo
    echo "========================================"
    echo "LOCAL NATIVE LIBRARIES"
    echo "========================================"

    find "$ROOT/app/src/main/jniLibs" \
        -type f \
        -name '*.so' \
        -exec sh -c '
            echo
            echo "FILE: $1"
            file "$1"
            sha256sum "$1"
        ' sh {} \;

} > "$REPORT"

echo
echo "[OK] Audit complete"
echo
echo "Sources:"
echo "  $SRC"
echo
echo "Report:"
echo "  $REPORT"
echo
echo "Bridge files:"
echo "  $SRC/bridge-files.txt"
echo
echo "Launch files:"
echo "  $SRC/launch-files.txt"
echo
echo "Native files:"
echo "  $SRC/native-files.txt"
