package com.januam.companion.ui.theme

import android.graphics.Paint as APaint
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary           = NeuAccent,
    onPrimary         = NeuSurface,
    background        = NeuSurface,
    surface           = NeuSurface,
    onBackground      = NeuTextPrimary,
    onSurface         = NeuTextPrimary,
    secondary         = NeuAccentDim,
    onSecondary       = NeuTextPrimary,
    outline           = NeuTextDim,
)

@Composable
fun PortholeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}

fun Modifier.neuRaised(cornerRadius: Dp = 16.dp, offset: Float = 6f, blur: Float = 12f): Modifier =
    this.drawBehind {
        drawIntoCanvas { canvas ->
            val r = cornerRadius.toPx()
            val darkPaint = APaint().apply {
                isAntiAlias = true
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blur, offset, offset, NeuShadowDark.toArgb())
            }
            val lightPaint = APaint().apply {
                isAntiAlias = true
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blur, -offset, -offset, NeuShadowLight.toArgb())
            }
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, darkPaint)
            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, lightPaint)
        }
    }.background(NeuSurface, RoundedCornerShape(cornerRadius))

fun Modifier.neuPressed(cornerRadius: Dp = 16.dp): Modifier =
    this.background(NeuPressed, RoundedCornerShape(cornerRadius))
        .drawBehind {
            drawIntoCanvas { canvas ->
                val r = cornerRadius.toPx()
                val offset = 4f
                val blur = 8f
                val darkPaint = APaint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(blur, -offset, -offset, NeuShadowDark.toArgb())
                }
                val lightPaint = APaint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(blur, offset, offset, NeuShadowLight.toArgb())
                }
                canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, darkPaint)
                canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, lightPaint)
            }
        }
