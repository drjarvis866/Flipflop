package com.flipfocus.app

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.*
import java.time.LocalTime

@Composable
fun Label(text: String, color: Color, modifier: Modifier = Modifier) = Text(
    text.lowercase(), modifier, color = color,
    style = TextStyle(fontSize = 15.sp, letterSpacing = 3.sp, fontFeatureSettings = "smcp, tnum")
)

@Composable
fun FlipCards(values: List<String>, pal: Palette, modifier: Modifier, stack: Boolean = true) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val column = stack && maxHeight > maxWidth
        val n = values.size
        val gap = 12.dp
        val h: Dp
        val w: Dp
        if (column) {
            h = min((maxHeight - gap * (n - 1)) / n, maxWidth * 0.85f)
            w = min(maxWidth, h * 1.25f)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) { values.forEach { FlipCard(it, pal, w, h) } }
        } else {
            w = min((maxWidth - gap * (n - 1)) / n, maxHeight * 1.1f)
            h = min(maxHeight, w)
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) { values.forEach { FlipCard(it, pal, w, h) } }
        }
    }
}

@Composable
private fun FlipCard(value: String, pal: Palette, w: Dp, h: Dp) {
    var old by remember { mutableStateOf(value) }
    var new by remember { mutableStateOf(value) }
    val anim = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value != new) {
            old = new; new = value
            anim.snapTo(0f)
            anim.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        }
    }
    val p = anim.value
    Box(Modifier.size(w, h)) {
        Half(new, true, pal, w, h)
        Half(old, false, pal, w, h, Modifier.align(Alignment.BottomCenter), shadow = if (p < 1f) p else 0f)
        val top = p < 0.5f
        Half(
            if (top) old else new, top, pal, w, h,
            Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter).graphicsLayer {
                rotationX = if (top) -p * 180f else (1f - p) * 180f
                transformOrigin = TransformOrigin(0.5f, if (top) 1f else 0f)
                cameraDistance = 14f * density
            }
        )
        Canvas(Modifier.fillMaxSize()) {
            drawLine(pal.bg, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
        }
    }
}

@Composable
private fun Half(text: String, top: Boolean, pal: Palette, w: Dp, h: Dp, modifier: Modifier = Modifier, shadow: Float = 0f) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            fontFeatureSettings = "tnum, lnum"
            letterSpacing = -0.03f
        }
    }
    Canvas(modifier.size(w, h / 2)) {
        val full = h.toPx()
        val y = if (top) 0f else -full / 2
        clipRect {
            drawRoundRect(pal.tile, Offset(0f, y), Size(size.width, full), CornerRadius(full * 0.07f))
            paint.color = pal.ink.toArgb()
            paint.textSize = kotlin.math.min(full * 0.76f, size.width * 0.8f)
            val baseline = y + full / 2 - (paint.ascent() + paint.descent()) / 2
            drawIntoCanvas { it.nativeCanvas.drawText(text, size.width / 2, baseline, paint) }
            val shade = if (top) listOf(Color.Transparent, Color.Black.copy(alpha = 0.12f))
                else listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent)
            drawRect(Brush.verticalGradient(shade))
            if (shadow > 0f) drawRect(
                Color.Black.copy(alpha = 0.4f * (1f - shadow)),
                size = Size(size.width, size.height * (shadow * 2).coerceAtMost(1f))
            )
        }
    }
}

@Composable
fun AnalogDial(pal: Palette, modifier: Modifier) {
    var time by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) withFrameMillis { time = LocalTime.now() } }
    Canvas(modifier) {
        val r = size.minDimension / 2 * 0.95f
        fun at(y: Float) = Offset(center.x, center.y + y * r)
        repeat(60) {
            val hour = it % 5 == 0
            rotate(it * 6f) {
                drawLine(pal.ink.copy(alpha = if (hour) 1f else 0.4f), at(-1f), at(if (hour) -0.88f else -0.95f),
                    (if (hour) 2.5f else 1f).dp.toPx())
            }
        }
        fun hand(deg: Float, len: Float, tail: Float, width: Float, color: Color) = rotate(deg) {
            drawLine(color, at(tail), at(-len), r * width, StrokeCap.Round)
        }
        val s = time.second + time.nano / 1e9f
        val m = time.minute + s / 60
        hand((time.hour % 12 + m / 60) * 30, 0.52f, 0.08f, 0.04f, pal.ink)
        hand(m * 6, 0.78f, 0.1f, 0.025f, pal.ink)
        hand(s * 6, 0.86f, 0.24f, 0.008f, pal.accent)
        rotate(s * 6) { drawCircle(pal.accent, r * 0.035f, at(0.2f)) }
        drawCircle(pal.accent, r * 0.03f)
        drawCircle(pal.bg, r * 0.01f)
    }
}
