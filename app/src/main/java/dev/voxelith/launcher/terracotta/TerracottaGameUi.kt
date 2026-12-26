package dev.voxelith.launcher.terracotta

import dev.voxelith.launcher.core.tr
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.net.VpnService
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.ui.components.pingPong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Точка входа из меню игры: ControlsHost ставит сюда обработчик. */
object TerracottaEntry { var open: (() -> Unit)? = null }

private val GBg = Color(0xF2101114)
private val GLine = Color(0xFF2A2C31)
private val GGreen = Color(0xFF3DDC84)
private val GText = Color(0xFFE6E6E6)
private val GMuted = Color(0xFF8A8D93)
private val GRed = Color(0xFFFF5C5C)
private val GAmber = Color(0xFFFFC857)
private val GCard = Color(0x14FFFFFF)
private val GMono = FontFamily.Monospace

private fun findActivity(c: Context): Activity? {
    var x: Context? = c
    while (x is ContextWrapper) {
        if (x is Activity) return x
        x = x.baseContext
    }
    return x as? Activity
}

private fun playerName(ctx: Context): String {
    val n = runCatching { dev.voxelith.launcher.account.Accounts.find(ctx, Prefs.account)?.name }.getOrNull()
    return if (n.isNullOrBlank()) tr("Anonymous player") else n
}

@Composable
private fun GT(t: String, color: Color = GText, size: Int = 13, bold: Boolean = false, modifier: Modifier = Modifier) =
    Text(t, color = color, fontSize = size.sp, fontFamily = GMono, fontWeight = if (bold) FontWeight.Bold else null,
        lineHeight = (size * 1.4f).sp, modifier = modifier)

@Composable
private fun GBtn(label: String, color: Color = GGreen, enabled: Boolean = true, onClick: () -> Unit) =
    Text("[ $label ]", color = color, fontSize = 13.sp, fontFamily = GMono,
        modifier = Modifier.alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp))

@Composable
private fun GDivider() = Box(Modifier.fillMaxWidth().height(1.dp).background(GLine))

@Composable
private fun GBar(modifier: Modifier = Modifier) {
    val tcAnim = rememberInfiniteTransition(label = "tcbar")
    val p by tcAnim.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "p")
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        drawRect(GLine)
        val w = size.width * 0.32f
        val x = (size.width + w) * p - w
        val a = x.coerceAtLeast(0f)
        val b = (x + w).coerceAtMost(size.width)
        if (b > a) drawRect(GGreen, Offset(a, 0f), Size(b - a, size.height))
    }
}

@Composable
private fun GCardBtn(icon: ImageVector?, title: String, desc: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(8.dp)).background(GCard)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), GText)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            GT(title, bold = true)
            Text(desc, color = GMuted, fontSize = 11.sp, fontFamily = GMono, maxLines = 1, softWrap = false,
                modifier = Modifier.pingPong())
        }
    }
}

private fun kindLabel(k: TcKind) = when (k) { TcKind.HOST -> tr("Host"); TcKind.LOCAL -> tr("You"); TcKind.GUEST -> tr("Guest") }

@Composable
private fun ProfileList(profiles: List<TcProfile>, modifier: Modifier) {
    Column(modifier) {
        GT(tr("Player list"), bold = true)
        GDivider()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
            profiles.forEach { p ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name ?: tr("Anonymous player"), color = GText, fontSize = 13.sp, fontFamily = GMono, maxLines = 1,
                            softWrap = false, modifier = Modifier.weight(1f, fill = false).pingPong())
                        Spacer(Modifier.width(8.dp))
                        GT(kindLabel(p.kind), if (p.kind == TcKind.LOCAL) GGreen else GMuted, 11)
                    }
                    Text(p.vendor, color = GMuted, fontSize = 10.sp, fontFamily = GMono, maxLines = 1, softWrap = false,
                        modifier = Modifier.pingPong())
                }
            }
        }
    }
}

@Composable
private fun OkRoom(okText: String, label: String, code: String, copyTitle: String, copyDesc: String, backDesc: String,
                   profiles: List<TcProfile>, onCopy: () -> Unit, onExit: () -> Unit) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                GT(okText, bold = true, size = 14)
                Spacer(Modifier.height(4.dp))
                GDivider()
                Spacer(Modifier.height(4.dp))
                GT(label, GMuted, 11)
                GT(code, GGreen, 14)
            }
            Spacer(Modifier.height(6.dp))
            GCardBtn(Icons.Filled.ContentCopy, copyTitle, copyDesc, onClick = onCopy)
            Spacer(Modifier.height(6.dp))
            GCardBtn(null, tr("[<] Leave"), backDesc, onClick = onExit)
        }
        ProfileList(profiles, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun Progress(title: String, backDesc: String, onBack: () -> Unit, extra: (@Composable ColumnScope.() -> Unit)? = null) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GT(title, bold = true, size = 14)
            Spacer(Modifier.height(6.dp))
            GBar()
            Spacer(Modifier.height(8.dp))
            extra?.invoke(this)
        }
        Spacer(Modifier.height(6.dp))
        GCardBtn(null, tr("[<] Leave"), backDesc, onClick = onBack)
    }
}

