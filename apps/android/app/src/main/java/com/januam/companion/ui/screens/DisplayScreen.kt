package com.januam.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.januam.companion.ui.components.NeuCard
import com.januam.companion.ui.theme.NeuTextSecond

@Composable
fun DisplayScreen(nav: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Display") { nav.popBackStack() }
        NeuCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Extended display mode requires the PORTHOLE IddCx virtual driver", color = NeuTextSecond, fontSize = 13.sp)
                Text("Install from: github.com/smyrna-pergamum/PORTHOLE/releases", color = NeuTextSecond, fontSize = 11.sp)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f).neuPressed(16.dp), contentAlignment = Alignment.Center) {
            Text("🖥️  Mirror / Extend — coming in v0.3", color = NeuTextSecond, fontSize = 14.sp)
        }
    }
}

@Composable
fun DeveloperScreen(nav: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Developer") { nav.popBackStack() }
        Box(modifier = Modifier.fillMaxWidth().weight(1f).neuPressed(16.dp), contentAlignment = Alignment.Center) {
            Text(">_  Build monitor, CI status — v0.4", color = NeuTextSecond, fontSize = 14.sp)
        }
    }
}

@Composable
fun AutomationScreen(nav: NavController) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Automation") { nav.popBackStack() }
        Box(modifier = Modifier.fillMaxWidth().weight(1f).neuPressed(16.dp), contentAlignment = Alignment.Center) {
            Text("⚙️  MQTT triggers, webhooks — v0.5", color = NeuTextSecond, fontSize = 14.sp)
        }
    }
}
