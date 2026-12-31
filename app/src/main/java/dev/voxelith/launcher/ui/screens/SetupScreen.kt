package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.setup.ItemState
import dev.voxelith.launcher.setup.SetupController
import dev.voxelith.launcher.setup.SetupItem
import dev.voxelith.launcher.setup.SetupPhase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BgDark = Color(0xFF0A0F1E)
private val Green = Color(0xFF3DDC84)
private val Cyan = Color(0xFF3FD2E8)
private val Blue = Color(0xFF5B8CFF)
private val Red = Color(0xFFFF5C6C)
private val TextMain = Color(0xFFEAF0FF)
private val TextDim = Color(0xFF8E9BB8)

private val SuBg get() = dev.voxelith.launcher.ui.VxBackground
private val SuPanel get() = dev.voxelith.launcher.ui.VxSurface2
private val SuItemBg get() = dev.voxelith.launcher.ui.VxSurface3
private val SuText get() = dev.voxelith.launcher.ui.VxText
private val SuSec get() = dev.voxelith.launcher.ui.VxTextSecondary
private val SuAcc get() = dev.voxelith.launcher.ui.VxGreen

private val TsMono = FontFamily.Monospace

private fun tsBar(p: Float, n: Int = 16): String {
    val f = (p.coerceIn(0f, 1f) * n).toInt()
    return "[" + "#".repeat(f) + "-".repeat(n - f) + "]"
}

@Composable
private fun TsText(t: String, color: Color = SuText, size: Int = 13, bold: Boolean = false) =
    Text(
        tr(t), color = color, fontSize = size.sp, fontFamily = TsMono,
        fontWeight = if (bold) FontWeight.Bold else null, lineHeight = (size * 1.4f).sp
    )

@Composable
fun SetupScreen(c: SetupController, onFinish: () -> Unit) {
    val phase = c.phase
    LaunchedEffect(phase) {
        if (phase == SetupPhase.DONE) {
            delay(1900)
            onFinish()
        }
    }
    Box(Modifier.fillMaxSize().background(SuBg)) {
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val wide = maxWidth > maxHeight * 1.3f
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TsHeader(c)
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TsList(c, Modifier.weight(2.2f).fillMaxHeight())
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            TsInfo(c)
                            TsFooter(c, onFinish)
                        }
                    }
                } else {
                    TsList(c, Modifier.weight(1f).fillMaxWidth())
                    TsInfo(c)
                    TsFooter(c, onFinish)
                }
            }
        }
    }
}

@Composable
private fun TsHeader(c: SetupController) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TsText("voxelith", SuAcc, 14, true)
        TsText(" ~ first run", SuSec, 14)
        Spacer(Modifier.weight(1f))
        TsText("${c.doneCount}/${c.items.size}", SuSec, 13)
    }
}

@Composable
private fun TsInfo(c: SetupController) {
    val t = when (c.phase) {
        SetupPhase.READY -> tr("The launcher needs to unpack these files to run Minecraft. They are bundled with the app and must be extracted before first use. Press install to begin.")
        SetupPhase.RUNNING -> tr("Unpacking files. You will be taken to the home screen automatically when it finishes. Please wait.")
        SetupPhase.DONE -> tr("All set. Opening the home screen...")
        SetupPhase.ERROR -> tr("Installation failed.") + (c.error?.let { "\n" + it } ?: "")
    }
    TsText(t, SuText, 13)
}

@Composable
private fun TsFooter(c: SetupController, onFinish: () -> Unit) {
    val running = c.phase == SetupPhase.RUNNING
    val label = when (c.phase) {
        SetupPhase.READY -> "install"
        SetupPhase.RUNNING -> "installing"
        SetupPhase.ERROR -> "retry"
        SetupPhase.DONE -> "play"
    }
    val col = if (running) SuSec else SuAcc
    val shape = RoundedCornerShape(8.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TsText("${tsBar(c.overall, 24)} ${(c.overall * 100).toInt()}%", SuSec, 12)
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(shape).border(1.dp, col, shape)
                .clickable(enabled = !running) { if (c.phase == SetupPhase.DONE) onFinish() else c.start() },
            contentAlignment = Alignment.Center
        ) { TsText("[ ${tr(label)} ]", col, 15, true) }
    }
}

