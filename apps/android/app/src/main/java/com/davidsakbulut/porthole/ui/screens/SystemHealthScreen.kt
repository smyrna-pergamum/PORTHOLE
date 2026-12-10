package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.model.ProcessInfo
import com.davidsakbulut.porthole.model.SystemSnapshot
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import java.util.Locale

private fun gb(mb: Long) = String.format(Locale.US, "%.1f", mb / 1024.0)

private fun rate(kb: Long): String = when {
    kb >= 1024 * 1024 -> String.format(Locale.US, "%.1f GB/s", kb / (1024.0 * 1024.0))
    kb >= 1024 -> String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
    else -> "$kb KB/s"
}

private fun uptime(secs: Long): String {
    val d = secs / 86_400
    val h = (secs % 86_400) / 3600
    val m = (secs % 3600) / 60
    return if (d > 0) "${d}g ${h}s" else "${h}s ${m}dk"
}

@Composable
fun SystemHealthScreen(vm: AppViewModel) {
    val snap by vm.snapshot.collectAsState()
    val cpuHistory by vm.cpuHistory.collectAsState()
    val memHistory by vm.memHistory.collectAsState()
    var target by remember { mutableStateOf<ProcessInfo?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle("System Health", "Canlı telemetri · süreçleri buradan kapatın") {
            if (snap != null) Badge("LIVE", Teal500, Teal500.copy(alpha = 0.15f), Teal500.copy(alpha = 0.3f))
            else Badge("OFFLINE", Slate400, Navy800, Navy600)
        }
        val s = snap
        if (s == null) {
            PCard(Modifier.fillMaxWidth()) {
                Text("Veri yok", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Masaüstü ajanına bağlanınca CPU, bellek, disk, ağ ve süreç verileri burada canlı akar.",
                    color = Slate400, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else {
            HealthContent(s, cpuHistory, memHistory, onKill = { target = it })
        }
    }

    target?.let { p ->
        AlertDialog(
            onDismissRequest = { target = null },
            containerColor = Navy800,
            title = { Text("${p.name} kapatılsın mı?", color = Color.White, fontSize = 16.sp) },
            text = {
                Text(
                    "PID ${p.pid} sonlandırılacak. Kaydedilmemiş veriler kaybolabilir.",
                    color = Slate300, fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.killProcess(p.pid); target = null }) {
                    Text("Kapat", color = Rose400, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { target = null }) { Text("Vazgeç", color = Slate300) }
            },
        )
    }
}

@Composable
private fun HealthContent(s: SystemSnapshot, cpuHistory: List<Float>, memHistory: List<Float>, onKill: (ProcessInfo) -> Unit) {
    val memPct = if (s.mem_total_mb > 0) s.mem_used_mb * 100f / s.mem_total_mb else 0f
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard(
            "CPU", "${s.cpu_usage.toInt()}%", "${s.cpu_per_core.size} Threads", uptime(s.uptime_secs),
            s.cpu_usage / 100f, Teal500, cpuHistory, Modifier.weight(1f),
        )
        MetricCard(
            "RAM", "${memPct.toInt()}%", "${gb(s.mem_used_mb)}/${gb(s.mem_total_mb)} GB", "Bellek",
            memPct / 100f, Cyan400, memHistory, Modifier.weight(1f),
        )
    }

    val diskFrac = if (s.disk_total_gb > 0) (s.disk_used_gb / s.disk_total_gb).toFloat() else 0f
    PCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Disk (tüm sürücüler)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            MonoText(
                String.format(Locale.US, "%.0f / %.0f GB (%d%%)", s.disk_used_gb, s.disk_total_gb, (diskFrac * 100).toInt()),
                Teal500, 12.sp, FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
        BarMeter(diskFrac, height = 8.dp, brush = Brush.horizontalGradient(listOf(Teal500, Cyan400)))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("Disk I/O", "↓ ${rate(s.disk_read_kb)}", sub = "↑ ${rate(s.disk_write_kb)}", modifier = Modifier.weight(1f))
        StatTile("Swap", "${gb(s.swap_used_mb)} GB", sub = "/ ${gb(s.swap_total_mb)} GB", modifier = Modifier.weight(1f))
        StatTile("Network", "↓ ${rate(s.net_rx_kb)}", Cyan400, sub = "↑ ${rate(s.net_tx_kb)}", modifier = Modifier.weight(1f))
    }

    PCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        SectionLabel("Aktif Süreçler", trailing = "CPU'ya göre ilk ${s.processes.size}")
        Spacer(Modifier.height(6.dp))
        s.processes.forEachIndexed { i, p ->
            val color = when (i) { 0 -> Teal500; 1 -> Cyan400; else -> Slate400 }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    MonoText(p.name, Slate200, 12.sp)
                    MonoText(String.format(Locale.US, "PID %d · %.1f%% CPU · %d MB", p.pid, p.cpu, p.mem_mb), color, 10.sp)
                }
                val shape = RoundedCornerShape(8.dp)
                Row(
                    Modifier.clip(shape).background(Rose500.copy(alpha = 0.12f)).border(1.dp, Rose400.copy(alpha = 0.4f), shape)
                        .clickable { onKill(p) }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Close, null, tint = Rose400, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Kapat", color = Rose400, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    detail: String,
    corner: String,
    fraction: Float,
    color: Color,
    history: List<Float>,
    modifier: Modifier,
) {
    PCard(modifier, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Slate300, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            MonoText(corner, Amber400, 10.sp)
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            MonoText(value, Color.White, 20.sp, FontWeight.Bold, Modifier.weight(1f))
            MonoText(detail, Slate400, 10.sp)
        }
        Spacer(Modifier.height(8.dp))
        BarMeter(fraction, brush = Brush.horizontalGradient(listOf(color, color)))
        Spacer(Modifier.height(8.dp))
        Sparkline(history, color)
    }
}
