#!/data/data/com.termux/files/usr/bin/bash
set -e

MOD="app/src/main/java/dev/voxelith/launcher/mods/Mod.kt"
SCREEN="app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt"

echo "[1/3] Restoring ModSource..."

if ! grep -qE 'enum class ModSource|sealed class ModSource' "$MOD"; then
    python3 - "$MOD" <<'PY'
from pathlib import Path
p = Path(__import__("sys").argv[1])
s = p.read_text()

# Insert before the first data class.
marker = "data class Mod("
enum_text = """enum class ModSource {
    MODRINTH
}

"""

if marker in s:
    s = s.replace(marker, enum_text + marker, 1)
else:
    s = enum_text + s

p.write_text(s)
PY
fi

echo "[2/3] Removing obsolete calculateBottomPadding..."

python3 - "$SCREEN" <<'PY'
from pathlib import Path
p = Path(__import__("sys").argv[1])
s = p.read_text()

# Remove the invalid import.
s = s.replace(
    "import androidx.compose.foundation.layout.calculateBottomPadding\n",
    ""
)

# Remove calls left from the old bottom-inset implementation.
s = s.replace("calculateBottomPadding()", "0.dp")

p.write_text(s)
PY

echo "[3/3] Checking source..."

grep -qE 'enum class ModSource|sealed class ModSource' "$MOD" \
    || { echo "[FAIL] ModSource still missing"; exit 1; }

if grep -q "calculateBottomPadding" "$SCREEN"; then
    echo "[FAIL] calculateBottomPadding still present"
    exit 1
fi

echo "[OK] ModSource restored"
echo "[OK] obsolete bottom padding removed"
echo
echo "=== Gradle build ==="

gradle assembleDebug
