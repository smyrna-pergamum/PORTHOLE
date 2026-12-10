package com.januam.companion.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.januam.companion.model.ProcessInfo
import com.januam.companion.model.SystemSnapshot
import com.januam.companion.ui.components.NeuCard
import com.januam.companion.ui.theme.*
import com.januam.companion.viewmodel.AppViewModel

@Composable
fun SystemHealthScreen(nav: NavController, vm: AppViewModel) {
    val snap by vm.connectionManager.snapshots.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("System Health") { nav.popBackStack() }

        if (snap == null) {
            Text("No data — connect to desktop first.", color = NeuTextSecond)
            return@Column
        }

        val s = snap!!

        // ── CPU + RAM gauges ──────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GaugeCard("CPU", s.cpu_usage, "%", Modifier.weight(1f))
            GaugeCard(
                "RAM",
                if (s.mem_total_mb > 0) s.mem_used_mb * 100f / s.mem_total_mb else 0f,
                "%",
                Modifier.weight(1f),
            )
        }

        // ── Memory + uptime details ───────────────────────────────────────
        NeuCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatRow("RAM", "${s.mem_used_mb} / ${s.mem_total_mb} MB")
                StatRow("Swap", "${s.swap_used_mb} / ${s.swap_total_mb} MB")
                StatRow("Uptime", formatUptime(s.uptime_secs))
            }
        }

        // ── Disk ──────────────────────────────────────────────────────────
        NeuCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Disk", color = NeuTextSecond, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                val diskPct = if (s.disk_total_gb > 0) (s.disk_used_gb / s.disk_total_gb * 100).toFloat() else 0f
                BarRow("Used", diskPct, "${fmtGb(s.disk_used_gb)} / ${fmtGb(s.disk_total_gb)} GB")
                StatRow("Read",  "${s.disk_read_kb}  KB/s")
                StatRow("Write", "${s.disk_write_kb} KB/s")
            }
        }

        // ── Network ───────────────────────────────────────────────────────
        NeuCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Network", color = NeuTextSecond, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                StatRow("↓ Rx", "${s.net_rx_kb} KB/s")
                StatRow("↑ Tx", "${s.net_tx_kb} KB/s")
            }
        }

        // ── Per-core CPU ──────────────────────────────────────────────────
        if (s.cpu_per_core.isNotEmpty()) {
            NeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Per-Core", color = NeuTextSecond, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    s.cpu_per_core.forEachIndexed { i, usage -> CoreBar(i, usage) }
                }
            }
        }

        // ── Top processes ─────────────────────────────────────────────────
        if (s.processes.isNotEmpty()) {
            NeuCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Top Processes", color = NeuTextSecond, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    s.processes.forEach { proc -> ProcessRow(proc) }
                }
            }
        }
    }
}

// ── Composables ───────────────────────────────────────────────────────────────

@Composable
private fun GaugeCard(label: String, value: Float, unit: String, modifier: Modifier) {
    NeuCard(modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(label, color = NeuTextSecond, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            ArcGauge(value = value.coerceIn(0f, 100f))
            Spacer(Modifier.height(4.dp))
            Text(
                "${value.toInt()}$unit",
                color = NeuTextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ArcGauge(value: Float) {
    val sweep = value / 100f * 220f
    Canvas(modifier = Modifier.size(80.dp)) {
        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        val start  = 160f
        drawArc(
            color = NeuShadowDark, startAngle = start, sweepAngle = 220f, useCenter = false,
            style = stroke,
            topLeft = Offset(stroke.width / 2, stroke.width / 2),
            size = Size(size.width - stroke.width, size.height - stroke.width),
        )
        drawArc(
            color = NeuAccent, startAngle = start, sweepAngle = sweep, useCenter = false,
            style = stroke,
            topLeft = Offset(stroke.width / 2, stroke.width / 2),
            size = Size(size.width - stroke.width, size.height - stroke.width),
        )
    }
}

@Composable
private fun CoreBar(index: Int, usage: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("C$index", color = NeuTextDim, fontSize = 11.sp, modifier = Modifier.width(24.dp))
        Canvas(modifier = Modifier.weight(1f).height(6.dp)) {
            drawRoundRect(NeuShadowDark, cornerRadius = CornerRadius(3.dp.toPx()))
            drawRoundRect(NeuAccent,
                size = Size(size.width * (usage / 100f).coerceIn(0f, 1f), size.height),
                cornerRadius = CornerRadius(3.dp.toPx()))
        }
        Text("${usage.toInt()}%", color = NeuTextSecond, fontSize = 11.sp, modifier = Modifier.width(32.dp))
    }
}

@Composable
private fun BarRow(label: String, pct: Float, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = NeuTextSecond, fontSize = 12.sp)
            Text(detail, color = NeuTextPrimary, fontSize = 12.sp)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
            drawRoundRect(NeuShadowDark, cornerRadius = CornerRadius(3.dp.toPx()))
            drawRoundRect(NeuAccent,
                size = Size(size.width * (pct / 100f).coerceIn(0f, 1f), size.height),
                cornerRadius = CornerRadius(3.dp.toPx()))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = NeuTextSecond, fontSize = 13.sp)
        Text(value,  color = NeuTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ProcessRow(proc: ProcessInfo) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(proc.name, color = NeuTextSecond, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text("${proc.cpu.toInt()}%", color = NeuAccent, fontSize = 12.sp,
             modifier = Modifier.width(36.dp))
        Text("${proc.mem_mb} MB", color = NeuTextDim, fontSize = 11.sp,
             modifier = Modifier.width(56.dp))
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatUptime(secs: Long): String {
    val h = secs / 3600; val m = (secs % 3600) / 60
    return "${h}h ${m}m"
}

private fun fmtGb(gb: Double) = "%.1f".format(gb)