@Composable
private fun TsList(c: SetupController, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val ls = rememberLazyListState()
    val firstRunning = c.items.indexOfFirst { it.state == ItemState.RUNNING }
    LaunchedEffect(firstRunning) {
        if (firstRunning >= 0) ls.animateScrollToItem((firstRunning - 1).coerceAtLeast(0))
    }
    Box(modifier.clip(shape).background(SuPanel).border(1.dp, SuItemBg, shape)) {
        LazyColumn(
            state = ls, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(c.items, key = { _, item -> item.id }) { _, item -> TsRow(item) }
        }
    }
}

@Composable
private fun TsRow(item: SetupItem) {
    val st = item.state
    val spin = listOf("|", "/", "-", "\\")
    var f by remember { mutableStateOf(0) }
    if (st == ItemState.RUNNING) {
        LaunchedEffect(st) {
            while (true) {
                delay(110)
                f = (f + 1) % 4
            }
        }
    }
    val (mark, col) = when (st) {
        ItemState.IDLE -> "[ ]" to SuSec
        ItemState.RUNNING -> "[${spin[f]}]" to SuText
        ItemState.DONE -> "[x]" to SuAcc
        ItemState.ERROR -> "[!]" to Red
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Top) {
        TsText(mark, col, 14, true)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            TsText(item.title, SuText, 14, true)
            TsText(item.subtitle, SuSec, 12)
            if (st == ItemState.RUNNING) {
                TsText("> " + item.activity, SuSec, 12)
                TsText("${tsBar(item.progress)} ${(item.progress * 100).toInt()}%", SuAcc, 12)
            }
        }
    }
}

@Composable
private fun AnimatedBackdrop() {
    val t by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing))
    )
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val a = t * 2f * PI.toFloat()
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0F1E), Color(0xFF111B33))))
        fun glow(cx: Float, cy: Float, r: Float, col: Color) {
            drawCircle(
                brush = Brush.radialGradient(listOf(col, Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r,
                center = Offset(cx, cy)
            )
        }
        glow(w * (0.18f + 0.08f * sin(a)), h * (0.30f + 0.10f * cos(a)), w * 0.50f, Color(0x3330D158))
        glow(w * (0.85f + 0.06f * cos(a)), h * (0.78f + 0.08f * sin(a)), w * 0.45f, Color(0x335B8CFF))
        glow(w * 0.55f, h * (0.05f + 0.05f * sin(a)), w * 0.40f, Color(0x2233E0C9))
        for (i in 0 until 22) {
            val seed = (i * 0.618034f) % 1f
            val k = 1 + (i % 3)
            val x = ((seed * 7.3f) % 1f) * w
            val y = h * (1f - ((seed * 3.7f + t * k) % 1f))
            val s = 4f + (i % 4) * 3f
            val alpha = 0.10f + 0.10f * ((i % 3) / 2f)
            drawRect(
                Color.White.copy(alpha = alpha),
                topLeft = Offset(x - s / 2f, y - s / 2f),
                size = Size(s, s)
            )
        }
    }
}

@Composable
private fun VoxelLogo(logoSize: Dp) {
    val t by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing))
    )
    Canvas(Modifier.size(logoSize)) {
        val w = size.width
        val bob = sin(t * 2f * PI.toFloat()) * w * 0.03f
        val cx = w / 2f
        val cy = w / 2f + bob
        val r = w * 0.44f
        val k = 0.866f * r
        val top = Offset(cx, cy - r)
        val ur = Offset(cx + k, cy - r / 2f)
        val lr = Offset(cx + k, cy + r / 2f)
        val bot = Offset(cx, cy + r)
        val ll = Offset(cx - k, cy + r / 2f)
        val ul = Offset(cx - k, cy - r / 2f)
        val mid = Offset(cx, cy)
        fun face(a: Offset, b: Offset, c: Offset, d: Offset, brush: Brush) {
            val p = Path().apply {
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            drawPath(p, brush)
            drawPath(p, Color(0x33000000), style = Stroke(width = w * 0.015f))
        }
        face(top, ur, mid, ul, Brush.linearGradient(listOf(Color(0xFFA8F8C6), Color(0xFF3DDC84)), Offset(cx - k, cy - r), Offset(cx + k, cy)))
        face(ul, mid, bot, ll, Brush.linearGradient(listOf(Color(0xFF2FB36B), Color(0xFF1F7F4C)), Offset(cx - k, cy), Offset(cx, cy + r)))
        face(mid, ur, lr, bot, Brush.linearGradient(listOf(Color(0xFF1C6E43), Color(0xFF124D2F)), Offset(cx, cy), Offset(cx + k, cy + r)))
    }
}

