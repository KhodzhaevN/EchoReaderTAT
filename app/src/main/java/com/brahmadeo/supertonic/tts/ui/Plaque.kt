package com.brahmadeo.supertonic.tts.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.Glyph

/** A thin edge of brass. */
internal fun brass(dark: Boolean, width: androidx.compose.ui.unit.Dp = 1.2.dp) = androidx.compose.foundation.BorderStroke(width, Brush.linearGradient(if (dark) listOf(Color(0xFF6B4F28), Color(0xFFB88C4B), Color(0xFF5C4320)) else listOf(Color(0xFFC6A266), Color(0xFFE2C48C), Color(0xFFB08A4A))))

/** A name plate, as on the drawers of a card catalogue: a sign and a word in a frame of brass with two pins. */
@Composable
internal fun Plaque(icon: String?, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val dark = cs.surface.luminance() < 0.5f; val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState(); val k by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "plaque")
    val brass = if (dark) listOf(Color(0xFF7A5A2C), Color(0xFFC79A55), Color(0xFF6B4D22)) else listOf(Color(0xFFB98F4C), Color(0xFFDDBB7C), Color(0xFF9A7335))
    Row(modifier.graphicsLayer { scaleX = 1f - 0.025f * k; scaleY = 1f - 0.025f * k }.drawBehind {
        val r = CornerRadius(9.dp.toPx()); drawRoundRect(cs.surfaceContainerHigh, cornerRadius = r); if (k > 0f) drawRoundRect(cs.primary.copy(alpha = 0.10f * k), cornerRadius = r)
        drawRoundRect(Brush.linearGradient(brass, Offset.Zero, Offset(size.width, size.height)), Offset(0.8.dp.toPx(), 0.8.dp.toPx()), Size(size.width - 1.6.dp.toPx(), size.height - 1.6.dp.toPx()), r, style = Stroke(1.5.dp.toPx()))
        for (x in listOf(7.dp.toPx(), size.width - 7.dp.toPx())) { drawCircle(brass[1], 1.7.dp.toPx(), Offset(x, size.height / 2)); drawCircle(Color.Black.copy(alpha = 0.25f), 0.7.dp.toPx(), Offset(x, size.height / 2)) }
    }.clickable(src, null, role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Glyph(icon, 21.dp, if (dark) cs.primary else cs.primary, Modifier.padding(end = 10.dp)); Text(text, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1)
    }
}
