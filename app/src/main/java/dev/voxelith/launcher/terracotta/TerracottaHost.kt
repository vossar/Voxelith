package dev.voxelith.launcher.terracotta

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Невидимый обработчик: когда Terracotta просит VPN, запрашивает согласие и запускает службу. */
@Composable
fun TerracottaVpnHost() {
    val ctx = LocalContext.current
    val seen = remember { mutableIntStateOf(TerracottaCore.vpnRequests) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) TerracottaVpnService.start(ctx) else TerracottaCore.rejectVpn()
    }
    val n = TerracottaCore.vpnRequests
    LaunchedEffect(n) {
        if (n > seen.intValue) {
            seen.intValue = n
            val ask = VpnService.prepare(ctx)
            if (ask != null) launcher.launch(ask) else TerracottaVpnService.start(ctx)
        }
    }
}
