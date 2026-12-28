cd ~/voxelith
python3 - <<'PY'
import os,shutil
h=os.path.expanduser('~/voxelith/')
os.makedirs(h+'baks',exist_ok=True)
L=h+'app/src/main/java/dev/voxelith/launcher/'
for f in ['ui/screens/ModsScreen.kt','mods/ModrinthBrowse.kt']:
    shutil.copy(L+f,h+'baks/'+os.path.basename(f)+'.bak.compact')

# ================= ui/components/VxIcons.kt =================
open(L+'ui/components/VxIcons.kt','w',encoding='utf-8').write(r'''package dev.voxelith.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Ic {
    MOD, PACK, SHADER, BOX, HEART, HEART_FILL, SEARCH, FILTER, DOWNLOAD, FOLDER,
    CHEVRON_DOWN, CHEVRON_LEFT, CHEVRON_RIGHT, TRASH, CHECK, PLUS, LINK, CODE, CLOSE
}

private fun DrawScope.poly(c: Color, vararg p: Float) {
    val path = Path()
    var i = 0
    while (i < p.size) {
        if (i == 0) path.moveTo(p[i], p[i + 1]) else path.lineTo(p[i], p[i + 1])
        i += 2
    }
    drawPath(path, c, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.ln(c: Color, x1: Float, y1: Float, x2: Float, y2: Float) =
    drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2f, cap = StrokeCap.Round)

private fun heartPath(): Path = Path().apply {
    moveTo(12f, 20f)
    cubicTo(4f, 14.5f, 3f, 10.5f, 3f, 8.5f)
    cubicTo(3f, 5.5f, 5.2f, 4f, 7.3f, 4f)
    cubicTo(9.2f, 4f, 11f, 5.2f, 12f, 7f)
    cubicTo(13f, 5.2f, 14.8f, 4f, 16.7f, 4f)
    cubicTo(18.8f, 4f, 21f, 5.5f, 21f, 8.5f)
    cubicTo(21f, 10.5f, 20f, 14.5f, 12f, 20f)
    close()
}

private fun DrawScope.drawIc(ic: Ic, c: Color) {
    val st = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (ic) {
        Ic.MOD -> {
            val p = Path().apply {
                moveTo(4f, 8f); lineTo(9.5f, 8f)
                arcTo(Rect(9.5f, 5.5f, 14.5f, 10.5f), 180f, 180f, false)
                lineTo(20f, 8f); lineTo(20f, 10.5f)
                arcTo(Rect(17.5f, 10.5f, 22.5f, 15.5f), 270f, 180f, false)
                lineTo(20f, 20f); lineTo(4f, 20f); close()
            }
            drawPath(p, c, style = st)
        }
        Ic.PACK -> {
            drawRoundRect(c, Offset(5f, 4f), Size(12f, 5f), CornerRadius(1.5f), style = st)
            poly(c, 17f, 6.5f, 20f, 6.5f, 20f, 12f, 12f, 12f, 12f, 14.5f)
            drawRoundRect(c, Offset(10.5f, 14.5f), Size(3f, 5.5f), CornerRadius(1f), style = st)
        }
        Ic.SHADER -> {
            val p = Path().apply {
                moveTo(7.79f, 13.5f)
                arcTo(Rect(6.5f, 4.5f, 17.5f, 15.5f), 140f, 260f, false)
                lineTo(14.5f, 16.5f); lineTo(9.5f, 16.5f); close()
            }
            drawPath(p, c, style = st)
            ln(c, 10f, 19f, 14f, 19f)
            ln(c, 10.8f, 21.5f, 13.2f, 21.5f)
        }
        Ic.BOX -> {
            poly(c, 12f, 3f, 19.8f, 7.5f, 19.8f, 16.5f, 12f, 21f, 4.2f, 16.5f, 4.2f, 7.5f, 12f, 3f)
            poly(c, 4.2f, 7.5f, 12f, 12f, 19.8f, 7.5f)
            ln(c, 12f, 12f, 12f, 21f)
        }
        Ic.HEART -> drawPath(heartPath(), c, style = st)
        Ic.HEART_FILL -> drawPath(heartPath(), c)
        Ic.SEARCH -> {
            drawCircle(c, 6f, Offset(10.5f, 10.5f), style = st)
            ln(c, 15f, 15f, 20f, 20f)
        }
        Ic.FILTER -> {
            ln(c, 4f, 7f, 6.6f, 7f); drawCircle(c, 2.4f, Offset(9f, 7f), style = st); ln(c, 11.4f, 7f, 20f, 7f)
            ln(c, 4f, 12f, 12.6f, 12f); drawCircle(c, 2.4f, Offset(15f, 12f), style = st); ln(c, 17.4f, 12f, 20f, 12f)
            ln(c, 4f, 17f, 5.6f, 17f); drawCircle(c, 2.4f, Offset(8f, 17f), style = st); ln(c, 10.4f, 17f, 20f, 17f)
        }
        Ic.DOWNLOAD -> {
            ln(c, 12f, 4f, 12f, 15f)
            poly(c, 7.5f, 10.5f, 12f, 15f, 16.5f, 10.5f)
            ln(c, 5f, 20f, 19f, 20f)
        }
        Ic.FOLDER -> poly(c, 3.5f, 6.5f, 9.5f, 6.5f, 11.5f, 9f, 20.5f, 9f, 20.5f, 19f, 3.5f, 19f, 3.5f, 6.5f)
        Ic.CHEVRON_DOWN -> poly(c, 6f, 9f, 12f, 15f, 18f, 9f)
        Ic.CHEVRON_LEFT -> poly(c, 15f, 5f, 8f, 12f, 15f, 19f)
        Ic.CHEVRON_RIGHT -> poly(c, 9f, 5f, 16f, 12f, 9f, 19f)
        Ic.TRASH -> {
            ln(c, 5f, 7f, 19f, 7f)
            poly(c, 9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
            poly(c, 6.5f, 7f, 7.5f, 20f, 16.5f, 20f, 17.5f, 7f)
            ln(c, 10.5f, 11f, 10.5f, 16f); ln(c, 13.5f, 11f, 13.5f, 16f)
        }
        Ic.CHECK -> poly(c, 5f, 12.5f, 10f, 17.5f, 19f, 7f)
        Ic.PLUS -> { ln(c, 12f, 5f, 12f, 19f); ln(c, 5f, 12f, 19f, 12f) }
        Ic.LINK -> {
            ln(c, 10f, 14f, 20f, 4f)
            poly(c, 13f, 4f, 20f, 4f, 20f, 11f)
            poly(c, 18f, 14f, 18f, 20f, 4f, 20f, 4f, 6f, 10f, 6f)
        }
        Ic.CODE -> {
            poly(c, 8f, 7f, 3f, 12f, 8f, 17f)
            poly(c, 16f, 7f, 21f, 12f, 16f, 17f)
            ln(c, 13.5f, 5f, 10.5f, 19f)
        }
        Ic.CLOSE -> { ln(c, 6f, 6f, 18f, 18f); ln(c, 18f, 6f, 6f, 18f) }
    }
}

@Composable
fun VxIcon(ic: Ic, tint: Color, sz: Dp = 22.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sz)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) { drawIc(ic, tint) }
    }
}

@Composable
fun IconBtn(
    ic: Ic,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bg: Color = Color.Transparent,
    box: Dp = 36.dp,
    icon: Dp = 20.dp,
    enabled: Boolean = true
) {
    Box(
        modifier.size(box).clip(CircleShape).background(bg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { VxIcon(ic, tint, icon) }
}
''')

