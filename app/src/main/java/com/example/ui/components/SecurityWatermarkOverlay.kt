package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Draws a medium-density diagonal semi-transparent (~30%) gray security code watermark
 * over assignments, solutions, photos, and PDF pages without intercepting touch gestures.
 */
@Composable
fun SecurityWatermarkOverlay(
    securityCode: String,
    modifier: Modifier = Modifier
) {
    val cleanCode = remember(securityCode) { securityCode.trim().uppercase() }
    if (cleanCode.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val watermarkColor = Color(0xFF7D8596).copy(alpha = 0.30f)
    val style = remember(watermarkColor) {
        TextStyle(
            color = watermarkColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )
    }
    val textLayoutResult = remember(cleanCode, style, textMeasurer) {
        textMeasurer.measure(text = cleanCode, style = style)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val textWidth = textLayoutResult.size.width.toFloat()
        val textHeight = textLayoutResult.size.height.toFloat()
        if (textWidth <= 0f || textHeight <= 0f) return@Canvas

        // Medium-density staggered grid spacing
        val stepX = maxOf(165.dp.toPx(), textWidth + 72.dp.toPx())
        val stepY = maxOf(120.dp.toPx(), textHeight + 78.dp.toPx())

        var rowIndex = 0
        var y = 24.dp.toPx()
        while (y < size.height + stepY * 0.5f) {
            val rowOffsetX = if (rowIndex % 2 == 1) stepX * 0.5f else 0f
            var x = 18.dp.toPx() - stepX * 0.25f + rowOffsetX
            while (x < size.width + stepX * 0.4f) {
                val pivot = Offset(x + textWidth / 2f, y + textHeight / 2f)
                rotate(degrees = -24f, pivot = pivot) {
                    drawText(
                        textLayoutResult = textLayoutResult,
                        topLeft = Offset(x, y)
                    )
                }
                x += stepX
            }
            y += stepY
            rowIndex++
        }
    }
}
