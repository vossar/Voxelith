package dev.voxelith.launcher.ui.engine

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** Элемент интерфейса: id, страница и порядок по умолчанию (порядок = место в списке реестра), содержимое получает своё название. */
class VxElement(val id: String, val page: Int, val title: String, val content: @Composable (String) -> Unit)

/** Правка раскладки одного элемента. Пустые поля = как по умолчанию. */
data class VxSlot(val page: Int? = null, val order: Double? = null, val hidden: Boolean = false, val title: String? = null)

/** Режим редактора. Не сохраняется: после перезапуска выключен. */
object VxEditor {
    var enabled by mutableStateOf(false)
    var selectedId by mutableStateOf<String?>(null)
    var selectedTitle by mutableStateOf("")
    var newHome by mutableStateOf(dev.voxelith.launcher.core.Prefs.newHome)
    var tile by mutableStateOf(dev.voxelith.launcher.core.Prefs.tileMode)
    fun select(id: String, title: String) { selectedId = id; selectedTitle = title }
}

object VxLayout {
    /** Сколько страниц сейчас собирается из реестра (Игра, Графика, Экран). */
    const val ELEMENT_PAGES = 3

    private val map = mutableStateMapOf<String, VxSlot>()
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) {
        if (sp != null) return
        val p = c.applicationContext.getSharedPreferences("voxelith_layout", Context.MODE_PRIVATE)
        sp = p
        p.getString("json", null)?.let { applyJson(it) }
    }

    fun slot(id: String): VxSlot = map[id] ?: VxSlot()

    fun titleOf(e: VxElement): String = slot(e.id).title?.takeIf { it.isNotBlank() } ?: e.title

    private fun pageOf(e: VxElement): Int = (slot(e.id).page ?: e.page).coerceIn(0, ELEMENT_PAGES - 1)
    private fun orderOf(e: VxElement, all: List<VxElement>): Double = slot(e.id).order ?: all.indexOf(e).toDouble()

    fun elementsFor(page: Int, all: List<VxElement>, includeHidden: Boolean): List<VxElement> =
        all.filter { pageOf(it) == page && (includeHidden || !slot(it.id).hidden) }
            .sortedBy { orderOf(it, all) }

    fun move(id: String, page: Int, all: List<VxElement>, delta: Int) {
        val list = elementsFor(page, all, true)
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= list.size) return
        val a = list[i]
        val b = list[j]
        val oa = orderOf(a, all)
        val ob = orderOf(b, all)
        put(a.id, slot(a.id).copy(order = ob))
        put(b.id, slot(b.id).copy(order = oa))
    }

    fun setPage(id: String, page: Int) = put(id, slot(id).copy(page = page.coerceIn(0, ELEMENT_PAGES - 1)))
    fun setHidden(id: String, hidden: Boolean) = put(id, slot(id).copy(hidden = hidden))
    fun setTitle(id: String, title: String) = put(id, slot(id).copy(title = title.trim().ifEmpty { null }))
    fun orderOf(id: String, def: Double): Double = slot(id).order ?: def
    fun swapOrder(idA: String, defA: Double, idB: String, defB: Double) {
        val oa = orderOf(idA, defA)
        val ob = orderOf(idB, defB)
        put(idA, slot(idA).copy(order = ob))
        put(idB, slot(idB).copy(order = oa))
    }
    fun reset(id: String) = put(id, VxSlot())
    fun resetAll() { map.clear(); save() }

    private fun put(id: String, s: VxSlot) {
        if (s == VxSlot()) map.remove(id) else map[id] = s
        save()
    }

    fun toJson(): JsonObject {
        val root = JsonObject()
        map.forEach { (id, s) ->
            val j = JsonObject()
            s.page?.let { j.addProperty("page", it) }
            s.order?.let { j.addProperty("order", it) }
            if (s.hidden) j.addProperty("hidden", true)
            s.title?.let { j.addProperty("title", it) }
            root.add(id, j)
        }
        return root
    }

    /** Принимает JSON-объект {id: {page, order, hidden, title}}, возвращает число применённых правок. */
    fun applyJson(text: String): Int {
        val root = runCatching { JsonParser.parseString(text.trim()).asJsonObject }.getOrNull() ?: return 0
        var n = 0
        root.entrySet().forEach { (id, v) ->
            runCatching {
                val o = v.asJsonObject
                map[id] = VxSlot(
                    page = o.get("page")?.asInt?.coerceIn(0, ELEMENT_PAGES - 1),
                    order = o.get("order")?.asDouble,
                    hidden = o.get("hidden")?.asBoolean ?: false,
                    title = o.get("title")?.asString?.takeIf { it.isNotBlank() }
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
