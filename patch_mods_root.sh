#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="app/src/main/java/dev/voxelith/launcher"

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/ui/VoxelithRoot.kt")
s = p.read_text()

old = '''                    ModsScreen(
                        instanceId = instanceId,
                        minecraftVersion = version
                    )'''

new = '''                    ModsScreen(
                        context = context,
                        instanceId = instanceId
                    )'''

if old not in s:
    raise SystemExit("[ERROR] Старый вызов ModsScreen не найден")

p.write_text(s.replace(old, new))
print("[OK] VoxelithRoot.kt: ModsScreen call fixed")
PY

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt")
s = p.read_text()

old = "    val scope = rememberCoroutineScope()\n"
if old in s:
    s = s.replace(old, "", 1)
    p.write_text(s)
    print("[OK] Removed unused scope from ModsScreen")
else:
    print("[INFO] Unused scope declaration already absent")
PY

echo
echo "=== BUILD ==="
gradle assembleDebug
