package dev.voxelith.launcher.ui.engine

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.components.VxField

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VxCard

/** Пользовательская кнопка-ссылка на главной. */
data class VxBtn(val id: String, val title: String, val url: String)

object VxCustom {
    val list = mutableStateListOf<VxBtn>()
    private var sp: android.content.SharedPreferences? = null

    fun init(c: Context) {
        if (sp != null) return
        val p = c.applicationContext.getSharedPreferences("voxelith_custom", Context.MODE_PRIVATE)
        sp = p
        p.getString("json", null)?.let { applyJson(it) }
    }

    /** Разрешены только http и https. */
    private fun normalize(raw: String): String? {
        val u = raw.trim()
        if (u.isEmpty()) return null
        if (u.startsWith("http://", true) || u.startsWith("https://", true)) return u
        if (u.contains("://")) return null
        return "https://" + u
    }

    fun add(title: String, url: String): Boolean {
        val t = title.trim().take(24)
        val u = normalize(url)
        if (t.isEmpty() || u == null || list.size >= 12) return false
        list.add(VxBtn(System.currentTimeMillis().toString(36), t, u))
        save()
        return true
    }

    fun remove(id: String) { list.removeAll { it.id == id }; save() }

    fun toJson(): JsonArray {
        val a = JsonArray()
        list.forEach { b ->
            val o = JsonObject()
            o.addProperty("id", b.id); o.addProperty("title", b.title); o.addProperty("url", b.url)
            a.add(o)
        }
        return a
    }

    /** Заменяет список кнопок массивом [{id, title, url}], возвращает число принятых. */
    fun applyJson(text: String): Int {
        val arr = runCatching { JsonParser.parseString(text.trim()).asJsonArray }.getOrNull() ?: return 0
        val out = ArrayList<VxBtn>()
        arr.forEach { e ->
            runCatching {
                val o = e.asJsonObject
                val u = normalize(o.get("url").asString)
                val t = o.get("title").asString.trim().take(24)
                val id = o.get("id").asString
                if (u != null && t.isNotEmpty() && id.isNotEmpty() && out.size < 12) out.add(VxBtn(id, t, u))
            }
        }
        list.clear(); list.addAll(out)
        save()
        return out.size
    }

    private fun save() { sp?.edit()?.putString("json", toJson().toString())?.apply() }
}

private fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(ctx, tr("Could not open the link"), Toast.LENGTH_SHORT).show() }
}

/** Ряд пользовательских кнопок на главной. В режиме редактора показывает карточку добавления. */
@Composable
fun VxCustomRow() {
    val ctx = LocalContext.current
    remember { VxCustom.init(ctx); true }
    val edit = VxEditor.enabled
    var addOpen by remember { mutableStateOf(false) }
    if (VxCustom.list.isEmpty() && !edit) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        VxCustom.list.forEach { b ->
            VxCard(Modifier.vxEdit("custom." + b.id, b.title), onClick = { openUrl(ctx, b.url) }) {
                Text(b.title, color = VxText, fontSize = 15.sp, maxLines = 1)
                Text(b.url.removePrefix("https://").removePrefix("http://"), color = VxTextMuted, fontSize = 11.sp, maxLines = 1)
            }
        }
        if (edit && VxCustom.list.size < 12) {
            VxCard(onClick = { addOpen = true }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VxMiniIcon(VxMini.PLUS, VxGreen, 22.dp)
                    Text(tr("Button"), color = VxGreen, fontSize = 15.sp)
                }
            }
        }
    }
    if (addOpen) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(tr("New button")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VxField(value = title, onValueChange = { title = it.take(24) }, singleLine = true, label = { Text(tr("Name")) })
                    VxField(value = url, onValueChange = { url = it }, singleLine = true, label = { Text(tr("Link (http or https)")) })
                }
            },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("add", onClick = {
                    if (VxCustom.add(title, url)) addOpen = false
                    else Toast.makeText(ctx, tr("Enter a name and an http/https link"), Toast.LENGTH_SHORT).show()
                })
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { addOpen = false }, muted = true) }
        )
    }
}
