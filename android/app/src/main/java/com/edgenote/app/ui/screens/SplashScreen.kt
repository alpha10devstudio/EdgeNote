package com.edgenote.app.ui.screens

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun AnimatedSplashScreen(
    initReady: Boolean,
    initProgress: Float,
    initError: String?,
    onFinished: () -> Unit,
    onRetry: () -> Unit = onFinished
) {
    val context = LocalContext.current
    val reduceMotion = remember {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    // Master timeline 0f..1f across the 5 stages
    val timeline = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var minShowcaseComplete by remember { mutableStateOf(reduceMotion) }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            delay(320)
            minShowcaseComplete = true
        } else {
            timeline.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1400, easing = FastOutSlowInEasing)
            )
            minShowcaseComplete = true
        }
    }

    LaunchedEffect(initReady, minShowcaseComplete, initError) {
        if (initReady && minShowcaseComplete && initError == null) {
            delay(140)
            onFinished()
        }
    }

    val p = timeline.value
    // Stage progress slices
    val edgeProgress = (p / 0.25f).coerceIn(0f, 1f)
    val notebookProgress = ((p - 0.18f) / 0.30f).coerceIn(0f, 1f)
    val writeProgress = ((p - 0.42f) / 0.32f).coerceIn(0f, 1f)
    val brandAlpha = ((p - 0.65f) / 0.25f).coerceIn(0f, 1f)
    val loaderAlpha = ((p - 0.76f) / 0.24f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101116))
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Hybrid Stage 1–3 Canvas: Edge Reveal + Notebook Awakens + Write & Reveal
            Canvas(modifier = Modifier.size(116.dp)) {
                val w = size.width
                val h = size.height
                val accent = Color(0xFFA5B4FC)
                val fg = Color(0xFF171B36)

                // Stage 1: Edge light line sweeps inward and blooms into Rounded Square
                if (edgeProgress < 0.55f) {
                    val lineT = edgeProgress / 0.55f
                    val startX = w * 1.35f - (w * 0.85f * lineT)
                    drawLine(
                        color = accent,
                        start = Offset(startX, h * 0.22f),
                        end = Offset(startX, h * 0.78f),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                } else {
                    val boxT = ((edgeProgress - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    val boxW = (w * 0.15f) + (w * 0.85f * boxT)
                    val boxH = (h * 0.56f) + (h * 0.44f * boxT)
                    val left = (w - boxW) / 2f
                    val top = (h - boxH) / 2f
                    val cr = w * 0.24f * boxT + 6.dp.toPx() * (1f - boxT)
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(left, top),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(cr, cr)
                    )
                }

                // Stage 2: Notebook Awakens
                if (notebookProgress > 0f) {
                    val strokeW = w * 0.068f
                    val alpha = notebookProgress.coerceIn(0f, 1f)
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
                        color = fg.copy(alpha = alpha),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawLine(
                        color = fg.copy(alpha = alpha),
                        start = Offset(w * 0.35f, h * 0.21f),
                        end = Offset(w * 0.35f, h * 0.21f + (h * 0.58f * alpha)),
                        strokeWidth = strokeW * 0.85f,
                        cap = StrokeCap.Round
                    )

                    // Sequential ruled lines
                    val l1 = ((notebookProgress - 0.2f) / 0.4f).coerceIn(0f, 1f)
                    val l2 = ((notebookProgress - 0.45f) / 0.4f).coerceIn(0f, 1f)
                    if (l1 > 0f) {
                        drawLine(fg, Offset(w * 0.42f, h * 0.37f), Offset(w * 0.42f + w * 0.17f * l1, h * 0.37f), strokeW * 0.78f, StrokeCap.Round)
                    }
                    if (l2 > 0f) {
                        drawLine(fg, Offset(w * 0.42f, h * 0.49f), Offset(w * 0.42f + w * 0.12f * l2, h * 0.49f), strokeW * 0.78f, StrokeCap.Round)
                    }
                }

                // Stage 3: Write & Reveal — Pencil draws final stroke and settles into logo lockup
                if (writeProgress > 0f) {
                    val strokeW = w * 0.068f
                    val lineLen = w * 0.08f * writeProgress
                    drawLine(
                        fg,
                        Offset(w * 0.42f, h * 0.61f),
                        Offset(w * 0.42f + lineLen, h * 0.61f),
                        strokeW * 0.78f,
                        StrokeCap.Round
                    )

                    val pivotX = w * (0.56f + 0.12f * writeProgress)
                    val pivotY = h * (0.54f - 0.07f * writeProgress)
                    rotate(degrees = -45f, pivot = Offset(pivotX, pivotY)) {
                        val pw = w * 0.125f
                        val ph = h * 0.40f
                        val px = pivotX - pw / 2f
                        val py = pivotY - ph / 2f

                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(px - strokeW * 0.65f, py - strokeW * 0.65f),
                            size = Size(pw + strokeW * 1.3f, ph + strokeW * 2.1f),
                            cornerRadius = CornerRadius(pw * 0.4f, pw * 0.4f)
                        )
                        drawRoundRect(
                            color = fg.copy(alpha = writeProgress),
                            topLeft = Offset(px, py),
                            size = Size(pw, ph * 0.78f),
                            cornerRadius = CornerRadius(pw * 0.3f, pw * 0.3f)
                        )
                        val tip = Path().apply {
                            moveTo(px, py + ph * 0.76f)
                            lineTo(px + pw, py + ph * 0.76f)
                            lineTo(px + pw / 2f, py + ph * 1.03f)
                            close()
                        }
                        drawPath(tip, color = fg.copy(alpha = writeProgress))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Stage 4: Brand Reveal
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(brandAlpha)
            ) {
                Text(
                    text = "EdgeNote",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Quick Notes. Always Within Reach.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF8993A3)
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            // Stage 5: Loading Indicator synced with real initialization progress
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth()
                    .alpha(loaderAlpha)
            ) {
                if (initError != null) {
                    Text(
                        text = initError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFEF5350)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFA5B4FC),
                            contentColor = Color(0xFF171B36)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Continue")
                    }
                } else {
                    LinearProgressIndicator(
                        progress = { initProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Color(0xFFA5B4FC),
                        trackColor = Color(0xFF232B38)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Preparing your workspace...",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF8993A3)
                    )
                }
            }
        }
    }
}