@Composable
private fun BrandTitle() {
    Text(
        "Voxelith",
        style = TextStyle(
            brush = Brush.horizontalGradient(listOf(Color(0xFFA8F8C6), Cyan, Blue)),
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
    )
}

@Composable
private fun ItemsCard(c: SetupController, modifier: Modifier) {
    val shape = RoundedCornerShape(30.dp)
    val listState = rememberLazyListState()
    LaunchedEffect(c.currentIndex) {
        if (c.currentIndex >= 0) listState.animateScrollToItem((c.currentIndex - 1).coerceAtLeast(0))
    }
    Box(modifier.clip(shape).background(Color(0x14FFFFFF)).border(1.dp, Color(0x22FFFFFF), shape)) {
        LazyColumn(
            state = listState,
            modifier = (Modifier.fillMaxSize()).thinScrollbar(listState, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(c.items, key = { _, item -> item.id }) { i, item ->
androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.drumItem(listState, i)) { SetupRow(item, i) 
}}
        }
    }
}

@Composable
private fun SetupRow(item: SetupItem, index: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(55L * index.coerceAtMost(10))
        shown = true
    }
    val state = item.state
    val p by animateFloatAsState(item.progress, tween(260, easing = LinearOutSlowInEasing))
    val shape = RoundedCornerShape(18.dp)
    val borderColor by animateColorAsState(
        when (state) {
            ItemState.DONE -> Green.copy(alpha = 0.45f)
            ItemState.RUNNING -> Cyan.copy(alpha = 0.55f)
            ItemState.ERROR -> Red.copy(alpha = 0.60f)
            else -> Color(0x1FFFFFFF)
        }
    )
    val bgColor by animateColorAsState(
        when (state) {
            ItemState.DONE -> Color(0x1A3DDC84)
            ItemState.RUNNING -> Color(0x1A3FD2E8)
            ItemState.ERROR -> Color(0x1AFF5C6C)
            else -> Color(0x0FFFFFFF)
        }
    )
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 4 }
    ) {
        Column(Modifier.fillMaxWidth().clip(shape).background(bgColor).border(1.dp, borderColor, shape)) {
            ProgressStrip(p, state)
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(item.emoji, state)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(item.subtitle, color = TextDim, fontSize = 12.sp, lineHeight = 15.sp)
                }
                Spacer(Modifier.width(10.dp))
                StatusSlot(state, p)
            }
        }
    }
}

@Composable
private fun ProgressStrip(p: Float, state: ItemState) {
    val shimmer by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing))
    )
    Canvas(Modifier.fillMaxWidth().height(5.dp)) {
        drawRect(Color(0x14FFFFFF))
        val fw = size.width * p
        if (fw > 0f) {
            val brush: Brush = when (state) {
                ItemState.DONE -> Brush.horizontalGradient(listOf(Green, Color(0xFF7CF0A8)))
                ItemState.ERROR -> SolidColor(Red)
                else -> Brush.horizontalGradient(listOf(Blue, Cyan))
            }
            drawRect(brush, size = Size(fw, size.height))
            if (state == ItemState.RUNNING) {
                clipRect(0f, 0f, fw, size.height) {
                    val bw = 90f
                    val x = -bw + (fw + bw) * shimmer
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0x66FFFFFF), Color.Transparent),
                            startX = x,
                            endX = x + bw
                        ),
                        topLeft = Offset(x, 0f),
                        size = Size(bw, size.height)
                    )
                }
            }
        }
    }
}

