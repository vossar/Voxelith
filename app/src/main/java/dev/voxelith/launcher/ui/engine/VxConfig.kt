package dev.voxelith.launcher.ui.engine

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.ui.UiCfg
import dev.voxelith.launcher.ui.VxUi

/** Единый конфиг лаунчера: масштаб, опции интерфейса, правки элементов. Старый формат UiCfg тоже читается. */
object VxConfig {
    private const val FORMAT = "voxelith-config"

    fun export(): String {
        val o = JsonObject()
        o.addProperty("format", FORMAT)
        o.addProperty("version", 1)
        o.addProperty("scale", VxUi.percent)
        o.add("ui", runCatching { JsonParser.parseString(UiCfg.export()) }.getOrDefault(JsonObject()))
        o.add("overrides", VxOverrides.toJson())
        o.add("layout", VxLayout.toJson())
        o.add("custom", VxCustom.toJson())
        return GsonBuilder().setPrettyPrinting().create().toJson(o)
    }

    fun import(text: String): Int {
        val o = runCatching { JsonParser.parseString(text.trim()).asJsonObject }.getOrNull() ?: return 0
        if (o.get("format")?.asString != FORMAT) return UiCfg.import(text)
        var n = 0
        o.get("scale")?.let { runCatching { VxUi.set(it.asInt); n++ } }
        o.get("ui")?.let { n += UiCfg.import(it.toString()) }
        o.get("overrides")?.let { n += VxOverrides.applyJson(it.toString()) }
        o.get("layout")?.let { n += VxLayout.applyJson(it.toString()) }
        o.get("custom")?.let { n += VxCustom.applyJson(it.toString()) }
        return n
    }
}
