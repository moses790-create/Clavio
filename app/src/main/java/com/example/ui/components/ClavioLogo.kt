package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CoralBright
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.WarmAmber

/**
 * Custom vector Clavio logo mark:
 * Stylized geometric letter "C" paired with an inner indigo book ribbon
 * and a four-pointed warm coral-gold AI spark on deep midnight navy.
 */
@Composable
fun ClavioLogoMark(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(MidnightNavy)
            .semantics { contentDescription = "Clavio logo" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.78f)) {
            val w = this.size.width
            val h = this.size.height
            val outerStroke = w * 0.17f
            val innerStroke = w * 0.11f

            // Outer warm coral "C" arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(CoralBright, Color(0xFFFF8A5B), CoralBright)
                ),
                startAngle = 44f,
                sweepAngle = 272f,
                useCenter = false,
                topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
                size = Size(w - outerStroke, h - outerStroke),
                style = Stroke(width = outerStroke, cap = StrokeCap.Round)
            )

            // Inner indigo open-book ribbon arc
            val inset = outerStroke * 1.12f
            drawArc(
                color = IndigoBright,
                startAngle = 54f,
                sweepAngle = 252f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                style = Stroke(width = innerStroke, cap = StrokeCap.Round)
            )

            // Crisp 4-point AI spark inside the C
            val cx = w * 0.54f
            val cy = h * 0.50f
            val rOuter = w * 0.17f
            val rInner = w * 0.052f
            val sparkPath = Path().apply {
                moveTo(cx, cy - rOuter)
                quadraticTo(cx + rInner * 0.4f, cy - rInner * 0.4f, cx + rOuter, cy)
                quadraticTo(cx + rInner * 0.4f, cy + rInner * 0.4f, cx, cy + rOuter)
                quadraticTo(cx - rInner * 0.4f, cy + rInner * 0.4f, cx - rOuter, cy)
                quadraticTo(cx - rInner * 0.4f, cy - rInner * 0.4f, cx, cy - rOuter)
                close()
            }
            drawPath(path = sparkPath, color = WarmAmber)
        }
    }
}

@Composable
fun ClavioWordmark(
    logoSize: Dp = 36.dp,
    showSubtitle: Boolean = true,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ClavioLogoMark(size = logoSize)
        Column {
            Text(
                text = "Clavio",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (onDarkSurface) Color.White else MaterialTheme.colorScheme.onSurface
            )
            if (showSubtitle) {
                Text(
                    text = "ClavioAIC.in · AI Study Companion",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (onDarkSurface) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
