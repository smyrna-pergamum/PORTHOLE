package com.davidsakbulut.porthole.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.davidsakbulut.porthole.ui.theme.Navy900
import com.davidsakbulut.porthole.ui.theme.Teal500

/** Big start / stop button shared by the Camera and Microphone screens. */
@Composable
internal fun StreamToggle(
    running: Boolean,
    enabled: Boolean,
    startLabel: String,
    stopLabel: String,
    startIcon: ImageVector,
    stopIcon: ImageVector,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (running) Teal500.copy(alpha = 0.18f) else Teal500,
        ),
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
    ) {
        val tint = if (running) Teal500 else Navy900
        Icon(if (running) stopIcon else startIcon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(8.dp))
        Text(if (running) stopLabel else startLabel, color = tint, fontWeight = FontWeight.SemiBold)
    }
}
