package dev.voxelith.launcher.ui.screens

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.ui.engine.LocalTile
import dev.voxelith.launcher.ui.tile.TileAccounts

import dev.voxelith.launcher.ui.components.VxField

import dev.voxelith.launcher.ui.engine.vxEdit

import dev.voxelith.launcher.ui.components.fadingEdges
import dev.voxelith.launcher.ui.components.thinScrollbar
import dev.voxelith.launcher.ui.components.drumItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.voxelith.launcher.account.AccountProviders
import dev.voxelith.launcher.account.AccountType
import dev.voxelith.launcher.account.Accounts
import dev.voxelith.launcher.ui.*
import dev.voxelith.launcher.ui.components.VxCard
import dev.voxelith.launcher.ui.components.appear

@Composable
fun AccountsScreen(selected: String, onSelect: (String) -> Unit) {
    if (LocalTile.current) { TileAccounts(selected, onSelect); return }
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(Accounts.list(ctx).toList()) }
    var addOpen by remember { mutableStateOf(false) }
    var offlineOpen by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    val cur = list.firstOrNull { it.key == selected }

    Row(Modifier.fillMaxSize().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.width(190.dp).fillMaxHeight().vxEdit("acc.profile", tr("Account profile")),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier.size(96.dp).background(VxSurface3, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(cur?.name?.firstOrNull()?.uppercase() ?: "?", color = VxGreen, fontSize = 42.sp, fontWeight = FontWeight.Bold)
            }
            Text(cur?.name ?: tr("No account selected"), color = VxText, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(cur?.let { AccountProviders.of(it.type).title } ?: "", color = VxTextSecondary, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Button(onClick = { addOpen = true }, modifier = Modifier.fillMaxWidth().vxEdit("acc.add", tr("Add button"))) { Text(tr("Add account")) }
        }

        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Accounts"), color = VxText, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.vxEdit("acc.title", tr("Heading")))
            if (list.isEmpty()) Text(tr("No accounts yet. Add the first one."), color = VxTextSecondary)
            val vxLs1 = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyColumn(
                modifier = androidx.compose.ui.Modifier.thinScrollbar(vxLs1, dev.voxelith.launcher.ui.VxGreen).fadingEdges(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                state = vxLs1
            ) {
                items(list, key = { it.key }) { acc ->
                    val sel = acc.key == selected
                    var menu by remember { mutableStateOf(false) }
                    VxCard(Modifier.appear().vxEdit("acc.card", tr("Account cards")), onClick = { onSelect(acc.key) }, accent = sel) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(44.dp).background(VxSurface3, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(acc.name.firstOrNull()?.uppercase() ?: "?", color = VxGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(acc.name, color = VxText, fontWeight = FontWeight.SemiBold)
                                Text(AccountProviders.of(acc.type).title + if (sel) tr(" · selected") else "", color = VxTextSecondary, fontSize = 12.sp)
                            }
                            TextButton(
                                enabled = acc.type != AccountType.OFFLINE,
                                onClick = { info = tr("Token refresh will arrive with Microsoft sign-in") }
                            ) { Text("↻", fontSize = 18.sp) }
                            Box {
                                TextButton(onClick = { menu = true }) { Text("⋮", fontSize = 20.sp) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text(tr("Delete")) }, onClick = {
                                        menu = false
                                        Accounts.remove(ctx, acc.key)
                                        if (sel) onSelect("")
                                        list = Accounts.list(ctx).toList()
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addOpen) {
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { addOpen = false },
            title = { Text(tr("Add account")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountProviders.all.forEach { pr ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(VxSurface2)
                                .clickable {
                                    addOpen = false
                                    when {
                                        !pr.available -> info = tr("Sign-in with {0} is not available yet: client_id is not set.", pr.title)
                                        pr.type == AccountType.OFFLINE -> { name = ""; offlineOpen = true }
                                        else -> info = tr("Sign-in with {0} will arrive in the next update", pr.title)
                                    }
                                }.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) { Text(pr.title, color = VxText, fontSize = 15.sp, modifier = Modifier.weight(1f)) }
                    }
                }
            },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("close", onClick = { addOpen = false }) }
        )
    }

    if (offlineOpen) {
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { offlineOpen = false },
            title = { Text(tr("Offline account")) },
            text = {
                VxField(value = name, onValueChange = { name = it }, label = { Text(tr("Nickname")) }, singleLine = true)
            },
            confirmButton = {
                dev.voxelith.launcher.ui.tile.DlgBtn("add", onClick = {
                    val n = name.trim()
                    if (n.isNotEmpty()) {
                        val k = Accounts.add(ctx, n)
                        list = Accounts.list(ctx).toList()
                        onSelect(k)
                        offlineOpen = false
                    }
                })
            },
            dismissButton = { dev.voxelith.launcher.ui.tile.DlgBtn("cancel", onClick = { offlineOpen = false }, muted = true) }
        )
    }

    info?.let { msg ->
        dev.voxelith.launcher.ui.tile.TileAlertDialog(
            onDismissRequest = { info = null },
            text = { Text(msg) },
            confirmButton = { dev.voxelith.launcher.ui.tile.DlgBtn("ok", onClick = { info = null }) }
        )
    }
}