private fun difficultyText(d: String): String? = when (d) {
    "EASIEST" -> tr("Great network: almost connected!")
    "SIMPLE" -> tr("Good network: connecting may take a while…")
    "MEDIUM" -> tr("Average network: fallback routes are on, the connection may fail")
    "TOUGH" -> tr("Poor network: fallback routes are on, the connection may fail")
    else -> null
}

@Composable
private fun CodeInput(onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    val type = remember(code) { if (code.isBlank()) null else TerracottaCore.roomType(code.trim()) }
    val err = code.isNotBlank() && type == null
    val hint = when (type) {
        "TERRACOTTA_LEGACY" -> tr("Terracotta invite code (old format)")
        "PCL2CE" -> tr("PCL CE invite code (old format)")
        "SCAFFOLDING" -> tr("Scaffolding invite code")
        else -> if (err) tr("Invalid invite code") else null
    }
    val shape = RoundedCornerShape(6.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GT(tr("Enter the invite code from the host"), bold = true, size = 14)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = code, onValueChange = { code = it.replace("\n", "") }, singleLine = true,
            textStyle = TextStyle(color = GText, fontSize = 14.sp, fontFamily = GMono),
            cursorBrush = SolidColor(GGreen),
            modifier = Modifier.fillMaxWidth().background(Color(0x22FFFFFF), shape)
                .border(1.dp, if (err) GRed else GLine, shape).padding(10.dp),
            decorationBox = { inner ->
                Box {
                    if (code.isEmpty()) GT("U/XXXX-XXXX-XXXX-XXXX", GMuted, 14)
                    inner()
                }
            }
        )
        if (hint != null) GT(hint, if (err) GRed else GMuted, 11, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(6.dp))
        Row {
            GBtn(tr("paste")) {
                val clip = runCatching { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip }.getOrNull()
                val t = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
                if (!t.isNullOrBlank()) code = t.trim().replace("\n", "")
            }
            GBtn(tr("cancel"), GMuted) { onCancel() }
            GBtn(tr("confirm")) {
                val c = code.trim()
                if (err || c.isEmpty() || TerracottaCore.roomType(c) == null) TerracottaCore.toast(tr("Invalid invite code"))
                else onConfirm(c)
            }
        }
    }
}

