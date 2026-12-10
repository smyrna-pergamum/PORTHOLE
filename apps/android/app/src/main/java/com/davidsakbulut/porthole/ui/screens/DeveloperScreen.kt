package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.data.GithubCi
import com.davidsakbulut.porthole.data.WorkflowStatus
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import com.davidsakbulut.porthole.viewmodel.CiState

@Composable
fun DeveloperScreen(vm: AppViewModel, initialTab: Int) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Developer & Automation", "CI Pipelines, AI Tokens & Local Rules")
        Segmented(listOf("Developer", "Automation"), tab, { tab = it }, Modifier.fillMaxWidth(), fill = true)
        if (tab == 0) DeveloperPanel(vm) else AutomationPanel(vm)
    }
}

@Composable
private fun DeveloperPanel(vm: AppViewModel) {
    val ci by vm.ciState.collectAsState()

    PCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("AI Coding Session", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Badge("Kaynak yok", Slate400, Navy900)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Token Kullanımı", "—", sub = "Context: —", modifier = Modifier.weight(1f))
            StatTile("Tahmini Maliyet", "—", Cyan400, sub = "PORTHOLE Repo", modifier = Modifier.weight(1f))
        }
        Text(
            "Token sayacı, masaüstü ajanına bir AI oturum sağlayıcısı bağlandığında dolar.",
            color = Slate500, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp),
        )
    }

    PCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "GitHub Actions (${GithubCi.DEFAULT_REPO})", color = Color.White, fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1,
            )
            MonoText("↻", Teal500, 14.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = vm::refreshCi).padding(horizontal = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        when (val state = ci) {
            CiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(14.dp), color = Teal500, strokeWidth = 1.5.dp)
                Text("  Yükleniyor…", color = Slate400, fontSize = 11.sp)
            }
            is CiState.Error -> Text("CI durumu alınamadı: ${state.message}", color = Rose400, fontSize = 11.sp)
            is CiState.Loaded -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.runs.isEmpty()) Text("Henüz workflow çalışması yok", color = Slate400, fontSize = 11.sp)
                state.runs.forEach { WorkflowRow(it) }
            }
        }
    }
}

@Composable
private fun WorkflowRow(run: WorkflowStatus) {
    val color = when (run.label) {
        "PASS" -> Emerald400
        "FAIL" -> Rose400
        "RUN" -> Amber400
        else -> Slate400
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Navy900).border(1.dp, Navy700, shape).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            MonoText(run.file, Slate200, 12.sp, FontWeight.SemiBold)
            Text("${run.workflow} · ${run.branch} · ${run.durationLabel}", color = Slate400, fontSize = 10.sp, maxLines = 1)
        }
        Badge(run.label, color, color.copy(alpha = 0.15f), color.copy(alpha = 0.3f))
    }
}

@Composable
private fun AutomationPanel(vm: AppViewModel) {
    val prefs by vm.automation.collectAsState()
    AutomationRow("MQTT Broker (Local)", "mqtt://192.168.1.10:1883") { PillSwitch(prefs.mqtt, vm::toggleMqtt) }
    AutomationRow("Home Assistant Sync", "Sensör: PC Aktif / Ekran Kilidi") { PillSwitch(prefs.homeAssistant, vm::toggleHomeAssistant) }
    AutomationRow("Webhook Trigger", "POST /api/v1/hooks/deploy") {
        val shape = RoundedCornerShape(12.dp)
        Text(
            "Tetikle", color = Cyan400, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(shape).background(Cyan500.copy(alpha = 0.2f)).border(1.dp, Cyan400.copy(alpha = 0.5f), shape)
                .clickable { vm.action("webhook", "webhook_deploy", "Webhook tetiklendi") }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AutomationRow(title: String, detail: String, trailing: @Composable () -> Unit) {
    PCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                MonoText(detail, Slate400, 10.sp)
            }
            trailing()
        }
    }
}
