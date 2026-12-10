package com.januam.companion.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.januam.companion.model.DEFAULT_DECK
import com.januam.companion.model.InputEvent
import com.januam.companion.ui.components.NeuButton
import com.januam.companion.ui.theme.NeuAccent
import com.januam.companion.viewmodel.AppViewModel

@Composable
fun ControlDeckScreen(nav: NavController, vm: AppViewModel) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ScreenHeader("Control Deck") { nav.popBackStack() }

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
