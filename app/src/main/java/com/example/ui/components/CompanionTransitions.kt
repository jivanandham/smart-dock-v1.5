package com.example.ui.components

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * One frame of an "acted" activity change. Instead of cross-fading between two poses, the
 * cat gets up out of the old pose, walks to where the new activity happens and settles in:
 *
 *   0.00 - 0.30  stand up: the old pose dissolves into a standing cat
 *   0.30 - 0.70  walk: the standing cat walks from the old spot to the new one
 *   0.70 - 1.00  settle: the standing cat dissolves into the new pose, with a little squash
 *
 * All values are pure functions of the progress, so they can be unit-tested.
 */
data class CompanionTransitionBeat(
    /** Opacity of the old pose (only when it is not itself the standing pose). */
    val outgoingAlpha: Float,
    /** Opacity of the standing, walking cat that carries the transition. */
    val standingAlpha: Float,
    /** Opacity of the new pose. */
    val incomingAlpha: Float,
    /** World x of the standing cat. */
    val standingX: Float,
    /** +1 walking right, -1 walking left. */
    val facing: Float,
    /** 0 standing .. 1 full stride, for the gait. */
    val walkBlend: Float,
    /** Distance walked so far (drives the paws, so they never slide). */
    val walkedPx: Float,
    /** 0..1 bell used to squash the new pose as it settles. */
    val settle: Float,
    /** 0 upright .. 1 crouched low: the standing cat crouches into / rises out of a lying pose. */
    val crouch: Float = 0f
)

private fun smooth(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

fun companionTransitionBeat(
    progress: Float,
    fromX: Float,
    toX: Float,
    outgoingIsStanding: Boolean,
    incomingIsStanding: Boolean
): CompanionTransitionBeat {
    val p = progress.coerceIn(0f, 1f)
    val standUp = smooth(p / 0.3f)
    val walkT = smooth((p - 0.3f) / 0.4f)
    val settleT = smooth((p - 0.7f) / 0.3f)
    val travel = toX - fromX

    val outgoing = if (outgoingIsStanding) 0f else 1f - standUp
    val standing = when {
        p < 0.3f -> if (outgoingIsStanding) 1f else standUp
        p < 0.7f -> 1f
        else -> if (incomingIsStanding) 0f else 1f - settleT
    }
    val incoming = when {
        p < 0.7f -> 0f
        incomingIsStanding -> 1f
        else -> settleT
    }
    val walking = p in 0.3f..0.7f && abs(travel) > 1f
    val stride = if (walking) sin(((p - 0.3f) / 0.4f) * PI.toFloat()).let { (it * 1.6f).coerceIn(0f, 1f) } else 0f
    return CompanionTransitionBeat(
        outgoingAlpha = outgoing,
        standingAlpha = standing,
        incomingAlpha = incoming,
        standingX = fromX + travel * walkT,
        facing = if (travel >= 0f) 1f else -1f,
        walkBlend = stride,
        walkedPx = abs(travel) * walkT,
        settle = if (p >= 0.7f) sin(((p - 0.7f) / 0.3f) * PI.toFloat()) else 0f,
        crouch = when {
            p < 0.3f && !outgoingIsStanding -> 1f - standUp
            p >= 0.7f && !incomingIsStanding -> settleT
            else -> 0f
        }
    )
}
