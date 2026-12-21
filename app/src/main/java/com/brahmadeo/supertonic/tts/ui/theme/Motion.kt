package com.brahmadeo.supertonic.tts.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** EchoReaderTAT: the app's timings — short for a touch, medium for things that appear; all ease-out. */
object Motion {
    const val SHORT = 150
    const val MEDIUM = 220
    /** ease-out: quick start, soft landing (Material's «emphasized decelerate») */
    val EaseOut = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/**
 * EchoReaderTAT: the touch feedback of every plain clickable row and card (Modifier.clickable / combinedClickable
 * with no indication of its own): on a press it sinks a little (2 %) and darkens softly, at once; on release it
 * comes back in 220 ms. Only the drawing is scaled — no new size, no new layout, nothing measured again:
 * the GPU does it (as transform/opacity in CSS). Material's own buttons keep their ripple.
 */
object PressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0x5EC0
}

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val pressed = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest { i ->
                when (i) {
                    is PressInteraction.Press ->
                        pressed.animateTo(1f, tween(Motion.SHORT, easing = Motion.EaseOut)) { invalidateDraw() }
                    is PressInteraction.Release, is PressInteraction.Cancel ->
                        pressed.animateTo(0f, tween(Motion.MEDIUM, easing = Motion.EaseOut)) { invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val p = pressed.value
        if (p <= 0f) { drawContent(); return }
        scale(1f - 0.02f * p) { this@draw.drawContent() }
        drawRect(Color.Gray, alpha = 0.10f * p)
    }
}
