package dev.voxelith.launcher.ui.tile

import dev.voxelith.launcher.core.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.voxelith.launcher.ui.*

internal fun licenseKey(l: String): String? = when {
    l.startsWith("AGPL-3.0") -> "agpl-3.0"
    l.startsWith("LGPL-3.0") -> "lgpl-3.0"
    l.startsWith("LGPL-2.1 or Apache") -> "apache-2.0"
    l.startsWith("LGPL-2") -> "lgpl-2.1"
    l.startsWith("GPL-3.0") -> "gpl-3.0"
    l.startsWith("GPL-2.0 with Classpath") -> "gpl-2.0-classpath"
    l.startsWith("FTL or GPL-2.0") -> "ftl-or-gpl-2.0"
    l.startsWith("GPL-2.0") -> "gpl-2.0"
    l.startsWith("Apache-2.0 with LLVM") -> "apache-2.0-llvm"
    l.startsWith("Apache-2.0") -> "apache-2.0"
    l.startsWith("BSD-3") -> "bsd-3-clause"
    l.startsWith("BSD-2") -> "bsd-2-clause"
    l.startsWith("zlib") -> "zlib"
    l.startsWith("0BSD") -> "0bsd"
    l.startsWith("MIT") -> "mit"
    else -> null
}

@Composable
internal fun TileLicense(lib: AboutLib, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val lines = remember(lib) {
        runCatching {
            ctx.assets.open("licenses/" + licenseKey(lib.license) + ".txt").bufferedReader().readLines()
        }.getOrDefault(listOf(tr("license text is missing")))
            .map { if ("[year]" in it) lib.copyright else it }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lib.name, color = VxGreen, fontSize = 14.sp)
                    Text(lib.license, color = VxTextSecondary, fontSize = 11.sp)
                }
                TileAct("[close]", false) { onClose() }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(lines) { Text(it, color = VxText, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
            }
        }
    }
}
