package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * iOS-flavoured motion tokens. Apple describes springs by "response" (seconds) and
 * "damping fraction"; Compose wants stiffness, which is (2π / response)².
 */
object IosMotion {
    private fun stiffnessFor(responseSec: Float): Float {
        val w = (2f * PI.toFloat()) / responseSec
        return w * w
    }

    /** SwiftUI `.smooth`: response 0.5, no bounce. */
    fun <T> smooth(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = stiffnessFor(0.5f))

    /** SwiftUI `.snappy`: response 0.4, a hint of bounce. */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = stiffnessFor(0.4f))

    /** SwiftUI `.bouncy`: response 0.5, visible but tasteful overshoot. */
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = 0.7f, stiffness = stiffnessFor(0.5f))

    /** Long, decelerating curve used for cinematic reveals. */
    val EaseOutQuint: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** UIKit's default ease-in-out. */
    val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
}

/**
 * How the camera frames the companion for an activity.
 *
 * @param zoom 1 = wide shot of the whole stage
 * @param focusY vertical pivot of the zoom as a fraction of the stage height: around the cat's
 *   middle for upright poses, near the floor for lying poses
 * @param backgroundBlur depth of field: how much the far layer is blurred, in dp
 * @param shake handheld shake strength (alarms), 0..1
 * @param drift slow push-in breathing, 0..1 (sleep shots)
 */
data class CameraShot(
    val zoom: Float,
    val focusY: Float,
    val backgroundBlur: Float,
    val shake: Float = 0f,
    val drift: Float = 0f
)

fun cameraShotFor(activity: AiToyActivity): CameraShot = when (activity) {
    AiToyActivity.ROAMING -> CameraShot(zoom = 1f, focusY = 0.9f, backgroundBlur = 0f)                         // wide
    AiToyActivity.GYM -> CameraShot(zoom = 1.06f, focusY = 0.75f, backgroundBlur = 2f)                           // action, slightly closer
    AiToyActivity.WORKING, AiToyActivity.BUSY_MEETING,
    AiToyActivity.EATING, AiToyActivity.TIMER -> CameraShot(zoom = 1.14f, focusY = 0.62f, backgroundBlur = 4f)  // medium
    AiToyActivity.PANDORA_TIMER -> CameraShot(zoom = 1.18f, focusY = 0.6f, backgroundBlur = 6f, drift = 0.5f)  // calm close-up
    AiToyActivity.NAPPING, AiToyActivity.SLEEPING -> CameraShot(zoom = 1.22f, focusY = 0.95f, backgroundBlur = 7f, drift = 1f) // intimate push-in
    AiToyActivity.ALARM -> CameraShot(zoom = 1f, focusY = 0.6f, backgroundBlur = 0f, shake = 1f)               // wide (puffed cat is tall), handheld
}

/**
 * Soft, slowly drifting key + rim light, like a film set lit for one character.
 * The key light follows the companion with a lag, so the light always "finds" it.
 */
fun DrawScope.drawCinematicKeyLight(
    actorX: Float,
    floorY: Float,
    accent: Color,
    timeSec: Float,
    isLight: Boolean,
    reducedMotion: Boolean
) {
    val w = size.width
    val h = size.height
    val drift = if (reducedMotion) 0f else sin(timeSec * 0.21f)
    val drift2 = if (reducedMotion) 0f else sin(timeSec * 0.13f + 1.7f)

    // Warm key light from above, centred on the actor.
    val keyCenter = Offset(actorX + drift * w * 0.04f, floorY - h * 0.42f)
    val keyRadius = max(w, h) * 0.55f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                lerpColor(accent, Color.White, 0.55f).copy(alpha = if (isLight) 0.20f else 0.26f),
                accent.copy(alpha = if (isLight) 0.06f else 0.10f),
                Color.Transparent
            ),
            center = keyCenter,
            radius = keyRadius
        ),
        radius = keyRadius,
        center = keyCenter
    )

    // Cool rim light from the far side for depth.
    val rimCenter = Offset(w * (0.82f + drift2 * 0.05f), h * 0.18f)
    val rimRadius = w * 0.38f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF7FB4FF).copy(alpha = if (isLight) 0.08f else 0.14f), Color.Transparent),
            center = rimCenter,
            radius = rimRadius
        ),
        radius = rimRadius,
        center = rimCenter
    )
}

/**
 * Depth-of-field bokeh: a few large, out-of-focus discs drifting behind the actor.
 * Deterministic from [timeSec], so nothing is allocated per frame beyond the gradients.
 */
