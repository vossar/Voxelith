#!/data/data/com.termux/files/usr/bin/bash
set -e

FILE="app/src/main/java/dev/voxelith/launcher/ui/VoxelithRoot.kt"

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/ui/VoxelithRoot.kt")
s = p.read_text()

# Добавляем LocalContext import
if "import androidx.compose.ui.platform.LocalContext" not in s:
    marker = "import androidx.compose.runtime.setValue"
    if marker not in s:
        raise SystemExit("[ERROR] Не найден import compose runtime")
    s = s.replace(
        marker,
        marker + "\nimport androidx.compose.ui.platform.LocalContext",
        1
    )

# Получаем Android Context внутри VoxelithRoot
needle = """    var page by remember {
        mutableStateOf(VoxelithPage.HOME)
    }
"""

replacement = """    val context = LocalContext.current

    var page by remember {
        mutableStateOf(VoxelithPage.HOME)
    }
"""

if needle in s and "val context = LocalContext.current" not in s:
    s = s.replace(needle, replacement, 1)
elif "val context = LocalContext.current" not in s:
    raise SystemExit("[ERROR] Не найден блок page state")

p.write_text(s)
print("[OK] LocalContext добавлен в VoxelithRoot")
PY

echo
echo "=== CHECK ==="
grep -n "LocalContext\|val context\|ModsScreen" "$FILE"

echo
echo "=== BUILD ==="
./gradlew assembleDebug
