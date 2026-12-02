package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun TrophyIllustration(
  modifier: Modifier = Modifier,
  isGold: Boolean = true,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    // Subtle ambient glow behind trophy
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.25f),
          Color.Transparent,
        ),
        center = Offset(cx, h * 0.44f),
        radius = w * 0.48f,
      ),
      radius = w * 0.48f,
      center = Offset(cx, h * 0.44f),
    )

    val cupColors = if (isGold) {
      listOf(Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFB45309))
    } else {
      listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A))
    }

    // Left and right handles
    val handleStroke = w * 0.06f
    val handleColor = if (isGold) Color(0xFFFBBF24) else Color(0xFF334155)
    drawArc(
      color = handleColor,
      startAngle = 90f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(cx - w * 0.34f, h * 0.22f),
      size = Size(w * 0.22f, h * 0.26f),
      style = Stroke(width = handleStroke, cap = StrokeCap.Round),
    )
    drawArc(
      color = handleColor,
      startAngle = -90f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(cx + w * 0.12f, h * 0.22f),
      size = Size(w * 0.22f, h * 0.26f),
      style = Stroke(width = handleStroke, cap = StrokeCap.Round),
    )

    // Trophy cup body
    val cupPath = Path().apply {
      moveTo(cx - w * 0.22f, h * 0.16f)
      lineTo(cx + w * 0.22f, h * 0.16f)
      cubicTo(
        cx + w * 0.22f, h * 0.44f,
        cx + w * 0.14f, h * 0.56f,
        cx + w * 0.05f, h * 0.62f,
      )
      lineTo(cx - w * 0.05f, h * 0.62f)
      cubicTo(
        cx - w * 0.14f, h * 0.56f,
        cx - w * 0.22f, h * 0.44f,
        cx - w * 0.22f, h * 0.16f,
      )
      close()
    }
    drawPath(
      path = cupPath,
      brush = Brush.horizontalGradient(
        colors = cupColors,
        startX = cx - w * 0.22f,
        endX = cx + w * 0.22f,
      ),
    )

    // Stem
    drawRect(
      brush = Brush.horizontalGradient(cupColors),
      topLeft = Offset(cx - w * 0.045f, h * 0.61f),
      size = Size(w * 0.09f, h * 0.16f),
    )

    // Base pedestal
    drawRoundRect(
      brush = Brush.horizontalGradient(cupColors),
      topLeft = Offset(cx - w * 0.16f, h * 0.76f),
      size = Size(w * 0.32f, h * 0.08f),
      cornerRadius = CornerRadius(8f, 8f),
    )
    drawRoundRect(
      color = if (isGold) Color(0xFF92400E) else Color(0xFF090D16),
      topLeft = Offset(cx - w * 0.21f, h * 0.83f),
      size = Size(w * 0.42f, h * 0.09f),
      cornerRadius = CornerRadius(10f, 10f),
    )

    // Star emblem on cup
    val starY = h * 0.35f
    val rOuter = w * 0.075f
    val rInner = w * 0.032f
    val starPath = Path().apply {
      for (i in 0 until 10) {
        val angle = Math.toRadians((i * 36.0) - 90.0)
        val r = if (i % 2 == 0) rOuter else rInner
        val sx = cx + (kotlin.math.cos(angle) * r).toFloat()
        val sy = starY + (kotlin.math.sin(angle) * r).toFloat()
        if (i == 0) moveTo(sx, sy) else lineTo(sx, sy)
      }
      close()
    }
    drawPath(
      path = starPath,
      color = if (isGold) Color.White.copy(alpha = 0.85f) else Color(0xFF94A3B8),
    )
  }
}
