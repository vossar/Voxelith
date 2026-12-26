package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import dev.voxelith.launcher.core.LaunchLog
import dev.voxelith.launcher.ui.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val UPLOAD_LIMIT = 2 * 1024 * 1024

@Composable
private fun LogBtn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        "[ $text ]", color = if (enabled) VxText else VxTextMuted, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(VxSurface3)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)
    )
}

@Composable
private fun LogBox(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.width(340.dp).clip(RoundedCornerShape(6.dp)).background(VxSurface).padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp), content = content
)

private fun chooser(ctx: Context, i: Intent) {
    runCatching { ctx.startActivity(Intent.createChooser(i, null)) }
        .onFailure { Toast.makeText(ctx, tr("No app to share with"), Toast.LENGTH_SHORT).show() }
}

internal fun upload(content: String): String {
    val c = URL("https://api.mclo.gs/1/log").openConnection() as HttpURLConnection
    try {
        c.requestMethod = "POST"
        c.connectTimeout = 20000
        c.readTimeout = 60000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(("content=" + URLEncoder.encode(content, "UTF-8")).toByteArray()) }
        val body = (if (c.responseCode < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        val j = org.json.JSONObject(body)
        if (!j.optBoolean("success")) error(j.optString("error", "HTTP ${c.responseCode}"))
        return j.getString("url")
    } finally {
        c.disconnect()
    }
}

/** 0: меню, 1: просмотр, 2: предупреждение, 3: загрузка, 4: ошибка. */
@Composable
fun LaunchLogDialog(id: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) { text = withContext(Dispatchers.IO) { runCatching { LaunchLog.text(ctx, id) }.getOrElse { it.toString() } } }
    val canUpload = text?.let { it.toByteArray().size <= UPLOAD_LIMIT } == true

    if (step == 1) {
        LogViewer(text.orEmpty()) { step = 0 }
        return
    }
    Dialog(onDismissRequest = { if (step != 3) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LogBox {
            when (step) {
                0 -> {
                    LogBtn(tr("View"), text != null) { step = 1 }
                    LogBtn(tr("Share log"), text != null) {
                        runCatching {
                            val f = File(ctx.cacheDir, "share/launch.log")
                            f.parentFile?.mkdirs()
                            f.writeText(text.orEmpty())
                            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".vxfiles", f)
                            val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            i.clipData = android.content.ClipData.newRawUri("log", uri)
                            chooser(ctx, i)
                        }.onFailure { error = it.toString(); step = 4 }
                    }
                    LogBtn(tr("Share link"), canUpload) { step = 2 }
                    LogBtn(tr("Close")) { onClose() }
                }
                2 -> {
                    Text(tr("The launcher will upload the game log to the public site mclo.gs. You get a link that lets anyone see the log."), color = VxText, fontSize = 13.sp)
                    LogBtn(tr("Send")) {
                        step = 3
                        job = scope.launch {
                            val res = withContext(Dispatchers.IO) { runCatching { upload(text.orEmpty()) } }
                            res.onSuccess { url ->
                                clip.setText(AnnotatedString(url))
                                Toast.makeText(ctx, tr("Link copied"), Toast.LENGTH_SHORT).show()
                                chooser(ctx, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url))
                                step = 0
                            }.onFailure { error = it.message ?: it.toString(); step = 4 }
                        }
                    }
                    LogBtn(tr("Cancel")) { step = 0 }
                }
                3 -> {
                    Text(tr("Uploading the log to https://mclo.gs"), color = VxText, fontSize = 13.sp)
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = VxGreen)
                    LogBtn(tr("Cancel")) { job?.cancel(); step = 0 }
                }
                else -> {
                    Text(tr("Failed: {0}", error), color = VxText, fontSize = 13.sp)
                    LogBtn(tr("Close")) { step = 0 }
                }
            }
        }
    }
}

private val NUM = Regex("\\d+(\\.\\d+)*")

private fun paint(s: String) = buildAnnotatedString {
    append(s)
    NUM.findAll(s).forEach { addStyle(SpanStyle(color = Color(0xFF569CD6)), it.range.first, it.range.last + 1) }
}

