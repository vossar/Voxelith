package dev.voxelith.launcher.mods

import com.google.gson.JsonParser
import java.io.File
import java.util.zip.ZipFile

/** Моды, эмулирующие фиксированный конвейер: SFPEW с ними выключается (как detectFpeEmulatorMods в ZL2). */
object FpeMods {
    private val IDS = setOf("angelica", "actinium")

    /** Есть ли включённый мод с таким id. */
    fun has(dir: File, id: String): Boolean =
        dir.listFiles()?.any { f -> f.isFile && f.name.endsWith(".jar", true) && modId(f) == id } == true

    fun detect(dir: File): Boolean =
        dir.listFiles()?.any { f ->
            f.isFile && (f.name.endsWith(".jar", true) || f.name.endsWith(".zip", true)) && modId(f) in IDS
        } == true

    // порядок как у ZL2: mcmod.info, mods.toml, neoforge.mods.toml, fabric, quilt
    private fun modId(file: File): String? = runCatching {
        ZipFile(file).use { zip ->
            fun text(name: String): String? =
                zip.getEntry(name)?.let { e -> zip.getInputStream(e).bufferedReader().use { it.readText() } }

            fun forgeOld(): String? = runCatching {
                val root = JsonParser.parseString(text("mcmod.info")!!)
                val list = if (root.isJsonArray) root.asJsonArray else root.asJsonObject.getAsJsonArray("modList")
                list.get(0).asJsonObject.get("modid").asString
            }.getOrNull()

            fun toml(name: String): String? = text(name)
                ?.substringAfter("[[mods]]", "")
                ?.let { Regex("""(?m)^\s*modId\s*=\s*["']([^"']+)["']""").find(it)?.groupValues?.get(1) }

            fun fabric(): String? = runCatching {
                JsonParser.parseString(text("fabric.mod.json")!!).asJsonObject.get("id").asString
            }.getOrNull()

            fun quilt(): String? = runCatching {
                JsonParser.parseString(text("quilt.mod.json")!!).asJsonObject
                    .getAsJsonObject("quilt_loader").get("id").asString
            }.getOrNull()

            forgeOld() ?: toml("META-INF/mods.toml") ?: toml("META-INF/neoforge.mods.toml") ?: fabric() ?: quilt()
        }
    }.getOrNull()
}
