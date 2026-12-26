package dev.voxelith.launcher.terracotta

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
    return if (n.isNullOrBlank()) "Анонимный игрок" else n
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
    val tr = rememberInfiniteTransition(label = "tcbar")
    val p by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "p")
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

private fun kindLabel(k: TcKind) = when (k) { TcKind.HOST -> "Хост"; TcKind.LOCAL -> "Вы"; TcKind.GUEST -> "Гость" }

@Composable
private fun ProfileList(profiles: List<TcProfile>, modifier: Modifier) {
    Column(modifier) {
        GT("Список игроков", bold = true)
        GDivider()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
            profiles.forEach { p ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name ?: "Анонимный игрок", color = GText, fontSize = 13.sp, fontFamily = GMono, maxLines = 1,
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
            GCardBtn(null, "[<] Выйти", backDesc, onClick = onExit)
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
        GCardBtn(null, "[<] Выйти", backDesc, onClick = onBack)
    }
}

private fun difficultyText(d: String): String? = when (d) {
    "EASIEST" -> "Отличная сеть: почти подключились!"
    "SIMPLE" -> "Хорошая сеть: подключение может занять время…"
    "MEDIUM" -> "Средняя сеть: включаются резервные маршруты, подключение может не удаться"
    "TOUGH" -> "Плохая сеть: включаются резервные маршруты, подключение может не удаться"
    else -> null
}

@Composable
private fun CodeInput(onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    val type = remember(code) { if (code.isBlank()) null else TerracottaCore.roomType(code.trim()) }
    val err = code.isNotBlank() && type == null
    val hint = when (type) {
        "TERRACOTTA_LEGACY" -> "Код приглашения Terracotta (старый формат)"
        "PCL2CE" -> "Код приглашения PCL CE (старый формат)"
        "SCAFFOLDING" -> "Код приглашения Scaffolding"
        else -> if (err) "Неверный код приглашения" else null
    }
    val shape = RoundedCornerShape(6.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GT("Введите код приглашения от хоста", bold = true, size = 14)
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
            GBtn("вставить") {
                val clip = runCatching { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip }.getOrNull()
                val t = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()
                if (!t.isNullOrBlank()) code = t.trim().replace("\n", "")
            }
            GBtn("отмена", GMuted) { onCancel() }
            GBtn("подтвердить") {
                val c = code.trim()
                if (err || c.isEmpty() || TerracottaCore.roomType(c) == null) TerracottaCore.toast("Неверный код приглашения")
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
                TerracottaCore.toast("Неверный адрес узла: " + (it.message ?: ""))
                TerracottaCore.interactive = true
                return@launch
            }
            val name = playerName(ctx)
            val ok = if (code == null) TerracottaCore.startHost(name, nodes) else TerracottaCore.startGuest(code, name, nodes)
            if (!ok && code != null) TerracottaCore.toast("Неверный код приглашения")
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
            GT("Меню мультиплеера", bold = true, size = 15)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val st = TerracottaCore.state
                val log = logText
                val ie = initErr
                if (ie != null) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        GT("Не удалось загрузить ядро мультиплеера:", GRed, 12)
                        GT(ie, GMuted, 10)
                    }
                } else if (log != null) {
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { GT(log, GText, 10) }
                        Spacer(Modifier.height(6.dp))
                        GCardBtn(null, "[<] Выйти", "Закрыть лог и вернуться на страницу функций.") { logText = null }
                    }
                } else if (askCode) {
                    CodeInput(onConfirm = { c -> askCode = false; go(c) }, onCancel = { askCode = false })
                } else when (st) {
                    null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { GBar(Modifier.fillMaxWidth(0.6f)) }
                    is TcState.Waiting -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GCardBtn(Icons.Filled.Home, "Я хочу создать сессию",
                            "Создайте комнату и получите код приглашения, чтобы играть с друзьями",
                            enabled = TerracottaCore.interactive) { go(null) }
                        GCardBtn(Icons.Filled.Group, "Я хочу присоединиться к сессии",
                            "Введите код приглашения от хоста, чтобы войти в игровой мир",
                            enabled = TerracottaCore.interactive) { askCode = true }
                        if (!TerracottaCore.interactive) GBar()
                    }
                    is TcState.HostScanning -> Progress("Сканирование миров в локальной сети",
                        "Это также остановит сканирование миров в локальной сети.", { TerracottaCore.setWaiting(true) }) {
                        GT("Откройте мир, нажмите ESC, выберите \"Open to LAN\" («Открыть для сети»), затем \"Start LAN World\" («Открыть мир для сети»).", GMuted, 11)
                    }
                    is TcState.HostStarting -> Progress("Создание комнаты", "Это остановит создание комнаты.", { TerracottaCore.setWaiting(true) })
                    is TcState.HostOk -> OkRoom(
                        "Комната создана", "Код приглашения (скопирован):", st.code,
                        "Копировать код приглашения",
                        "Напомните друзьям выбрать режим гостя в мультиплеере и ввести этот код приглашения.",
                        "Это также закроет комнату: остальные гости выйдут и не смогут вернуться.",
                        TerracottaCore.profiles,
                        { TerracottaCore.copyText("terracotta invite code", st.code, "Код приглашения скопирован в буфер обмена") },
                        { TerracottaCore.setWaiting(true) })
                    is TcState.GuestConnecting -> Progress("Вход в комнату", "Это не помешает другим гостям входить в комнату.", { TerracottaCore.setWaiting(true) })
                    is TcState.GuestStarting -> Progress("Вход в комнату", "Это не помешает другим гостям входить в комнату.", { TerracottaCore.setWaiting(true) }) {
                        val d = difficultyText(st.difficulty)
                        if (d != null) {
                            val good = st.difficulty == "EASIEST" || st.difficulty == "SIMPLE"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (good) Icons.Filled.Info else Icons.Filled.Warning, null, Modifier.size(20.dp), if (good) GGreen else GAmber)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    GT(d, GText, 12)
                                    GT("Вероятность успеха — оценка по типам NAT хоста и клиента, только для справки!", GMuted, 10)
                                }
                            }
                        }
                    }
                    is TcState.GuestOk -> OkRoom(
                        "Вы в комнате",
                        "Запустите игру, выберите «Сетевая игра» (Multiplayer) и дважды нажмите «Terracotta Lobby». Запасной адрес:",
                        st.url ?: "",
                        "Копировать запасной адрес", "Не используйте этот адрес без необходимости.",
                        "Это не помешает другим гостям входить в комнату.",
                        TerracottaCore.profiles,
                        { st.url?.let { TerracottaCore.copyText("terracotta server address", it, "Запасной адрес скопирован в буфер обмена") } },
                        { TerracottaCore.setWaiting(true) })
                    is TcState.Failure -> Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                            GT(TcState.failText(st.type), GRed, 13)
                            Spacer(Modifier.height(4.dp))
                            GDivider()
                            Spacer(Modifier.height(4.dp))
                            GT("Вы можете поделиться логами на странице мультиплеера лаунчера, чтобы дать больше информации для разбора ошибки.", GMuted, 11)
                        }
                        Spacer(Modifier.height(6.dp))
                        GCardBtn(null, "[<] Выйти", "Попробуйте снова") { TerracottaCore.setWaiting(true) }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    GT("Версия Terracotta: " + (TerracottaCore.terracottaVer ?: "загрузка…"), GMuted, 10)
                    GT("Версия EasyTier: " + (TerracottaCore.easyTierVer ?: "загрузка…"), GMuted, 10)
                }
                GBtn(if (logText != null) "обновить" else "просмотр логов", enabled = !collecting && TerracottaCore.initialized) { showLog() }
                GBtn("закрыть") { onClose() }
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