@Composable
private fun LogViewer(text: String, onBack: () -> Unit) {
    val lines = remember(text) { text.trimEnd('\n').split('\n').flatMap { if (it.length > 1000) it.chunked(1000) else listOf(it) } }
    val list = rememberLazyListState()
    val h = rememberScrollState()
    val scope = rememberCoroutineScope()
    var fontSp by remember { mutableStateOf(12f) }
    var bar by remember { mutableStateOf(true) }
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSp.sp, color = Color(0xFFD4D4D4))
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val charW = remember(density, fontSp) { with(density) { (measurer.measure("0".repeat(100), style).size.width / 100f).toDp() } }
    val gutter = charW * (lines.size.toString().length + 1) + 4.dp
    val longest = remember(lines) { lines.maxOfOrNull { it.length } ?: 0 }
    var dragging by remember { mutableStateOf(false) }
    var bubble by remember { mutableStateOf(false) }
    LaunchedEffect(list.isScrollInProgress, dragging) {
        if (list.isScrollInProgress || dragging) bubble = true else { delay(900); bubble = false }
    }
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -4f) bar = false else if (available.y > 4f) bar = true
                return Offset.Zero
            }
        }
    }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val root = LocalView.current
        SideEffect {
            (root.parent as? DialogWindowProvider)?.window?.let { w ->
                val bars = WindowCompat.getInsetsController(w, root)
                bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                bars.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        Column(Modifier.fillMaxSize().background(VxBackground).windowInsetsPadding(dev.voxelith.launcher.ui.VxCutout.horizontal)) {
            AnimatedVisibility(bar) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("←", color = VxText, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 12.dp, vertical = 8.dp))
                    Text(tr("Launch log"), color = VxText, fontSize = 16.sp, fontFamily = FontFamily.Monospace)
                }
            }
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().background(Color(0xFF1E1E1E))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val e = awaitPointerEvent(PointerEventPass.Initial)
                                if (e.changes.count { it.pressed } >= 2) {
                                    val old = fontSp
                                    fontSp = (old * e.calculateZoom()).coerceIn(7f, 30f)
                                    val k = fontSp / old
                                    if (k != 1f) scope.launch { h.scrollTo((h.value * k).toInt()) }
                                    e.changes.forEach { it.consume() }
                                }
                            } while (e.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { bar = !bar } }
                    .nestedScroll(hideOnScroll)
            ) {
                val view = maxWidth
                val height = maxHeight
                val wide = maxOf(view, gutter + charW * (longest + 4))
                Box(Modifier.fillMaxSize().horizontalScroll(h)) {
                    LazyColumn(Modifier.width(wide).fillMaxHeight(), state = list, contentPadding = PaddingValues(bottom = 28.dp)) {
                        items(lines.size) { i ->
                            Row {
                                Text(
                                    "${i + 1}", style = style.copy(color = VxTextMuted), softWrap = false,
                                    modifier = Modifier.zIndex(1f).offset { IntOffset(h.value, 0) }.width(gutter)
                                        .background(Color(0xFF1E1E1E)).padding(start = 4.dp)
                                )
                                Text(paint(lines[i]), style = style, softWrap = false, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                if (lines.size > 1) {
                    val thumb = 44.dp
                    val pos = list.firstVisibleItemIndex.toFloat() / (lines.size - 1)
                    val y = (height - thumb - 28.dp) * pos
                    Box(
                        Modifier.align(Alignment.TopEnd).width(28.dp).fillMaxHeight().padding(bottom = 28.dp).pointerInput(lines.size) {
                            fun jump(py: Float) {
                                val i = (py / size.height * (lines.size - 1)).toInt().coerceIn(0, lines.size - 1)
                                scope.launch { list.scrollToItem(i) }
                            }
                            detectVerticalDragGestures(
                                onDragStart = { dragging = true; jump(it.y) },
                                onDragEnd = { dragging = false },
                                onDragCancel = { dragging = false }
                            ) { change, _ -> jump(change.position.y) }
                        }
                    ) {
                        Box(Modifier.align(Alignment.TopEnd).offset(y = y).width(8.dp).height(thumb).background(VxTextSecondary))
                    }
                    if (bubble) Text(
                        "L${list.firstVisibleItemIndex + 1}", color = VxText, fontSize = 18.sp, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.align(Alignment.TopEnd).offset(x = (-34).dp, y = y)
                            .clip(RoundedCornerShape(20.dp)).background(Color.Black).padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                val max = h.maxValue
                if (max in 1 until Int.MAX_VALUE) {
                    val track = view - 28.dp
                    val tw = maxOf(64.dp, track * (view / wide))
                    val x = (track - tw) * (h.value.toFloat() / max)
                    Box(
                        Modifier.align(Alignment.BottomStart).width(track).height(28.dp).pointerInput(max, tw) {
                            fun jump(px: Float) {
                                val t = tw.toPx()
                                val f = ((px - t / 2) / (size.width - t)).coerceIn(0f, 1f)
                                scope.launch { h.scrollTo((f * max).toInt()) }
                            }
                            detectHorizontalDragGestures(onDragStart = { jump(it.x) }) { change, _ -> jump(change.position.x) }
                        }
                    ) {
                        Box(Modifier.align(Alignment.BottomStart).offset(x = x).width(tw).height(8.dp).background(VxTextSecondary))
                    }
                }
            }
        }
    }
}