@Composable
private fun IconTile(kind: String, state: ItemState) {
    val colors = when (state) {
        ItemState.DONE -> listOf(Color(0xFF1F6B45), Color(0xFF2DAA6B))
        ItemState.RUNNING -> listOf(Color(0xFF1E4F8F), Color(0xFF2B86C5))
        ItemState.ERROR -> listOf(Color(0xFF8F2A3A), Color(0xFFC5424F))
        else -> listOf(Color(0xFF2A3350), Color(0xFF3A4668))
    }
    val tint = when (state) {
        ItemState.DONE -> Color(0xFF9CF5C2)
        ItemState.RUNNING -> Color(0xFF8FE6F5)
        ItemState.ERROR -> Color(0xFFFFB3BC)
        else -> Color(0xFFB8C7F0)
    }
    Box(
        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(34.dp)) {
            when (kind) {
                "java" -> drawJavaGlyph(tint)
                "lib" -> drawLibGlyph(tint)
                "window" -> drawWindowGlyph(tint)
                else -> drawGpuGlyph(tint)
            }
        }
    }
}

@Composable
private fun StatusSlot(state: ItemState, p: Float) {
    Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
        when (state) {
            ItemState.DONE -> CheckBadge(32.dp, Green)
            ItemState.RUNNING -> Text("${(p * 100).toInt()}%", color = Cyan, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            ItemState.ERROR -> Box(Modifier.size(30.dp).clip(CircleShape).background(Red), contentAlignment = Alignment.Center) {
                Text("!", color = Color.White, fontWeight = FontWeight.Bold)
            }
            else -> Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0x44FFFFFF)))
        }
    }
}

@Composable
private fun CheckBadge(badgeSize: Dp, color: Color) {
    val pop = remember { Animatable(0f) }
    val tick = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f)) }
        launch { tick.animateTo(1f, tween(380, delayMillis = 140, easing = FastOutSlowInEasing)) }
    }
    Canvas(Modifier.size(badgeSize)) {
        val s = size.minDimension
        drawCircle(color, radius = s / 2f * pop.value.coerceAtLeast(0f))
        val full = Path().apply {
            moveTo(s * 0.27f, s * 0.52f)
            lineTo(s * 0.43f, s * 0.67f)
            lineTo(s * 0.73f, s * 0.35f)
        }
        val pm = PathMeasure()
        pm.setPath(full, false)
        val seg = Path()
        pm.getSegment(0f, pm.length * tick.value, seg, true)
        drawPath(seg, Color(0xFF06241A), style = Stroke(width = s * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun OverallRing(progress: Float, done: Boolean, ringSize: Dp, caption: String) {
    val p by animateFloatAsState(progress, tween(420, easing = FastOutSlowInEasing))
    Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.075f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(Color(0x1FFFFFFF), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (p > 0.003f) {
                rotate(-90f) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Blue, Cyan, Green, Blue)),
                        startAngle = 0f,
                        sweepAngle = 360f * p,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        if (done) {
            CheckBadge(ringSize * 0.42f, Green)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${(p * 100).toInt()}%", color = TextMain, fontSize = (ringSize.value * 0.2f).sp, fontWeight = FontWeight.Bold)
                Text(caption, color = TextDim, fontSize = (ringSize.value * 0.085f).coerceAtLeast(10f).sp)
            }
        }
    }
}

@Composable
private fun SidePanel(c: SetupController, onFinish: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VoxelLogo(42.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                BrandTitle()
                Text(tr("First run"), color = TextDim, fontSize = 12.sp)
            }
        }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val d = minOf(maxWidth, maxHeight)
            OverallRing(c.overall, c.phase == SetupPhase.DONE, d.coerceAtMost(150.dp), tr("{0} of {1}", c.doneCount, c.items.size))
        }
        StatusText(c)
        Spacer(Modifier.height(10.dp))
        ActionButton(c, onFinish, Modifier.fillMaxWidth(0.9f))
    }
}

