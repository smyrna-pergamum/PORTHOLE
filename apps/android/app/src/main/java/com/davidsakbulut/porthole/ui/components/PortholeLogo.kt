package com.davidsakbulut.porthole.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin

private val SeaColors = listOf(Color(0xFF3B0F8C), Color(0xFF1D4ED8), Color(0xFF0D9488))
private val BrassColors = listOf(Color(0xFFFEF3C7), Color(0xFFFCD34D), Color(0xFFF59E0B), Color(0xFF9A3412))
private val WaterColors = listOf(Color(0xFF0E4F7A), Color(0xFF061B3A), Color(0xFF020617))
private val Sweep = Color(0xFF2DD4BF)
private val Blip = Color(0xFFFB7185)

/**
 * The PORTHOLE mark, alive: the radar sweeps (faster while [live]) and the
 * coral blip pulses when a PC is connected. Same geometry as the app icon.
 */
@Composable
fun PortholeLogo(live: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "logo")
    val angle by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (live) 1600 else 3200, easing = LinearEasing)),
        label = "sweep",
    )
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")

    Canvas(modifier) {
        val u = size.minDimension / 72f // 72 viewport units, centred on 36
        val c = Offset(size.width / 2, size.height / 2)
        fun at(deg: Float, r: Float) = Offset(
            c.x + r * u * cos(Math.toRadians(deg.toDouble())).toFloat(),
            c.y + r * u * sin(Math.toRadians(deg.toDouble())).toFloat(),
        )

        drawCircle(Brush.linearGradient(SeaColors, c - Offset(36 * u, 36 * u), c + Offset(36 * u, 36 * u)), 35.5f * u, c)
        drawCircle(
            Brush.verticalGradient(BrassColors, c.y - 30 * u, c.y + 30 * u),
            26.7f * u, c, style = Stroke(6.6f * u),
        )
        repeat(8) { i -> drawCircle(Color(0xFFFFFBEB), 1.35f * u, at(22.5f + 45 * i, 26.7f)) }
        drawCircle(Brush.radialGradient(WaterColors, c - Offset(3 * u, 3 * u), 29 * u), 23.4f * u, c)
        drawCircle(Color(0x475EEAD4), 8f * u, c, style = Stroke(0.3f * u))
        drawCircle(Color(0x475EEAD4), 15.7f * u, c, style = Stroke(0.3f * u))

        rotate(angle, c) {
            val r = 23.4f * u
            drawArc(
                Brush.sweepGradient(
                    0f to Color.Transparent, 0.74f to Color.Transparent, 1f to Sweep.copy(alpha = 0.85f),
                    center = c,
                ),
                startAngle = -95f, sweepAngle = 95f, useCenter = true,
                topLeft = c - Offset(r, r), size = Size(2 * r, 2 * r),
            )
            drawLine(Color(0xFFCCFBF1), c, Offset(c.x + r, c.y), strokeWidth = 0.7f * u, cap = StrokeCap.Round)
        }

        val b = at(-64f, 14.5f)
        val haloAlpha = if (live) 0.25f + 0.35f * pulse else 0.15f
        drawCircle(Blip.copy(alpha = haloAlpha), (3.5f + if (live) 2f * pulse else 0f) * u, b)
        drawCircle(Color(0xFFFFE4E6), 1.5f * u, b)
        drawCircle(Blip, 1.5f * u, b, style = Stroke(0.6f * u))
        drawCircle(Color(0xFFECFEFF), 2f * u, c)
    }
}
