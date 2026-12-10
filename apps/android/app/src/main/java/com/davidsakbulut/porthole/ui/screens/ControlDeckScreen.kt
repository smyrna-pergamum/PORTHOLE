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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel

private data class DeckTile(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val action: String,
    val confirmation: String,
    val danger: Boolean = false,
)

private val deckTiles = listOf(
    DeckTile("Play / Pause", Icons.Outlined.PlayArrow, Teal500, "media_play_pause", "Medya: Oynat / Duraklat"),
    DeckTile("OBS: Coding", Icons.Outlined.Videocam, Cyan400, "obs_scene_coding", "OBS sahnesi: Coding"),
    DeckTile("Audio Out", Icons.Outlined.Headphones, Teal500, "audio_output_switch", "Ses çıkışı değiştirildi"),
    DeckTile("Screenshot", Icons.Outlined.PhotoCamera, Slate200, "screenshot", "Ekran görüntüsü aracı açıldı"),
    DeckTile("CI Sync", Icons.Outlined.Sync, Emerald400, "ci_sync", "GitHub CI durumu yenilendi"),
    DeckTile("Cargo Build", Icons.Outlined.Build, Amber400, "cargo_build", "cargo build --release gönderildi"),
    DeckTile("Next Track", Icons.Outlined.SkipNext, Cyan400, "media_next", "Sonraki parça"),
    DeckTile("Desk Lamp", Icons.Outlined.Lightbulb, Teal500, "mqtt_desk_lamp", "Masa lambası MQTT komutu gönderildi"),
    DeckTile("Lock PC", Icons.Outlined.Lock, Rose400, "lock_screen", "PC kilitlendi (Win+L)", danger = true),
)

@Composable
fun ControlDeckScreen(vm: AppViewModel) {
    val deck by vm.deck.collectAsState()
    val nowPlaying by vm.nowPlaying.collectAsState()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Control Deck", "Makrolar, Medya & Uygulama Sesleri") { MicButton(deck.micMuted, vm::toggleMic) }

        nowPlaying?.takeIf { it.has_media }?.let { np ->
            PCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (np.is_playing) Icons.Outlined.GraphicEq else Icons.Outlined.PauseCircle, null, tint = Teal500)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(np.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(np.artist, color = Slate400, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }

        PCard(Modifier.fillMaxWidth()) {
            VolumeRow("Master Volume", deck.masterVolume, Teal500, big = true) { vm.setMasterVolume(it) }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Navy700))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                deck.appVolumes.forEach { (app, value) ->
                    Column(Modifier.weight(1f)) {
                        VolumeRow(app, value, Cyan400, big = false) { vm.setAppVolume(app, it) }
                    }
                }
            }
        }

        SectionLabel("Makro & Kontrol Tuşları (3×3)")
        deckTiles.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tile ->
                    DeckButton(tile, Modifier.weight(1f)) {
                        if (tile.action == "ci_sync") {
                            vm.refreshCi()
                            vm.toast(tile.confirmation)
                        } else {
                            vm.action("deck", tile.action, tile.confirmation)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicButton(muted: Boolean, onClick: () -> Unit) {
    val color = if (muted) Rose400 else Teal400
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.clip(shape).background(color.copy(alpha = 0.15f)).border(1.dp, color.copy(alpha = 0.4f), shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(if (muted) Icons.Outlined.MicOff else Icons.Outlined.Mic, null, tint = color, modifier = Modifier.size(14.dp))
        Text(if (muted) "Mic Muted" else "Mic Live", color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun VolumeRow(label: String, value: Int, valueColor: Color, big: Boolean, onChange: (Int) -> Unit) {
    var local by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label, color = if (big) Color.White else Slate300, fontSize = if (big) 12.sp else 10.sp,
            fontWeight = if (big) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f), maxLines = 1,
        )
        MonoText("${local.toInt()}%", valueColor, if (big) 12.sp else 10.sp)
    }
    Slider(
        value = local,
        onValueChange = { local = it },
        onValueChangeFinished = { onChange(local.toInt()) },
        valueRange = 0f..100f,
        colors = SliderDefaults.colors(
            thumbColor = Teal500,
            activeTrackColor = Teal500,
            inactiveTrackColor = Navy900,
        ),
        modifier = Modifier.height(28.dp),
    )
}

@Composable
private fun DeckButton(tile: DeckTile, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.height(80.dp).clip(shape).background(Navy800)
            .border(1.dp, if (tile.danger) Rose500.copy(alpha = 0.35f) else Navy600, shape)
            .clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tile.icon, null, tint = tile.tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(tile.label, color = Slate100, fontSize = 10.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 12.sp)
    }
}