# ================= mods/ModrinthBrowse.kt =================
open(L+'mods/ModrinthBrowse.kt','w',encoding='utf-8').write(r'''package dev.voxelith.launcher.mods

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class BrowseHit(
    val id: String,
    val type: String,
    val title: String,
    val author: String,
    val description: String,
    val iconUrl: String?,
    val downloads: Long,
    val categories: List<String>
)

data class BrowsePage(val hits: List<BrowseHit>, val total: Int)

data class ProjectInfo(
    val id: String,
    val slug: String,
    val type: String,
    val title: String,
    val description: String,
    val iconUrl: String?,
    val sourceUrl: String?,
    val issuesUrl: String?,
    val wikiUrl: String?
)

data class FileVer(
    val id: String,
    val name: String,
    val number: String,
    val mc: List<String>,
    val loaders: List<String>,
    val channel: String,
    val downloads: Long,
    val date: String,
    val fileName: String,
    val url: String,
    val sha1: String?,
    val size: Long
)

object ModrinthBrowse {
    private const val API = "https://api.modrinth.com/v2"
    private const val UA = "Voxelith/1.0 (Minecraft launcher for Android)"
    private val cache = HashMap<String, String>()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, cacheIt: Boolean = false): String {
        if (cacheIt) synchronized(cache) { cache[url]?.let { return it } }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 25000
        c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Accept", "application/json")
        try {
            val code = c.responseCode
            if (code !in 200..299) error("HTTP $code")
            val body = c.inputStream.bufferedReader().use { it.readText() }
            if (cacheIt) synchronized(cache) { cache[url] = body }
            return body
        } finally {
            c.disconnect()
        }
    }

    private fun JsonObject.str(k: String): String =
        get(k)?.takeIf { it.isJsonPrimitive }?.asString ?: ""

    private fun strList(a: JsonArray?): List<String> = a?.map { it.asString } ?: emptyList()

    fun search(
        type: String,
        query: String,
        mcVersion: String?,
        loader: String?,
        category: String?,
        sort: String,
        offset: Int,
        limit: Int = 20
    ): BrowsePage {
        val facets = JsonArray()
        fun add(v: String) { facets.add(JsonArray().also { it.add(v) }) }
        add("project_type:$type")
        if (!mcVersion.isNullOrBlank()) add("versions:$mcVersion")
        if (!loader.isNullOrBlank()) add("categories:$loader")
        if (!category.isNullOrBlank()) add("categories:$category")
        val url = "$API/search?query=${enc(query.trim())}&facets=${enc(facets.toString())}" +
            "&index=$sort&offset=$offset&limit=$limit"
        val root = JsonParser.parseString(get(url)).asJsonObject
        val hits = root.getAsJsonArray("hits").map { e ->
            val o = e.asJsonObject
            val cats = strList(o.getAsJsonArray("display_categories") ?: o.getAsJsonArray("categories"))
            BrowseHit(
                id = o.str("project_id"),
                type = o.str("project_type").ifEmpty { type },
                title = o.str("title"),
                author = o.str("author"),
                description = o.str("description"),
                iconUrl = o.str("icon_url").ifEmpty { null },
                downloads = o.get("downloads")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                categories = cats
            )
        }
        val total = root.get("total_hits")?.takeIf { it.isJsonPrimitive }?.asInt ?: hits.size
        return BrowsePage(hits, total)
    }

    fun project(id: String): ProjectInfo {
        val o = JsonParser.parseString(get("$API/project/${enc(id)}")).asJsonObject
        return ProjectInfo(
            id = o.str("id").ifEmpty { id },
            slug = o.str("slug").ifEmpty { id },
            type = o.str("project_type"),
            title = o.str("title"),
            description = o.str("description"),
            iconUrl = o.str("icon_url").ifEmpty { null },
            sourceUrl = o.str("source_url").ifEmpty { null },
            issuesUrl = o.str("issues_url").ifEmpty { null },
            wikiUrl = o.str("wiki_url").ifEmpty { null }
        )
    }

    /** Файлы проекта, новые первыми. mc и loader фильтруют на стороне сервера. */
    fun versions(id: String, mc: String?, loader: String?): List<FileVer> {
        val q = StringBuilder()
        if (!mc.isNullOrBlank()) q.append("game_versions=").append(enc(JsonArray().also { it.add(mc) }.toString()))
        if (!loader.isNullOrBlank()) {
            if (q.isNotEmpty()) q.append('&')
            q.append("loaders=").append(enc(JsonArray().also { it.add(loader) }.toString()))
        }
        val url = "$API/project/${enc(id)}/version" + if (q.isNotEmpty()) "?$q" else ""
        val arr = JsonParser.parseString(get(url)).asJsonArray
        val out = ArrayList<FileVer>()
        for (e in arr) {
            val o = e.asJsonObject
            val files = o.getAsJsonArray("files") ?: continue
            if (files.size() == 0) continue
            val f = files.map { it.asJsonObject }.firstOrNull { it.get("primary")?.asBoolean == true }
                ?: files[0].asJsonObject
            out.add(
                FileVer(
                    id = o.str("id"),
                    name = o.str("name").ifEmpty { o.str("version_number") },
                    number = o.str("version_number"),
                    mc = strList(o.getAsJsonArray("game_versions")),
                    loaders = strList(o.getAsJsonArray("loaders")),
                    channel = o.str("version_type").ifEmpty { "release" },
                    downloads = o.get("downloads")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L,
                    date = o.str("date_published"),
                    fileName = f.str("filename"),
                    url = f.str("url"),
                    sha1 = f.getAsJsonObject("hashes")?.str("sha1")?.ifEmpty { null },
                    size = f.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L
                )
            )
        }
        return out
    }

    fun categories(type: String): List<String> = runCatching {
        JsonParser.parseString(get("$API/tag/category", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { it.str("project_type") == type }
            .map { it.str("name") }
    }.getOrDefault(emptyList())

    fun loaders(): List<String> = runCatching {
        val l = JsonParser.parseString(get("$API/tag/loader", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { o -> o.getAsJsonArray("supported_project_types")?.any { it.asString == "mod" } == true }
            .map { it.str("name") }
        if (l.isEmpty()) listOf("fabric", "forge", "neoforge", "quilt") else l
    }.getOrDefault(listOf("fabric", "forge", "neoforge", "quilt"))

    fun gameVersions(): List<String> = runCatching {
        JsonParser.parseString(get("$API/tag/game_version", true)).asJsonArray
            .map { it.asJsonObject }
            .filter { it.str("version_type") == "release" }
            .map { it.str("version") }
    }.getOrDefault(emptyList())
}
''')

