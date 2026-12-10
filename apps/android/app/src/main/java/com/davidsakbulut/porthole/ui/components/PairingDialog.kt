package com.davidsakbulut.porthole.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.transport.DiscoveredHost
import com.davidsakbulut.porthole.ui.theme.*

@Composable
fun PairingDialog(
    state: ConnState,
    hosts: List<DiscoveredHost>,
    scanning: Boolean,
    initialHost: String,
    onConnectHost: (String) -> Unit,
    onConnectUsb: () -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PCard(
            Modifier.fillMaxWidth().padding(16.dp),
            radius = 24.dp,
            padding = 16.dp,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Desktop Agent Eşleştirme", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Yerel ağ · bulut yok · hesap yok", color = Slate400, fontSize = 10.sp)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(Navy900).clickable(onClick = onDismiss).padding(6.dp),
                ) { Icon(Icons.Outlined.Close, "Kapat", tint = Slate400, modifier = Modifier.size(16.dp)) }
            }
            Spacer(Modifier.height(14.dp))
            QrScanArea()
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("mDNS Yerel Ağ Cihazları", Modifier.weight(1f))
                if (scanning) CircularProgressIndicator(Modifier.size(12.dp), color = Teal500, strokeWidth = 1.5.dp)
            }
            Spacer(Modifier.height(6.dp))
            val connectedHost = (state as? ConnState.Connected)?.host
            if (hosts.isEmpty()) {
                Text(
                    if (scanning) "Ağda PORTHOLE ajanı aranıyor…" else "Ajan bulunamadı. PC'de PORTHOLE açık mı?",
                    color = Slate500, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            hosts.forEach { host ->
                val isConnected = connectedHost == "${host.address}:${host.port}" || connectedHost == host.address
                HostRow(host.name, "${host.address}:${host.port}", if (isConnected) "Bağlı" else "Seç", isConnected) {
                    onConnectHost("${host.address}:${host.port}")
                    onDismiss()
                }
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(8.dp))
            SectionLabel("Elle bağlan")
            Spacer(Modifier.height(6.dp))
            ManualHostRow(initialHost) { onConnectHost(it); onDismiss() }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionChip("USB (ADB)", Icons.Outlined.Usb, Modifier.weight(1f)) { onConnectUsb(); onDismiss() }
                if (state is ConnState.Connected) {
                    ActionChip("Bağlantıyı kes", null, Modifier.weight(1f), Rose400) { onDisconnect(); onDismiss() }
                }
            }
        }
    }
}

@Composable
private fun QrScanArea() {
    val t by rememberInfiniteTransition(label = "scan")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "y")
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().height(140.dp).clip(shape).background(Navy950).border(1.dp, Teal500.copy(alpha = 0.4f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(96.dp).border(2.dp, Teal500, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter)
                    .offset(y = (94 * t).dp).background(Teal400),
            )
            Text(
                "PC'deki QR'ı\ntelefon kamerasıyla\nokutun",
                color = Teal400, fontSize = 9.sp, fontFamily = Mono, lineHeight = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HostRow(name: String, detail: String, trailing: String, highlighted: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Navy900)
            .border(1.dp, if (highlighted) Teal500.copy(alpha = 0.4f) else Navy600, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            MonoText(detail, Slate400, 10.sp)
        }
        MonoText(trailing, if (highlighted) Teal500 else Cyan400, 10.sp)
    }
}

@Composable
private fun ManualHostRow(initial: String, onConnect: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val shape = RoundedCornerShape(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = Mono),
            cursorBrush = SolidColor(Teal500),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onConnect(text) }),
            modifier = Modifier.weight(1f).clip(shape).background(Navy900).border(1.dp, Navy600, shape)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            decorationBox = { inner ->
                if (text.isEmpty()) MonoText("192.168.1.42", Slate500, 12.sp)
                inner()
            },
        )
        Box(
            Modifier.clip(shape).background(Teal500).clickable { onConnect(text) }.padding(horizontal = 14.dp, vertical = 9.dp),
        ) { Text("Bağlan", color = Navy900, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    modifier: Modifier,
    color: Color = Teal500,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.clip(shape).background(color.copy(alpha = 0.12f)).border(1.dp, color.copy(alpha = 0.4f), shape)
            .clickable(onClick = onClick).padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(14.dp).padding(end = 2.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
