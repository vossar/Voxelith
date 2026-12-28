#!/data/data/com.termux/files/usr/bin/bash
set -e

ROOT="app/src/main/java/dev/voxelith/launcher"
REPO="$ROOT/mods/ModRepository.kt"
MODRINTH="$ROOT/mods/ModrinthRepository.kt"

echo "[1/3] Adding gameVersions() to ModRepository..."

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModRepository.kt")
s = p.read_text()

if "fun gameVersions()" not in s:
    marker = """interface ModRepository {
"""
    if marker not in s:
        raise SystemExit("[ERROR] ModRepository interface not found")

    s = s.replace(
        marker,
        """interface ModRepository {
    fun gameVersions(): List<String>

""",
        1
    )

    p.write_text(s)
    print("[OK] ModRepository.gameVersions() added")
else:
    print("[OK] gameVersions() already exists")
PY


echo "[2/3] Implementing Modrinth game-version API..."

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt")
s = p.read_text()

if "override fun gameVersions()" not in s:
    marker = """    override fun search(
"""

    if marker not in s:
        raise SystemExit("[ERROR] search() not found in ModrinthRepository")

    method = """    override fun gameVersions(): List<String> {
        val root = getJson("$API/tag/game_version")

        if (!root.isJsonArray) {
            return emptyList()
        }

        return root.asJsonArray
            .mapNotNull { element ->
                if (!element.isJsonObject) {
                    return@mapNotNull null
                }

                element.asJsonObject.string("version")
            }
            .filter { it.isNotBlank() }
            .distinct()
    }

"""

    s = s.replace(marker, method + marker, 1)

    p.write_text(s)
    print("[OK] Modrinth gameVersions() implemented")
else:
    print("[OK] Modrinth gameVersions() already exists")
PY


echo "[3/3] Fixing version selection behavior..."

python - <<'PY'
from pathlib import Path

p = Path("app/src/main/java/dev/voxelith/launcher/mods/ModrinthRepository.kt")
s = p.read_text()

old = """            val version = minecraftVersion?.takeIf { mcVersions.contains(it) }
                ?: mcVersions.firstOrNull()
                ?: ""
"""

new = """            val version = minecraftVersion?.takeIf { mcVersions.contains(it) }
                ?: ""
"""

if old in s:
    s = s.replace(old, new, 1)
    p.write_text(s)
    print("[OK] Search results no longer silently fall back to another Minecraft version")
else:
    print("[INFO] Version fallback already removed")
PY


echo
echo "=== CHECKING ==="

grep -n \
    "gameVersions\\|selectedVersion\\|minecraftVersion" \
    "$REPO" "$MODRINTH" \
    | head -80

echo
echo "=== BUILD ==="

./gradlew assembleDebug
