package dev.voxelith.launcher.runtime

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Настройки встроенного MobileGlues: значения по умолчанию и формат config.json как у ZL2. */
object MgConfig {
    val DEFAULTS = mapOf(
        "sfpewLayer" to "true", "MG_COUNT_LAUNCH" to "true",
        "enableANGLE" to "0", "enableNoError" to "0",
        "angleDepthClearFixMode" to "false", "customGLVersion" to "0",
        "maxGlslCacheSize" to "32", "enableExtTimerQuery" to "true",
        "enableExtComputeShader" to "false", "enableExtDirectStateAccess" to "false",
        "fsr1Setting" to "0"
    )
    const val GLOBAL = "multidrawOrder"
    private val GLOBAL_DEF = "native,multiindirect,multibasevertex,multiarrays,indirect,basevertex,unroll,compute".split(",")

    class Fn(val id: String, val name: String, val native: String, val def: List<String>)
    private fun fn(id: String, name: String, native: String, def: String) = Fn(id, name, native, def.split(","))
    val FUNCTIONS = listOf(
        fn("multidrawOrderArrays", "glMultiDrawArrays", "multiarrays", "multiarrays,multiindirect,unroll"),
        fn("multidrawOrderElements", "glMultiDrawElements", "multiarrays", "multiarrays,multiindirect,multibasevertex,indirect,unroll"),
        fn("multidrawOrderElementsBaseVertex", "glMultiDrawElementsBaseVertex", "multibasevertex", "multibasevertex,multiindirect,indirect,basevertex,unroll,compute"),
        fn("multidrawOrderArraysIndirect", "glMultiDrawArraysIndirect", "multiindirect", "multiindirect,indirect"),
        fn("multidrawOrderElementsIndirect", "glMultiDrawElementsIndirect", "multiindirect", "multiindirect,indirect")
    )

    private fun sp(c: Context, s: String) = c.getSharedPreferences(if (s.isEmpty()) "mobileglues" else "mobileglues_" + s, Context.MODE_PRIVATE)
    private fun raw(c: Context, k: String, s: String): String? =
        sp(c, s).getString(k, null) ?: if (s.isEmpty()) null else sp(c, "").getString(k, null)
    fun get(c: Context, k: String, s: String = ""): String = raw(c, k, s) ?: DEFAULTS[k].orEmpty()
    fun bool(c: Context, k: String, s: String = "") = get(c, k, s) == "true"
    fun set(c: Context, k: String, v: String, s: String = "") { sp(c, s).edit().putString(k, v).commit() }
    fun changed(c: Context, s: String = "") = sp(c, s).all.isNotEmpty()
    fun reset(c: Context, s: String = "") { sp(c, s).edit().clear().commit() }
    fun isSet(c: Context, k: String, s: String = "") = sp(c, s).contains(k)
    fun unset(c: Context, k: String, s: String = "") { sp(c, s).edit().remove(k).commit() }
    fun own(c: Context, id: String, s: String = "") = raw(c, id + "_on", s) == "true"

    fun order(c: Context, id: String, s: String = ""): List<String> {
        val f = FUNCTIONS.firstOrNull { it.id == id }
        val def = f?.def ?: GLOBAL_DEF
        val saved = raw(c, id, s)?.split(",")
        val base = saved ?: if (f == null) def else order(c, GLOBAL, s).map { if (it == "native") f.native else it }
        return (base.filter { it in def } + def).distinct()
    }

    fun apply(c: Context, env: MutableMap<String, String>, s: String = "") {
        val dir = File(c.filesDir, "mobileglues").apply { mkdirs() }
        env["MG_DIR_PATH"] = dir.absolutePath
        if (bool(c, "MG_COUNT_LAUNCH", s)) env["MG_COUNT_LAUNCH"] = "1" else env.remove("MG_COUNT_LAUNCH")
        val file = File(dir, "config.json")
        val json = runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
        for (k in listOf("enableANGLE", "enableNoError", "customGLVersion", "fsr1Setting"))
            json.put(k, get(c, k, s).toIntOrNull() ?: 0)
        for (k in listOf("angleDepthClearFixMode", "enableExtTimerQuery", "enableExtComputeShader", "enableExtDirectStateAccess"))
            json.put(k, if (bool(c, k, s)) 1 else 0)
        json.put("maxGlslCacheSize", get(c, "maxGlslCacheSize", s).toIntOrNull() ?: -1)
        json.put(GLOBAL, order(c, GLOBAL, s).joinToString(","))
        for (f in FUNCTIONS) if (own(c, f.id, s)) json.put(f.id, order(c, f.id, s).joinToString(",")) else json.remove(f.id)
        val tmp = File(dir, "config.json.tmp")
        tmp.writeText(json.toString())
        tmp.renameTo(file)
    }
}