@Composable
private fun TerracottaPanel(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var initErr by remember { mutableStateOf<String?>(null) }
    var logText by remember { mutableStateOf<String?>(null) }
    var collecting by remember { mutableStateOf(false) }
    var askCode by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!TerracottaCore.initialized) {
            val e = withContext(Dispatchers.IO) { TerracottaCore.init(ctx) }
            if (e != null) initErr = e else TerracottaCore.setWaiting(true)
        }
    }

    fun showLog() {
        scope.launch(Dispatchers.IO) {
            collecting = true
            val t = TerracottaCore.logs()
            logText = t
            collecting = false
        }
    }

    fun go(code: String?) {
        scope.launch(Dispatchers.Main) {
            TerracottaCore.interactive = false
            val r = withContext(Dispatchers.IO) { runCatching { TerracottaNodes.resolve(ctx) } }
            val nodes = r.getOrElse {
                TerracottaCore.toast(tr("Invalid node address: ") + (it.message ?: ""))
                TerracottaCore.interactive = true
                return@launch
            }
            val name = playerName(ctx)
            val ok = if (code == null) TerracottaCore.startHost(name, nodes) else TerracottaCore.startGuest(code, name, nodes)
            if (!ok && code != null) TerracottaCore.toast(tr("Invalid invite code"))
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.fillMaxSize().zIndex(20f)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.92f).clip(shape).background(GBg).border(1.dp, GLine, shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(14.dp)
        ) {
            GT(tr("Multiplayer menu"), bold = true, size = 15)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val st = TerracottaCore.state
                val log = logText
                val ie = initErr
                if (ie != null) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        GT(tr("Failed to load the multiplayer core:"), GRed, 12)
                        GT(ie, GMuted, 10)
                    }
                } else if (log != null) {
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { GT(log, GText, 10) }
                        Spacer(Modifier.height(6.dp))
                        GCardBtn(null, tr("[<] Leave"), tr("Close the log and return to the features page.")) { logText = null }
                    }
                } else if (askCode) {
                    CodeInput(onConfirm = { c -> askCode = false; go(c) }, onCancel = { askCode = false })
                } else when (st) {
                    null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GBar(Modifier.fillMaxWidth(0.6f)) }
                    is TcState.Waiting -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GCardBtn(Icons.Filled.Home, tr("I want to create a session"),
                            tr("Create a room and get an invite code to play with friends"),
                            enabled = TerracottaCore.interactive) { go(null) }
                        GCardBtn(Icons.Filled.Group, tr("I want to join a session"),
                            tr("Enter the invite code from the host to enter the game world"),
                            enabled = TerracottaCore.interactive) { askCode = true }
                        if (!TerracottaCore.interactive) GBar()
                    }
                    is TcState.HostScanning -> Progress(tr("Scanning for LAN worlds"),
                        tr("This will also stop scanning for LAN worlds."), { TerracottaCore.setWaiting(true) }) {
                        GT(tr("Open a world, press ESC, choose \"Open to LAN\", then \"Start LAN World\"."), GMuted, 11)
                    }
                    is TcState.HostStarting -> Progress(tr("Creating the room"), tr("This will stop creating the room."), { TerracottaCore.setWaiting(true) })
                    is TcState.HostOk -> OkRoom(
                        tr("Room created"), tr("Invite code (copied):"), st.code,
                        tr("Copy invite code"),
                        tr("Remind your friends to choose guest mode in multiplayer and enter this invite code."),
                        tr("This will also close the room: other guests will leave and cannot return."),
                        TerracottaCore.profiles,
                        { TerracottaCore.copyText("terracotta invite code", st.code, tr("Invite code copied to the clipboard")) },
                        { TerracottaCore.setWaiting(true) })
                    is TcState.GuestConnecting -> Progress(tr("Joining the room"), tr("This will not stop other guests from joining the room."), { TerracottaCore.setWaiting(true) })
                    is TcState.GuestStarting -> Progress(tr("Joining the room"), tr("This will not stop other guests from joining the room."), { TerracottaCore.setWaiting(true) }) {
                        val d = difficultyText(st.difficulty)
                        if (d != null) {
                            val good = st.difficulty == "EASIEST" || st.difficulty == "SIMPLE"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (good) Icons.Filled.Info else Icons.Filled.Warning, null, Modifier.size(20.dp), if (good) GGreen else GAmber)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    GT(d, GText, 12)
                                    GT(tr("The success chance is estimated from host and client NAT types, for reference only!"), GMuted, 10)
                                }
                            }
                        }
                    }
                    is TcState.GuestOk -> OkRoom(
                        tr("You are in the room"),
                        tr("Start the game, choose Multiplayer and double-click \"Terracotta Lobby\". Backup address:"),
                        st.url ?: "",
                        tr("Copy backup address"), tr("Do not use this address unless you need to."),
                        tr("This will not stop other guests from joining the room."),
                        TerracottaCore.profiles,
                        { st.url?.let { TerracottaCore.copyText("terracotta server address", it, tr("Backup address copied to the clipboard")) } },
                        { TerracottaCore.setWaiting(true) })
                    is TcState.Failure -> Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            GT(TcState.failText(st.type), GRed, 13)
                            Spacer(Modifier.height(4.dp))
                            GDivider()
                            Spacer(Modifier.height(4.dp))
                            GT(tr("You can share logs from the launcher's multiplayer page to give more details about the error."), GMuted, 11)
                        }
                        Spacer(Modifier.height(6.dp))
                        GCardBtn(null, tr("[<] Leave"), tr("Try again")) { TerracottaCore.setWaiting(true) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    GT(tr("Terracotta version: ") + (TerracottaCore.terracottaVer ?: tr("loading…")), GMuted, 10)
                    GT(tr("EasyTier version: ") + (TerracottaCore.easyTierVer ?: tr("loading…")), GMuted, 10)
                }
                GBtn(if (logText != null) tr("refresh") else tr("view logs"), enabled = !collecting && TerracottaCore.initialized) { showLog() }
                GBtn(tr("close")) { onClose() }
            }
        }
    }
}

/** Всегда в композиции: обрабатывает запрос VPN от Terracotta; рисует меню, когда оно открыто. */
@Composable
fun TerracottaGameHost(visible: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var seen by remember { mutableIntStateOf(TerracottaCore.vpnRequests) }
    val n = TerracottaCore.vpnRequests
    LaunchedEffect(n) {
        if (n > seen) {
            seen = n
            try {
                val ask = VpnService.prepare(ctx)
                val act = findActivity(ctx)
                if (ask == null) TerracottaVpnService.start(ctx)
                else if (act != null) act.startActivityForResult(ask, TerracottaCore.REQ_VPN)
                else TerracottaCore.rejectVpn()
            } catch (t: Throwable) {
                TerracottaCore.rejectVpn()
            }
        }
    }
    if (visible) TerracottaPanel(onClose)
}
