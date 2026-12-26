package dev.voxelith.launcher.mods

import android.content.Context
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.loaders.ForgeLikeInstaller
import dev.voxelith.launcher.loaders.LoaderInstaller
import dev.voxelith.launcher.versions.VersionIcons
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File
import java.net.URI
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile

/** Установка сборок Modrinth (.mrpack). Возвращает id готовой версии. */
object MrpackInstaller {
    private val HOSTS = setOf("cdn.modrinth.com", "github.com", "raw.githubusercontent.com", "gitlab.com")
    private val LOADERS = mapOf("fabric-loader" to "fabric", "quilt-loader" to "quilt", "forge" to "forge", "neoforge" to "neoforge")

    private fun inside(root: File, f: File) = f.canonicalPath.startsWith(root.canonicalPath + File.separator)

    fun install(ctx: Context, projectId: String, chosen: FileVer? = null, iconUrl: String? = null, onStatus: (String) -> Unit): String {
        if (projectId.startsWith("cf:")) error("CurseForge-сборки пока не поддерживаются")
        if (!Prefs.versionIsolation) error("Для сборок включите «Изоляцию версий» в настройках")
        onStatus("Поиск файла сборки…")
        val fv = chosen ?: ModrinthBrowse.versions(projectId, null, null).firstOrNull() ?: error("У сборки нет файлов")
        if (!fv.fileName.endsWith(".mrpack", true)) error("Неизвестный формат сборки: ${fv.fileName}")
        val pack = File(ctx.cacheDir, "pack-" + System.nanoTime() + ".mrpack")
        try {
            onStatus("Загрузка сборки…")
            Net.download(fv.url, pack, fv.sha1)
            return installFile(ctx, pack, iconUrl, onStatus)
        } finally {
            pack.delete()
        }
    }

    private fun installFile(ctx: Context, pack: File, iconUrl: String?, onStatus: (String) -> Unit): String =
        ZipFile(pack).use { zip ->
            val idx = zip.getEntry("modrinth.index.json") ?: error("В архиве нет modrinth.index.json")
            val index = JsonParser.parseString(zip.getInputStream(idx).bufferedReader().readText()).asJsonObject
            val deps = index.getAsJsonObject("dependencies") ?: error("В сборке не указаны зависимости")
            val mc = deps.get("minecraft")?.asString ?: error("В сборке не указана версия игры")
            val loaderKey = LOADERS.keys.firstOrNull { deps.has(it) }
            val name = index.get("name")?.asString ?: "сборка"

            onStatus("Версия игры $mc…")
            val item = VersionsRepo.manifest().firstOrNull { it.id == mc }
                ?: error("Версия $mc не найдена в каталоге Mojang")
            if (!VersionsRepo.isInstalled(ctx, mc)) {
                VersionsRepo.download(ctx, item) { _, d, t -> onStatus("Игра $mc: $d / $t") }
            }
            var id = mc
            if (loaderKey != null) {
                val type = LOADERS.getValue(loaderKey)
                val ver = deps.get(loaderKey).asString
                onStatus("Загрузчик $type $ver…")
                id = if (type == "forge" || type == "neoforge")
                    ForgeLikeInstaller.install(ctx, item, type, ver, "") { onStatus(it) }
                else
                    LoaderInstaller.install(ctx, item, type, ver) { onStatus(it) }
            }

            val dir = VersionsRepo.gameDir(ctx, id).also { it.mkdirs() }
            val todo = (index.getAsJsonArray("files") ?: com.google.gson.JsonArray()).map { it.asJsonObject }
                .filter { it.getAsJsonObject("env")?.get("client")?.asString != "unsupported" }
            val total = todo.size
            val done = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(4)
            try {
                val jobs = todo.map { f ->
                    pool.submit(Runnable {
                        val rel = f.get("path").asString
                        val target = File(dir, rel)
                        if (!inside(dir, target)) error("Небезопасный путь в сборке: $rel")
                        val url = f.getAsJsonArray("downloads").map { it.asString }
                            .firstOrNull { runCatching { URI(it).host }.getOrNull() in HOSTS }
                            ?: error("Нет разрешённой ссылки для $rel")
                        target.parentFile?.mkdirs()
                        Net.download(url, target, f.getAsJsonObject("hashes")?.get("sha1")?.asString)
                        onStatus("Файлы: ${done.incrementAndGet()} / $total")
                    })
                }
                jobs.forEach { j ->
                    try { j.get() } catch (e: ExecutionException) { throw (e.cause ?: e) }
                }
            } finally {
                pool.shutdownNow()
            }

            onStatus("Копирование настроек сборки…")
            for (prefix in listOf("overrides/", "client-overrides/")) {
                for (e in java.util.Collections.list(zip.entries())) {
                    if (e.isDirectory || !e.name.startsWith(prefix)) continue
                    val target = File(dir, e.name.removePrefix(prefix))
                    if (!inside(dir, target)) continue
                    target.parentFile?.mkdirs()
                    zip.getInputStream(e).use { i -> target.outputStream().use { o -> i.copyTo(o) } }
                }
            }
            if (!iconUrl.isNullOrBlank()) runCatching { VersionIcons.save(ctx, id, Net.getBytes(iconUrl)) }
            onStatus("Готово: $name")
            id
        }
}
