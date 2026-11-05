package com.petebuilds.dualsimmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petebuilds.dualsimmonitor.data.Settings
import com.petebuilds.dualsimmonitor.model.DataSimState
import com.petebuilds.dualsimmonitor.model.Describe
import com.petebuilds.dualsimmonitor.model.Health
import com.petebuilds.dualsimmonitor.model.Indicator
import com.petebuilds.dualsimmonitor.model.SimState
import com.petebuilds.dualsimmonitor.model.Transport

@Composable
fun DashboardScreen(
    state: DataSimState,
    monitoringEnabled: Boolean,
    permissionAsked: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onOpenMobileSettings: () -> Unit,
    onRename: (storageKey: String, name: String, badge: String) -> Unit,
) {
    var editing by remember { mutableStateOf<SimState?>(null) }

    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Data SIM", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)

            if (!state.permissions.phoneState || !state.permissions.notifications) {
                PermissionCard(state, permissionAsked, onRequestPermissions, onOpenAppSettings)
            }

            ActiveCard(state)
            InternetCard(state)

            if (state.health == Health.NO_SIMS) {
                Note("No active SIM was reported. If a SIM or eSIM is enabled, check it in Android's mobile network settings.")
            }
            if (state.sims.size == 1) {
                Note("Only one SIM is active, so it is the only one shown.")
            }
            state.sims.forEach { SimCard(it, onEdit = { editing = it }) }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Status-bar indicator", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Keeps a notification with the active data SIM's letter in the status bar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = monitoringEnabled, onCheckedChange = onToggleMonitoring)
                    }
                    OutlinedButton(onClick = onOpenMobileSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("Open mobile network settings")
                    }
                    Text(
                        "This app reads which SIM carries data. Android does not let apps change it, so switching is done in the system settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    editing?.let { sim ->
        RenameDialog(sim, onDismiss = { editing = null }) { name, badge ->
            onRename(sim.sub.storageKey, name, badge)
            editing = null
        }
    }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun PermissionCard(state: DataSimState, asked: Boolean, onRequest: () -> Unit, onSettings: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Permissions needed", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (!state.permissions.phoneState) {
                Text(
                    "Phone state: lets Android tell this app which SIM carries data and each SIM's signal. Without it, SIMs cannot be identified. Phone numbers and call history are not read.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (!state.permissions.notifications) {
                Text(
                    "Notifications: needed to show the status-bar indicator.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRequest) { Text("Grant") }
                if (asked) TextButton(onClick = onSettings) { Text("App settings") }
            }
        }
    }
}

@Composable
private fun Badge(letter: String, color: Color, size: Int = 48) {
    Box(
        Modifier.size(size.dp).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = MaterialTheme.colorScheme.surface, fontSize = (size * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ActiveCard(state: DataSimState) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val (letter, color) = when (val i = state.indicator) {
                is Indicator.Sim -> i.badge.toString() to CarrierColors.accent(i.kind)
                Indicator.Unknown -> "?" to MaterialTheme.colorScheme.outline
            }
            Badge(letter, color, 56)
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Mobile data is using", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when (state.health) {
                        Health.OK -> state.activeData!!.friendlyName
                        else -> Describe.title(state)
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (state.defaultDiffersFromActive) {
                    Text(
                        "Preferred SIM is ${state.defaultData!!.friendlyName}, but Android is using this one right now.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun InternetCard(state: DataSimState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Internet right now", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Describe.internetLine(state).removePrefix("Internet: ").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
            if (state.internet.transport == Transport.WIFI) {
                Text(
                    "Traffic is on Wi-Fi. The data SIM above is the one cellular data would use.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SimCard(sim: SimState, onEdit: () -> Unit) {
    val accent = CarrierColors.accent(sim.kind)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Badge(sim.badge.toString(), accent, 36)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(sim.friendlyName, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.SemiBold)
                    val where = (if (sim.sub.isEmbedded) "eSIM" else "SIM") + " · slot ${sim.sub.slotIndex + 1}"
                    val carrier = sim.sub.carrierName.takeIf { it.isNotBlank() && !it.equals(sim.friendlyName, true) }
                    Text(
                        listOfNotNull(carrier, where).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onEdit) { Text("Rename") }
            }
            Pill(Describe.dataRole(sim), highlighted = sim.isActiveData, accent = accent)
            Fact("Network", Describe.regLabel(sim.runtime.regState))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Signal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
                Row(Modifier.weight(0.58f), verticalAlignment = Alignment.CenterVertically) {
                    SignalBars(sim.runtime.signalLevel, accent)
                    Spacer(Modifier.width(8.dp))
                    Text(Describe.signalLabel(sim.runtime.signalLevel), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Fact("Technology", sim.runtime.networkTech ?: "Not reported")
            Fact(
                "Data link",
                when (sim.runtime.dataConnected) {
                    true -> "Connected"
                    false -> "Not connected"
                    null -> "Not reported"
                },
            )
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    // Proportional columns, not a fixed width: a zoomed display or large font would clip the label.
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.42f))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.58f))
    }
}

@Composable
private fun Pill(text: String, highlighted: Boolean, accent: Color) {
    val bg = if (highlighted) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHighest
    Text(
        text,
        modifier = Modifier.background(bg, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SignalBars(level: Int?, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..4) {
            val on = level != null && i <= level
            Box(
                Modifier
                    .width(5.dp)
                    .height((4 + i * 4).dp)
                    .background(if (on) color else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(1.dp)),
            )
        }
    }
}

@Composable
private fun RenameDialog(sim: SimState, onDismiss: () -> Unit, onSave: (name: String, badge: String) -> Unit) {
    var name by remember { mutableStateOf(sim.friendlyName) }
    var badge by remember { mutableStateOf(sim.badge.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name this SIM") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(Settings.MAX_NAME) },
                    label = { Text("Name") }, singleLine = true,
                )
                OutlinedTextField(
                    value = badge, onValueChange = { badge = it.take(1) },
                    label = { Text("Status-bar letter") }, singleLine = true,
                    supportingText = { Text("One character. Clear both fields to restore the automatic name.") },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, badge) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
