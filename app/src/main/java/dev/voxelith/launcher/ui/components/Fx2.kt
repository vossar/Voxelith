package dev.voxelith.launcher.ui.components

import android.app.Activity
import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import dev.voxelith.launcher.ui.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Tilt {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

object Confetti {
    var trigger by mutableIntStateOf(0)
    fun burst() { trigger += 1 }
}

fun Modifier.tilt3d(): Modifier = graphicsLayer {
    val on = UiCfg.bool("fx.tilt")
    rotationY = if (on) Tilt.x * 6f else 0f
    rotationX = if (on) -Tilt.y * 6f else 0f
    cameraDistance = 14f * density
}

@Composable
fun TiltSensor() {
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            var bh = 0f
            var bv = 0f
            override fun onSensorChanged(e: SensorEvent) {
                @Suppress("DEPRECATION")
                val rot = (ctx as? Activity)?.windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_90
                val ax = e.values[0] / 9.81f
                val ay = e.values[1] / 9.81f
                val (h, v) = when (rot) {
                    Surface.ROTATION_90 -> -ay to ax
                    Surface.ROTATION_270 -> ay to -ax
                    Surface.ROTATION_180 -> -ax to -ay
                    else -> ax to ay
                }
                bh += (h - bh) * 0.01f
                bv += (v - bv) * 0.01f
                Tilt.x += (((h - bh) * 2f).coerceIn(-1f, 1f) - Tilt.x) * 0.08f
                Tilt.y += (((v - bv) * 2f).coerceIn(-1f, 1f) - Tilt.y) * 0.08f
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sm != null && sensor != null) sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(l) }
    }
}

@Composable
fun LiveBackdrop() {
    TiltSensor()
    if (UiCfg.int("bg.style") != 1 && Build.VERSION.SDK_INT >= 33) ShaderBackdrop() else AuroraParallax()
}

@Composable
private fun AuroraParallax() {
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.2f; scaleY = 1.2f
            translationX = Tilt.x * 60f
            translationY = Tilt.y * 40f
        }
    ) { AuroraBackdrop() }
}

private const val AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float2 tilt;
uniform float3 colA;
uniform float3 colB;
uniform float3 colBg;

half4 main(float2 fc) {
    float2 uv = fc / iResolution;
    float2 p = (uv - 0.5) * float2(iResolution.x / iResolution.y, 1.0);
    p += tilt * 0.06;
    float t = iTime * 0.25;
    float v = 0.0;
    v += sin(p.x * 3.0 + t);
    v += sin((p.y * 3.0 + t) * 1.3);
    v += sin((p.x + p.y) * 2.5 + t * 1.7);
    float2 c = p + 0.5 * float2(sin(t * 0.7), cos(t * 0.9));
    v += sin(sqrt(dot(c, c) * 8.0 + 1.0) * 3.0 - t * 2.0);
    v = v * 0.25 + 0.5;
    float glow = smoothstep(0.35, 1.0, v);
    float3 col = mix(colBg, colB, smoothstep(0.0, 0.7, v) * 0.7);
    col = mix(col, colA, glow * 0.22);
    float vig = smoothstep(1.1, 0.2, length(uv - 0.5));
    col *= 0.55 + 0.45 * vig;
    return half4(half3(col), 1.0);
}
"""

@RequiresApi(33)
@Composable
private fun ShaderBackdrop() {
    val shader = remember { runCatching { RuntimeShader(AGSL) }.getOrNull() }
    if (shader != null) ShaderLayer(shader) else AuroraParallax()
}

@RequiresApi(33)
@Composable
private fun ShaderLayer(shader: RuntimeShader) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1_000_000_000f }
    }
    val a = VxGreen
    val b = VxGreenDark
    val bg = VxBackground
    Canvas(Modifier.fillMaxSize()) {
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", time)
        shader.setFloatUniform("tilt", Tilt.x, Tilt.y)
        shader.setFloatUniform("colA", a.red, a.green, a.blue)
        shader.setFloatUniform("colB", b.red, b.green, b.blue)
        shader.setFloatUniform("colBg", bg.red, bg.green, bg.blue)
        drawRect(ShaderBrush(shader))
    }
}

@Composable
fun ConfettiLayer() {
    val trig = Confetti.trigger
    val progress = remember { Animatable(1f) }
    var seed by remember { mutableIntStateOf(0) }
    LaunchedEffect(trig) {
        if (trig == 0) return@LaunchedEffect
        seed = trig
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1900, easing = LinearEasing))
    }
    val palette = listOf(VxGreen, VxGreenBright, Color(0xFFFCD34D), Color(0xFFF9A8D4), Color(0xFFC4B5FD))
    Canvas(Modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val rnd = java.util.Random(seed.toLong())
        repeat(80) { i ->
            val ang = rnd.nextFloat() * 2f * PI.toFloat()
            val speed = 300f + rnd.nextFloat() * 900f
            val x = size.width / 2f + cos(ang) * speed * p
            val y = size.height * 0.4f + sin(ang) * speed * p + 1100f * p * p
            val s = 8f + rnd.nextFloat() * 10f
            val spin = rnd.nextFloat() * 720f * p
            val col = palette[i % palette.size].copy(alpha = (1f - p).coerceIn(0f, 1f))
            rotate(spin, Offset(x, y)) {
                drawRect(col, Offset(x - s / 2, y - s / 2), Size(s, s))
            }
        }
    }
}
