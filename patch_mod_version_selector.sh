#!/data/data/com.termux/files/usr/bin/bash
set -e

REPO="app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt"
MODRINTH="app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt"
SCREEN="app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt"

python - <<'PY'
from pathlib import Path

# ------------------------------------------------------------
# ModRepository.kt
# ------------------------------------------------------------

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt")
s = p.read_text()

if "fun gameVersions()" not in s:
    marker = """interface ModRepository {

"""
    if marker not in s:
        raise SystemExit("[ERROR] Не найден интерфейс ModRepository")

    s = s.replace(
        marker,
        """interface ModRepository {

    fun gameVersions(): List<String>

""",
        1
    )

    p.write_text(s)
    print("[OK] ModRepository: gameVersions() added")
else:
    print("[INFO] ModRepository: gameVersions() already exists")


# ------------------------------------------------------------
# ModrinthRepository.kt
# ------------------------------------------------------------

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt")
s = p.read_text()

if "override fun gameVersions()" not in s:
    marker = """    override fun search(
"""

    if marker not in s:
        raise SystemExit("[ERROR] Не найден override fun search в ModrinthRepository")

    method = """    override fun gameVersions(): List<String> {
        val root = getJson("$API/tag/game_version")

        if (!root.isJsonArray) {
            return emptyList()
        }

        return root.asJsonArray
            .mapNotNull { raw ->
                if (!raw.isJsonObject) {
                    return@mapNotNull null
                }

                raw.asJsonObject
                    .string("version")
                    ?.takeIf { it.isNotBlank() }
            }
            .distinct()
    }

"""

    s = s.replace(marker, method + marker, 1)

    p.write_text(s)
    print("[OK] ModrinthRepository: gameVersions() implemented")
else:
    print("[INFO] ModrinthRepository: gameVersions() already exists")


# ------------------------------------------------------------
# ModsScreen.kt
# ------------------------------------------------------------

p = Path("app/src/main/java/dev/voxelith/launcher/ui/screens/ModsScreen.kt")
s = p.read_text()

old = """            if (loaded.isNotEmpty()) {
                if (selectedVersion.isBlank()) {
                    selectedVersion = loaded.first()
                }
            } else {
                error =
                    "Modrinth не вернул версии Minecraft"
            }
"""

new = """            if (loaded.isEmpty()) {
                error =
                    "Modrinth не вернул версии Minecraft"
            }
"""

if old in s:
    s = s.replace(old, new, 1)
    print("[OK] Автоматический выбор первой версии отключён")
elif "selectedVersion = loaded.first()" in s:
    raise SystemExit(
        "[ERROR] Найден автоматический выбор версии, но формат блока отличается. "
        "Не изменяю ModsScreen вслепую."
    )
else:
    print("[INFO] Автоматический выбор первой версии уже отсутствует")

p.write_text(s)

PY

echo
echo "=== CHECK ==="

grep -n \
    "gameVersions\|selectedVersion = loaded.first\|repository.gameVersions" \
    "$REPO" "$MODRINTH" "$SCREEN" || true

echo
echo "=== BUILD ==="

./gradlew assembleDebug
