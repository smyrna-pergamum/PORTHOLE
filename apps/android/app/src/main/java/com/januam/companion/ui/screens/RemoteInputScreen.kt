package com.januam.companion.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.januam.companion.model.InputEvent
import com.januam.companion.ui.components.NeuButton
import com.januam.companion.ui.theme.*
import com.januam.companion.viewmodel.AppViewModel

@Composable
fun RemoteInputScreen(nav: NavController, vm: AppViewModel) {
    var lastPos by remember { mutableStateOf(Offset.Zero) }
    var padSize by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Remote Input") { nav.popBackStack() }

        // Touchpad surface — concave (pressed) look
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .neuPressed(24.dp)
                .border(1.dp, NeuTextDim, RoundedCornerShape(24.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start -> lastPos = start },
                        onDrag = { change, _ ->
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val dx = (change.position.x - lastPos.x) / w
                            val dy = (change.position.y - lastPos.y) / h
                            if (w > 0 && h > 0) vm.send(InputEvent.MouseMove(dx * 4, dy * 4))
                            lastPos = change.position
                            change.consume()
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { vm.send(InputEvent.MouseClick(double_click = true)) },
                        onTap = { vm.send(InputEvent.MouseClick()) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Touchpad", color = NeuTextDim, fontSize = 13.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NeuButton(
                "Left Click",
                modifier = Modifier.weight(1f).height(56.dp),
            ) { vm.send(InputEvent.MouseClick("left")) }

            NeuButton(
                "Scroll Up",
                modifier = Modifier.weight(1f).height(56.dp),
            ) { vm.send(InputEvent.MouseScroll(0f, -3f)) }

            NeuButton(
                "Scroll Down",
                modifier = Modifier.weight(1f).height(56.dp),
            ) { vm.send(InputEvent.MouseScroll(0f, 3f)) }

            NeuButton(
                "Right Click",
                modifier = Modifier.weight(1f).height(56.dp),
            ) { vm.send(InputEvent.MouseClick("right")) }
        }
    }
}
