package com.januam.companion.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.januam.companion.ui.components.NeuButton
import com.januam.companion.ui.theme.NeuTextPrimary

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        NeuButton("←", modifier = Modifier) { onBack() }
        Text(
            title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = NeuTextPrimary,
            letterSpacing = 1.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
