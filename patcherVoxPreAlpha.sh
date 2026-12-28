cd ~/voxelith
python3 - <<'PY'
import os,shutil
h=os.path.expanduser('~/voxelith/')
os.makedirs(h+'baks',exist_ok=True)
L=h+'app/src/main/java/dev/voxelith/launcher/'
shutil.copy(L+'ui/screens/ModsScreen.kt',h+'baks/ModsScreen.kt.bak.browse')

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

object ModrinthBrowse {
    private const val API = "https://api.modrinth.com/v2"
    private const val UA = "Voxelith/1.0 (Minecraft launcher for Android)"
    private val cache = HashMap<String, String>()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(url: String, cacheIt: Boolean = false): String {
        if (cacheIt) synchronized(cache) { cache[url]?.let { return it } }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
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
            val cats = (o.getAsJsonArray("display_categories") ?: o.getAsJsonArray("categories"))
                ?.map { it.asString } ?: emptyList()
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
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import dev.voxelith.launcher.Net
import dev.voxelith.launcher.Prefs
import dev.voxelith.launcher.VersionsRepo
import dev.voxelith.launcher.loaders.LoaderType
import dev.voxelith.launcher.mods.BrowseHit
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthBrowse
import dev.voxelith.launcher.mods.ModrinthRepository
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Confetti
import dev.voxelith.launcher.ui.components.LoaderIcon
import dev.voxelith.launcher.ui.components.appear
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val PAGE = 20

private class Sec(val type: String, val name: String, val emoji: String, val fixed: Color?) {
    val color: Color get() = fixed ?: VxGreen
}

private val SECS = listOf(
    Sec("mod", "Моды", "🧩", null),
    Sec("resourcepack", "Ресурс-паки", "🎨", Color(0xFFFCD34D)),
    Sec("shader", "Шейдеры", "💡", Color(0xFFC4B5FD)),
    Sec("modpack", "Сборки", "📦", Color(0xFFF9A8D4))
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
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            st.versions = ModrinthBrowse.gameVersions()
            st.loaders = ModrinthBrowse.loaders()
        }
    }

    LaunchedEffect(st.section) {
        hits = emptyList(); total = 0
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

    fun toggleFav(h: BrowseHit) {
        val i = favs.indexOfFirst { it.id == h.id }
        if (i >= 0) favs.removeAt(i) else favs.add(0, h)
        FavStore.save(context, favs.toList())
    }

    fun install(hit: BrowseHit, setStatus: (String) -> Unit) {
        scope.launch {
            setStatus("Загрузка…")
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val lt = if (hit.type == "mod")
                        st.loader?.let { id -> LoaderType.values().firstOrNull { it.id == id } }
                    else null
                    val v = ModrinthRepository().versions(hit.id, st.mc.ifBlank { null }, lt).firstOrNull()
                        ?: error("Нет файла для ${st.mc.ifBlank { "этой версии" }}")
                    if (hit.type == "mod") {
                        ModManager.install(context, instanceId, v)
                    } else {
                        val dir = dirFor(context, instanceId, hit.type) ?: error("Установка этого типа пока недоступна")
                        Net.download(v.downloadUrl, File(dir, v.fileName), v.sha1)
                    }
                }
            }
            r.onSuccess {
                setStatus("Установлено"); installedIds[hit.id] = true; tick++; Confetti.burst()
            }.onFailure { setStatus(it.message ?: "Ошибка установки") }
        }
    }

    fun resetFilters() {
        st.query = ""; st.mc = gameMc; st.category = null; st.sort = "relevance"
        st.loader = if (sec.type == "mod") gameLoader else null
        st.page = 0; st.favOnly = false
    }

    val shown: List<BrowseHit> =
        if (st.favOnly) favs.filter {
            it.type == sec.type && (st.query.isBlank() || it.title.contains(st.query, true))
        } else hits
    val pages = if (st.favOnly) 1 else maxOf(1, (total + PAGE - 1) / PAGE)
    val installedCount = remember(st.section, tick, st.tab) { listFor(context, instanceId, sec.type).size }

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val wide = maxWidth > 720.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Моды и контент", color = VxText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("${sec.emoji} ${sec.name} · Modrinth", color = sec.color, fontSize = 12.sp)
                }
                if (!wide && st.tab == 0) {
                    Pill("⚙ Фильтры", st.filtersOpen, sec.color) { st.filtersOpen = !st.filtersOpen }
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SECS.forEachIndexed { i, s ->
                    Pill("${s.emoji} ${s.name}", st.section == i, s.color) { st.section = i }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Каталог", st.tab == 0, sec.color) { st.tab = 0 }
                Pill("Установлено ($installedCount)", st.tab == 1, sec.color) { st.tab = 1 }
            }

            if (sec.type == "mod" && (gameVersion.isBlank() || gameLoader == null)) {
                Notice(
                    if (gameVersion.isBlank()) "Версия не выбрана."
                    else "У «$gameVersion» нет загрузчика (Fabric, Forge, Quilt): моды не загрузятся."
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (st.tab == 0) {
                    if (wide) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1.7f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PagerBar(st.page, pages, if (st.favOnly) shown.size else total, sec.color) { st.page = it }
                                ResultList(
                                    shown, loading, error, st.source, sec, favs, installedIds, listState,
                                    { toggleFav(it) }, { h, set -> install(h, set) },
                                    Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                            FilterPanel(
                                st, sec, { resetFilters() },
                                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())
                            )
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedVisibility(
                                visible = st.filtersOpen,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                FilterPanel(
                                    st, sec, { resetFilters() },
                                    Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState())
                                )
                            }
                            PagerBar(st.page, pages, if (st.favOnly) shown.size else total, sec.color) { st.page = it }
                            ResultList(
                                shown, loading, error, st.source, sec, favs, installedIds, listState,
                                { toggleFav(it) }, { h, set -> install(h, set) },
                                Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                } else {
                    InstalledPane(context, instanceId, sec, tick) { tick++ }
                }
            }
        }
    }
}

