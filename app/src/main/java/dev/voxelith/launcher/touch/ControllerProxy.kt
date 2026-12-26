package dev.voxelith.launcher.touch

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.system.Os
import android.view.KeyEvent
import dev.voxelith.launcher.controls.KeyMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.lwjgl.glfw.CallbackBridge
import top.fifthlight.touchcontroller.proxy.client.LauncherProxyClient
import top.fifthlight.touchcontroller.proxy.client.PlatformCapability
import top.fifthlight.touchcontroller.proxy.client.android.transport.UnixSocketTransport
import top.fifthlight.touchcontroller.proxy.message.VibrateMessage

/** Связь с модом Touch Controller (та же библиотека и переменная, что у ZL2). */
object ControllerProxy {
    private const val SOCKET = "Voxelith"
    private val client = MutableStateFlow<LauncherProxyClient?>(null)
    val proxyClient = client.asStateFlow()

    fun start(context: Context, vibrateMs: Int, vibrateKind: String): Result<Unit> = runCatching {
        if (client.value != null) return@runCatching
        val transport = UnixSocketTransport(SOCKET)
        Os.setenv("TOUCH_CONTROLLER_PROXY_SOCKET", SOCKET, true)
        val c = LauncherProxyClient(transport = transport, capabilities = setOf(PlatformCapability.TEXT_STATUS))
        c.vibrationHandler = object : LauncherProxyClient.VibrationHandler {
            override fun vibrate(kind: VibrateMessage.Kind) {
                TouchVibro.play(context.applicationContext, vibrateKind, vibrateMs)
            }
        }
        c.run()
        client.value = c
    }
}

/** Типы вибрации как у ZL2. Длительность действует только на постоянную. */
object TouchVibro {
    const val STEADY = "ONE_SHOT"
    val KINDS = listOf(
        STEADY to tr("constant"),
        "CLICK" to tr("click"),
        "DOUBLE_CLICK" to tr("double click"),
        "HEAVY_CLICK" to tr("heavy click"),
        "TICK" to tr("tick")
    )

    fun play(context: Context, kind: String, ms: Int) {
        runCatching {
            val predefined = if (Build.VERSION.SDK_INT >= 29) when (kind) {
                "CLICK" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                "DOUBLE_CLICK" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
                "HEAVY_CLICK" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
                "TICK" -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
                else -> null
            } else null
            val effect = predefined ?: VibrationEffect.createOneShot(
                ms.coerceIn(80, 500).toLong(), VibrationEffect.DEFAULT_AMPLITUDE
            )
            context.getSystemService(Vibrator::class.java).vibrate(effect)
        }
    }
}

/** Пальцы, отданные моду. Координаты 0..1 от размера слоя управления. */
class TouchPointers {
    private val ids = HashMap<Int, Int>()
    private var next = 1

    fun down(id: Int, x: Float, y: Float) {
        val c = ControllerProxy.proxyClient.value ?: return
        val p = next++
        ids[id] = p
        c.addPointer(p, x, y)
    }

    fun move(id: Int, x: Float, y: Float) {
        val p = ids[id] ?: return
        ControllerProxy.proxyClient.value?.addPointer(p, x, y)
    }

    fun up(id: Int) {
        val p = ids.remove(id) ?: return
        ControllerProxy.proxyClient.value?.removePointer(p)
    }

    fun clear() {
        if (ids.isEmpty()) return
        ControllerProxy.proxyClient.value?.clearPointer()
        ids.clear()
    }
}

/** Вернуть фокус физической клавиатуре после ввода в поле мода. */
object TouchKeyboard {
    var onClosed: (() -> Unit)? = null
}

object LWJGLCharSender {
    fun sendEnter() = tap(257)

    fun sendOther(event: KeyEvent) {
        val key = KeyMap.glfw(event.keyCode)
        if (key > 0 && event.action == KeyEvent.ACTION_DOWN) tap(key)
    }

    private fun tap(key: Int) {
        runCatching {
            CallbackBridge.nativeSendKey(key, 0, 1, 0)
            CallbackBridge.nativeSendKey(key, 0, 0, 0)
        }
    }
}
