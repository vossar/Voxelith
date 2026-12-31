package dev.voxelith.launcher.setup

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.BuiltinRendererManager
import dev.voxelith.launcher.runtime.LwjglPort
import dev.voxelith.launcher.runtime.RuntimeManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

enum class ItemState { IDLE, RUNNING, DONE, ERROR }
enum class SetupPhase { READY, RUNNING, DONE, ERROR }

class SetupItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val emoji: String,
    val weight: Float,
    val activity: String,
    val check: (Context) -> Boolean,
    val install: (Context, (Float) -> Unit) -> Unit
) {
    var state by mutableStateOf(ItemState.IDLE)
    var progress by mutableStateOf(0f)
}

class SetupController(private val appCtx: Context, private val demo: Boolean = false) {
    val items: List<SetupItem> = if (demo) SetupManager.buildDemo(appCtx) else SetupManager.build(appCtx)

    var phase by mutableStateOf(SetupPhase.READY)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var status by mutableStateOf(tr("Ready to install"))
        private set
    var currentIndex by mutableStateOf(-1)
        private set

    init {
        for (it in items) {
            if (it.check(appCtx)) {
                it.state = ItemState.DONE
                it.progress = 1f
            }
        }
        if (items.isNotEmpty() && items.all { it.state == ItemState.DONE }) {
            phase = SetupPhase.DONE
            status = tr("All installed")
        }
    }

    val doneCount: Int get() = items.count { it.state == ItemState.DONE }

    val overall: Float
        get() {
            val tw = items.sumOf { it.weight.toDouble() }
            if (tw <= 0.0) return 1f
            return (items.sumOf { (it.weight * it.progress).toDouble() } / tw).toFloat()
        }

    fun start() {
        if (phase == SetupPhase.RUNNING) return
        phase = SetupPhase.RUNNING
        error = null
        thread(name = "voxelith-setup") {
            val failed = java.util.concurrent.atomic.AtomicReference<Pair<SetupItem, Throwable>?>(null)
            val workers = ArrayList<Thread>()
            for ((i, item) in items.withIndex()) {
                if (item.check(appCtx)) {
                    item.progress = 1f
                    item.state = ItemState.DONE
                    continue
                }
                currentIndex = i
                item.progress = 0f
                item.state = ItemState.RUNNING
                status = item.activity
                workers.add(thread(name = "voxelith-setup-" + item.id) {
                    try {
                        item.install(appCtx) { p -> item.progress = p.coerceIn(0f, 1f) }
                        if (!item.check(appCtx)) throw IOException(tr("{0}: files not found after installation", item.title))
                        item.progress = 1f
                        item.state = ItemState.DONE
                    } catch (e: Throwable) {
                        item.state = ItemState.ERROR
                        failed.compareAndSet(null, item to e)
                    }
                })
            }
            workers.forEach { it.join() }
            val f = failed.get()
            if (f == null) {
                if (!demo) Prefs.runtimesInitialized = true
                status = tr("All installed")
                phase = SetupPhase.DONE
            } else {
                error = f.second.message ?: f.second.javaClass.simpleName
                status = tr("Failed to install {0}", f.first.title)
                phase = SetupPhase.ERROR
            }
        }
    }
}

private class CountingStream(input: InputStream) : FilterInputStream(input) {
    @Volatile
    var count = 0L

    override fun read(): Int {
        val r = super.read()
        if (r >= 0) count++
        return r
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val r = super.read(b, off, len)
        if (r > 0) count += r
        return r
    }
}

object SetupManager {

    fun allDone(c: Context): Boolean = build(c).all { it.check(c) }

    fun build(c: Context): List<SetupItem> {
        val list = ArrayList<SetupItem>()

        val javaDesc = mapOf(
            "8" to tr("Java 8 runtime (required for Minecraft 1.16 and below)"),
            "17" to tr("Java 17 runtime (required for Minecraft 1.17+)"),
            "21" to tr("Java 21 runtime (required for Minecraft 1.20.5+)"),
            "25" to tr("Java 25 runtime (required for Minecraft 26.1+)")
        )
        for (name in RuntimeManager.NAMES) {
            val v = name.substringAfter("Internal ").trim()
            list.add(
                SetupItem(
                    id = "rt-$v", title = "Internal-$v",
                    subtitle = javaDesc[v] ?: tr("Java runtime"),
                    emoji = "java", weight = 10f, activity = tr("Unpacking lib/modules"),
                    check = { ctx -> RuntimeManager.isInstalled(ctx, name) },
                    install = { ctx, p -> installRuntime(ctx, name, p) }
                )
            )
        }

        val lwjglHave = c.assets.list("lwjgl")?.toList().orEmpty()
        for (v in listOf("3.3.3", "3.4.1")) {
            if (v !in lwjglHave) continue
            list.add(
                SetupItem(
                    id = "lwjgl-$v", title = "LWJGL $v",
                    subtitle = tr("Lightweight Java game library (required by Minecraft)"),
                    emoji = "lib", weight = 3f, activity = tr("Installing LWJGL {0}...", v),
                    check = { ctx ->
                        val d = LwjglPort.dir(ctx, v)
                        File(d, "lwjgl.jar").length() > 0 && File(d, "natives/arm64-v8a/liblwjgl.so").length() > 0
                    },
                    install = { ctx, p -> installLwjgl(ctx, v, p) }
                )
            )
        }

        val cacioNames = c.assets.list("components/cacio8")?.toList().orEmpty()
        if (cacioNames.isNotEmpty()) {
            list.add(
                SetupItem(
                    id = "cacio8", title = "Caciocavallo",
                    subtitle = tr("Portable GUI backend for OpenJDK"),
                    emoji = "window", weight = 1f, activity = tr("Installing Caciocavallo..."),
                    check = { ctx ->
                        cacioNames.all { n -> File(ctx.filesDir, "components/cacio8/$n").let { it.isFile && it.length() > 0 } }
                    },
                    install = { ctx, p ->
                        val dir = File(ctx.filesDir, "components/cacio8")
                        dir.mkdirs()
                        for ((i, n) in cacioNames.withIndex()) {
                            val t = File(dir, n)
                            if (!t.isFile || t.length() == 0L) {
                                ctx.assets.open("components/cacio8/$n").use { inp -> t.outputStream().use { out -> inp.copyTo(out) } }
                            }
                            p((i + 1f) / cacioNames.size)
                        }
                    }
                )
            )
        }

        for (r in BuiltinRendererManager.renderers) {
            list.add(
                SetupItem(
                    id = "gfx-${r.id}", title = r.name, subtitle = rendererDesc(r.id.toString()),
                    emoji = "gpu", weight = 1f, activity = dev.voxelith.launcher.core.tr("Installing {0}...", r.name),
                    check = { ctx -> BuiltinRendererManager.isInstalled(ctx, r) },
                    install = { ctx, p ->
                        var i = 0
                        val n = r.files.size.coerceAtLeast(1)
                        BuiltinRendererManager.ensureInstalled(ctx, r) { _ ->
                            i++
                            p(i.toFloat() / n)
                        }
                        p(1f)
                    }
                )
            )
        }
        return list
    }

