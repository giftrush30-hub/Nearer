package com.nearer.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Small, crisp duotone symbols for NeaRer's five primary destinations.
 * Each icon shares the same geometry, stroke weight and gold secondary detail.
 */
@Composable
internal fun NeaRerNavigationIcon(
    destinationId: String,
    modifier: Modifier = Modifier.size(25.dp),
    active: Boolean
) {
    val accent = when (destinationId) {
        "home" -> Color(0xFFFFD12D)
        "chats" -> Color(0xFF55A7FF)
        "share" -> Color(0xFF42D6C5)
        "games" -> Color(0xFFB69AFF)
        "people" -> Color(0xFF55D6A6)
        "rooms" -> Color(0xFFFFD12D)
        else -> Color(0xFFA8B6C9)
    }
    val primary = if (active) accent else accent.copy(alpha = 0.78f)
    val detail = Color(0xFFFFD12D).copy(alpha = if (active) 1f else 0.82f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(25.dp)) {
            val sx = size.width / 24f
            val sy = size.height / 24f
            fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
            fun line(path: Path, color: Color, width: Float = 1.9f) {
                drawPath(path, color, style = Stroke(width = width * sx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            when (destinationId) {
                "home" -> {
                    val roof = Path().apply {
                        moveTo(p(3.5f, 10.5f).x, p(3.5f, 10.5f).y)
                        lineTo(p(12f, 3.2f).x, p(12f, 3.2f).y)
                        lineTo(p(20.5f, 10.5f).x, p(20.5f, 10.5f).y)
                        lineTo(p(20.5f, 20.5f).x, p(20.5f, 20.5f).y)
                        lineTo(p(3.5f, 20.5f).x, p(3.5f, 20.5f).y)
                        close()
                    }
                    line(roof, primary, 2.2f)
                    drawLine(detail, p(8f, 20.5f), p(8f, 15f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                    drawLine(detail, p(8f, 15f), p(12f, 15f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                }
                "chats" -> {
                    val bubble = Path().apply {
                        moveTo(p(4f, 5f).x, p(4f, 5f).y)
                        lineTo(p(19f, 5f).x, p(19f, 5f).y)
                        quadraticTo(p(21f, 5f).x, p(21f, 5f).y, p(21f, 7f).x, p(21f, 7f).y)
                        lineTo(p(21f, 14f).x, p(21f, 14f).y)
                        quadraticTo(p(21f, 16f).x, p(21f, 16f).y, p(19f, 16f).x, p(19f, 16f).y)
                        lineTo(p(10f, 16f).x, p(10f, 16f).y)
                        lineTo(p(5f, 20f).x, p(5f, 20f).y)
                        lineTo(p(6f, 16f).x, p(6f, 16f).y)
                        lineTo(p(4f, 16f).x, p(4f, 16f).y)
                        quadraticTo(p(2f, 16f).x, p(2f, 16f).y, p(2f, 14f).x, p(2f, 14f).y)
                        lineTo(p(2f, 7f).x, p(2f, 7f).y)
                        quadraticTo(p(2f, 5f).x, p(2f, 5f).y, p(4f, 5f).x, p(4f, 5f).y)
                    }
                    line(bubble, primary)
                    drawLine(detail, p(7f, 9f), p(16f, 9f), strokeWidth = 1.5f * sx, cap = StrokeCap.Round)
                    drawLine(detail, p(7f, 12f), p(13f, 12f), strokeWidth = 1.5f * sx, cap = StrokeCap.Round)
                }
                "share" -> {
                    val up = Path().apply {
                        moveTo(p(12f, 3f).x, p(12f, 3f).y)
                        lineTo(p(5.5f, 9f).x, p(5.5f, 9f).y)
                        lineTo(p(9f, 9f).x, p(9f, 9f).y)
                        lineTo(p(9f, 17f).x, p(9f, 17f).y)
                        lineTo(p(15f, 17f).x, p(15f, 17f).y)
                        lineTo(p(15f, 9f).x, p(15f, 9f).y)
                        lineTo(p(18.5f, 9f).x, p(18.5f, 9f).y)
                        close()
                    }
                    line(up, primary, 2f)
                    drawLine(detail, p(12f, 17f), p(12f, 21f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                    drawLine(detail, p(7f, 21f), p(17f, 21f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                }
                "games" -> {
                    val controller = Path().apply {
                        moveTo(p(7f, 8f).x, p(7f, 8f).y)
                        lineTo(p(17f, 8f).x, p(17f, 8f).y)
                        quadraticTo(p(20f, 8f).x, p(20f, 8f).y, p(21f, 11f).x, p(21f, 11f).y)
                        lineTo(p(22f, 16f).x, p(22f, 16f).y)
                        quadraticTo(p(22.5f, 20f).x, p(22.5f, 20f).y, p(19f, 19f).x, p(19f, 19f).y)
                        lineTo(p(15.5f, 16f).x, p(15.5f, 16f).y)
                        lineTo(p(8.5f, 16f).x, p(8.5f, 16f).y)
                        lineTo(p(5f, 19f).x, p(5f, 19f).y)
                        quadraticTo(p(1.5f, 20f).x, p(1.5f, 20f).y, p(2f, 16f).x, p(2f, 16f).y)
                        lineTo(p(3f, 11f).x, p(3f, 11f).y)
                        quadraticTo(p(4f, 8f).x, p(4f, 8f).y, p(7f, 8f).x, p(7f, 8f).y)
                    }
                    line(controller, primary)
                    drawLine(detail, p(6f, 12f), p(10f, 12f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                    drawLine(detail, p(8f, 10f), p(8f, 14f), strokeWidth = 1.8f * sx, cap = StrokeCap.Round)
                    drawCircle(detail, radius = 1.1f * sx, center = p(16f, 12f))
                    drawCircle(detail, radius = 1.1f * sx, center = p(19f, 14f))
                }
                "people" -> {
                    drawCircle(primary, radius = 3.2f * sx, center = p(9f, 7.5f))
                    drawCircle(primary, radius = 2.7f * sx, center = p(17f, 8.5f))
                    val left = Path().apply {
                        moveTo(p(2.5f, 20f).x, p(2.5f, 20f).y)
                        quadraticTo(p(2.5f, 13f).x, p(2.5f, 13f).y, p(9f, 13f).x, p(9f, 13f).y)
                        quadraticTo(p(15.5f, 13f).x, p(15.5f, 13f).y, p(15.5f, 20f).x, p(15.5f, 20f).y)
                    }
                    line(left, primary, 2f)
                    val right = Path().apply {
                        moveTo(p(15f, 14f).x, p(15f, 14f).y)
                        quadraticTo(p(21.5f, 13.5f).x, p(21.5f, 13.5f).y, p(21.5f, 20f).x, p(21.5f, 20f).y)
                    }
                    line(right, detail, 1.8f)
                }
                "rooms" -> {
                    drawCircle(primary, radius = 3.0f * sx, center = p(7f, 8f))
                    drawCircle(detail, radius = 3.0f * sx, center = p(17f, 8f))
                    val group = Path().apply {
                        moveTo(p(2.5f, 20f).x, p(2.5f, 20f).y)
                        quadraticTo(p(2.5f, 14f).x, p(2.5f, 14f).y, p(7f, 14f).x, p(7f, 14f).y)
                        lineTo(p(17f, 14f).x, p(17f, 14f).y)
                        quadraticTo(p(21.5f, 14f).x, p(21.5f, 14f).y, p(21.5f, 20f).x, p(21.5f, 20f).y)
                    }
                    line(group, primary, 2f)
                }
            }
        }
    }
}
