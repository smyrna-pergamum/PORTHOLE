package com.januam.companion.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.januam.companion.ui.theme.*

@Composable
fun NeuCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .neuRaised(cornerRadius)
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun NeuButton(
    label: String,
    modifier: Modifier = Modifier,
    icon: String = "",
    accentColor: Color = NeuAccent,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(
                if (pressed) Modifier.neuPressed(16.dp)
                else Modifier.neuRaised(16.dp)
            )
            .then(
                if (pressed) Modifier.border(1.5.dp, accentColor, RoundedCornerShape(16.dp))
                else Modifier
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon.isNotEmpty()) {
                Text(icon, fontSize = 22.sp, color = if (pressed) accentColor else NeuTextSecond)
            }
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (pressed) accentColor else NeuTextSecond,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun ConnectionBadge(label: String, active: Boolean) {
    Box(
        modifier = Modifier
            .neuRaised(20.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .then(
                if (active) Modifier.border(1.dp, NeuAccent, RoundedCornerShape(20.dp))
                else Modifier
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(8.dp).neuRaised(4.dp)
                    .then(if (active) Modifier.border(1.dp, NeuAccent, RoundedCornerShape(4.dp)) else Modifier)
            )
            Text(label, color = if (active) NeuAccent else NeuTextSecond, fontSize = 13.sp)
        }
    }
}