    fun buildDemo(c: Context): List<SetupItem> {
        val done = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        return build(c).map { src ->
            SetupItem(
                id = src.id, title = src.title, subtitle = src.subtitle, emoji = src.emoji,
                weight = src.weight, activity = src.activity,
                check = { done.contains(src.id) },
                install = { _, p ->
                    val steps = (src.weight * 5 + 14).toInt()
                    for (i in 1..steps) {
                        Thread.sleep(45)
                        p(i / steps.toFloat())
                    }
                    done.add(src.id)
                }
            )
        }
    }

    private fun rendererDesc(id: String): String = when (id.lowercase()) {
        "gl4es" -> tr("OpenGL over GLES: fast and compatible")
        "kopper" -> tr("Zink: OpenGL over Vulkan")
        "virgl" -> "VirGL (Mesa)"
        "freedreno" -> tr("Mesa Freedreno for Adreno")
        "panfrost" -> tr("Mesa Panfrost for Mali")
        "krypton" -> "Krypton Wrapper"
        else -> tr("Graphics renderer")
    }

    private fun countAssets(c: Context, path: String): Int {
        val kids = c.assets.list(path) ?: return 1
        if (kids.isEmpty()) return 1
        return kids.sumOf { countAssets(c, "$path/$it") }
    }

    private fun installLwjgl(c: Context, v: String, onProgress: (Float) -> Unit) {
        val total = countAssets(c, "lwjgl/$v").coerceAtLeast(1)
        val target = LwjglPort.dir(c, v)
        val stop = AtomicBoolean(false)
        val poller = thread(name = "lwjgl-progress") {
            while (!stop.get()) {
                val n = target.walkTopDown().count { it.isFile }
                onProgress((n.toFloat() / total).coerceAtMost(0.98f))
                Thread.sleep(80)
            }
        }
        try {
            LwjglPort.ensure(c, v)
        } finally {
            stop.set(true)
            poller.join()
        }
        onProgress(1f)
    }

    private fun assetSize(c: Context, path: String): Long {
        runCatching { c.assets.openFd(path).use { return it.length } }
        var n = 0L
        c.assets.open(path).use { s ->
            val b = ByteArray(65536)
            while (true) {
                val r = s.read(b)
                if (r < 0) break
                n += r
            }
        }
        return n
    }

    private fun installRuntime(c: Context, name: String, onProgress: (Float) -> Unit) {
        val ver = name.substringAfter("Internal ").trim()
        val assetPath = "runtimes/jre$ver-android-arm64.tar.xz"
        val total = assetSize(c, assetPath).coerceAtLeast(1L)
        val dest = RuntimeManager.dir(c, name)
        dest.deleteRecursively()
        dest.mkdirs()
        val root = dest.canonicalPath
        val counter = CountingStream(c.assets.open(assetPath))
        TarArchiveInputStream(XZCompressorInputStream(BufferedInputStream(counter, 256 * 1024))).use { tar ->
            var entry = tar.nextTarEntry
            var last = 0L
            while (entry != null) {
                val out = File(dest, entry.name).canonicalFile
                if (out.path == root || out.path.startsWith(root + File.separator)) {
                    when {
                        entry.isDirectory -> out.mkdirs()
                        entry.isSymbolicLink -> {
                            out.parentFile?.mkdirs()
                            runCatching { out.delete() }
                            java.nio.file.Files.createSymbolicLink(out.toPath(), java.nio.file.Paths.get(entry.linkName))
                        }
                        entry.isLink -> {
                            val src = File(dest, entry.linkName)
                            out.parentFile?.mkdirs()
                            if (src.isFile) src.copyTo(out, overwrite = true)
                        }
                        else -> {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { tar.copyTo(it) }
                            out.setReadable(true, false)
                            if ((entry.mode and 0x49) != 0) out.setExecutable(true, false)
                        }
                    }
                }
                val now = counter.count
                if (now - last > 256 * 1024) {
                    last = now
                    onProgress((now.toFloat() / total).coerceAtMost(0.99f))
                }
                entry = tar.nextTarEntry
            }
        }
        val javaBin = RuntimeManager.findJava(dest) ?: run {
            dest.deleteRecursively()
            throw IOException(tr("{0}: Android JRE not found in archive", name))
        }
        javaBin.parentFile?.listFiles()?.forEach { it.setExecutable(true, false) }
        onProgress(1f)
    }
}
