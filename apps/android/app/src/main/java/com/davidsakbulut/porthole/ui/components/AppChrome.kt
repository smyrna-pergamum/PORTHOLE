package com.davidsakbulut.porthole.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.transport.TransportKind
import com.davidsakbulut.porthole.ui.theme.*

enum class Dest(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Home),
    DISPLAY("display", "Display", Icons.Outlined.DesktopWindows),
    HEALTH("health", "Health", Icons.Outlined.MonitorHeart),
    INPUT("input", "Input", Icons.Outlined.TouchApp),
    DECK("deck", "Deck", Icons.Outlined.GridView),
    DEV("dev", "Developer", Icons.Outlined.Terminal),
}

private data class LinkView(val title: String, val subtitle: String, val badge: String?, val dot: Color, val kind: TransportKind?)

private fun ConnState.view(): LinkView = when (this) {
    ConnState.Idle -> LinkView("Bağlı değil", "Eşleştirmek için dokunun", null, Slate500, null)
    is ConnState.Connecting -> LinkView(host, "${via.label} · bağlanıyor…", null, Amber400, via)
    is ConnState.Connected -> LinkView(
        if (via == TransportKind.USB) "USB Host" else host,
        if (via == TransportKind.USB) "USB · ADB reverse · WebSocket" else "Wi-Fi · WebSocket · :7437",
        "$handshakeMs ms",
        Teal500,
        via,
    )
    is ConnState.Failed -> LinkView("Bağlantı yok", reason, null, Rose400, via)
}

@Composable
private fun PulseDot(color: Color, pulsing: Boolean) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), label = "t")
    Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) {
        if (pulsing) {
            Box(
                Modifier
                    .size(10.dp)
                    .scale(0.85f + t * 1.25f)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.8f * (1f - t))),
            )
        }
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
    }
}

@Composable
fun TopConnectionBar(
    state: ConnState,
    onOpenPairing: () -> Unit,
    onSelectTransport: (TransportKind) -> Unit,
) {
    val v = state.view()
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Navy900)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(Navy800)
                .border(1.dp, Navy600, shape)
                .clickable(onClick = onOpenPairing)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PulseDot(v.dot, pulsing = state is ConnState.Connected || state is ConnState.Connecting)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(v.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (v.badge != null) Badge(v.badge, Teal500, Teal500.copy(alpha = 0.15f))
                }
                Text(v.subtitle, color = Slate400, fontSize = 10.sp, fontFamily = Mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Navy900).padding(6.dp)) {
                Icon(Icons.Outlined.QrCode2, "Eşleştir", tint = Teal500, modifier = Modifier.size(16.dp))
            }
        }
        Box {
            val pillShape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .clip(pillShape)
                    .background(Navy800)
                    .border(1.dp, Teal500.copy(alpha = 0.4f), pillShape)
                    .clickable { menuOpen = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text((v.kind ?: TransportKind.USB).label, color = Teal500, fontSize = 11.sp, fontFamily = Mono, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Teal500, modifier = Modifier.size(14.dp))
            }
            DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.background(Navy800)) {
                TransportKind.entries.forEach { kind ->
                    val icon = when (kind) {
                        TransportKind.USB -> Icons.Outlined.Usb
                        TransportKind.WIFI -> Icons.Outlined.Wifi
                        TransportKind.BLUETOOTH -> Icons.Outlined.Bluetooth
                    }
                    DropdownMenuItem(
                        text = { Text(kind.label, color = Slate200, fontFamily = Mono, fontSize = 12.sp) },
                        leadingIcon = { Icon(icon, null, tint = Teal500) },
                        onClick = { menuOpen = false; onSelectTransport(kind) },
                    )
                }
            }
        }
    }
}

@Composable
fun BottomNav(current: Dest, onSelect: (Dest) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Navy950)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Dest.entries.filter { it != Dest.DEV }.forEach { dest ->
            val active = dest == current || (current == Dest.DEV && dest == Dest.HOME)
            val tint = if (active) Teal500 else Slate400
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) Teal500.copy(alpha = 0.1f) else Color.Transparent)
                    .clickable { onSelect(dest) }
                    .padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(dest.icon, dest.label, tint = tint, modifier = Modifier.size(18.dp))
                Text(dest.label, color = tint, fontSize = 10.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ToastHost(message: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(shape)
                .background(Navy800.copy(alpha = 0.97f))
                .border(1.dp, Teal500.copy(alpha = 0.6f), shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Teal500))
            Text(message.orEmpty(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
        }
    }
}