@Composable
private fun StatusText(c: SetupController) {
    Crossfade(targetState = c.status, animationSpec = tween(300)) { s ->
        Text(s, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
    }
    val err = c.error
    if (err != null) {
        Text(err, color = Red, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun CompactHeader(c: SetupController) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        VoxelLogo(46.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            BrandTitle()
            Text(c.status, color = TextDim, fontSize = 13.sp, maxLines = 1)
        }
        OverallRing(c.overall, c.phase == SetupPhase.DONE, 72.dp, "${c.doneCount}/${c.items.size}")
    }
}

@Composable
private fun ActionButton(c: SetupController, onFinish: () -> Unit, modifier: Modifier) {
    when (c.phase) {
        SetupPhase.READY -> PrimaryButton(tr("Install"), true, false, listOf(Blue, Cyan), { c.start() }, modifier)
        SetupPhase.RUNNING -> PrimaryButton(tr("Installing… {0}%", (c.overall * 100).toInt()), false, true, listOf(Blue, Cyan), {}, modifier)
        SetupPhase.ERROR -> PrimaryButton(tr("Retry"), true, false, listOf(Color(0xFFFF8A5B), Red), { c.start() }, modifier)
        SetupPhase.DONE -> PrimaryButton(tr("Play"), true, false, listOf(Green, Cyan), onFinish, modifier)
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    enabled: Boolean,
    busy: Boolean,
    gradient: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed && enabled) 0.96f else 1f, spring(dampingRatio = 0.6f))
    val shimmer by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart)
    )
    val shape = RoundedCornerShape(30.dp)
    val bg: Brush = if (enabled || busy) Brush.horizontalGradient(gradient) else Brush.horizontalGradient(listOf(Color(0xFF2B3550), Color(0xFF2B3550)))
    Box(
        modifier
            .height(50.dp)
            .scale(sc)
            .clip(shape)
            .background(bg)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            Canvas(Modifier.matchParentSizeCompat()) {
                val bw = size.width * 0.35f
                val x = -bw + (size.width + bw) * shimmer
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0x55FFFFFF), Color.Transparent),
                        startX = x,
                        endX = x + bw
                    ),
                    topLeft = Offset(x, 0f),
                    size = Size(bw, size.height)
                )
            }
        }
        Text(
            text,
            color = if (busy) Color.White else Color(0xFF06101F),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxSize()


private fun shade(c: Color, f: Float) =
    Color((c.red * f).coerceIn(0f, 1f), (c.green * f).coerceIn(0f, 1f), (c.blue * f).coerceIn(0f, 1f), c.alpha)

private fun DrawScope.drawJavaGlyph(tint: Color) {
    val s = size.minDimension
    val body = Path().apply {
        moveTo(s * 0.18f, s * 0.40f); lineTo(s * 0.66f, s * 0.40f); lineTo(s * 0.62f, s * 0.68f)
        quadraticBezierTo(s * 0.60f, s * 0.76f, s * 0.52f, s * 0.76f); lineTo(s * 0.32f, s * 0.76f)
        quadraticBezierTo(s * 0.24f, s * 0.76f, s * 0.22f, s * 0.68f); close()
    }
    drawPath(body, Brush.verticalGradient(listOf(Color.White, shade(tint, 0.85f)), startY = s * 0.40f, endY = s * 0.76f))
    drawOval(Color(0xFF7A4B24), Offset(s * 0.20f, s * 0.37f), Size(s * 0.44f, s * 0.08f))
    drawArc(Color.White, -90f, 180f, false, Offset(s * 0.56f, s * 0.46f), Size(s * 0.20f, s * 0.20f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
    drawRoundRect(tint, Offset(s * 0.12f, s * 0.79f), Size(s * 0.62f, s * 0.05f), CornerRadius(s * 0.025f))
    for (i in 0..2) {
        val x = s * (0.30f + 0.12f * i)
        val p = Path().apply {
            moveTo(x, s * 0.33f)
            cubicTo(x - s * 0.06f, s * 0.26f, x + s * 0.06f, s * 0.20f, x, s * 0.12f)
        }
        drawPath(p, tint.copy(alpha = 0.55f + 0.15f * i), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.isoCube(cx: Float, cy: Float, r: Float, tint: Color) {
    val k = 0.866f * r
    val top = Offset(cx, cy - r)
    val ur = Offset(cx + k, cy - r / 2f)
    val lr = Offset(cx + k, cy + r / 2f)
    val bot = Offset(cx, cy + r)
    val ll = Offset(cx - k, cy + r / 2f)
    val ul = Offset(cx - k, cy - r / 2f)
    val mid = Offset(cx, cy)
    fun face(a: Offset, b: Offset, c: Offset, d: Offset, col: Color) {
        val p = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
        drawPath(p, col)
        drawPath(p, Color(0x44000000), style = Stroke(r * 0.07f))
    }
    face(top, ur, mid, ul, shade(tint, 1.12f))
    face(ul, mid, bot, ll, shade(tint, 0.82f))
    face(mid, ur, lr, bot, shade(tint, 0.60f))
}

private fun DrawScope.drawLibGlyph(tint: Color) {
    val s = size.minDimension
    val r = s * 0.17f
    isoCube(s * 0.34f, s * 0.66f, r, tint)
    isoCube(s * 0.66f, s * 0.66f, r, tint)
    isoCube(s * 0.50f, s * 0.38f, r, tint)
}

private fun DrawScope.drawWindowGlyph(tint: Color) {
    val s = size.minDimension
    val l = s * 0.10f
    val t = s * 0.16f
    val w = s * 0.80f
    val h = s * 0.68f
    val rad = CornerRadius(s * 0.09f)
    drawRoundRect(Color(0xFFEAF2FF), Offset(l, t), Size(w, h), rad)
    drawRoundRect(tint, Offset(l, t), Size(w, s * 0.17f), rad)
    drawRect(tint, Offset(l, t + s * 0.09f), Size(w, s * 0.08f))
    for (i in 0..2) {
        drawCircle(Color.White.copy(alpha = 0.9f), s * 0.022f, Offset(l + s * (0.08f + 0.065f * i), t + s * 0.085f))
    }
    val base = t + h - s * 0.04f
    val m = Path().apply {
        moveTo(l + s * 0.04f, base)
        lineTo(l + s * 0.26f, t + s * 0.30f)
        lineTo(l + s * 0.42f, base - s * 0.14f)
        lineTo(l + s * 0.56f, t + s * 0.36f)
        lineTo(l + w - s * 0.04f, base)
        close()
    }
    drawPath(m, Brush.verticalGradient(listOf(Color(0xFF52C27E), Color(0xFF1F7F4C)), startY = t + s * 0.3f, endY = base))
    drawCircle(Color(0xFFFFD25A), s * 0.05f, Offset(l + w - s * 0.16f, t + s * 0.29f))
}

private fun DrawScope.drawGpuGlyph(tint: Color) {
    val s = size.minDimension
    val a = s * 0.24f
    val b = s * 0.76f
    val pw = s * 0.035f
    for (i in 0..3) {
        val p = s * (0.31f + 0.12f * i)
        val col = tint.copy(alpha = 0.85f)
        drawLine(col, Offset(p, s * 0.12f), Offset(p, a), pw, StrokeCap.Round)
        drawLine(col, Offset(p, b), Offset(p, s * 0.88f), pw, StrokeCap.Round)
        drawLine(col, Offset(s * 0.12f, p), Offset(a, p), pw, StrokeCap.Round)
        drawLine(col, Offset(b, p), Offset(s * 0.88f, p), pw, StrokeCap.Round)
    }
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFF2B3A67), Color(0xFF16203D)), Offset(a, a), Offset(b, b)),
        Offset(a, a), Size(b - a, b - a), CornerRadius(s * 0.07f)
    )
    drawRoundRect(tint, Offset(a, a), Size(b - a, b - a), CornerRadius(s * 0.07f), style = Stroke(s * 0.03f))
    val tri = Path().apply {
        moveTo(s * 0.50f, s * 0.34f); lineTo(s * 0.64f, s * 0.62f); lineTo(s * 0.36f, s * 0.62f); close()
    }
    drawPath(tri, tint.copy(alpha = 0.28f))
    drawPath(tri, tint, style = Stroke(s * 0.03f, join = StrokeJoin.Round))
    for (pt in listOf(Offset(0.50f, 0.34f), Offset(0.64f, 0.62f), Offset(0.36f, 0.62f))) {
        drawCircle(Color.White, s * 0.022f, Offset(s * pt.x, s * pt.y))
    }
}