# ================= ui/screens/ModsScreen.kt =================
open(L+'ui/screens/ModsScreen.kt','w',encoding='utf-8').write(r'''package dev.voxelith.launcher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import dev.voxelith.launcher.Net
import dev.voxelith.launcher.Prefs
import dev.voxelith.launcher.VersionsRepo
import dev.voxelith.launcher.mods.BrowseHit
import dev.voxelith.launcher.mods.FileVer
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthBrowse
import dev.voxelith.launcher.mods.ProjectInfo
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Confetti
import dev.voxelith.launcher.ui.components.Ic
import dev.voxelith.launcher.ui.components.IconBtn
import dev.voxelith.launcher.ui.components.VxIcon
import dev.voxelith.launcher.ui.components.WavyProgress
import dev.voxelith.launcher.ui.components.appear
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val PAGE = 20
private val AMBER = Color(0xFFFCD34D)
private val RED = Color(0xFFF87171)
private val DARK = Color(0xFF0B0E14)

private class Sec(val type: String, val name: String, val icon: Ic, val fixed: Color?) {
    val color: Color get() = fixed ?: VxGreen
}

private val SECS = listOf(
    Sec("mod", "Моды", Ic.MOD, null),
    Sec("resourcepack", "Ресурс-паки", Ic.PACK, Color(0xFFFCD34D)),
    Sec("shader", "Шейдеры", Ic.SHADER, Color(0xFFC4B5FD)),
    Sec("modpack", "Сборки", Ic.BOX, Color(0xFFF9A8D4))
)

private val SORTS = listOf(
    "Релевантность" to "relevance",
    "Загрузки" to "downloads",
    "Подписчики" to "follows",
    "Новые" to "newest",
    "Обновлённые" to "updated"
)

private val CAT_RU = mapOf(
    "optimization" to "Оптимизация", "library" to "Библиотеки", "utility" to "Утилиты",
    "technology" to "Технологии", "magic" to "Магия", "adventure" to "Приключения",
    "decoration" to "Декор", "equipment" to "Снаряжение", "food" to "Еда",
    "game-mechanics" to "Механики", "management" to "Управление", "mobs" to "Мобы",
    "storage" to "Хранение", "transportation" to "Транспорт", "worldgen" to "Генерация мира",
    "social" to "Социальное", "economy" to "Экономика", "minigame" to "Мини-игры",
    "cursed" to "Проклятое", "realistic" to "Реализм", "vanilla-like" to "Как в ваниле",
    "fantasy" to "Фэнтези", "themed" to "Тематические", "simplistic" to "Минимализм",
    "tweaks" to "Правки", "gui" to "Интерфейс", "blocks" to "Блоки", "items" to "Предметы",
    "entities" to "Сущности", "environment" to "Окружение", "fonts" to "Шрифты",
    "locale" to "Локализация", "combat" to "Бой", "modded" to "Для модов", "models" to "Модели",
    "core-shaders" to "Шейдеры ядра", "cartoon" to "Мультяшные", "semi-realistic" to "Полуреализм",
    "multiplayer" to "Мультиплеер", "kitchen-sink" to "Всё в одном", "lightweight" to "Лёгкие",
    "quests" to "Квесты", "challenging" to "Сложные"
)

private fun catLabel(n: String): String =
    CAT_RU[n] ?: n.replace('-', ' ').replaceFirstChar { it.uppercase() }

private fun prettyLoader(n: String): String = when (n) {
    "neoforge" -> "NeoForge"
    "legacy-fabric" -> "Legacy Fabric"
    else -> n.replaceFirstChar { it.uppercase() }
}

private fun loaderIdOf(id: String): String? {
    val l = id.lowercase()
    return when {
        "neoforge" in l -> "neoforge"
        "quilt" in l -> "quilt"
        "fabric" in l -> "fabric"
        "forge" in l -> "forge"
        else -> null
    }
}

private fun fmt(n: Long): String = when {
    n >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", n / 1e9)
    n >= 1_000_000L -> String.format(Locale.US, "%.1fM", n / 1e6)
    n >= 1_000L -> String.format(Locale.US, "%.1fK", n / 1e3)
    else -> n.toString()
}

private fun ago(iso: String): String = runCatching {
    val d = java.time.Duration.between(java.time.Instant.parse(iso), java.time.Instant.now()).toDays()
    when {
        d < 1 -> "сегодня"
        d < 30 -> "$d дн. назад"
        d < 365 -> "${d / 30} мес. назад"
        else -> "${d / 365} г. назад"
    }
}.getOrDefault("")

private fun channelRu(c: String): String = when (c) {
    "release" -> "Стабильная"
    "beta" -> "Бета"
    else -> "Альфа"
}

private fun sizeText(f: File): String {
    if (f.isDirectory) return "папка"
    val b = f.length()
    return if (b >= 1048576) String.format(Locale.US, "%.1f МБ", b / 1048576.0) else "${b / 1024} КБ"
}

private fun dirFor(ctx: Context, instanceId: String, type: String): File? = when (type) {
    "mod" -> ModManager.modsDir(ctx, instanceId)
    "resourcepack" -> File(VersionsRepo.gameRoot(ctx), "resourcepacks").apply { mkdirs() }
    "shader" -> File(VersionsRepo.gameRoot(ctx), "shaderpacks").apply { mkdirs() }
    else -> null
}

private fun listFor(ctx: Context, instanceId: String, type: String): List<File> = when (type) {
    "mod" -> ModManager.list(ctx, instanceId)
    else -> dirFor(ctx, instanceId, type)?.listFiles()
        ?.filter { it.isDirectory || it.name.endsWith(".zip", true) }
        ?.sortedBy { it.name.lowercase() } ?: emptyList()
}

private fun fileName(c: Context, uri: Uri): String? =
    c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cur -> if (cur.moveToFirst()) cur.getString(0) else null }

private fun importInto(ctx: Context, dir: File, uri: Uri, name: String): File {
    val t = File(dir, File(name).name)
    val i = ctx.contentResolver.openInputStream(uri) ?: error("Не удалось открыть файл")
    i.use { s -> t.outputStream().use { o -> s.copyTo(o) } }
    return t
}

private object FavStore {
    private const val K = "list"
    fun load(c: Context): List<BrowseHit> = runCatching {
        val s = c.getSharedPreferences("voxelith_favs", Context.MODE_PRIVATE).getString(K, null)
        if (s == null) emptyList() else Gson().fromJson(s, Array<BrowseHit>::class.java).toList()
    }.getOrDefault(emptyList())

    fun save(c: Context, l: List<BrowseHit>) {
        c.getSharedPreferences("voxelith_favs", Context.MODE_PRIVATE)
            .edit().putString(K, Gson().toJson(l)).apply()
    }
}

private class BS(startMc: String, startLoader: String?) {
    var section by mutableStateOf(0)
    var tab by mutableStateOf(0)
    var query by mutableStateOf("")
    var mc by mutableStateOf(startMc)
    var loader by mutableStateOf(startLoader)
    var category by mutableStateOf<String?>(null)
    var sort by mutableStateOf("relevance")
    var source by mutableStateOf(0)
    var page by mutableStateOf(0)
    var favOnly by mutableStateOf(false)
    var filtersOpen by mutableStateOf(false)
    var selected by mutableStateOf<BrowseHit?>(null)
    var versions by mutableStateOf<List<String>>(emptyList())
    var loaders by mutableStateOf<List<String>>(emptyList())
    var categories by mutableStateOf<List<String>>(emptyList())
}

@Composable
fun ModsScreen(context: Context, instanceId: String) {
    val scope = rememberCoroutineScope()
    val gameVersion = remember { Prefs.version }
    val gameMc = remember { Regex("\\d+\\.\\d+(\\.\\d+)?").find(gameVersion)?.value ?: "" }
    val gameLoader = remember { loaderIdOf(gameVersion) }
    val st = remember { BS(gameMc, gameLoader) }
    val sec = SECS[st.section]
    val favs = remember { mutableStateListOf<BrowseHit>().also { it.addAll(FavStore.load(context)) } }
    val installedIds = remember { mutableStateMapOf<String, Boolean>() }
    var hits by remember { mutableStateOf<List<BrowseHit>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<ProjectInfo?>(null) }
    var files by remember { mutableStateOf<List<FileVer>>(emptyList()) }
    var filesLoading by remember { mutableStateOf(false) }
    var filesError by remember { mutableStateOf<String?>(null) }
    var onlyMc by remember { mutableStateOf(true) }
    var onlyRelease by remember { mutableStateOf(false) }
    val fileStatus = remember { mutableStateMapOf<String, String>() }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            st.versions = ModrinthBrowse.gameVersions()
            st.loaders = ModrinthBrowse.loaders()
        }
    }

    LaunchedEffect(st.section) {
        hits = emptyList(); total = 0
        st.selected = null
        val type = SECS[st.section].type
        st.loader = if (type == "mod") gameLoader else null
        st.page = 0
        st.category = null
        st.categories = withContext(Dispatchers.IO) { ModrinthBrowse.categories(type) }
    }

    LaunchedEffect(st.section, st.tab, st.query, st.mc, st.loader, st.category, st.sort, st.page, st.source, st.favOnly) {
        if (st.tab != 0 || st.source != 0 || st.favOnly) return@LaunchedEffect
        delay(300)
        loading = true; error = null
        val type = SECS[st.section].type
        try {
            val p = withContext(Dispatchers.IO) {
                ModrinthBrowse.search(
                    type, st.query, st.mc.ifBlank { null }, st.loader,
                    st.category, st.sort, st.page * PAGE, PAGE
                )
            }
            hits = p.hits; total = p.total
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            hits = emptyList(); total = 0
            error = e.message ?: "Ошибка загрузки"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(st.page, st.section) { listState.scrollToItem(0) }

    LaunchedEffect(st.selected?.id, onlyMc, st.mc, st.loader) {
        val h = st.selected ?: return@LaunchedEffect
        filesLoading = true; filesError = null
        try {
            val r = withContext(Dispatchers.IO) {
                val info = runCatching { ModrinthBrowse.project(h.id) }.getOrNull()
                val vs = ModrinthBrowse.versions(
                    h.id,
                    if (onlyMc) st.mc.ifBlank { null } else null,
                    if (onlyMc && h.type == "mod") st.loader else null
                )
                info to vs
            }
            detail = r.first; files = r.second
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            files = emptyList(); filesError = e.message ?: "Ошибка загрузки"
        } finally {
            filesLoading = false
        }
    }

    fun toggleFav(h: BrowseHit) {
        val i = favs.indexOfFirst { it.id == h.id }
        if (i >= 0) favs.removeAt(i) else favs.add(0, h)
        FavStore.save(context, favs.toList())
    }

    fun openHit(h: BrowseHit) {
        st.selected = h; detail = null; files = emptyList()
    }

    fun link(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    fun quickInstall(hit: BrowseHit, setStatus: (String) -> Unit) {
        scope.launch {
            setStatus("Загрузка…")
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = ModrinthBrowse.versions(
                        hit.id, st.mc.ifBlank { null }, if (hit.type == "mod") st.loader else null
                    ).firstOrNull() ?: error("Нет файла для ${st.mc.ifBlank { "этой версии" }}")
                    val dir = dirFor(context, instanceId, hit.type) ?: error("Установка этого типа пока недоступна")
                    Net.download(f.url, File(dir, f.fileName), f.sha1)
                }
            }
            r.onSuccess {
                setStatus("Установлено"); installedIds[hit.id] = true; tick++; Confetti.burst()
            }.onFailure { setStatus(it.message ?: "Ошибка установки") }
        }
    }

    fun installFile(hit: BrowseHit, f: FileVer) {
        scope.launch {
            fileStatus[f.id] = "Загрузка…"
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = dirFor(context, instanceId, hit.type) ?: error("Установка этого типа пока недоступна")
                    Net.download(f.url, File(dir, f.fileName), f.sha1)
                }
            }
            r.onSuccess {
                fileStatus[f.id] = "Установлено"; installedIds[hit.id] = true; tick++; Confetti.burst()
            }.onFailure { fileStatus[f.id] = it.message ?: "Ошибка" }
        }
    }

    fun resetFilters() {
        st.query = ""; st.mc = gameMc; st.category = null; st.sort = "relevance"
        st.loader = if (sec.type == "mod") gameLoader else null
        st.page = 0
    }

    val shown: List<BrowseHit> =
        if (st.favOnly) favs.filter {
            it.type == sec.type && (st.query.isBlank() || it.title.contains(st.query, true))
        } else hits
    val pages = if (st.favOnly) 1 else maxOf(1, (total + PAGE - 1) / PAGE)
    val installedCount = remember(st.section, tick, st.tab) { listFor(context, instanceId, sec.type).size }
    val dir = remember(sec.type) { dirFor(context, instanceId, sec.type) }
    val warn: String? =
        if (sec.type == "mod" && st.tab == 0 && (gameVersion.isBlank() || gameLoader == null))
            (if (gameVersion.isBlank()) "Версия не выбрана" else "Нет загрузчика: моды не загрузятся")
        else null

    val pager: @Composable () -> Unit = {
        PagerBar(
            st.page, pages,
            warn ?: (if (st.favOnly) "Избранное: ${shown.size}" else "Найдено: $total"),
            warn != null, sec.color
        ) { st.page = it }
    }
    val resultList: @Composable (Modifier) -> Unit = { m ->
        ResultList(
            shown, loading, error, st.source, sec, favs, installedIds, listState, st.selected?.id,
            { openHit(it) }, { toggleFav(it) }, { h, set -> quickInstall(h, set) }, m
        )
    }
    val detailPanel: @Composable (Modifier) -> Unit = { m ->
        st.selected?.let { h ->
            DetailPanel(
                hit = h, info = detail, files = files, loading = filesLoading, error = filesError, sec = sec,
                fav = favs.any { it.id == h.id }, mc = st.mc, onlyMc = onlyMc, onlyRelease = onlyRelease,
                dir = dir, status = fileStatus,
                onClose = { st.selected = null }, onFav = { toggleFav(h) },
                onToggleMc = { onlyMc = !onlyMc }, onToggleRelease = { onlyRelease = !onlyRelease },
                onInstall = { installFile(h, it) }, onLink = { link(it) }, modifier = m
            )
        }
    }
    val filterPanel: @Composable (Int, Modifier) -> Unit = { cols, m ->
        FilterPanel(st, sec, cols, { resetFilters() }, m)
    }

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val wide = maxWidth > 480.dp
        val splitDetail = maxWidth > 640.dp
        val detailFull = st.selected != null && !splitDetail
        val panelW by animateDpAsState(if (st.selected != null) 300.dp else 210.dp, tween(300), label = "panelW")

        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopBar(st, sec, installedCount, wide)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    st.tab == 1 -> InstalledPane(context, instanceId, sec, tick, Modifier.fillMaxSize()) { tick++ }
                    detailFull -> detailPanel(Modifier.fillMaxSize())
                    wide -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pager()
                            resultList(Modifier.weight(1f).fillMaxWidth())
                        }
                        Box(Modifier.width(panelW).fillMaxHeight()) {
                            if (st.selected != null) detailPanel(Modifier.fillMaxSize())
                            else filterPanel(1, Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
                        }
                    }
                    else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnimatedVisibility(st.filtersOpen) {
                            filterPanel(2, Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
                        }
                        pager()
                        resultList(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(st: BS, sec: Sec, installedCount: Int, wide: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SECS.forEachIndexed { i, s ->
                SectionTab(s, st.section == i) { st.section = i; st.selected = null }
            }
        }
        ModeBtn(Ic.DOWNLOAD, st.tab == 0, sec.color, null) { st.tab = 0 }
        ModeBtn(Ic.FOLDER, st.tab == 1, sec.color, installedCount) { st.tab = 1; st.selected = null }
        if (st.tab == 0) {
            ModeBtn(if (st.favOnly) Ic.HEART_FILL else Ic.HEART, st.favOnly, RED, null) { st.favOnly = !st.favOnly; st.page = 0 }
            if (!wide && st.selected == null) {
                ModeBtn(Ic.FILTER, st.filtersOpen, sec.color, null) { st.filtersOpen = !st.filtersOpen }
            }
        }
    }
}

@Composable
private fun SectionTab(s: Sec, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) s.color.copy(alpha = 0.2f) else Color.Transparent, tween(250), label = "tb")
    val fg by animateColorAsState(if (selected) s.color else VxTextSecondary, tween(250), label = "tf")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp).animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VxIcon(s.icon, fg, 20.dp)
        AnimatedVisibility(selected) {
            Text(s.name, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun ModeBtn(ic: Ic, selected: Boolean, color: Color, badge: Int?, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.2f) else VxSurface2, tween(250), label = "mb")
    val fg by animateColorAsState(if (selected) color else VxTextSecondary, tween(250), label = "mf")
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VxIcon(ic, fg, 18.dp)
        if (badge != null) Text("$badge", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Pill(text: String, selected: Boolean, color: Color, compact: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.22f) else VxSurface2, tween(250), label = "pbg")
    val fg by animateColorAsState(if (selected) color else VxTextSecondary, tween(250), label = "pfg")
    val shape = RoundedCornerShape(50)
    Text(
        text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = if (compact) 11.sp else 13.sp, maxLines = 1,
        modifier = Modifier.clip(shape).background(bg)
            .border(1.dp, if (selected) color else VxBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 5.dp else 8.dp)
    )
}

@Composable
private fun SearchField(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.height(40.dp).clip(shape).background(VxSurface2).border(1.dp, VxBorder, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, color = VxTextMuted, fontSize = 13.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = VxText, fontSize = 13.sp),
                cursorBrush = SolidColor(VxGreen), modifier = Modifier.fillMaxWidth()
            )
        }
        VxIcon(Ic.SEARCH, VxTextSecondary, 18.dp)
    }
}

@Composable
private fun PagerBar(page: Int, pages: Int, text: String, isWarn: Boolean, color: Color, onPage: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text, color = if (isWarn) AMBER else VxTextSecondary, fontSize = 11.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        Row(
            Modifier.background(VxSurface2, shape).border(1.dp, VxBorder, shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(Ic.CHEVRON_LEFT, if (page > 0) color else VxTextMuted, { onPage(page - 1) },
                enabled = page > 0, box = 28.dp, icon = 16.dp)
            Text("${page + 1} / $pages", color = VxText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            IconBtn(Ic.CHEVRON_RIGHT, if (page < pages - 1) color else VxTextMuted, { onPage(page + 1) },
                enabled = page < pages - 1, box = 28.dp, icon = 16.dp)
        }
    }
}

@Composable
private fun DropCard(
    title: String,
    label: String,
    options: List<Pair<String, String>>,
    color: Color,
    modifier: Modifier = Modifier,
    icon: (@Composable (String) -> Unit)? = null,
    onPick: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(VxSurface).border(1.dp, VxBorder, shape)
                .clickable { open = true }.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = VxTextSecondary, fontSize = 10.sp)
                Text(label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            VxIcon(Ic.CHEVRON_DOWN, VxTextSecondary, 16.dp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            options.forEach { (l, v) ->
                if (icon != null) {
                    DropdownMenuItem(text = { Text(l) }, leadingIcon = { icon(v) }, onClick = { open = false; onPick(v) })
                } else {
                    DropdownMenuItem(text = { Text(l) }, onClick = { open = false; onPick(v) })
                }
            }
        }
    }
}

@Composable
private fun FilterPanel(st: BS, sec: Sec, columns: Int, onReset: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val cells = mutableListOf<@Composable (Modifier) -> Unit>()
    cells.add { m ->
        Column(
            m.background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Платформа", color = VxTextSecondary, fontSize = 10.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill("Modrinth", st.source == 0, sec.color, compact = true) { st.source = 0; st.page = 0 }
                Pill("CurseForge", st.source == 1, sec.color, compact = true) { st.source = 1 }
            }
        }
    }
    cells.add { m ->
        DropCard("Версия игры", st.mc.ifBlank { "Любая" }, listOf("Любая" to "") + st.versions.map { it to it },
            sec.color, m) { st.mc = it; st.page = 0 }
    }
    cells.add { m ->
        DropCard("Сортировать по", SORTS.firstOrNull { it.second == st.sort }?.first ?: "Релевантность",
            SORTS, sec.color, m) { st.sort = it; st.page = 0 }
    }
    cells.add { m ->
        DropCard("Категория", st.category?.let { catLabel(it) } ?: "Не выбрано",
            listOf("Не выбрано" to "") + st.categories.map { catLabel(it) to it },
            sec.color, m) { st.category = it.ifBlank { null }; st.page = 0 }
    }
    if (sec.type == "mod") {
        cells.add { m ->
            DropCard("Мод-лоудер", st.loader?.let { prettyLoader(it) } ?: "Любой",
                listOf("Любой" to "") + st.loaders.map { prettyLoader(it) to it },
                sec.color, m, icon = { id ->
                    if (id.isNotEmpty()) dev.voxelith.launcher.ui.components.LoaderIcon(id, size = 18.dp)
                }) { st.loader = it.ifBlank { null }; st.page = 0 }
        }
    }
    cells.add { m ->
        OutlinedButton(onClick = onReset, modifier = m) { Text("Сбросить фильтры", fontSize = 12.sp, maxLines = 1) }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchField(st.query, "Поиск по имени", { st.query = it; st.page = 0 }, Modifier.fillMaxWidth())
        cells.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cell -> cell(Modifier.weight(1f)) }
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ResultList(
    shown: List<BrowseHit>,
    loading: Boolean,
    error: String?,
    source: Int,
    sec: Sec,
    favs: List<BrowseHit>,
    installed: Map<String, Boolean>,
    listState: LazyListState,
    selectedId: String?,
    onOpen: (BrowseHit) -> Unit,
    onFav: (BrowseHit) -> Unit,
    onInstall: (BrowseHit, (String) -> Unit) -> Unit,
    modifier: Modifier
) {
    LazyColumn(modifier, state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            source == 1 -> item { Notice("CurseForge: ещё не сделано. Пока используйте Modrinth.") }
            loading && shown.isEmpty() -> items(4) { SkeletonCard() }
            else -> {
                error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
                if (shown.isEmpty() && !loading && error == null) {
                    item { Text("Ничего не найдено", color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp)) }
                }
                itemsIndexed(shown, key = { _, h -> h.id }) { i, h ->
                    HitCard(
                        hit = h, sec = sec, fav = favs.any { it.id == h.id },
                        installed = installed[h.id] == true, index = i, selected = h.id == selectedId,
                        onOpen = { onOpen(h) }, onFav = { onFav(h) }, onInstall = { set -> onInstall(h, set) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text, color = VxText, fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().background(VxSurface3, shape).border(1.dp, VxBorder, shape).padding(10.dp)
    )
}

@Composable
private fun SkeletonCard() {
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().height(72.dp).background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(48.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.fillMaxWidth(0.5f).height(12.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(6.dp)))
            Box(Modifier.fillMaxWidth(0.9f).height(9.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
            Box(Modifier.fillMaxWidth(0.6f).height(9.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
        }
    }
}

@Composable
private fun HitCard(
    hit: BrowseHit,
    sec: Sec,
    fav: Boolean,
    installed: Boolean,
    index: Int,
    selected: Boolean,
    onOpen: () -> Unit,
    onFav: () -> Unit,
    onInstall: ((String) -> Unit) -> Unit
) {
    var status by remember { mutableStateOf<String?>(null) }
    val busy = status == "Загрузка…"
    val done = installed || status == "Установлено"
    val shape = RoundedCornerShape(16.dp)
    val heart by animateFloatAsState(if (fav) 1.25f else 1f, spring(dampingRatio = 0.3f, stiffness = 400f), label = "heart")

    Row(
        Modifier.appear(index % 6).fillMaxWidth().clip(shape)
            .background(if (selected) sec.color.copy(alpha = 0.12f) else VxSurface)
            .border(1.dp, if (selected) sec.color else VxBorder, shape)
            .clickable(onClick = onOpen).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AsyncImage(
            model = hit.iconUrl, contentDescription = hit.title,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(VxSurface2),
            contentScale = ContentScale.Crop
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(hit.title, color = VxText, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text("От ${hit.author}", color = VxTextMuted, fontSize = 10.sp, maxLines = 1)
            }
            Text(hit.description, color = VxTextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VxIcon(Ic.DOWNLOAD, VxTextMuted, 12.dp)
                Text(fmt(hit.downloads), color = VxTextSecondary, fontSize = 10.sp)
                hit.categories.take(2).forEach { c ->
                    Text(
                        catLabel(c), color = sec.color, fontSize = 10.sp, maxLines = 1,
                        modifier = Modifier.background(sec.color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            status?.takeIf { it != "Загрузка…" && it != "Установлено" }?.let {
                Text(it, color = RED, fontSize = 10.sp, maxLines = 2)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconBtn(
                if (fav) Ic.HEART_FILL else Ic.HEART, if (fav) RED else VxTextSecondary, onFav,
                modifier = Modifier.graphicsLayer { scaleX = heart; scaleY = heart }, box = 34.dp, icon = 18.dp
            )
            when {
                sec.type == "modpack" -> Unit
                busy -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = sec.color)
                }
                done -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { VxIcon(Ic.CHECK, sec.color, 18.dp) }
                else -> IconBtn(Ic.DOWNLOAD, DARK, { onInstall { status = it } }, bg = sec.color, box = 34.dp, icon = 18.dp)
            }
        }
    }
}

@Composable
private fun LinkChip(ic: Ic, text: String, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(VxSurface2).border(1.dp, VxBorder, shape).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        VxIcon(ic, color, 14.dp)
        Text(text, color = VxText, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun DetailPanel(
    hit: BrowseHit,
    info: ProjectInfo?,
    files: List<FileVer>,
    loading: Boolean,
    error: String?,
    sec: Sec,
    fav: Boolean,
    mc: String,
    onlyMc: Boolean,
    onlyRelease: Boolean,
    dir: File?,
    status: Map<String, String>,
    onClose: () -> Unit,
    onFav: () -> Unit,
    onToggleMc: () -> Unit,
    onToggleRelease: () -> Unit,
    onInstall: (FileVer) -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val shownFiles = files.filter { !onlyRelease || it.channel == "release" }
    val pageUrl = "https://modrinth.com/${hit.type}/${info?.slug ?: hit.id}"

    LazyColumn(
        modifier.clip(shape).background(VxSurface).border(1.dp, VxBorder, shape),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Ic.CHEVRON_LEFT, VxText, onClose, box = 32.dp, icon = 18.dp)
                Row(
                    Modifier.weight(1f).padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VxIcon(sec.icon, sec.color, 16.dp)
                    Text(sec.name, color = sec.color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                IconBtn(if (fav) Ic.HEART_FILL else Ic.HEART, if (fav) RED else VxTextSecondary, onFav, box = 32.dp, icon = 18.dp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = info?.iconUrl ?: hit.iconUrl, contentDescription = hit.title,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(VxSurface2),
                    contentScale = ContentScale.Crop
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(hit.title, color = VxText, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    Text("От ${hit.author}", color = VxTextMuted, fontSize = 10.sp)
                    Text(info?.description ?: hit.description, color = VxTextSecondary, fontSize = 11.sp,
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LinkChip(Ic.LINK, "Страница", sec.color) { onLink(pageUrl) }
                info?.sourceUrl?.let { u -> LinkChip(Ic.CODE, "Код", sec.color) { onLink(u) } }
                info?.issuesUrl?.let { u -> LinkChip(Ic.LINK, "Задачи", sec.color) { onLink(u) } }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (mc.isNotBlank()) Pill("Только $mc", onlyMc, sec.color, compact = true) { onToggleMc() }
                Pill("Только релизы", onlyRelease, sec.color, compact = true) { onToggleRelease() }
            }
        }
        if (loading) item { WavyProgress(null) }
        error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
        if (!loading && error == null && shownFiles.isEmpty()) {
            item { Text("Нет файлов для выбранных условий. Попробуйте снять фильтры.", color = VxTextSecondary, fontSize = 12.sp) }
        }
        items(shownFiles, key = { it.id }) { f ->
            val installed = dir != null && (File(dir, f.fileName).exists() || File(dir, f.fileName + ".disabled").exists())
            FileRow(f, sec, installed, status[f.id]) { onInstall(f) }
        }
    }
}

@Composable
private fun FileRow(f: FileVer, sec: Sec, installed: Boolean, status: String?, onInstall: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val busy = status == "Загрузка…"
    val done = installed || status == "Установлено"
    val chColor = when (f.channel) { "release" -> sec.color; "beta" -> AMBER; else -> RED }
    Row(
        Modifier.fillMaxWidth().background(VxSurface2, shape).padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(f.name, color = VxText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(channelRu(f.channel), color = chColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(fmt(f.downloads) + " · " + ago(f.date), color = VxTextSecondary, fontSize = 10.sp, maxLines = 1)
            }
            Text(
                f.mc.take(3).joinToString(", ") + (if (f.mc.size > 3) "…" else "") +
                    " · " + f.loaders.joinToString(", ") { prettyLoader(it) },
                color = VxTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            status?.takeIf { it != "Загрузка…" && it != "Установлено" }?.let {
                Text(it, color = RED, fontSize = 10.sp, maxLines = 2)
            }
        }
        when {
            busy -> Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = sec.color)
            }
            done -> Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { VxIcon(Ic.CHECK, sec.color, 18.dp) }
            else -> IconBtn(Ic.DOWNLOAD, sec.color, onInstall, box = 36.dp, icon = 18.dp)
        }
    }
}

@Composable
private fun InstalledPane(ctx: Context, instanceId: String, sec: Sec, version: Int, modifier: Modifier, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var local by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<File?>(null) }
    val dir = remember(sec.type) { dirFor(ctx, instanceId, sec.type) }
    val files = remember(sec.type, version, local) { listFor(ctx, instanceId, sec.type) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && dir != null) scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val name = fileName(ctx, uri) ?: "file"
                    if (sec.type == "mod") {
                        if (!name.endsWith(".jar", true)) error("Нужен файл .jar")
                        ModManager.importFrom(ctx, instanceId, uri, name)
                    } else {
                        if (!name.endsWith(".zip", true)) error("Нужен файл .zip")
                        importInto(ctx, dir, uri, name)
                    }
                }
            }
            msg = r.fold({ "Добавлен: ${it.name}" }, { it.message ?: "Ошибка добавления" })
            local++; onChanged()
        }
    }

    if (dir == null) {
        Box(modifier) { Text("Установка сборок появится позже.", color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp)) }
        return
    }

    val shown = files.filter {
        it.name.contains(query.trim(), ignoreCase = true) &&
            (sec.type != "mod" || when (filter) { 1 -> ModManager.isEnabled(it); 2 -> !ModManager.isEnabled(it); else -> true })
    }
    val enabledCount = files.count { ModManager.isEnabled(it) }

    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(query, "Поиск", { query = it }, Modifier.weight(1f))
                IconBtn(Ic.PLUS, DARK, { picker.launch(arrayOf("*/*")) }, bg = sec.color, box = 40.dp, icon = 20.dp)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (sec.type == "mod") "Включено $enabledCount из ${files.size}" else "Всего: ${files.size}",
                    color = VxTextSecondary, fontSize = 11.sp, modifier = Modifier.weight(1f)
                )
                if (sec.type == "mod") {
                    listOf("Все", "Вкл", "Выкл").forEachIndexed { i, t -> Pill(t, filter == i, sec.color, compact = true) { filter = i } }
                }
            }
        }
        item {
            Text(dir.absolutePath, color = VxTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        msg?.let { m -> item { Text(m, color = sec.color, fontSize = 12.sp) } }
        if (files.isEmpty()) {
            item { Text("Здесь пока пусто. Скачайте из каталога или добавьте свой файл.", color = VxTextSecondary, modifier = Modifier.padding(vertical = 10.dp)) }
        }
        itemsIndexed(shown, key = { _, f -> f.absolutePath }) { i, f ->
            val on = ModManager.isEnabled(f)
            val shape = RoundedCornerShape(14.dp)
            Row(
                Modifier.appear(i % 6).fillMaxWidth()
                    .background(if (on) VxSurface else Color.Transparent, shape)
                    .border(1.dp, VxBorder, shape)
                    .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (sec.type == "mod") ModManager.displayName(f) else f.name,
                        color = if (on) VxText else VxTextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(sizeText(f) + if (on) "" else " · выключен", color = VxTextSecondary, fontSize = 10.sp)
                }
                if (sec.type == "mod") {
                    Switch(checked = on, onCheckedChange = { ModManager.setEnabled(f, it); local++; onChanged() })
                }
                IconBtn(Ic.TRASH, RED, { toDelete = f }, box = 36.dp, icon = 18.dp)
            }
        }
    }

    toDelete?.let { f ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Удалить?") },
            text = { Text(f.name) },
            confirmButton = {
                TextButton(onClick = {
                    if (sec.type == "mod") ModManager.remove(ctx, instanceId, f)
                    else {
                        val root = dir.canonicalFile
                        val t = f.canonicalFile
                        if (t.parentFile?.canonicalFile == root) t.deleteRecursively()
                    }
                    toDelete = null; local++; onChanged()
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Отмена") } }
        )
    }
}
''')
print("ok")
PY
