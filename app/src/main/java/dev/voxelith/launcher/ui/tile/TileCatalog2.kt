package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.pingPong
import dev.voxelith.launcher.ui.components.thinScrollbar
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.engine.tactile
import dev.voxelith.launcher.ui.screens.BS
import dev.voxelith.launcher.ui.screens.SORTS
import dev.voxelith.launcher.ui.screens.SearchField
import dev.voxelith.launcher.ui.screens.Sec
import dev.voxelith.launcher.ui.screens.catLabel
import dev.voxelith.launcher.ui.screens.prettyLoader

private val AMBER = Color(0xFFFCD34D)
private val RED = Color(0xFFF87171)

/** Действие-тег справа в строке: [get], [ok], [x], [del]. Зона касания не меньше 40x36 dp. */
@Composable
internal fun TileAct(label: String, hot: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.tactile(enabled, onClick).widthIn(min = 40.dp).heightIn(min = 36.dp), contentAlignment = Alignment.Center) {
        Text(tr(label), color = if (hot) VxGreen else VxTextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier.pingPong())
    }
}

@Composable
private fun TileDrop(label: String, current: String, options: List<Pair<String, String>>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().tactile { open = !open }.heightIn(min = 36.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = VxTextMuted, fontSize = 12.sp, maxLines = 1, modifier = Modifier.width(68.dp))
            Text(current, color = VxGreen, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = (Modifier.weight(1f)).pingPong())
            Text(if (open) "^" else "v", color = VxTextMuted, fontSize = 11.sp)
        }
        if (open) {
            LazyColumn(Modifier.heightIn(max = 200.dp)) {
                items(options, key = { it.second + "|" + it.first }) { opt ->
                    Row(
                        Modifier.fillMaxWidth().tactile { open = false; onPick(opt.second) }.heightIn(min = 36.dp)
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (opt.first == current) ">" else " ", color = VxGreen, fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            opt.first, color = if (opt.first == current) VxText else VxTextSecondary, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TileFilters(st: BS, sec: Sec, onReset: () -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SearchField(st.query, "search", { st.query = it; st.page = 0 }, Modifier.fillMaxWidth())
        Text(tr("source"), color = VxTextMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TileTagBtn("modrinth", st.source == 0, pad = 8) { st.source = 0; st.page = 0 }
            TileTagBtn("curseforge", st.source == 1, pad = 8) { st.source = 1 }
        }
        TileDrop("version", st.mc.ifBlank { "any" }, listOf("any" to "") + st.versions.map { it to it }) { st.mc = it; st.page = 0 }
        TileDrop("sort", SORTS.firstOrNull { it.second == st.sort }?.first ?: SORTS.first().first, SORTS) { st.sort = it; st.page = 0 }
        TileDrop("category", st.category?.let { catLabel(it) } ?: "-", listOf("-" to "") + st.categories.map { catLabel(it) to it }) {
            st.category = it.ifBlank { null }; st.page = 0
        }
        if (sec.type == "mod") {
            TileDrop("loader", st.loader?.let { prettyLoader(it) } ?: "any", listOf("any" to "") + st.loaders.map { prettyLoader(it) to it }) {
                st.loader = it.ifBlank { null }; st.page = 0
            }
        }
        TileTagBtn("[reset]", false, pad = 8) { onReset() }
    }
}

@Composable
internal fun TileNotice(text: String) {
    Text("! $text", color = AMBER, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp))
}

@Composable
internal fun TileSkeleton() {
    val t = rememberInfiniteTransition(label = "tsk")
    val a by t.animateFloat(0.18f, 0.42f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "tska")
    Box(Modifier.fillMaxWidth().height(40.dp).background(VxSurface3.copy(alpha = a), RoundedCornerShape(6.dp)))
}

internal class TileFile(
    val id: String,
    val name: String,
    val channel: String,
    val meta: String,
    val installed: Boolean,
    val status: String?,
    val onInstall: () -> Unit,
    val mc: List<String> = emptyList(),
    val loaders: List<String> = emptyList()
)

private class VerGroup(val mc: String, val loader: String, val files: List<TileFile>) {
    val key = "$mc|$loader"
}

/** Новые версии выше; снапшоты и прочие нечисловые в конце. */
private fun verCmp(a: String, b: String): Int {
    val x = a.split('.').map { it.toIntOrNull() }
    val y = b.split('.').map { it.toIntOrNull() }
    val xn = x.all { it != null }
    val yn = y.all { it != null }
    if (xn != yn) return if (xn) -1 else 1
    if (!xn) return b.compareTo(a)
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = (y.getOrNull(i) ?: 0) - (x.getOrNull(i) ?: 0)
        if (d != 0) return d
    }
    return 0
}

private fun groupFiles(files: List<TileFile>, byLoader: Boolean): List<VerGroup> {
    val m = LinkedHashMap<Pair<String, String>, MutableList<TileFile>>()
    files.forEach { f ->
        val vs = f.mc.distinct().ifEmpty { listOf("other") }
        val ls = if (byLoader) f.loaders.distinct().ifEmpty { listOf("") } else listOf("")
        vs.forEach { v -> ls.forEach { l -> m.getOrPut(v to l) { ArrayList() }.add(f) } }
    }
    return m.map { VerGroup(it.key.first, it.key.second, it.value) }
        .sortedWith(Comparator { a, b -> verCmp(a.mc, b.mc).takeIf { it != 0 } ?: a.loader.compareTo(b.loader) })
}

@Composable
private fun TileFileLine(f: TileFile) {
    val busy = f.status == tr("Loading…")
    val ok = f.installed || f.status?.startsWith(tr("Installed")) == true
    val ch = when (f.channel) { "release" -> VxGreen; "beta" -> AMBER; else -> RED }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().tactile(!busy) { f.onInstall() }.heightIn(min = 44.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                when (f.channel) { "release" -> "R"; "beta" -> "B"; else -> "A" },
                color = ch, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(f.name, color = VxText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
                Text(f.meta, color = VxTextMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                f.status?.takeIf { it != tr("Loading…") && !it.startsWith(tr("Installed")) }?.let {
                    Text(it, color = RED, fontSize = 10.sp, maxLines = 2)
                }
            }
            if (busy) Text("…", color = VxTextMuted, fontSize = 12.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}

@Composable
internal fun TileDetail(
    title: String,
    author: String,
    description: String,
    iconUrl: Any?,
    fav: Boolean,
    mc: String,
    onlyMc: Boolean,
    onlyRelease: Boolean,
    loading: Boolean,
    error: String?,
    links: List<Pair<String, String>>,
    files: List<TileFile>,
    onClose: () -> Unit,
    onFav: () -> Unit,
    onToggleMc: () -> Unit,
    onToggleRelease: () -> Unit,
    onLink: (String) -> Unit,
    modifier: Modifier,
    byLoader: Boolean = false,
    myMc: String = "",
    myLoader: String? = null
) {
    val groups = groupFiles(files, byLoader)
    val mine = groups.firstOrNull { it.mc == myMc && (!byLoader || myLoader == null || it.loader == myLoader) }?.key
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    val opened = remember(title) { mutableStateMapOf<String, Boolean>() }
    var jumped by remember(title) { mutableStateOf(false) }
    LaunchedEffect(title, loading, files.size) {
        if (!jumped && !loading && files.isNotEmpty()) {
            kotlinx.coroutines.delay(100)
            val i = groups.indexOfFirst { it.key == mine }
            // 5 постоянных строк над списком версий
            if (i >= 0) ls.animateScrollToItem(5 + i)
            jumped = true
        }
    }
    LazyColumn(
        modifier.padding(horizontal = 2.dp).thinScrollbar(ls, VxGreen), state = ls,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TileTagBtn("[<] back", false, pad = 8, onClick = onClose)
                Spacer(Modifier.weight(1f))
                TileTagBtn(if (fav) "[x] fav" else "[ ] fav", fav, pad = 8, onClick = onFav)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = iconUrl, contentDescription = title,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(VxSurface2),
                    contentScale = ContentScale.Crop
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = VxText, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong())
                    Text(tr("by {0}", author), color = VxTextMuted, fontSize = 10.sp)
                    Text(description, color = VxTextSecondary, fontSize = 11.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                links.forEach { (n, u) -> TileTagBtn("[$n]", false, pad = 8) { onLink(u) } }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                if (mc.isNotBlank()) TileTagBtn(if (onlyMc) tr("[x] only {0}", mc) else tr("[ ] only {0}", mc), onlyMc, pad = 8, onClick = onToggleMc)
                TileTagBtn(if (onlyRelease) "[x] releases" else "[ ] releases", onlyRelease, pad = 8, onClick = onToggleRelease)
            }
        }
        item { Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3)) }
        if (loading) item { Text(tr("loading..."), color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(4.dp)) }
        error?.let { e -> item { Text(e, color = RED, fontSize = 12.sp, modifier = Modifier.padding(4.dp)) } }
        if (!loading && error == null && files.isEmpty()) {
            item { Text(tr("no files for these filters, try clearing them"), color = VxTextSecondary, fontSize = 12.sp, modifier = Modifier.padding(4.dp)) }
        }
        groups.forEach { g ->
            val open = opened[g.key] ?: (g.key == mine)
            item(key = "h/" + g.key) {
                Row(
                    Modifier.fillMaxWidth().tactile { opened[g.key] = !open }.heightIn(min = 40.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(if (open) "v" else ">", color = VxTextMuted, fontSize = 12.sp)
                    Text(
                        g.mc + (if (g.loader.isEmpty()) "" else " " + prettyLoader(g.loader)),
                        color = if (g.key == mine) VxGreen else VxText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text("(${g.files.size})", color = VxTextMuted, fontSize = 11.sp)
                }
            }
            if (open) items(g.files, key = { g.key + "/" + it.id }) { f -> TileFileLine(f) }
        }
    }
}

@Composable
internal fun TileFileRow(name: String, meta: String, on: Boolean, isMod: Boolean, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    name, color = if (on) VxText else VxTextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = androidx.compose.ui.Modifier.pingPong()
                )
                Text(meta, color = VxTextSecondary, fontSize = 10.sp)
            }
            if (isMod) TileAct(if (on) "[x]" else "[ ]", on) { onToggle(!on) }
            TileAct("[del]", false) { onDelete() }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}

@Composable
internal fun TileVersionRow(id: String, type: String, installed: Boolean, pct: Int?, onClick: () -> Unit, date: String = "") {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().tactile(pct == null, onClick).heightIn(min = 44.dp).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(id, color = VxText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = androidx.compose.ui.Modifier)
                    Text(type, color = VxTextMuted, fontSize = 11.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier)
                }
                if (date.isNotEmpty()) Text(date, color = VxTextMuted, fontSize = 10.sp, maxLines = 1, modifier = androidx.compose.ui.Modifier)
            }
            if (pct != null) Text("$pct%", color = VxGreen, fontSize = 12.sp)
        }
        if (pct != null) Box(Modifier.fillMaxWidth((pct / 100f).coerceIn(0f, 1f)).height(2.dp).background(VxGreen))
        else Box(Modifier.fillMaxWidth().height(1.dp).background(VxSurface3))
    }
}
