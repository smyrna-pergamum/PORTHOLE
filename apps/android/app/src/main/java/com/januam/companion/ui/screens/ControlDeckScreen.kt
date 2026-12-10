package com.januam.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.januam.companion.model.DEFAULT_DECK
import com.januam.companion.model.InputEvent
import com.januam.companion.model.NowPlaying
import com.januam.companion.ui.components.NeuButton
import com.januam.companion.ui.components.NeuCard
import com.januam.companion.ui.theme.*
import com.januam.companion.viewmodel.AppViewModel

@Composable
fun ControlDeckScreen(nav: NavController, vm: AppViewModel) {
    val nowPlaying by vm.connectionManager.nowPlaying.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ScreenHeader("Control Deck") { nav.popBackStack() }

        // ── Now Playing card ──────────────────────────────────────────────
        nowPlaying?.takeIf { it.has_media }?.let { np ->
            NowPlayingCard(np, vm)
        }

        // ── Shortcut grid ─────────────────────────────────────────────────
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(DEFAULT_DECK) { btn ->
                NeuButton(
                    label = btn.label,
                    icon = btn.icon,
                    accentColor = if (btn.color == "accent") NeuAccent else NeuAccent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    vm.send(InputEvent.ButtonPress(id = btn.id, action = btn.action))
                }
            }
        }
    }
}

@Composable
private fun NowPlayingCard(np: NowPlaying, vm: AppViewModel) {
    NeuCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "NOW PLAYING",
                color = NeuAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Text(
                np.title.ifEmpty { "Unknown Title" },
                color = NeuTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    append(np.artist.ifEmpty { "Unknown Artist" })
                    if (np.album.isNotEmpty()) append(" · ${np.album}")
                },
                color = NeuTextSecond,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NeuButton("⏮", modifier = Modifier.weight(1f).height(44.dp)) {
                    vm.send(InputEvent.ButtonPress("prev", "media_prev"))
                }
                NeuButton(
                    if (np.is_playing) "⏸" else "▶",
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    vm.send(InputEvent.ButtonPress("play", "media_play_pause"))
                }
                NeuButton("⏭", modifier = Modifier.weight(1f).height(44.dp)) {
                    vm.send(InputEvent.ButtonPress("next", "media_next"))
                }
            }
        }
    }
}
