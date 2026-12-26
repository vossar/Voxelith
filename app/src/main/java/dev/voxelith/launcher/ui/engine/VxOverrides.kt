package dev.voxelith.launcher.ui.engine

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Правка одного элемента интерфейса. Значения по умолчанию = элемент без изменений. */
data class VxOv(
    val scale: Float = 1f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val alpha: Float = 1f,
    val hidden: Boolean = false,
    val blur: Float = 0f,
    val radius: Float = 0f,
    val backdrop: Float = 0f
)

/** Хранилище правок по id элемента. Сохраняется между запусками. */
object VxOverrides {
    private val map = mutableStateMapOf<String, VxOv>()
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) {
        if (sp != null) return
        val p = c.applicationContext.getSharedPreferences("voxelith_overrides", Context.MODE_PRIVATE)
        sp = p
        p.getString("json", null)?.let { applyJson(it) }
    }

    fun get(id: String): VxOv = map[id] ?: VxOv()

    fun set(id: String, ov: VxOv) {
        if (ov == VxOv()) map.remove(id) else map[id] = ov
        save()
    }

    fun reset(id: String) { map.remove(id); save() }
    fun resetAll() { map.clear(); save() }

    fun toJson(): JsonObject {
        val root = JsonObject()
        map.forEach { (id, o) ->
            val j = JsonObject()
            j.addProperty("scale", o.scale)
            j.addProperty("dx", o.dx)
            j.addProperty("dy", o.dy)
            j.addProperty("alpha", o.alpha)
            j.addProperty("hidden", o.hidden)
            j.addProperty("blur", o.blur)
            j.addProperty("radius", o.radius)
            j.addProperty("backdrop", o.backdrop)
            root.add(id, j)
        }
        return root
    }

    /** Принимает JSON-объект {id: {scale, dx, dy, alpha, hidden}}, возвращает число применённых правок. */
    fun applyJson(text: String): Int {
        val root = runCatching { JsonParser.parseString(text.trim()).asJsonObject }.getOrNull() ?: return 0
        var n = 0
        root.entrySet().forEach { (id, v) ->
            runCatching {
                val o = v.asJsonObject
                map[id] = VxOv(
                    scale = (o.get("scale")?.asFloat ?: 1f).coerceIn(0.3f, 2f),
                    dx = (o.get("dx")?.asFloat ?: 0f).coerceIn(-600f, 600f),
                    dy = (o.get("dy")?.asFloat ?: 0f).coerceIn(-600f, 600f),
                    alpha = (o.get("alpha")?.asFloat ?: 1f).coerceIn(0f, 1f),
                    hidden = o.get("hidden")?.asBoolean ?: false,
                    blur = (o.get("blur")?.asFloat ?: 0f).coerceIn(0f, 40f),
                    radius = (o.get("radius")?.asFloat ?: 0f).coerceIn(0f, 48f),
                    backdrop = (o.get("backdrop")?.asFloat ?: 0f).coerceIn(0f, 1f)
                )
                n++
            }
        }
        if (n > 0) save()
        return n
    }

    private fun save() {
        sp?.edit()?.putString("json", toJson().toString())?.apply()
    }
}

/** Ставится на любой элемент: применяет сохранённые правки по его id. */
fun Modifier.vx(id: String): Modifier = composed {
    val ctx = LocalContext.current
    remember { VxOverrides.init(ctx); true }
    val o = VxOverrides.get(id)
    if (o.hidden) Modifier.layout { _, _ -> layout(0, 0) {} }
    else Modifier.vxStyle(o)
}
