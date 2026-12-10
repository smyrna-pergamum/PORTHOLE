package com.davidsakbulut.porthole.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.davidsakbulut.porthole.transport.ConnState
import com.davidsakbulut.porthole.ui.components.*
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel
import com.davidsakbulut.porthole.viewmodel.Codec
import com.davidsakbulut.porthole.viewmodel.DisplayMode
import kotlinx.coroutines.launch

@Composable
fun DisplayScreen(vm: AppViewModel) {
    val prefs by vm.display.collectAsState()
    val conn by vm.connState.collectAsState()
    val metrics = LocalContext.current.resources.displayMetrics
    val refresh = rememberRefreshRate()
    val resolution = "${maxOf(metrics.widthPixels, metrics.heightPixels)}×${minOf(metrics.widthPixels, metrics.heightPixels)}"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenTitle("Second Screen", "IddCx Virtual Display · SurfaceView") {
            Segmented(
                listOf("Extend", "Mirror"),
                if (prefs.mode == DisplayMode.EXTEND) 0 else 1,
                { vm.setDisplayMode(if (it == 0) DisplayMode.EXTEND else DisplayMode.MIRROR) },
            )
        }

        StreamCanvas(
            modeLabel = if (prefs.mode == DisplayMode.EXTEND) "DISPLAY 2 · EXTEND" else "DISPLAY 1 · MIRROR",
            codecLabel = "${refresh}Hz · ${prefs.codec.label}",
            connected = conn is ConnState.Connected,
            penMode = prefs.penMode,
            onTogglePen = vm::togglePen,
            onKeyboard = { vm.toast("Sanal klavye: Input sekmesini kullanın") },
            onFullscreen = { vm.toast("Tam ekran, akış başladığında etkinleşir") },
        )

        PCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Video Codec", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Codec.entries.forEach { codec -> CodecChip(codec, codec == prefs.codec) { vm.setCodec(codec) } }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Navy700))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Çözünürlük", resolution, modifier = Modifier.weight(1f))
                StatTile("Yenileme", "$refresh Hz", Teal500, modifier = Modifier.weight(1f))
                StatTile("Giriş", if (prefs.penMode) "Stylus" else "Multi-touch", Cyan400, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun rememberRefreshRate(): Int {
    val context = LocalContext.current
    return remember {
        @Suppress("DEPRECATION")
        val display = (context.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
        display.refreshRate.toInt()
    }
}

@Composable
private fun StreamCanvas(
    modeLabel: String,
    codecLabel: String,
    connected: Boolean,
    penMode: Boolean,
    onTogglePen: () -> Unit,
    onKeyboard: () -> Unit,
    onFullscreen: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var ripplePos by remember { mutableStateOf(Offset.Unspecified) }
    val ripple = remember { Animatable(1f) }
    val shape = RoundedCornerShape(16.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .height(224.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF0B172A), Color(0xFF0F233C), Color(0xFF081220))))
            .border(1.dp, Teal500.copy(alpha = 0.4f), shape)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    ripplePos = pos
                    scope.launch { ripple.snapTo(0f); ripple.animateTo(1f, tween(600)) }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 16.dp.toPx()
            var y = step
            while (y < size.height) {
                var x = step
                while (x < size.width) {
                    drawCircle(Teal500.copy(alpha = 0.2f), 1f, Offset(x, y))
                    x += step
                }
                y += step
            }
            if (ripplePos != Offset.Unspecified && ripple.value < 1f) {
                drawCircle(
                    Teal400.copy(alpha = 1f - ripple.value),
                    radius = 6.dp.toPx() + ripple.value * 28.dp.toPx(),
                    center = ripplePos,
                    style = Stroke(2.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp)) {
            Badge(modeLabel, Teal400, Navy950.copy(alpha = 0.8f), Teal500.copy(alpha = 0.4f))
            Spacer(Modifier.weight(1f))
            Badge(codecLabel, Slate200, Navy950.copy(alpha = 0.8f), Navy600)
        }
        StatusWindow(connected, Modifier.align(Alignment.Center).padding(start = 16.dp, end = 28.dp, top = 30.dp, bottom = 36.dp))
        FloatingToolbar(penMode, onTogglePen, onKeyboard, onFullscreen, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
    }
}

@Composable
private fun StatusWindow(connected: Boolean, modifier: Modifier) {
    PCard(modifier.fillMaxWidth(), radius = 12.dp, color = Navy950.copy(alpha = 0.9f), padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(Rose500, Amber400, Emerald400).forEach { Box(Modifier.size(8.dp).clip(CircleShape).background(it)) }
            MonoText("porthole-agent · display", Slate400, 9.sp, modifier = Modifier.padding(start = 4.dp).weight(1f))
            MonoText("DXGI Capture", Teal500, 9.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (connected) {
            MonoText("Agent bağlı · akış bekleniyor", Teal400, 10.sp)
            MonoText("Video akışı (DXGI → H.265) ajanda", Slate400, 9.sp)
            MonoText("henüz uygulanmadı; ayarlar hazır.", Slate400, 9.sp)
        } else {
            MonoText("Agent bağlı değil", Amber400, 10.sp)
            MonoText("Üst çubuktan USB veya Wi-Fi ile eşleştirin.", Slate400, 9.sp)
        }
    }
}

@Composable
private fun FloatingToolbar(
    penMode: Boolean,
    onTogglePen: () -> Unit,
    onKeyboard: () -> Unit,
    onFullscreen: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.clip(CircleShape).background(Navy950.copy(alpha = 0.9f)).border(1.dp, Navy600, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.clip(CircleShape).background(if (penMode) Teal500 else Navy700).clickable(onClick = onTogglePen)
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Outlined.Draw, null, tint = if (penMode) Navy900 else Slate300, modifier = Modifier.size(12.dp))
            Text(if (penMode) "Stylus Pen" else "Finger", color = if (penMode) Navy900 else Slate300, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
        Text("|", color = Navy600, fontSize = 10.sp)
        Text("KB", color = Slate300, fontSize = 10.sp, modifier = Modifier.clickable(onClick = onKeyboard).padding(horizontal = 4.dp))
        Text("Fullscreen", color = Slate300, fontSize = 10.sp, modifier = Modifier.clickable(onClick = onFullscreen).padding(horizontal = 4.dp))
    }
}

@Composable
private fun CodecChip(codec: Codec, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        codec.label,
        color = if (active) Teal400 else Slate400,
        fontSize = 11.sp,
        fontFamily = Mono,
        modifier = Modifier.clip(shape)
            .background(if (active) Teal500.copy(alpha = 0.2f) else Navy900)
            .border(1.dp, if (active) Teal500 else Navy600, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}
