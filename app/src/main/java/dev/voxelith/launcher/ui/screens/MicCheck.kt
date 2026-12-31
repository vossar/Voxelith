package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.voxelith.launcher.ui.VxBorder
import dev.voxelith.launcher.ui.VxGreen
import dev.voxelith.launcher.ui.VxSurface
import dev.voxelith.launcher.ui.VxText
import dev.voxelith.launcher.ui.VxTextSecondary
import dev.voxelith.launcher.ui.components.VxCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

@Composable
fun MicCheckRow() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        open = ok
        denied = !ok
    }
    VxCard(onClick = {
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) open = true else ask.launch(Manifest.permission.RECORD_AUDIO)
    }) {
        Column {
            Text(tr("Voice test"), color = VxText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (denied) tr("No access. Tap again or enable the microphone in the app settings")
                else tr("Will the game hear you: needed for voice chat mods"),
                color = VxTextSecondary, fontSize = 11.sp
            )
        }
    }
    if (open) MicDialog { open = false }
}

@SuppressLint("MissingPermission")
@Composable
private fun MicDialog(onClose: () -> Unit) {
    var level by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            var rec: AudioRecord? = null
            try {
                val rate = 44100
                val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val r = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, 4096))
                rec = r
                r.startRecording()
                check(r.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                val buf = ShortArray(2048)
                while (isActive) {
                    val n = r.read(buf, 0, buf.size)
                    check(n > 0)
                    var sum = 0.0
                    for (i in 0 until n) sum += buf[i].toDouble() * buf[i]
                    val db = 20 * log10(max(sqrt(sum / n), 1.0))
                    level = (((db - 30.0) / 55.0).coerceIn(0.0, 1.0) * 100).toInt()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed = true
            } finally {
                runCatching { rec?.stop() }
                rec?.release()
            }
        }
    }

    Dialog(onDismissRequest = onClose) {
        val shape = RoundedCornerShape(6.dp)
        Column(
            Modifier.width(320.dp).background(VxSurface, shape).border(1.dp, VxBorder, shape).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(tr("> mic test"), color = VxText, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
            Text(
                if (failed) tr("The microphone did not open: it may be used by another app")
                else tr("Say something, the bar should jump"),
                color = VxTextSecondary, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp)
            )
            val n = level * 24 / 100
            Text("[" + "|".repeat(n) + "·".repeat(24 - n) + "]", color = VxGreen, fontSize = 18.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
            Text("$level %", color = VxText, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(
                tr("[ enough ]"), color = VxGreen, fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClose).padding(top = 14.dp, bottom = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
