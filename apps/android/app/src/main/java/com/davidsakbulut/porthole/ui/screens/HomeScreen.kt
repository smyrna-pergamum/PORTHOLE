package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import com.davidsakbulut.porthole.viewmodel.CiState

private data class ModeCard(
    val dest: Dest,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String,
    val badgeColor: Color,
    val badgeBg: Color = Navy900,
)

private data class Template(val name: String, val detail: String, val dot: Color, val dest: Dest)

private val templates = listOf(
    Template("Coding Setup", "GitHub CI + AI Token + Cargo Build Deck", Teal500, Dest.DEV),
    Template("Streaming / OBS", "Sahne Geçişi + Mic Mute + Per-App Ses", Cyan400, Dest.DECK),
    Template("Server Monitor", "CPU/RAM + Disk I/O + Süreçler", Amber400, Dest.HEALTH),
)

@Composable
fun HomeScreen(vm: AppViewModel, wide: Boolean, onNavigate: (Dest, devTab: Int?) -> Unit) {
    val snapshot by vm.snapshot.collectAsState()
    val ci by vm.ciState.collectAsState()

    val cpuBadge = snapshot?.let { "CPU ${it.cpu_usage.toInt()}%" } ?: "CPU —"
    val ciBadge = when (val c = ci) {
        is CiState.Loaded -> if (c.runs.all { it.label == "PASS" }) "CI OK" else "CI !"
        is CiState.Error -> "CI ?"
        CiState.Loading -> "CI …"
    }
    val ciOk = ciBadge == "CI OK"

    val modes = listOf(
        ModeCard(Dest.DISPLAY, "Display", "Extend / Mirror · Pen", Icons.Outlined.DesktopWindows, Teal500, "1080p60", Cyan400),
        ModeCard(Dest.HEALTH, "System Health", "CPU · RAM · Disk · Net", Icons.Outlined.MonitorHeart, Cyan400, cpuBadge, Teal500),
        ModeCard(Dest.INPUT, "Remote Input", "Touchpad · KB · BT HID", Icons.Outlined.TouchApp, Teal500, "HID", Slate300),
        ModeCard(Dest.DECK, "Control Deck", "Media · OBS · Per-App", Icons.Outlined.GridView, Cyan400, "3×3", Teal500),
        ModeCard(
            Dest.DEV, "Developer", "AI Tokens · GitHub CI", Icons.Outlined.Terminal, Teal500, ciBadge,
            if (ciOk) Emerald400 else Amber400, (if (ciOk) Emerald400 else Amber400).copy(alpha = 0.15f),
        ),
        ModeCard(Dest.DEV, "Automation", "Webhook · Home Asst.", Icons.Outlined.Bolt, Cyan400, "MQTT", Slate300),
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PORTHOLE", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Android Desktop Companion", color = Slate400, fontSize = 11.sp)
            }
            PrivacyPill()
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Modlar (6)", trailing = "124+ widgets")
            val columns = if (wide) 3 else 2
            modes.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { index, mode ->
                        ModeTile(mode, Modifier.weight(1f)) {
                            val isAutomation = mode.title == "Automation"
                            onNavigate(mode.dest, if (mode.dest == Dest.DEV) (if (isAutomation) 1 else 0) else null)
                        }
                        if (index == row.lastIndex) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Hızlı Şablonlar (30+ Templates)")
            templates.forEach { t ->
                TemplateRow(t) {
                    vm.toast("Şablon açıldı: ${t.name}")
                    onNavigate(t.dest, if (t.dest == Dest.DEV) 0 else null)
                }
            }
        }
    }
}

@Composable
private fun PrivacyPill() {
    val shape = CircleShape
    Row(
        Modifier.clip(shape).background(Navy800).border(1.dp, Navy600, shape).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Outlined.Shield, null, tint = Teal400, modifier = Modifier.size(12.dp))
        Text("No cloud · No account", color = Teal400, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ModeTile(mode: ModeCard, modifier: Modifier, onClick: () -> Unit) {
    PCard(modifier.height(112.dp), padding = 14.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(mode.accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Icon(mode.icon, null, tint = mode.accent, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.weight(1f))
            Badge(mode.badge, mode.badgeColor, mode.badgeBg)
        }
        Spacer(Modifier.weight(1f))
        Text(mode.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(mode.subtitle, color = Slate400, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun TemplateRow(t: Template, onClick: () -> Unit) {
    PCard(
        Modifier.fillMaxWidth(), radius = 12.dp, color = Navy800.copy(alpha = 0.7f),
        padding = 0.dp, onClick = onClick,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(t.dot))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(t.detail, color = Slate400, fontSize = 10.sp, maxLines = 1)
            }
            MonoText("Aç →", Teal500, 11.sp)
        }
    }
}
