package com.edgenote.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * EdgeNote Final Brand Symbol:
 * Lavender (#A5B4FC) rounded square with Deep Indigo (#171B36) Notebook + Pencil.
 */
@Composable
fun EdgeNoteLogoSymbol(
    modifier: Modifier = Modifier.size(38.dp)
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = "EdgeNote Logo" }
    ) {
        val w = size.width
        val h = size.height
        val corner = w * 0.24f

        // Background Rounded Square (#A5B4FC)
        drawRoundRect(
            color = Color(0xFFA5B4FC),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(corner, corner)
        )

        val fg = Color(0xFF171B36)
        val strokeW = w * 0.068f

        // Notebook rounded outline (right gap left for pencil)
        val nbPath = Path().apply {
            moveTo(w * 0.67f, h * 0.56f)
            lineTo(w * 0.67f, h * 0.74f)
            quadraticTo(w * 0.67f, h * 0.80f, w * 0.61f, h * 0.80f)
            lineTo(w * 0.31f, h * 0.80f)
            quadraticTo(w * 0.25f, h * 0.80f, w * 0.25f, h * 0.74f)
            lineTo(w * 0.25f, h * 0.26f)
            quadraticTo(w * 0.25f, h * 0.20f, w * 0.31f, h * 0.20f)
            lineTo(w * 0.61f, h * 0.20f)
            quadraticTo(w * 0.67f, h * 0.20f, w * 0.67f, h * 0.26f)
            lineTo(w * 0.67f, h * 0.31f)
        }
        drawPath(
            path = nbPath,
            color = fg,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Spine divider
        drawLine(
            color = fg,
            start = Offset(w * 0.35f, h * 0.21f),
            end = Offset(w * 0.35f, h * 0.79f),
            strokeWidth = strokeW * 0.85f,
            cap = StrokeCap.Round
        )

        // Page ruled lines
        drawLine(fg, Offset(w * 0.42f, h * 0.37f), Offset(w * 0.59f, h * 0.37f), strokeW * 0.78f, StrokeCap.Round)
        drawLine(fg, Offset(w * 0.42f, h * 0.49f), Offset(w * 0.54f, h * 0.49f), strokeW * 0.78f, StrokeCap.Round)
        drawLine(fg, Offset(w * 0.42f, h * 0.61f), Offset(w * 0.50f, h * 0.61f), strokeW * 0.78f, StrokeCap.Round)

        // Pencil angled across right side
        rotate(degrees = -45f, pivot = Offset(w * 0.68f, h * 0.47f)) {
            val pw = w * 0.125f
            val ph = h * 0.40f
            val px = w * 0.68f - pw / 2f
            val py = h * 0.47f - ph / 2f

            // Knock-out halo in #A5B4FC for clean flat separation
            drawRoundRect(
                color = Color(0xFFA5B4FC),
                topLeft = Offset(px - strokeW * 0.65f, py - strokeW * 0.65f),
                size = Size(pw + strokeW * 1.3f, ph + strokeW * 2.1f),
                cornerRadius = CornerRadius(pw * 0.4f, pw * 0.4f)
            )

            // Pencil body
            drawRoundRect(
                color = fg,
                topLeft = Offset(px, py),
                size = Size(pw, ph * 0.78f),
                cornerRadius = CornerRadius(pw * 0.3f, pw * 0.3f)
            )

            // Pencil tip
            val tip = Path().apply {
                moveTo(px, py + ph * 0.76f)
                lineTo(px + pw, py + ph * 0.76f)
                lineTo(px + pw / 2f, py + ph * 1.03f)
                close()
            }
            drawPath(tip, color = fg)
        }
    }
}

/**
 * Custom Open Trash Bin Icon:
 * Minimal rounded outline bin with tilted open lid and paper sheets peeking inside,
 * visually distinct from Permanent Delete.
 */
@Composable
fun OpenTrashBinIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = "Open Trash" }
    ) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f

        // Open tilted lid on upper-left/top
        rotate(degrees = -22f, pivot = Offset(w * 0.25f, h * 0.27f)) {
            drawLine(
                color = tint,
                start = Offset(w * 0.18f, h * 0.27f),
                end = Offset(w * 0.80f, h * 0.27f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            // Lid handle arch
            val handle = Path().apply {
                moveTo(w * 0.39f, h * 0.27f)
                lineTo(w * 0.42f, h * 0.17f)
                lineTo(w * 0.56f, h * 0.17f)
                lineTo(w * 0.59f, h * 0.27f)
            }
            drawPath(
                path = handle,
                color = tint,
                style = Stroke(width = stroke * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Two subtle paper/document silhouettes inside the open bin mouth
        val paper1 = Path().apply {
            moveTo(w * 0.34f, h * 0.42f)
            lineTo(w * 0.37f, h * 0.29f)
            lineTo(w * 0.51f, h * 0.32f)
            lineTo(w * 0.49f, h * 0.42f)
        }
        drawPath(
            path = paper1,
            color = tint.copy(alpha = 0.85f),
            style = Stroke(width = stroke * 0.78f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val paper2 = Path().apply {
            moveTo(w * 0.52f, h * 0.42f)
            lineTo(w * 0.57f, h * 0.28f)
            lineTo(w * 0.70f, h * 0.34f)
            lineTo(w * 0.66f, h * 0.42f)
        }
        drawPath(
            path = paper2,
            color = tint.copy(alpha = 0.85f),
            style = Stroke(width = stroke * 0.78f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Open bin body
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.76f, h * 0.42f)
            lineTo(w * 0.70f, h * 0.84f)
            quadraticTo(w * 0.69f, h * 0.90f, w * 0.62f, h * 0.90f)
            lineTo(w * 0.38f, h * 0.90f)
            quadraticTo(w * 0.31f, h * 0.90f, w * 0.30f, h * 0.84f)
            close()
        }
        drawPath(
            path = body,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Vertical ribs inside bin
        drawLine(
            color = tint.copy(alpha = 0.75f),
            start = Offset(w * 0.43f, h * 0.54f),
            end = Offset(w * 0.44f, h * 0.78f),
            strokeWidth = stroke * 0.8f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint.copy(alpha = 0.75f),
            start = Offset(w * 0.57f, h * 0.54f),
            end = Offset(w * 0.56f, h * 0.78f),
            strokeWidth = stroke * 0.8f,
            cap = StrokeCap.Round
        )
    }
}