@Composable
private fun Pill(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.22f) else VxSurface2, tween(250), label = "pbg")
    val fg by animateColorAsState(if (selected) color else VxTextSecondary, tween(250), label = "pfg")
    val sc by animateFloatAsState(if (selected) 1.05f else 1f, spring(dampingRatio = 0.55f), label = "psc")
    val shape = RoundedCornerShape(50)
    Text(
        text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1,
        modifier = Modifier
            .graphicsLayer { scaleX = sc; scaleY = sc }
            .clip(shape).background(bg)
            .border(1.dp, if (selected) color else VxBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun Notice(text: String) {
    val shape = RoundedCornerShape(12.dp)
    Text(
        text, color = VxText, fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth().background(VxSurface3, shape)
            .border(1.dp, VxBorder, shape).padding(10.dp)
    )
}

@Composable
private fun PagerBar(page: Int, pages: Int, total: Int, color: Color, onPage: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Найдено: $total", color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Row(
            Modifier.background(VxSurface2, shape).border(1.dp, VxBorder, shape).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "‹", color = if (page > 0) color else VxTextMuted, fontSize = 22.sp,
                modifier = Modifier.clip(CircleShape).clickable(enabled = page > 0) { onPage(page - 1) }
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            )
            Text("${page + 1} / $pages", color = VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "›", color = if (page < pages - 1) color else VxTextMuted, fontSize = 22.sp,
                modifier = Modifier.clip(CircleShape).clickable(enabled = page < pages - 1) { onPage(page + 1) }
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun DropCard(
    title: String,
    label: String,
    options: List<Pair<String, String>>,
    color: Color,
    icon: (@Composable (String) -> Unit)? = null,
    onPick: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Box {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(VxSurface).border(1.dp, VxBorder, shape)
                .clickable { open = true }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = VxTextSecondary, fontSize = 11.sp)
                Text(label, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("▾", color = VxTextSecondary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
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
private fun FilterPanel(st: BS, sec: Sec, onReset: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = st.query, onValueChange = { st.query = it; st.page = 0 }, singleLine = true,
            label = { Text("Поиск по имени") }, modifier = Modifier.fillMaxWidth()
        )
        Column(
            Modifier.fillMaxWidth().background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Целевая платформа", color = VxTextSecondary, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Modrinth", st.source == 0, sec.color) { st.source = 0; st.page = 0 }
                Pill("CurseForge", st.source == 1, sec.color) { st.source = 1 }
            }
        }
        DropCard(
            "Версия игры", st.mc.ifBlank { "Любая" },
            listOf("Любая" to "") + st.versions.map { it to it }, sec.color
        ) { st.mc = it; st.page = 0 }
        DropCard(
            "Сортировать по", SORTS.firstOrNull { it.second == st.sort }?.first ?: "Релевантность",
            SORTS, sec.color
        ) { st.sort = it; st.page = 0 }
        DropCard(
            "Категория", st.category?.let { catLabel(it) } ?: "Не выбрано",
            listOf("Не выбрано" to "") + st.categories.map { catLabel(it) to it }, sec.color
        ) { st.category = it.ifBlank { null }; st.page = 0 }
        if (sec.type == "mod") {
            DropCard(
                "Мод-лоудер", st.loader?.let { prettyLoader(it) } ?: "Любой",
                listOf("Любой" to "") + st.loaders.map { prettyLoader(it) to it }, sec.color,
                icon = { id -> if (id.isNotEmpty()) LoaderIcon(id, size = 18.dp) }
            ) { st.loader = it.ifBlank { null }; st.page = 0 }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill("♥ Избранное", st.favOnly, Color(0xFFF87171)) { st.favOnly = !st.favOnly; st.page = 0 }
            OutlinedButton(onClick = onReset) { Text("Сбросить") }
        }
        Spacer(Modifier.height(6.dp))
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
    onFav: (BrowseHit) -> Unit,
    onInstall: (BrowseHit, (String) -> Unit) -> Unit,
    modifier: Modifier
) {
    LazyColumn(modifier, state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            source == 1 -> item { Notice("CurseForge: ещё не сделано. Пока используйте Modrinth.") }
            loading && shown.isEmpty() -> items(4) { SkeletonCard() }
            else -> {
                error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) } }
                if (shown.isEmpty() && !loading && error == null) {
                    item { Text("Ничего не найдено", color = VxTextSecondary, modifier = Modifier.padding(vertical = 20.dp)) }
                }
                itemsIndexed(shown, key = { _, h -> h.id }) { i, h ->
                    HitCard(
                        hit = h, sec = sec, fav = favs.any { it.id == h.id },
                        installed = installed[h.id] == true, index = i,
                        onFav = { onFav(h) }, onInstall = { set -> onInstall(h, set) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonCard() {
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().height(96.dp).background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(60.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(0.5f).height(14.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(7.dp)))
            Box(Modifier.fillMaxWidth(0.9f).height(10.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
            Box(Modifier.fillMaxWidth(0.7f).height(10.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(5.dp)))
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
    onFav: () -> Unit,
    onInstall: ((String) -> Unit) -> Unit
) {
    var status by remember { mutableStateOf<String?>(null) }
    val busy = status == "Загрузка…"
    val done = installed || status == "Установлено"
    val shape = RoundedCornerShape(20.dp)
    val heart by animateFloatAsState(if (fav) 1.3f else 1f, spring(dampingRatio = 0.3f, stiffness = 400f), label = "heart")

    BoxWithConstraints(
        Modifier.appear(index % 6).fillMaxWidth()
            .background(VxSurface, shape).border(1.dp, VxBorder, shape).animateContentSize()
    ) {
        val compact = maxWidth < 440.dp

        val icon: @Composable () -> Unit = {
            AsyncImage(
                model = hit.iconUrl, contentDescription = hit.title,
                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)).background(VxSurface2),
                contentScale = ContentScale.Crop
            )
        }
        val titleBlock: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hit.title, color = VxText, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text("От ${hit.author}", color = VxTextMuted, fontSize = 11.sp, maxLines = 1)
            }
        }
        val tags: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                hit.categories.take(3).forEach { c ->
                    Text(
                        catLabel(c), color = sec.color, fontSize = 10.sp, maxLines = 1,
                        modifier = Modifier.background(sec.color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        val badge: @Composable () -> Unit = {
            Text(
                "Modrinth", color = Color(0xFF04120F), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xFF1BD96A), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        val actions: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (fav) "♥" else "♡", color = if (fav) Color(0xFFF87171) else VxTextSecondary, fontSize = 22.sp,
                    modifier = Modifier.graphicsLayer { scaleX = heart; scaleY = heart }
                        .clip(CircleShape).clickable(onClick = onFav).padding(6.dp)
                )
                Button(
                    enabled = !busy && !done && sec.type != "modpack",
                    onClick = { onInstall { status = it } },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = sec.color, contentColor = Color(0xFF0B0E14),
                        disabledContainerColor = VxSurface3, disabledContentColor = VxTextMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        when {
                            sec.type == "modpack" -> "Скоро"
                            done -> "Есть"
                            busy -> "…"
                            else -> "Скачать"
                        }, fontSize = 13.sp
                    )
                }
            }
        }
        val statusLine: @Composable () -> Unit = {
            status?.takeIf { it != "Загрузка…" && it != "Установлено" }?.let {
                Text(it, color = Color(0xFFF87171), fontSize = 11.sp, maxLines = 2)
            }
        }

        if (compact) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    Column(Modifier.weight(1f)) { titleBlock() }
                }
                Text(hit.description, color = VxTextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                tags()
                statusLine()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    badge()
                    Text("⬇ ${fmt(hit.downloads)}", color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    actions()
                }
            }
        } else {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                icon()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    titleBlock()
                    Text(hit.description, color = VxTextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    tags()
                    statusLine()
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    badge()
                    Text("⬇ ${fmt(hit.downloads)}", color = VxTextSecondary, fontSize = 12.sp)
                    actions()
                }
            }
        }
    }
}

@Composable
private fun InstalledPane(ctx: Context, instanceId: String, sec: Sec, version: Int, onChanged: () -> Unit) {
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
        Text("Установка сборок появится позже.", color = VxTextSecondary, modifier = Modifier.padding(vertical = 16.dp))
        return
    }

    val shown = files.filter {
        it.name.contains(query.trim(), ignoreCase = true) &&
            (sec.type != "mod" || when (filter) { 1 -> ModManager.isEnabled(it); 2 -> !ModManager.isEnabled(it); else -> true })
    }
    val enabledCount = files.count { ModManager.isEnabled(it) }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(dir.absolutePath, color = VxTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (sec.type == "mod") "Включено $enabledCount из ${files.size}" else "Всего: ${files.size}",
                        color = VxTextSecondary, modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { picker.launch(arrayOf("*/*")) }) {
                        Text(if (sec.type == "mod") "Добавить .jar" else "Добавить .zip")
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Поиск") }, modifier = Modifier.fillMaxWidth()
                )
                if (sec.type == "mod") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Все", "Включённые", "Выключенные").forEachIndexed { i, t ->
                            Pill(t, filter == i, sec.color) { filter = i }
                        }
                    }
                }
                msg?.let { Text(it, color = sec.color, fontSize = 13.sp) }
                if (files.isEmpty()) {
                    Text("Здесь пока пусто. Скачайте из каталога или добавьте свой файл.",
                        color = VxTextSecondary, modifier = Modifier.padding(vertical = 12.dp))
                }
            }
        }
        itemsIndexed(shown, key = { _, f -> f.absolutePath }) { i, f ->
            val on = ModManager.isEnabled(f)
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.appear(i % 6).fillMaxWidth()
                    .background(if (on) VxSurface else Color.Transparent, shape)
                    .border(1.dp, VxBorder, shape)
                    .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (sec.type == "mod") ModManager.displayName(f) else f.name,
                        color = if (on) VxText else VxTextMuted, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(sizeText(f) + if (on) "" else " · выключен", color = VxTextSecondary, fontSize = 12.sp)
                }
                if (sec.type == "mod") {
                    Switch(checked = on, onCheckedChange = { ModManager.setEnabled(f, it); local++; onChanged() })
                }
                TextButton(onClick = { toDelete = f }) { Text("Удалить") }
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
