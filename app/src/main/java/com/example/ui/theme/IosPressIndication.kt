package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * iOS-style press feedback used in place of the Material ripple: the pressed control
 * shrinks a little and springs back when released. Big surfaces shrink by a fixed few
 * pixels rather than a percentage, so a full-screen tap target never "jumps".
 */
object IosPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IosPressNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0x105
}

private class IosPressNode(
    private val interactionSource: InteractionSource
) : Modifier.Node(), DrawModifierNode {

    private val progress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                val target = when (interaction) {
                    is PressInteraction.Press -> 1f
                    is PressInteraction.Release, is PressInteraction.Cancel -> 0f
                    else -> return@collect
                }
                launch {
                    progress.animateTo(
                        target,
                        if (target == 1f) {
                            spring(dampingRatio = 1f, stiffness = 900f)
                        } else {
                            spring(dampingRatio = 0.6f, stiffness = 300f)
                        }
                    ) { invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val p = progress.value
        if (p == 0f) {
            drawContent()
            return
        }
        val longest = max(size.width, size.height).coerceAtLeast(1f)
        val shrink = min(0.05f, 10.dp.toPx() / longest)
        val s = 1f - shrink * p
        scale(s, s) { this@draw.drawContent() }
    }
}
