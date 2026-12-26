package dev.voxelith.launcher.terracotta

import dev.voxelith.launcher.core.tr
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.burningtnt.terracotta.TerracottaAndroidAPI
import java.io.File

/** Ядро мультиплеера: обёртка над libterracotta.so (AGPL-3.0, проект burningtnt/Terracotta). Живёт в процессе :game. */
object TerracottaCore {
    enum class Mode { HOST, GUEST }

    const val REQ_VPN = 7312

    var state by mutableStateOf<TcState?>(null)
        private set
    var mode by mutableStateOf<Mode?>(null)
        private set
    var vpnRequests by mutableIntStateOf(0)
        private set
    var meta by mutableStateOf("")
        private set
    var terracottaVer by mutableStateOf<String?>(null)
        private set
    var easyTierVer by mutableStateOf<String?>(null)
        private set
    var profiles by mutableStateOf<List<TcProfile>>(emptyList())
        private set

    /** Можно ли нажимать «создать» и «войти» (как isWaitingInteractive у ZL2). */
    var interactive by mutableStateOf(false)

    @Volatile
    var initialized = false
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var app: Context? = null

    /** null при успехе, иначе текст ошибки (стек). */
    @Synchronized
    fun init(c: Context): String? {
        if (initialized) return null
        val a = c.applicationContext
        return try {
            val root = File(a.filesDir, "terracotta").also { it.mkdirs() }
            val log = File(root, "terracotta.log")
            val m = TerracottaAndroidAPI.initialize(root.absolutePath, log.absolutePath) { vpnRequests++ }
            terracottaVer = m.terracottaVersion
            easyTierVer = m.easyTierVersion
            meta = "terracotta " + m.terracottaVersion + ", easytier " + m.easyTierVersion
            app = a
            initialized = true
            startPolling()
            null
        } catch (t: Throwable) {
            android.util.Log.getStackTraceString(t)
        }
    }

    private fun startPolling() {
        scope.launch {
            while (true) {
                runCatching {
                    val s = TcState.parse(TerracottaAndroidAPI.getState())
                    val cur = state
                    if (s != null && s.index > (cur?.index ?: -1)) {
                        state = s
                        onChanged(cur, s)
                    }
                }
                delay(200)
            }
        }
    }

    private fun onChanged(old: TcState?, s: TcState) {
        profiles = when (s) {
            is TcState.HostOk -> s.profiles
            is TcState.GuestOk -> s.profiles
            else -> emptyList()
        }
        if (s is TcState.Waiting && old !is TcState.Waiting) interactive = true
        if (s is TcState.HostOk && old !is TcState.HostOk && s.code.isNotEmpty()) {
            copyText("terracotta invite code", s.code, tr("Invite code copied to the clipboard"))
        }
        val a = app ?: return
        if (TerracottaVpnService.running && s !is TcState.Waiting) TerracottaVpnService.update(a, notifText(s))
    }

    fun notifText(s: TcState? = state): String {
        val who = when (mode) {
            Mode.HOST -> tr("host")
            Mode.GUEST -> tr("guest")
            null -> ""
        }
        val st = s?.label() ?: tr("preparing")
        return if (who.isEmpty()) st else "$who: $st"
    }

    fun toast(msg: String) {
        val a = app ?: return
        Handler(Looper.getMainLooper()).post { Toast.makeText(a, msg, Toast.LENGTH_SHORT).show() }
    }

    fun copyText(label: String, text: String, toastMsg: String) {
        val a = app ?: return
        runCatching {
            (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
        }
        toast(toastMsg)
    }

    fun setWaiting(manual: Boolean) {
        if (!initialized) return
        if (manual) {
            mode = null
            app?.let { TerracottaVpnService.stop(it) }
        }
        runCatching { TerracottaAndroidAPI.setWaiting() }
    }

    /** Хост: сканирует мир, открытый для сети. player: имя игрока в списке. */
    fun startHost(player: String?, nodes: List<String>): Boolean {
        if (!initialized || state !is TcState.Waiting) { interactive = true; return false }
        interactive = false
        return try {
            mode = Mode.HOST
            TerracottaAndroidAPI.setScanning(null, player, nodes)
            true
        } catch (t: Throwable) {
            android.util.Log.w("TerracottaCore", "setScanning failed", t)
            interactive = true
            false
        }
    }

    /** false: код неверный или вызов не прошёл. */
    fun startGuest(room: String, player: String?, nodes: List<String>): Boolean {
        if (!initialized || state !is TcState.Waiting) { interactive = true; return false }
        interactive = false
        return try {
            val ok = TerracottaAndroidAPI.setGuesting(room, player, nodes)
            if (ok) mode = Mode.GUEST else interactive = true
            ok
        } catch (t: Throwable) {
            android.util.Log.w("TerracottaCore", "setGuesting failed", t)
            interactive = true
            false
        }
    }

    fun roomType(room: String): String? =
        if (!initialized) null else runCatching { TerracottaAndroidAPI.parseRoomCode(room)?.name }.getOrNull()

    /** Пользователь отказал в VPN или не успел за 30 секунд. */
    fun rejectVpn() {
        runCatching { TerracottaAndroidAPI.getPendingVpnServiceRequest().reject() }
        setWaiting(true)
    }

    fun onVpnResult(c: Context, ok: Boolean) {
        if (ok) TerracottaVpnService.start(c)
        else {
            rejectVpn()
            toast(tr("Grant the app the VPN permission first."))
        }
    }

    /** Выход из игры: остановить комнату и VPN-службу (stopService, как у ZL2). */
    fun shutdown(c: Context) {
        if (initialized) runCatching { TerracottaAndroidAPI.setWaiting() }
        if (TerracottaVpnService.running) runCatching { c.stopService(Intent(c, TerracottaVpnService::class.java)) }
    }

    fun logs(): String = runCatching {
        TerracottaAndroidAPI.collectLogs().use { it.readText() }
    }.getOrElse { "failed to collect logs: " + it.message }

    /** Проверка без экрана: если есть /sdcard/Download/vx_tc_probe, пишет результат в terracotta_probe.txt. */
    fun probe(c: Context) {
        val flag = File("/sdcard/Download/vx_tc_probe")
        if (!runCatching { flag.exists() }.getOrDefault(false)) return
        val err = init(c)
        runCatching { File("/sdcard/Download/terracotta_probe.txt").writeText(if (err == null) "OK " + meta + "\n" else "FAIL\n" + err) }
    }
}
