#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="app/src/main/java/dev/voxelith/launcher"

python - <<'PY'
from pathlib import Path

# ============================================================
# ModRepository.kt
# ============================================================
p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt")
s = p.read_text()

needle = """interface ModRepository {
"""

replacement = """interface ModRepository {
    fun gameVersions(): List<String>

"""

if "fun gameVersions(): List<String>" not in s:
    if needle not in s:
        raise SystemExit("[ERROR] Не найден interface ModRepository")
    s = s.replace(needle, replacement, 1)
    p.write_text(s)
    print("[OK] ModRepository: добавлен gameVersions()")
else:
    print("[INFO] ModRepository: gameVersions() уже есть")


# ============================================================
# ModrinthRepository.kt
# ============================================================
p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt")
s = p.read_text()

marker = """    override fun search(
"""

method = """    override fun gameVersions(): List<String> {
        val root = getJson("$API/tag/game_version")

        if (!root.isJsonArray) {
            return emptyList()
        }

        return root.asJsonArray
            .mapNotNull { raw ->
                if (!raw.isJsonObject) return@mapNotNull null

                val obj = raw.asJsonObject
                val version = obj.string("version") ?: return@mapNotNull null

                val type = obj.string("version_type")
                if (type == null || type.equals("release", ignoreCase = true)) {
                    version
                } else {
                    null
                }
            }
    }

"""

if "override fun gameVersions()" not in s:
    if marker not in s:
        raise SystemExit("[ERROR] Не найден override fun search()")
    s = s.replace(marker, method + marker, 1)
    p.write_text(s)
    print("[OK] ModrinthRepository: добавлен запрос списка Minecraft-версий")
else:
    print("[INFO] ModrinthRepository: gameVersions() уже есть")

PY

echo
echo "=== CHECK ==="
grep -n "gameVersions" \
    app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt \
    app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt

echo
echo "=== BUILD ==="
./gradlew assembleDebug
