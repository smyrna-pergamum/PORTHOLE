package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.davidsakbulut.porthole.ui.theme.*
import com.davidsakbulut.porthole.viewmodel.AppViewModel

@Composable
fun CameraScreen(vm: AppViewModel) {
    val streaming by vm.cameraStreaming.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    var micOn by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Navy900)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Kamera",
            color = Slate100,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Text(
            if (streaming) "Kamera akışı aktif — PC bu ekranı görüyor"
            else "Kameranızı PC'ye ikinci görüntü kaynağı olarak yayınlayın",
            color = Slate400,
            fontSize = 13.sp,
        )

        Button(
            onClick = {
                if (streaming) {
                    vm.stopCamera()
                    if (micOn) { vm.stopMic(); micOn = false }
                } else {
                    vm.startCamera(lifecycleOwner)
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (streaming) Teal500.copy(alpha = 0.2f) else Teal500,
            ),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(
                if (streaming) Icons.Outlined.Stop else Icons.Outlined.FiberManualRecord,
                contentDescription = null,
                tint = if (streaming) Teal500 else Navy900,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (streaming) "Yayını Durdur" else "Yayını Başlat",
                color = if (streaming) Teal500 else Navy900,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (streaming) {
            Button(
                onClick = {
                    if (micOn) { vm.stopMic(); micOn = false }
                    else { vm.startMic(); micOn = true }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (micOn) Teal500.copy(alpha = 0.15f) else Navy800,
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    if (micOn) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                    contentDescription = null,
                    tint = if (micOn) Teal500 else Slate400,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (micOn) "Mikrofon açık" else "Mikrofon kapalı",
                    color = if (micOn) Teal500 else Slate400,
                )
            }
        }
    }
}
