package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import java.util.Locale

private data class Tile(val dest: Dest, val title: String, val detail: String, val icon: ImageVector, val color: Color)

private val tiles = listOf(
    Tile(Dest.DISPLAY, "Display", "Telefonu ikinci ekran yap", Icons.Outlined.DesktopWindows, Cyan400),
    Tile(Dest.HEALTH, "System Health", "CPU, bellek, süreçler", Icons.Outlined.MonitorHeart, Teal500),
    Tile(Dest.INPUT, "Remote Input", "Fare ve ekran klavyesi", Icons.Outlined.Mouse, Amber400),
    Tile(Dest.DECK, "Control Deck", "Medya, ses, ışık, kilit", Icons.Outlined.GridView, Rose400),
    Tile(Dest.CAMERA, "Kamera", "Ön / arka kamerayı PC'ye yayınla", Icons.Outlined.PhotoCamera, Cyan400),
    Tile(Dest.MIC, "Mikrofon", "Telefonu PC mikrofonu yap", Icons.Outlined.Mic, Teal500),
)

@Composable
fun HomeScreen(vm: AppViewModel, onScan: () -> Unit, onOpen: (Dest) -> Unit) {
    val conn by vm.connState.collectAsState()
    val pairing by vm.pairing.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ConnectionHero(conn, paired = pairing != null, onScan = onScan, vm = vm)

        SectionLabel("Menüler")
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile -> MenuTile(tile, Modifier.weight(1f)) { onOpen(tile.dest) } }
            }
        }

        SettingsCard(vm, paired = pairing != null)
        AboutCard()
    }
}

@Composable
private fun ConnectionHero(conn: ConnState, paired: Boolean, onScan: () -> Unit, vm: AppViewModel) {
    val v = conn.view()
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF1A1050), Navy800, Color(0xFF0B3B3A))))
            .border(1.dp, v.color.copy(alpha = 0.45f), shape)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PortholeLogo(v.live, Modifier.size(112.dp))
        Text(v.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(v.subtitle, color = Slate300, fontSize = 12.sp, fontFamily = Mono)

        PrimaryButton(
            if (paired) "Yeni QR okut" else "QR ile bağlan",
            Icons.Outlined.QrCodeScanner,
            Modifier.fillMaxWidth(),
            onClick = onScan,
        )
        if (paired) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (conn) {
                    is ConnState.Connected, is ConnState.Connecting ->
                        GhostButton("Bağlantıyı kes", Icons.Outlined.LinkOff, Modifier.weight(1f), vm::disconnect)
                    else -> GhostButton("Yeniden bağlan", Icons.Outlined.Sync, Modifier.weight(1f), vm::reconnect)
                }
            }
        } else {
            Text(
                "PC'de PORTHOLE Agent'ı açın, Wi-Fi, USB ya da Bluetooth seçin ve çıkan QR kodu telefonun kamerasıyla okutun.",
                color = Slate400, fontSize = 11.sp,
            )
        }
    }
}

@Composable
fun PrimaryButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.clip(shape).background(if (enabled) Teal500 else Navy600)
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Navy900, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Navy900, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GhostButton(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.clip(shape).background(Navy900.copy(alpha = 0.6f)).border(1.dp, Navy600, shape)
            .clickable(onClick = onClick).padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Slate200, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Slate200, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MenuTile(tile: Tile, modifier: Modifier, onClick: () -> Unit) {
    PCard(modifier.height(108.dp), padding = 14.dp, onClick = onClick) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tile.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(tile.icon, null, tint = tile.color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(tile.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(tile.detail, color = Slate400, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun SettingsCard(vm: AppViewModel, paired: Boolean) {
    val s by vm.settings.collectAsState()
    PCard(Modifier.fillMaxWidth()) {
        SectionLabel("Genel ayarlar")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("İşaretçi hızı", color = Slate200, fontSize = 13.sp, modifier = Modifier.weight(1f))
            MonoText(String.format(Locale.US, "%.1f×", s.pointerSpeed), Teal500, 12.sp)
        }
        Slider(
            value = s.pointerSpeed,
            onValueChange = { v -> vm.updateSettings { it.copy(pointerSpeed = v) } },
            valueRange = 0.6f..3.5f,
            colors = SliderDefaults.colors(thumbColor = Teal500, activeTrackColor = Teal500, inactiveTrackColor = Navy600),
        )
        SettingRow("Dokunsal geri bildirim", "Tuşlara basınca titreşim", s.haptics) { vm.updateSettings { it.copy(haptics = !it.haptics) } }
        SettingRow("Ekranı açık tut", "Bağlıyken ekran kararmasın", s.keepScreenOn) { vm.updateSettings { it.copy(keepScreenOn = !it.keepScreenOn) } }
        SettingRow("Otomatik yeniden bağlan", "Bağlantı koparsa tekrar dene", s.autoReconnect) { vm.updateSettings { it.copy(autoReconnect = !it.autoReconnect) } }
        if (paired) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Eşleşmeyi unut",
                color = Rose400, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = vm::forgetPairing).padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SettingRow(title: String, detail: String, checked: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Slate200, fontSize = 13.sp)
            Text(detail, color = Slate500, fontSize = 11.sp)
        }
        PillSwitch(checked, onToggle)
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    PCard(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PORTHOLE", color = Slate300, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            MonoText("v$version · davidsakbulut", Slate500, 10.sp)
        }
    }
}
