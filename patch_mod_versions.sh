#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="app/src/main/java/dev/voxelith/launcher"

echo "=== 1. Проверяем ModRepository ==="

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt")
s = p.read_text()

# gameVersions уже должен быть частью контракта.
if "fun gameVersions()" not in s:
    marker = """interface ModRepository {
"""
    if marker not in s:
        raise SystemExit("[ERROR] Не найден interface ModRepository")

    s = s.replace(
        marker,
        """interface ModRepository {
    fun gameVersions(): List<String>
""",
        1
    )
    p.write_text(s)
    print("[OK] gameVersions() добавлен в ModRepository")
else:
    print("[OK] gameVersions() уже есть")
PY


echo "=== 2. Исправляем CurseForgeRepository ==="

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/CurseForgeRepository.kt")
s = p.read_text()

if "override fun gameVersions()" not in s:
    # Вставляем метод перед последней закрывающей скобкой класса.
    pos = s.rfind("}")
    if pos == -1:
        raise SystemExit("[ERROR] Не найден конец CurseForgeRepository")

    method = """
    override fun gameVersions(): List<String> = emptyList()

"""
    s = s[:pos] + method + s[pos:]
    p.write_text(s)
    print("[OK] CurseForgeRepository теперь реализует gameVersions()")
else:
    print("[OK] CurseForgeRepository уже реализует gameVersions()")
PY


echo "=== 3. Добавляем получение версий Minecraft в ModrinthRepository ==="

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt")
s = p.read_text()

if "override fun gameVersions()" not in s:
    marker = """    override fun search(
"""
    if marker not in s:
        raise SystemExit("[ERROR] Не найден метод search() в ModrinthRepository")

    method = """    override fun gameVersions(): List<String> {
        val root = getJson("$API/tag/game_version")
        if (!root.isJsonArray) return emptyList()

        return root.asJsonArray
            .mapNotNull { raw ->
                raw.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.string("version")
            }
            .filter { it.isNotBlank() }
            .distinct()
    }

"""

    s = s.replace(marker, method + marker, 1)
    p.write_text(s)
    print("[OK] ModrinthRepository.gameVersions() добавлен")
else:
    print("[OK] ModrinthRepository.gameVersions() уже есть")
PY


echo "=== 4. Убираем ненужный !! в ModsScreen ==="

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt")
s = p.read_text()

old = "!!"
count = s.count(old)

# Убираем только типичный случай, который сейчас сообщает компилятор:
# значение уже доказано non-null.
s2 = s.replace("selectedVersion!!", "selectedVersion")

if s2 != s:
    p.write_text(s2)
    print("[OK] selectedVersion!! -> selectedVersion")
else:
    print("[INFO] selectedVersion!! не найден; предупреждение не критично")
PY


echo
echo "=== BUILD ==="
./gradlew assembleDebug
