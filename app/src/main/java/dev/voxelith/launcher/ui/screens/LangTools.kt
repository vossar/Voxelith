package dev.voxelith.launcher.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import dev.voxelith.launcher.core.I18n
import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.VxGreen
import java.io.File

/** Свои переводы: шаблон {"English": "перевод"} и импорт готового файла. */
@Composable
fun LangTools() {
    val ctx = LocalContext.current
    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            val base = JsonParser.parseString(ctx.assets.open("i18n/ru.json").bufferedReader().use { it.readText() }).asJsonObject
            val map = linkedMapOf("@name" to "My language", "@code" to "xx")
            base.keySet().filter { !it.startsWith("@") }.sorted().forEach { map[it] = it }
            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(map).toByteArray()) }
        }.onSuccess { toast(tr("Saved")) }.onFailure { toast(it.message ?: "error") }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }.also { require(it.size < 2_000_000) }.toString(Charsets.UTF_8)
            val code = JsonParser.parseString(text).asJsonObject.get("@code").asString
            require(code.length in 2..12 && code != "en" && code != "system" && code.all { it.isLetterOrDigit() || it == '-' || it == '_' })
            val dir = File(ctx.filesDir, "i18n").apply { mkdirs() }
            File(dir, "$code.json").writeText(text)
            I18n.setLang(ctx, code)
        }.onSuccess { I18n.restart(ctx) }.onFailure { toast(tr("Bad translation file")) }
    }
    SLine(tr("Export translation template"), tr("JSON with the strings: fill in your language"), { save.launch("voxelith_translation.json") })
    SLine(tr("Import translation (.json)"), tr("The launcher restarts in the imported language"), { load.launch(arrayOf("*/*")) })
}
