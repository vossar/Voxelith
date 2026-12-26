package dev.voxelith.launcher.mods

import dev.voxelith.launcher.core.tr
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.Gson
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.mods.BrowseHit
import dev.voxelith.launcher.mods.FileVer
import dev.voxelith.launcher.mods.CurseForgeMirror
import dev.voxelith.launcher.mods.ModManager
import dev.voxelith.launcher.mods.ModrinthBrowse
import dev.voxelith.launcher.mods.ProjectInfo
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.Confetti
import dev.voxelith.launcher.ui.components.LoaderBadge
import dev.voxelith.launcher.ui.components.Ic
import dev.voxelith.launcher.ui.components.IconBtn
import dev.voxelith.launcher.ui.components.VxIcon
import dev.voxelith.launcher.ui.components.WavyProgress
import dev.voxelith.launcher.ui.components.appear
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal var installTargets: List<String> = emptyList()

internal fun installedBuildIds(ctx: Context): List<String> =
    (File(VersionsRepo.gameRoot(ctx), "versions").listFiles() ?: emptyArray())
        .filter { d -> d.isDirectory && File(d, d.name + ".json").isFile && File(d, d.name + ".jar").isFile }
        .map { it.name }
        .sortedDescending()

internal fun dirForVer(ctx: Context, vid: String, type: String): File? {
    val root = VersionsRepo.gameDir(ctx, vid)
    return when (type) {
        "mod" -> File(root, "mods")
        "resourcepack" -> File(root, "resourcepacks")
        "shader" -> File(root, "shaderpacks")
        else -> null
    }?.apply { mkdirs() }
}

internal fun dirFor(ctx: Context, instanceId: String, type: String): File? = when (type) {
    "mod" -> ModManager.modsDir(ctx, instanceId)
    "resourcepack" -> File(VersionsRepo.gameDir(ctx, dev.voxelith.launcher.core.Prefs.version), "resourcepacks").apply { mkdirs() }
    "shader" -> File(VersionsRepo.gameDir(ctx, dev.voxelith.launcher.core.Prefs.version), "shaderpacks").apply { mkdirs() }
    else -> null
}

internal fun listFor(ctx: Context, instanceId: String, type: String): List<File> = when (type) {
    "mod" -> ModManager.list(ctx, instanceId)
    else -> dirFor(ctx, instanceId, type)?.listFiles()
        ?.filter { it.isDirectory || it.name.endsWith(".zip", true) }
        ?.sortedBy { it.name.lowercase() } ?: emptyList()
}

/** Скачивает файл и обязательные зависимости (моды). Возвращает имена доустановленных зависимостей. */
internal fun installWithDeps(
    ctx: Context, instanceId: String, type: String, f: FileVer,
    mc: String?, loader: String?
): List<String> {
    val ts = installTargets.ifEmpty { listOf(Prefs.version) }
    val added = LinkedHashSet<String>()
    for (v in ts) added += installOne(ctx, instanceId, type, f, mc, loader, 0, HashSet(), v)
    return added.toList()
}

internal fun installOne(
    ctx: Context, instanceId: String, type: String, f: FileVer,
    mc: String?, loader: String?, depth: Int, seen: MutableSet<String>, versionId: String
): List<String> {
    val dir = dirForVer(ctx, versionId, type) ?: error(tr("Installing this type is not available yet"))
    Net.download(f.url, File(dir, f.fileName), f.sha1)
    val added = ArrayList<String>()
    if (type == "mod" && depth < 3) {
        for (pid in f.deps) {
            if (!seen.add(pid)) continue
            val d = runCatching { ModrinthBrowse.versions(pid, mc, loader).firstOrNull() }.getOrNull() ?: continue
            if (File(dir, d.fileName).exists() || File(dir, d.fileName + ".disabled").exists()) continue
            added += installOne(ctx, instanceId, type, d, mc, loader, depth + 1, seen, versionId)
            added += d.fileName
        }
    }
    return added
}

internal fun fileName(c: Context, uri: Uri): String? =
    c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cur -> if (cur.moveToFirst()) cur.getString(0) else null }

internal fun importInto(ctx: Context, dir: File, uri: Uri, name: String): File {
    val t = File(dir, File(name).name)
    val i = ctx.contentResolver.openInputStream(uri) ?: error(tr("Could not open the file"))
    i.use { s -> t.outputStream().use { o -> s.copyTo(o) } }
    return t
}

internal object FavStore {
    private const val K = "list"
    fun load(c: Context): List<BrowseHit> = runCatching {
        val s = c.getSharedPreferences("voxelith_favs", Context.MODE_PRIVATE).getString(K, null)
        if (s == null) emptyList() else Gson().fromJson(s, Array<BrowseHit>::class.java).toList()
    }.getOrDefault(emptyList())

    fun save(c: Context, l: List<BrowseHit>) {
        c.getSharedPreferences("voxelith_favs", Context.MODE_PRIVATE)
            .edit().putString(K, Gson().toJson(l)).apply()
    }
}