fun DrawScope.drawBokehField(
    accent: Color,
    timeSec: Float,
    u: Float,
    isLight: Boolean,
    reducedMotion: Boolean,
    count: Int = 9
) {
    val w = size.width
    val h = size.height
    val t = if (reducedMotion) 0f else timeSec
    for (i in 0 until count) {
        val seedA = fract(sin(i * 12.9898f) * 43758.547f)
        val seedB = fract(sin(i * 78.233f) * 12345.678f)
        val seedC = fract(sin(i * 39.425f) * 24634.634f)
        val speed = 0.006f + seedB * 0.012f
        val x = fract(seedA + t * speed) * (w + 40f * u) - 20f * u
        val y = h * (0.10f + seedC * 0.55f) + sin(t * 0.3f + i) * 3f * u
        val r = (7f + seedB * 13f) * u
        val twinkle = 0.65f + 0.35f * sin(t * (0.4f + seedC * 0.5f) + i * 2.1f)
        val tint = if (i % 3 == 0) Color(0xFFFFE7C2) else lerpColor(accent, Color.White, 0.35f)
        val a = (if (isLight) 0.07f else 0.11f) * twinkle
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tint.copy(alpha = a), tint.copy(alpha = a * 0.55f), Color.Transparent),
                center = Offset(x, y),
                radius = r
            ),
            radius = r,
            center = Offset(x, y)
        )
    }
}

/**
 * Replaces the neon HUD floor with a quiet, glassy surface: a horizon glow that is
 * brightest beneath the actor, a faint reflection plane and a soft contact shadow.
 */
fun DrawScope.drawGlassFloor(
    actorX: Float,
    floorY: Float,
    u: Float,
    accent: Color,
    liftPx: Float,
    isLight: Boolean
) {
    val w = size.width
    val h = size.height
    val centerFrac = (actorX / w).coerceIn(0.15f, 0.85f)

    // Reflection plane below the horizon.
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                accent.copy(alpha = if (isLight) 0.05f else 0.09f),
                Color.Transparent
            ),
            startY = floorY,
            endY = h
        ),
        topLeft = Offset(0f, floorY),
        size = androidx.compose.ui.geometry.Size(w, h - floorY)
    )

    // Horizon hairline, brightest under the actor (like a light pool on glass).
    val lineColor = if (isLight) Color(0xFF0F172A) else Color.White
    drawLine(
        brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                (centerFrac - 0.3f).coerceAtLeast(0.01f) to lineColor.copy(alpha = 0.06f),
                centerFrac to lerpColor(accent, lineColor, 0.4f).copy(alpha = if (isLight) 0.35f else 0.55f),
                (centerFrac + 0.3f).coerceAtMost(0.99f) to lineColor.copy(alpha = 0.06f),
                1f to Color.Transparent
            )
        ),
        start = Offset(0f, floorY),
        end = Offset(w, floorY),
        strokeWidth = 0.8f * u
    )

    // Soft elliptical contact shadow, shrinking and fading as the actor lifts off.
    val lift = (liftPx / (30f * u)).coerceIn(0f, 1f)
    val shadowR = (30f - 10f * lift) * u
    val center = Offset(actorX, floorY)
    withTransform({ scale(scaleX = 1f, scaleY = 0.18f, pivot = center) }) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Black.copy(alpha = (if (isLight) 0.22f else 0.45f) * (1f - 0.6f * lift)),
                    Color.Transparent
                ),
                center = center,
                radius = shadowR
            ),
            radius = shadowR,
            center = center
        )
    }
}

/** Gentle edge vignette that focuses the eye on the centre of the stage. */
fun DrawScope.drawCinematicVignette(isLight: Boolean) {
    val w = size.width
    val h = size.height
    val r = max(w, h) * 0.75f
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.6f to Color.Transparent,
                1f to Color.Black.copy(alpha = if (isLight) 0.10f else 0.38f)
            ),
            center = Offset(w / 2f, h * 0.55f),
            radius = r
        )
    )
}

/** Letterbox bars that retract as [reveal] goes from 0 to 1 (the opening shot). */
fun DrawScope.drawLetterbox(reveal: Float) {
    if (reveal >= 1f) return
    val barH = size.height * 0.14f * (1f - reveal)
    drawRect(Color.Black, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, barH))
    drawRect(
        Color.Black,
        topLeft = Offset(0f, size.height - barH),
        size = androidx.compose.ui.geometry.Size(size.width, barH)
    )
}

/**
 * iOS-style page indicator: small dots, the current one stretches into a capsule.
 * It appears while the user swipes and fades away ~1.6 s after the page settles.
 */
@Composable
fun IosPageDots(
    pagerState: PagerState,
    pageCount: Int,
    activeColor: Color,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.isScrollInProgress, pagerState.settledPage) {
        if (pagerState.isScrollInProgress) {
            visible = true
        } else if (visible) {
            delay(1600)
            visible = false
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (visible) 180 else 420, easing = IosMotion.EaseInOut),
        label = "ios_dots_alpha"
    )
    if (alpha <= 0.01f) return

    Box(
        modifier = modifier
            .alpha(alpha)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val current = pagerState.currentPage
            for (i in 0 until pageCount) {
                val selected = i == current
                val width by animateDpAsState(
                    targetValue = if (selected) 14.dp else 5.dp,
                    animationSpec = IosMotion.snappy(),
                    label = "ios_dot_w"
                )
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (selected) activeColor else Color.White.copy(alpha = 0.38f))
                )
            }
        }
    }
}

private fun fract(v: Float): Float = v - kotlin.math.floor(v)

private fun lerpColor(a: Color, b: Color, t: Float): Color =
    androidx.compose.ui.graphics.lerp(a, b, t)
