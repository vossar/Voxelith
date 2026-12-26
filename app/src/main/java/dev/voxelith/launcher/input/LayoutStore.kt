package dev.voxelith.launcher.input

import dev.voxelith.launcher.core.tr
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object LayoutStore {
    class Info(val id: String, val name: String, val author: String, val version: String, val desc: String)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("voxelith_controls", Context.MODE_PRIVATE)
    private fun dir(ctx: Context) = File(ctx.filesDir, "layouts").apply { mkdirs() }
    private fun file(ctx: Context, id: String) = File(dir(ctx), id + ".json")

    fun selected(ctx: Context): String {
        val s = prefs(ctx).getString("layout_sel", "default") ?: "default"
        return if (s == "default" || file(ctx, s).isFile) s else "default"
    }

    fun select(ctx: Context, id: String) { prefs(ctx).edit().putString("layout_sel", id).apply() }

    fun list(ctx: Context): List<Info> {
        val out = ArrayList<Info>()
        out.add(Info("default", "default", "", "2.0", tr("Built-in layout")))
        dir(ctx).listFiles { f -> f.name.endsWith(".json") }?.sortedBy { it.name }?.forEach { f ->
            runCatching {
                val o = JSONObject(f.readText())
                out.add(Info(f.nameWithoutExtension, o.optString("name", f.nameWithoutExtension),
                    o.optString("author", ""), o.optString("version", "1.0"), o.optString("desc", "")))
            }
        }
        return out
    }

    private fun write(ctx: Context, name: String, author: String, els: String): String {
        val id = "l" + System.currentTimeMillis()
        val o = JSONObject().put("name", name).put("author", author).put("version", "1.0")
            .put("desc", "").put("els", JSONArray(els))
        file(ctx, id).writeText(o.toString())
        return id
    }

    fun create(ctx: Context, name: String, author: String): String = write(ctx, name, author, "[]")

    fun copy(ctx: Context, id: String) {
        val i = list(ctx).firstOrNull { it.id == id } ?: return
        write(ctx, i.name + tr(" (copy)"), i.author, readEls(ctx, id) ?: "[]")
    }

    fun delete(ctx: Context, id: String) {
        if (id == "default") return
        file(ctx, id).delete()
        if (prefs(ctx).getString("layout_sel", "default") == id) select(ctx, "default")
    }

    fun readEls(ctx: Context, id: String): String? =
        if (id == "default") prefs(ctx).getString("layout_v1", null)
        else runCatching { JSONObject(file(ctx, id).readText()).optJSONArray("els")?.toString() }.getOrNull()

    fun writeEls(ctx: Context, id: String, els: String) {
        if (id == "default") { prefs(ctx).edit().putString("layout_v1", els).apply(); return }
        runCatching {
            val f = file(ctx, id)
            val o = JSONObject(f.readText())
            o.put("els", JSONArray(els))
            f.writeText(o.toString())
        }
    }
}
