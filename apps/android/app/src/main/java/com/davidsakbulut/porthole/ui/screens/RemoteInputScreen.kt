package com.davidsakbulut.porthole.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.model.InputEvent
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel

/** Desktop pixels per dp of finger travel. */
private const val POINTER_SPEED = 1.6f

/** Dp of drag on the scroll strip per wheel notch. */
private const val SCROLL_DP_PER_NOTCH = 24f

private data class Shortcut(val label: String, val action: String)

private val shortcuts = listOf(
    Shortcut("Ctrl+C", "copy"),
    Shortcut("Ctrl+V", "paste"),
    Shortcut("Alt+Tab", "alt_tab"),
    Shortcut("Win+D", "show_desktop"),
)

@Composable
fun RemoteInputScreen(vm: AppViewModel) {
    var keyboardOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle("Remote Input", "Multi-touch Trackpad & Klavye") {
            Row(
                Modifier.clip(CircleShape).background(Cyan500.copy(alpha = 0.15f))
                    .border(1.dp, Cyan400.copy(alpha = 0.4f), CircleShape)
                    .clickable { vm.toast("Bluetooth HID henüz desteklenmiyor — Wi-Fi/USB kullanılıyor") }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Cyan400))
                MonoText("BT HID", Cyan400, 10.sp)
            }
        }

        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Trackpad(vm, Modifier.weight(1f).fillMaxHeight())
            ScrollStrip(vm, Modifier.width(36.dp).fillMaxHeight())
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MouseButton("Left Click", Modifier.weight(2f)) { vm.send(InputEvent.MouseClick("left")) }
            val kbShape = RoundedCornerShape(12.dp)
            Box(
                Modifier.weight(1f).height(46.dp).clip(kbShape)
                    .background(Teal500.copy(alpha = if (keyboardOpen) 0.3f else 0.15f))
                    .border(1.dp, Teal500.copy(alpha = 0.4f), kbShape)
                    .clickable { keyboardOpen = !keyboardOpen },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Keyboard, "Sanal klavye", tint = Teal400, modifier = Modifier.size(18.dp)) }
            MouseButton("Right Click", Modifier.weight(2f)) { vm.send(InputEvent.MouseClick("right")) }
        }

        AnimatedVisibility(keyboardOpen) { KeyboardDrawer(vm) }
    }
}

@Composable
private fun Trackpad(vm: AppViewModel, modifier: Modifier) {
    val density = LocalDensity.current.density
    var cursor by remember { mutableStateOf<Offset?>(null) }
    var pending by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier
            .clip(shape)
            .background(Navy800)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { cursor = it },
                    onDragEnd = { cursor = null; pending = Offset.Zero },
                    onDragCancel = { cursor = null; pending = Offset.Zero },
                    onDrag = { change, drag ->
                        change.consume()
                        cursor = change.position
                        // Accumulate fractional pixels so slow, precise moves aren't lost.
                        val total = pending + drag / density * POINTER_SPEED
                        val dx = total.x.toInt()
                        val dy = total.y.toInt()
                        pending = Offset(total.x - dx, total.y - dy)
                        if (dx != 0 || dy != 0) vm.send(InputEvent.MouseMove(dx.toFloat(), dy.toFloat()))
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { vm.send(InputEvent.MouseClick("left")) },
                    onDoubleTap = { vm.send(InputEvent.MouseClick("left", double_click = true)) },
                    onLongPress = { vm.send(InputEvent.MouseClick("right")) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 24.dp.toPx()
            var x = step
            while (x < size.width) { drawLine(Teal500.copy(alpha = 0.15f), Offset(x, 0f), Offset(x, size.height)); x += step }
            var y = step
            while (y < size.height) { drawLine(Teal500.copy(alpha = 0.15f), Offset(0f, y), Offset(size.width, y)); y += step }
            drawRoundRect(
                color = if (cursor != null) Teal500.copy(alpha = 0.6f) else Navy600,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))),
            )
            cursor?.let {
                drawCircle(Teal500.copy(alpha = 0.3f), 10.dp.toPx(), it)
                drawCircle(Teal400, 10.dp.toPx(), it, style = Stroke(2.dp.toPx()))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Outlined.TouchApp, null, tint = Teal500.copy(alpha = 0.6f), modifier = Modifier.size(32.dp))
            Text("Dokunmatik Yüzey", color = Slate300, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            MonoText("Dokun: tık · 2×: çift · Basılı: sağ", Teal500, 10.sp)
        }
    }
}

@Composable
private fun ScrollStrip(vm: AppViewModel, modifier: Modifier) {
    val density = LocalDensity.current.density
    var accumulated by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape).background(Navy800).border(1.dp, Navy600, shape)
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { accumulated = 0f }) { change, dy ->
                    change.consume()
                    accumulated += dy / density
                    val notches = (accumulated / SCROLL_DP_PER_NOTCH).toInt()
                    if (notches != 0) {
                        accumulated -= notches * SCROLL_DP_PER_NOTCH
                        // Dragging up scrolls the page up, like a touchpad.
                        vm.send(InputEvent.MouseScroll(0f, -notches.toFloat()))
                    }
                }
            }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("▲", color = Slate400, fontSize = 10.sp, modifier = Modifier.clickable { vm.send(InputEvent.MouseScroll(0f, -3f)) })
        "SCROLL".forEach { MonoText(it.toString(), Slate400, 9.sp) }
        Text("▼", color = Slate400, fontSize = 10.sp, modifier = Modifier.clickable { vm.send(InputEvent.MouseScroll(0f, 3f)) })
    }
}

@Composable
private fun MouseButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    PCard(modifier.height(46.dp), radius = 12.dp, padding = 0.dp, onClick = onClick) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, color = Slate100, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun KeyboardDrawer(vm: AppViewModel) {
    var text by remember { mutableStateOf("") }
    val send = { vm.typeText(text); text = "" }
    PCard(Modifier.fillMaxWidth(), padding = 10.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val shape = RoundedCornerShape(8.dp)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                cursorBrush = SolidColor(Teal500),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.weight(1f).clip(shape).background(Navy900).border(1.dp, Navy600, shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text("PC'ye metin gönder...", color = Slate500, fontSize = 12.sp)
                    inner()
                },
            )
            Box(
                Modifier.clip(shape).background(Teal500).clickable { send() }.padding(horizontal = 12.dp, vertical = 8.dp),
            ) { Text("Gönder", color = Navy900, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            shortcuts.forEach { sc ->
                val shape = RoundedCornerShape(8.dp)
                Box(
                    Modifier.weight(1f).clip(shape).background(Navy900).border(1.dp, Navy600, shape)
                        .clickable { vm.action("shortcut", sc.action, "Kısayol: ${sc.label}") }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) { MonoText(sc.label, Slate200, 10.sp) }
            }
        }
    }
}
