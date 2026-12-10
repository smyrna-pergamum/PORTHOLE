package com.januam.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.januam.companion.transport.ConnState
import com.januam.companion.ui.components.*
import com.januam.companion.ui.theme.*
import com.januam.companion.viewmodel.AppViewModel

private data class ModeItem(val route: String, val icon: String, val label: String)

private val MODES = listOf(
    ModeItem("system_health", "📊", "System Health"),
    ModeItem("remote_input",  "🖱️",  "Remote Input"),
    ModeItem("control_deck", "🎛️",  "Control Deck"),
    ModeItem("display",      "🖥️",  "Display"),
    ModeItem("developer",    ">_",  "Developer"),
    ModeItem("automation",   "⚙️",  "Automation"),
)

@Composable
fun HomeScreen(nav: NavController, vm: AppViewModel) {
    val connState by vm.connectionManager.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "PORTHOLE",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = NeuTextPrimary,
                letterSpacing = 2.sp,
            )
            ConnectionBadge(
                label = when (connState) {
                    is ConnState.Connected -> (connState as ConnState.Connected).via.name
                    is ConnState.Connecting -> "Connecting…"
                    is ConnState.Failed -> "Error"
                    else -> "Offline"
                },
                active = connState is ConnState.Connected,
            )
        }

        if (connState !is ConnState.Connected) {
            ConnectPanel(vm)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(MODES) { mode ->
                NeuButton(
                    label = mode.label,
                    icon = mode.icon,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                ) { nav.navigate(mode.route) }
            }
        }
    }
}

@Composable
private fun ConnectPanel(vm: AppViewModel) {
    var host by remember { mutableStateOf("192.168.1.") }
    NeuCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Connect to PC", color = NeuTextPrimary, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeuButton("USB", modifier = Modifier.weight(1f).height(48.dp)) { vm.connectUsb() }
                NeuButton("Wi-Fi", modifier = Modifier.weight(1f).height(48.dp)) { vm.connectWifi(host) }
            }
            val state by vm.connectionManager.state.collectAsStateWithLifecycle()
            if (state is ConnState.Failed) {
                Text((state as ConnState.Failed).reason, color = NeuAccent, fontSize = 12.sp)
            }
        }
    }
}
