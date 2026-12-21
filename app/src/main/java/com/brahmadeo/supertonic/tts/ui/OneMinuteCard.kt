package com.brahmadeo.supertonic.tts.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brahmadeo.supertonic.tts.ui.theme.Motion

/**
 * EchoReaderTAT: the library's top card on a day the goal is not reached: «Всего 1 минута» of the last book.
 * It slides in once; its ▶ breathes softly (scale only) to be noticed without shouting.
 */
@Composable
fun OneMinuteCard(title: String, line: String, onGo: () -> Unit) {
    val k = remember { Animatable(0f) }
    LaunchedEffect(Unit) { k.animateTo(1f, tween(Motion.MEDIUM + 120, easing = Motion.EaseOut)) }
    val t = rememberInfiniteTransition(label = "oneMin")
    val pulse by t.animateFloat(1f, 1.08f, infiniteRepeatable(tween(900, easing = Motion.EaseOut), RepeatMode.Reverse), label = "oneMinPulse")
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .graphicsLayer { alpha = k.value; translationY = (1f - k.value) * -20f }
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.large)
            .clickable(onClick = onGo)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).graphicsLayer { scaleX = pulse; scaleY = pulse }
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("▶", color = MaterialTheme.colorScheme.onPrimary, fontSize = 20.sp) }
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text("Всего 1 минута", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(line, style = MaterialTheme.typography.labelMedium, maxLines = 2,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
        }
    }
}
