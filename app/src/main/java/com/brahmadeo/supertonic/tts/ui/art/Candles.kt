package com.brahmadeo.supertonic.tts.ui.art

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.brahmadeo.supertonic.tts.ui.theme.Motion
import kotlin.math.sin

/**
 * The floor of the dungeon as a row of candles on a ledge: a candle for every room, lit when the room is passed. A chest
 * stands by the fifth, the guard's sign by the tenth; the wick of the next one is smouldering.
 */
@Composable
internal fun Candles(lit: Int, guard: String, modifier: Modifier = Modifier, of: Int = 10) {
    val c = LocalContext.current; val live = rememberLive(); val t by rememberClock(live); val sheet by rememberPic("fire")
    val chest = remember { Glyphs.path(c, "locked-chest") }; val sign = remember(guard) { Glyphs.path(c, guard) }
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val brass = if (dark) Color(0xFFB98A4A) else Color(0xFF8A5E17)
    // they are lit one after another
    val on = remember { Animatable(if (live) 0f else lit.toFloat()) }
    LaunchedEffect(lit) { on.animateTo(lit.toFloat(), tween((220 + 130 * lit).coerceAtMost(1500), easing = LinearEasing)) }
    Canvas(modifier.fillMaxWidth().aspectRatio(5.3f).semantics { contentDescription = "Пройдено комнат на этаже: $lit из $of" }) {
        val w = size.width; val h = size.height; val step = w / of; val ledge = h * 0.80f; val body = step * 0.30f
        // the ledge of iron, and its shadow
        drawRoundRect(Brush.verticalGradient(listOf(cs.outline.copy(alpha = if (dark) 0.55f else 0.6f), cs.outlineVariant.copy(alpha = 0.9f)), ledge, ledge + h * 0.05f), Offset(0f, ledge), Size(w, h * 0.045f), CornerRadius(h * 0.02f))
        for (i in 0 until of) {
            val k = (on.value - i).coerceIn(0f, 1f); val x = step * (i + 0.5f); val tall = h * (0.30f + 0.15f * Fire.hash(i, 71)) * (if (i < lit) 0.88f else 1f); val top = ledge - tall; val left = x - body / 2
            val wax = if (dark) Color(0xFF6B6157) else Color(0xFFF3E8CF); val warm = Color(0xFFFFD79A)
            // the puddle, the candle itself: its light comes from above, through the wax
            drawOval(if (dark) Color(0xFF4B433C) else Color(0xFFD9D3C4), Offset(x - body * 0.85f, ledge - h * 0.022f), Size(body * 1.7f, h * 0.044f))
            drawRoundRect(if (k > 0f) Brush.verticalGradient(0f to lerp(wax, warm, k), 0.5f to lerp(wax, Color(0xFFD08B45), k * (if (dark) 0.75f else 0.35f)), 1f to lerp(wax, Color(0xFF8A5A30), k * (if (dark) 0.6f else 0.12f)), startY = top, endY = ledge)
                else Brush.horizontalGradient(listOf(shade(wax, 0.82f), wax, shade(wax, 0.72f)), left, left + body), Offset(left, top), Size(body, tall), CornerRadius(body * 0.18f))
            // a drip on its side
            val dl = tall * (0.25f + 0.35f * Fire.hash(i, 72)); drawRoundRect(if (k > 0f) lerp(wax, warm, k * 0.8f) else shade(wax, 1.06f), Offset(left + body * (if (i % 2 == 0) -0.06f else 0.80f), top + body * 0.1f), Size(body * 0.26f, dl), CornerRadius(body * 0.13f))
            drawLine(if (dark) Color(0xFF15110F) else Color(0xFF4A3B2C), Offset(x, top), Offset(x + body * 0.06f, top - h * 0.045f), h * 0.016f, cap = StrokeCap.Round)
            val wick = Offset(x + body * 0.05f, top - h * 0.03f)
            if (k > 0f) with(Fire) { val f = h * 0.34f; if (dark) halo(wick - Offset(0f, f * 0.4f), f * 1.55f, 0.52f * light(t, i * 1.7f) * k); flame(sheet, wick + Offset(0f, h * 0.012f), f * (0.94f + 0.06f * sin(t * 3f + i)), t, i * 1.7f, k) }
            else if (i == lit) { val a = 0.5f + 0.5f * sin(t * 2.2f); drawCircle(Fire.EMBER.copy(alpha = 0.35f + 0.5f * a), h * 0.018f, wick)
                drawPath(Path().apply { moveTo(wick.x, wick.y); cubicTo(wick.x - step * 0.12f, wick.y - h * 0.10f, wick.x + step * (0.14f + 0.05f * a), wick.y - h * 0.18f, wick.x + step * 0.02f, wick.y - h * 0.30f) }, cs.onSurfaceVariant.copy(alpha = 0.30f), style = Stroke(h * 0.010f, cap = StrokeCap.Round)) }
            val icon = if (i == 4) chest else if (i == of - 1) sign else null
            if (icon != null) { val s = step * 0.44f; translate(x - s / 2, h * 0.855f) { scale(s * 0.74f / 512f, s * 0.74f / 512f, Offset.Zero) { drawPath(icon, if (i < lit) cs.outline.copy(alpha = 0.6f) else brass) } } }
        }
    }
}

internal fun lerp(a: Color, b: Color, k: Float) = androidx.compose.ui.graphics.lerp(a, b, k.coerceIn(0f, 1f))
/** Darker (k < 1) or lighter. */
internal fun shade(c: Color, k: Float) = Color((c.red * k).coerceIn(0f, 1f), (c.green * k).coerceIn(0f, 1f), (c.blue * k).coerceIn(0f, 1f), c.alpha)
