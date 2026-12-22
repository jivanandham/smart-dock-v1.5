package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.PathMeasure
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Orange tabby cat companion.
 *
 * Everything is drawn with vector paths and gradients (no bitmaps), in a local coordinate system:
 * origin = point on the floor under the cat, +x = the direction the cat faces, -y = up.
 * The caller mirrors the drawing for left-facing walks.
 *
 * Each activity maps to a natural cat behaviour:
 *   ROAMING      walks with a diagonal gait, tail up; looks around when it stops
 *   WORKING      sits at a laptop and taps the keyboard with a paw
 *   BUSY_MEETING sits upright with a tiny headset, head tilts, ear twitches, short meows
 *   EATING       crouches over a food bowl, chewing
 *   GYM          play-hunts a ball of yarn: butt wiggle, then pounce
 *   NAPPING      "loaf" pose, sleepy slit eyes
 *   SLEEPING     curled up with the tail over the nose, slow breathing, Zzz
 *   ALARM        startled: arched back, puffed bristled tail, ears flat, meowing
 *   TIMER        sits watching an hourglass, occasionally bats at it
 *   PANDORA      sits in calm focus, slow blinks, purring, orbiting focus orbs
 */

/** Selectable coats. Each is a full palette so shading, stripes and eyes all match. */
enum class CatCoat(
    val label: String,
    val base: Color, val light: Color, val dark: Color, val stripe: Color,
    val cream: Color, val nose: Color, val innerEar: Color,
    val irisLight: Color, val iris: Color, val irisEdge: Color,
    val outline: Color, val farTint: Color
) {
    ORANGE_TABBY(
        "Orange tabby",
        Color(0xFFE08A3C), Color(0xFFF6B86E), Color(0xFFB65A1F), Color(0xFFA34B16).copy(alpha = 0.62f),
        Color(0xFFF9E8CC), Color(0xFFD9847E), Color(0xFFF1A9A0),
        Color(0xFFF2D46B), Color(0xFFD5A22A), Color(0xFF7E5E10),
        Color(0xFF5E2D0D), Color(0xFF9A4A18)
    ),
    GREY_TABBY(
        "Grey tabby",
        Color(0xFF8E939B), Color(0xFFB9BEC5), Color(0xFF5F646C), Color(0xFF3E4248).copy(alpha = 0.6f),
        Color(0xFFE9EAEC), Color(0xFFC98A8E), Color(0xFFE7B1B4),
        Color(0xFFD7E58A), Color(0xFF9DB84A), Color(0xFF4E6420),
        Color(0xFF2E3136), Color(0xFF555A61)
    ),
    BLACK(
        "Black",
        Color(0xFF2A2724), Color(0xFF4A4541), Color(0xFF151311), Color(0xFF101010).copy(alpha = 0.25f),
        Color(0xFF3A3532), Color(0xFF4A3A3A), Color(0xFF8A6A6A),
        Color(0xFFE8F07A), Color(0xFFC4C93A), Color(0xFF6A6E12),
        Color(0xFF080706), Color(0xFF1C1A18)
    ),
    CREAM(
        "Cream",
        Color(0xFFE9CFA8), Color(0xFFF7E8D0), Color(0xFFC9A675), Color(0xFFB98D57).copy(alpha = 0.4f),
        Color(0xFFFFF7EA), Color(0xFFE29A96), Color(0xFFF4B9B4),
        Color(0xFFBFE3F7), Color(0xFF6FB3DD), Color(0xFF2B5E85),
        Color(0xFF7A5A33), Color(0xFFB08A58)
    );

    companion object {
        fun fromKey(key: String): CatCoat = entries.firstOrNull { it.name == key } ?: ORANGE_TABBY
    }
}

/** Full colour set used by the renderer. Presets come from [CatCoat]; pet twins build their own. */
data class CatPalette(
    val base: Color, val light: Color, val dark: Color, val stripe: Color,
    val cream: Color, val nose: Color, val innerEar: Color,
    val irisLight: Color, val iris: Color, val irisEdge: Color,
    val outline: Color, val farTint: Color,
    /** Second coat colour for calico/tortie patches. */
    val patch: Color = dark
)

fun CatCoat.toPalette() = CatPalette(base, light, dark, stripe, cream, nose, innerEar, irisLight, iris, irisEdge, outline, farTint)

/** Pet-twin markings layered on top of any palette. */
data class CatMarkings(
    val stripes: Float = 1f,
    val whiteChest: Boolean = false,
    val whiteSocks: Boolean = false,
    val tuxedo: Boolean = false,
    val darkPoints: Boolean = false,
    val patches: Boolean = false
)

/** Builds a matching palette from a pet's main colour, optional second colour and eye colour. */
fun paletteFromPet(base: Color, secondary: Color?, eye: Color): CatPalette {
    fun shade(c: Color, light: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hsv[2] = (hsv[2] * (1f + light)).coerceIn(0f, 1f)
        if (light > 0) hsv[1] = (hsv[1] * (1f - light * 0.5f)).coerceIn(0f, 1f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val veryDark = hsv[2] < 0.25f
    return CatPalette(
        base = base,
        light = shade(base, if (veryDark) 0.7f else 0.3f),
        dark = shade(base, -0.35f),
        stripe = shade(base, -0.5f).copy(alpha = if (veryDark) 0.25f else 0.6f),
        cream = if (veryDark) shade(base, 0.35f) else Color(0xFFF9EEDC),
        nose = if (veryDark) Color(0xFF4A3A3A) else Color(0xFFD9847E),
        innerEar = if (veryDark) Color(0xFF8A6A6A) else Color(0xFFF1A9A0),
        irisLight = shade(eye, 0.35f),
        iris = eye,
        irisEdge = shade(eye, -0.55f),
        outline = shade(base, -0.7f),
        farTint = shade(base, -0.3f),
        patch = secondary ?: shade(base, -0.4f)
    )
}

/** Palette and markings for the frame being drawn (set at the start of [drawOrangeCatCompanion]; UI thread only). */
private var activePalette: CatPalette = CatCoat.ORANGE_TABBY.toPalette()
private var activeMarkings: CatMarkings = CatMarkings()
/** Extra tail angle from the physics spring (degrees). */
private var activeTailKick: Float = 0f
private val SnowWhite = Color(0xFFF8F6F2)

/** Hat for the frame being drawn: "PARTY", "SANTA", "WITCH" or null. */
private var activeHat: String? = null

private val CatBase: Color get() = activePalette.base
private val CatLight: Color get() = activePalette.light
private val CatDark: Color get() = activePalette.dark
private val CatStripe: Color
    get() = activePalette.stripe.copy(alpha = activePalette.stripe.alpha * activeMarkings.stripes.coerceIn(0f, 1f))
private val CatCream: Color
    get() = if (activeMarkings.whiteChest || activeMarkings.tuxedo) SnowWhite else activePalette.cream
private val CatNose: Color get() = activePalette.nose
private val CatInnerEar: Color get() = activePalette.innerEar
private val CatIrisLight: Color get() = activePalette.irisLight
private val CatIris: Color get() = activePalette.iris
private val CatIrisEdge: Color get() = activePalette.irisEdge
private val CatPupil = Color(0xFF140E08)
private val CatOutline: Color get() = activePalette.outline
private val CatFarTint: Color get() = activePalette.farTint
private val CatPoint: Color get() = activePalette.dark.copy(alpha = 1f)

/** Ear flick angles (degrees) and eye-openness multiplier for the frame (life-like idle details). */
private var activeEarFlickL: Float = 0f
private var activeEarFlickR: Float = 0f
private var activeEyeScale: Float = 1f
/** Whisker pose: 0 relaxed, 1 fanned forward (alert); plus a small twitch. */
private var activeWhiskerAlert: Float = 0f
private var activeWhiskerTwitch: Float = 0f

/** A quick ear flick every few seconds; each ear has its own rhythm. Returns 0..1. */
internal fun earFlickAmount(t: Float, seed: Int): Float {
    val period = 4.2f + (seed * 1.73f) % 3.1f
    val ph = (t + seed * 1.37f) % period
    return if (ph < 0.22f) sin(ph / 0.22f * PI.toFloat()) else 0f
}

/** A relaxed "slow blink" (cat trust signal) roughly every 9 s. Returns the eye-open multiplier. */
internal fun slowBlinkScale(t: Float): Float {
    val ph = t % 9.3f
    if (ph > 1.2f) return 1f
    val x = ph / 1.2f
    return 1f - 0.85f * sin(x * PI.toFloat()).let { it * it }
}

/** Rim-light colour for the frame (warm white tinted by the activity accent). */
private var activeRim: Color = Color(0xFFFFE6C4)

// ---------------------------------------------------------------------------------------------
// Cinematic rendering helpers
// ---------------------------------------------------------------------------------------------

/**
 * Lights a filled fur shape like a film set: a soft key light from the upper front, ambient
 * occlusion where the body turns away underneath, and a thin rim light along the top edge.
 */
private fun DrawScope.shadeFur(shape: Path, u: Float, ao: Float = 1f, rim: Float = 1f, grain: Boolean = false) {
    val b = shape.getBounds()
    if (b.width <= 0f || b.height <= 0f) return
    clipPath(shape) {
        if (grain) drawFurGrain(b, u)
        val key = Offset(b.left + b.width * 0.66f, b.top + b.height * 0.1f)
        val kr = max(b.width, b.height) * 0.7f
        drawCircle(
            Brush.radialGradient(listOf(CatLight.copy(alpha = 0.5f), CatLight.copy(alpha = 0f)), key, kr),
            kr, key
        )
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, CatOutline.copy(alpha = 0.42f * ao)),
                startY = b.top + b.height * 0.5f, endY = b.bottom
            ),
            topLeft = b.topLeft, size = b.size
        )
        if (rim > 0f) {
            drawPath(
                shape,
                Brush.verticalGradient(
                    listOf(activeRim.copy(alpha = 0.75f * rim), activeRim.copy(alpha = 0f)),
                    startY = b.top, endY = b.top + b.height * 0.4f
                ),
                style = Stroke(width = 2.2f * u)
            )
        }
    }
}

/**
 * Fine fur texture: short hair strokes on a jittered grid, all leaning back and down like a
 * cat's coat. The pattern is anchored to the shape's bounds so it travels with the body.
 */
private fun DrawScope.drawFurGrain(b: Rect, u: Float) {
    val stepX = 3.2f * u
    val stepY = 2.6f * u
    val len = 1.6f * u
    val dark = CatDark.copy(alpha = 0.16f)
    val light = CatLight.copy(alpha = 0.18f)
    var row = 0
    var y = b.top + stepY * 0.5f
    while (y < b.bottom) {
        var col = 0
        var x = b.left + (if (row % 2 == 0) 0f else stepX * 0.5f)
        while (x < b.right) {
            val h = ((row * 73856093) xor (col * 19349663)) and 1023
            val jx = (h % 7 - 3) * 0.12f * u
            val jy = ((h / 7) % 5 - 2) * 0.12f * u
            val start = Offset(x + jx, y + jy)
            val end = start + Offset(-len * 0.55f, len * 0.83f)
            drawLine(if (h % 3 == 0) light else dark, start, end, 0.45f * u, StrokeCap.Round)
            x += stepX
            col++
        }
        y += stepY
        row++
    }
}

/** A curved, tapered tabby stripe (thin at both ends, full in the middle). */
private fun DrawScope.drawTaperStripe(a: Offset, ctrl: Offset, b: Offset, width: Float, color: Color = CatStripe) {
    val d = b - a
    val len = d.getDistance().coerceAtLeast(0.001f)
    val n = Offset(-d.y / len, d.x / len) * width
    val path = Path().apply {
        moveTo(a.x, a.y)
        quadraticTo(ctrl.x + n.x, ctrl.y + n.y, b.x, b.y)
        quadraticTo(ctrl.x - n.x, ctrl.y - n.y, a.x, a.y)
        close()
    }
    drawPath(path, color)
}

/**
 * A soft limb: a chain of joints with a radius each, filled as one tapered capsule chain.
 * Returns the outline so stripes can be clipped to it.
 */
private fun DrawScope.drawLimb(pts: List<Offset>, radii: List<Float>, brush: Brush): Path {
    val n = pts.size
    val left = ArrayList<Offset>(n)
    val right = ArrayList<Offset>(n)
    for (i in 0 until n) {
        val prev = pts[(i - 1).coerceAtLeast(0)]
        val next = pts[(i + 1).coerceAtMost(n - 1)]
        val t = next - prev
        val l = t.getDistance().coerceAtLeast(0.001f)
        val nn = Offset(-t.y / l, t.x / l) * radii[i]
        left.add(pts[i] + nn)
        right.add(pts[i] - nn)
    }
    // One clean contour: left side, rounded end cap, right side back, rounded start cap.
    // (No boolean path ops: this runs for every limb on every frame.)
    fun angleDeg(v: Offset) = (kotlin.math.atan2(v.y, v.x) * 180f / PI.toFloat())
    fun capRect(c: Offset, r: Float) = Rect(c.x - r, c.y - r, c.x + r, c.y + r)
    val path = Path().apply {
        moveTo(left[0].x, left[0].y)
        for (i in 1 until n) {
            val m = (left[i - 1] + left[i]) / 2f
            quadraticTo(left[i - 1].x, left[i - 1].y, m.x, m.y)
        }
        lineTo(left[n - 1].x, left[n - 1].y)
        arcTo(capRect(pts[n - 1], radii[n - 1]), angleDeg(left[n - 1] - pts[n - 1]), -180f, false)
        for (i in n - 2 downTo 0) {
            val m = (right[i + 1] + right[i]) / 2f
            quadraticTo(right[i + 1].x, right[i + 1].y, m.x, m.y)
        }
        lineTo(right[0].x, right[0].y)
        arcTo(capRect(pts[0], radii[0]), angleDeg(right[0] - pts[0]), -180f, false)
        close()
    }
    drawPath(path, brush)
    return path
}

/** Paw with a soft top highlight and two toe creases. */
private fun DrawScope.drawPaw(foot: Offset, u: Float, color: Color, far: Boolean) {
    val w = 7f * u
    val h = 3.4f * u
    drawOval(
        Brush.verticalGradient(listOf(lerp(color, Color.White, 0.18f), color, lerp(color, CatOutline, 0.25f)), foot.y - h, foot.y + 0.5f * h),
        topLeft = Offset(foot.x - w * 0.42f, foot.y - h * 0.62f),
        size = Size(w, h)
    )
    if (!far) {
        for (k in 0..1) {
            val x = foot.x + (k * 1.7f + 0.6f) * u
            drawLine(CatOutline.copy(alpha = 0.35f), Offset(x, foot.y - h * 0.55f), Offset(x + 0.25f * u, foot.y + h * 0.15f), 0.45f * u, StrokeCap.Round)
        }
    }
}

/** Fine fur strokes along the first [fraction] of an outline (the top line for our body paths). */
private fun DrawScope.drawFurAlong(path: Path, fromFrac: Float, toFrac: Float, u: Float, bristled: Boolean) {
    if (!bristled) return // the rim light already softens the edge; strokes only for raised fur
    val pm = PathMeasure()
    pm.setPath(path, false)
    val len = pm.length
    if (len <= 0f) return
    val steps = if (bristled) 22 else 16
    val col = if (bristled) CatBase else lerp(CatLight, CatBase, 0.5f)
    for (i in 0..steps) {
        val d = len * (fromFrac + (toFrac - fromFrac) * i / steps)
        val p = pm.getPosition(d)
        val t = pm.getTangent(d)
        val out = Offset(t.y, -t.x)
        val l = (if (bristled) 3.4f else 0.7f + (i % 3) * 0.2f) * u
        val tip = p + out * l - t * (l * 0.55f)
        drawLine(col, p - out * (0.8f * u), tip, (if (bristled) 1.3f else 0.9f) * u, StrokeCap.Round)
    }
}

private fun furBrush(top: Float, bottom: Float): Brush =
    Brush.verticalGradient(listOf(CatLight, CatBase, CatDark), startY = top, endY = bottom)

private fun ovalPath(center: Offset, w: Float, h: Float): Path =
    Path().apply { addOval(Rect(center.x - w / 2f, center.y - h / 2f, center.x + w / 2f, center.y + h / 2f)) }

/**
 * Draws the cat for one frame. Called from [InteractiveAiToyTopStage]'s Canvas.
 *
 * @param roamX world x while roaming; other activities sit at [stageCenterX]
 * @param facing +1 facing right, -1 facing left
 * @param walkDistancePx total distance walked, drives the gait so paws never slide
 * @param walkBlend 0 standing still .. 1 full walking stride
 * @param timeSec continuous animation clock in seconds
 * @param blink 0 open .. 1 closed
 * @param gazeX, gazeY -1..1 eye direction in world space
 * @return x position where the cat was drawn (used to anchor heart particles)
 */
internal fun DrawScope.drawOrangeCatCompanion(
    activity: AiToyActivity,
    roamX: Float,
    stageCenterX: Float,
    floorY: Float,
    u: Float,
    facing: Float,
    walkDistancePx: Float,
    walkBlend: Float,
    timeSec: Float,
    blink: Float,
    gazeX: Float,
    gazeY: Float,
    hopOffsetPx: Float,
    squashX: Float,
    squashY: Float,
    tiltDeg: Float,
    accent: Color,
    sandProgress: Float,
    coat: CatCoat = CatCoat.ORANGE_TABBY,
    /** Wellness cue the companion acts out first: WATER, STRETCH, EYE_REST, BREATHE, WALK, LUNCH, FATIGUE, WIND_DOWN, END_OF_DAY, TOP3. */
    cue: String? = null,
    hat: String? = null,
    /** Pet twin palette/markings override the preset coat. */
    palette: CatPalette? = null,
    markings: CatMarkings = CatMarkings(),
    /** Ambient light tint from time of day and weather (alpha = strength). */
    ambientLight: Color = Color.Transparent,
    /** 0 sleepy .. 1 lively: from time of day and the user's self-care mood. */
    energy: Float = 1f,
    /** Extra tail angle from physics (degrees). */
    tailKickDeg: Float = 0f,
    /** Overall opacity (used to cross-fade between activities). */
    alpha: Float = 1f
): Float {
    activePalette = palette ?: coat.toPalette()
    activeMarkings = markings
    activeTailKick = tailKickDeg
    activeHat = hat
    activeRim = lerp(Color(0xFFFFE6C4), accent, 0.35f)
    val t = timeSec
    val alert = activity == AiToyActivity.ALARM
    activeWhiskerAlert = when (activity) {
        AiToyActivity.ALARM -> 1f
        AiToyActivity.GYM -> 0.7f
        AiToyActivity.SLEEPING, AiToyActivity.NAPPING -> -0.4f
        else -> 0f
    }
    activeWhiskerTwitch = earFlickAmount(t * 1.3f, 5) * 0.06f + sin(t * 0.9f) * 0.015f
    activeEarFlickL = if (alert) 0f else earFlickAmount(t, 1) * 24f
    activeEarFlickR = if (alert) 0f else earFlickAmount(t, 2) * 24f
    activeEyeScale = when {
        activity == AiToyActivity.ALARM || activity == AiToyActivity.GYM -> 1f
        activity == AiToyActivity.ROAMING && walkBlend > 0.2f -> 1f // no slow blinks mid-stride
        else -> slowBlinkScale(t)
    }
    // Alarms always win over wellness cues.
    val effectiveCue = if (activity == AiToyActivity.ALARM) null else cue
    val cueActivity = when (effectiveCue) {
        "LUNCH" -> AiToyActivity.EATING
        "WIND_DOWN", "FATIGUE" -> AiToyActivity.NAPPING
        else -> null
    }
    val customCue = effectiveCue?.takeIf { it in setOf("WATER", "STRETCH", "EYE_REST", "BREATHE", "WALK", "END_OF_DAY", "TOP3") }
    val activity = cueActivity ?: activity
    val alarmShake = if (activity == AiToyActivity.ALARM) sin(t * 55f) * 0.7f * u else 0f
    val x = (if (activity == AiToyActivity.ROAMING && customCue == null) roamX else stageCenterX) + alarmShake
    val face = if (facing < 0f) -1f else 1f

    // Breathing: slow and deep when asleep, subtle when awake, none while walking.
    val breath = when (activity) {
        AiToyActivity.SLEEPING -> sin(t * 1.5f) * 0.035f
        AiToyActivity.NAPPING -> sin(t * 1.9f) * 0.028f
        AiToyActivity.ROAMING -> sin(t * 2.6f) * 0.012f * (1f - walkBlend)
        AiToyActivity.PANDORA_TIMER -> sin(t * 2.2f) * 0.016f + sin(t * 46f) * 0.003f // purr
        else -> sin(t * 2.4f) * 0.014f
    }

    // Soft contact shadow (world space, not mirrored).
    val hopLift = min(abs(hopOffsetPx) / (40f * u), 0.55f)
    val shadowW = when (activity) {
        AiToyActivity.SLEEPING -> 46f
        AiToyActivity.NAPPING -> 50f
        AiToyActivity.ROAMING, AiToyActivity.EATING, AiToyActivity.GYM, AiToyActivity.ALARM -> 62f
        else -> 42f
    } * u * (1f - hopLift)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.5f * (1f - hopLift)), Color.Transparent),
            center = Offset(x, floorY),
            radius = shadowW / 2f
        ),
        topLeft = Offset(x - shadowW / 2f, floorY - 3f * u),
        size = Size(shadowW, 6f * u)
    )

    // Eye direction in the cat's (possibly mirrored) local space.
    val gx = gazeX * face
    val gy = gazeY

    // Draw the cat into its own layer so lighting only tints the cat, and so it can fade.
    val layerBounds = Rect(x - 90f * u, floorY - 110f * u, x + 90f * u, floorY + 6f * u)
    drawIntoCanvas { canvas ->
        canvas.saveLayer(layerBounds, Paint().apply { this.alpha = alpha.coerceIn(0f, 1f) })
    }
    withTransform({
        translate(left = x, top = floorY + hopOffsetPx)
        scale(scaleX = face * squashX, scaleY = squashY * (1f + breath), pivot = Offset.Zero)
        rotate(degrees = tiltDeg, pivot = Offset(0f, -20f * u))
    }) {
        if (customCue != null) {
            drawWellnessCue(customCue, u, t, blink, accent)
        } else when (activity) {
            AiToyActivity.ROAMING -> {
                val idle = 1f - walkBlend
                // Idle moments while standing still: yawn, groom a paw, stretch, look around.
                // A new moment is chosen every 6 s; each fades in and out with a smooth bell curve.
                val slot = (t / 6f).toInt()
                val local = (t % 6f) / 6f
                val bell = (sin(local * PI.toFloat())).coerceAtLeast(0f) * idle
                val moment = if (energy < 0.45f && slot % 2 == 0) 0 else ((slot * 7919) xor (slot shr 2)).mod(4)
                val yawn = if (moment == 0) bell else 0f
                val groom = if (moment == 1) bell else 0f
                val stretch = if (moment == 2) bell else 0f
                val groomLick = if (groom > 0.3f) abs(sin(t * 9f)) else 0f
                drawStandingCat(
                    u = u, t = t,
                    gaitPhase = walkDistancePx / (6f * u),
                    walk = walkBlend,
                    legLen = (15f - stretch * 3f) * u,
                    frontDrop = stretch * 6f * u,
                    headOffset = Offset(-groom * 3f * u, groom * 6f * u + stretch * 2f * u),
                    nearFrontPaw = if (groom > 0.05f) {
                        Offset(27f * u, (-24f - groomLick * 1.5f) * u)
                    } else {
                        null
                    },
                    eyeOpen = (1f - blink) * (1f - yawn * 0.85f) * (1f - groom * 0.6f) * (0.7f + 0.3f * energy.coerceIn(0f, 1f)),
                    pupil = 0.32f,
                    gx = gx, gy = gy,
                    headTilt = sin(t * 0.7f) * 5f * idle + groom * 14f - yawn * 8f,
                    mouthOpen = yawn * 1f + groomLick * groom * 0.25f,
                    tailStart = 200f + stretch * 40f, tailCurl = 13f,
                    tailSwish = 7f + 10f * idle, tailFreq = 1.6f
                )
            }

            AiToyActivity.EATING -> {
                val chew = abs(sin(t * 7f))
                drawStandingCat(
                    u = u, t = t, gaitPhase = 0f, walk = 0f,
                    legLen = 12f * u, frontDrop = 4f * u,
                    headOffset = Offset(5f * u, 11f * u + chew * 0.8f * u),
                    eyeOpen = 0.5f * (1f - blink), pupil = 0.25f,
                    gx = 0.3f, gy = 0.6f,
                    headTilt = 10f, mouthOpen = chew * 0.25f,
                    tailStart = 185f, tailCurl = 6f, tailSwish = 5f, tailFreq = 1.2f
                )
                drawFoodBowl(u, t)
            }

            AiToyActivity.GYM -> {
                // 2.6 s hunting loop: wiggle (0-0.6), pounce (0.6-0.8), land (0.8-1).
                val cycle = (t % 2.6f) / 2.6f
                val pounce = when {
                    cycle < 0.6f -> 0f
                    cycle < 0.8f -> (cycle - 0.6f) / 0.2f
                    else -> 1f - (cycle - 0.8f) / 0.2f
                }
                val arc = sin(pounce * PI.toFloat())
                val wiggle = if (cycle < 0.6f) sin(t * 24f) * 1.3f * u else 0f
                withTransform({ translate(left = pounce * 9f * u, top = -arc * 7f * u) }) {
                    drawStandingCat(
                        u = u, t = t, gaitPhase = 0f, walk = 0f,
                        legLen = (11f + arc * 3f) * u, frontDrop = (5f - arc * 5f) * u,
                        rearWiggle = wiggle,
                        eyeOpen = 1.1f * (1f - blink * 0.5f), pupil = 0.78f,
                        gx = 0.9f, gy = 0.3f,
                        earRot = -6f,
                        tailStart = 190f, tailCurl = 4f, tailSwish = 16f, tailFreq = 5f
                    )
                }
                drawYarnBall(u, t, kick = if (cycle in 0.7f..1f) (cycle - 0.7f) / 0.3f else 0f, accent = accent)
            }

            AiToyActivity.ALARM -> {
                val meow = 0.45f + abs(sin(t * 6f)) * 0.5f
                drawStandingCat(
                    u = u, t = t, gaitPhase = 0f, walk = 0f,
                    legLen = 16.5f * u, arch = 4.5f * u, puffed = true,
                    eyeOpen = 1.2f, pupil = 0.88f,
                    gx = 0f, gy = -0.2f,
                    earRot = 38f, mouthOpen = meow,
                    tailStart = -100f, tailCurl = 2f, tailSwish = 4f, tailFreq = 9f, tailWidth = 7.5f * u
                )
                drawAlertBurst(Offset(27f * u, -54f * u), u, t, accent)
            }

            AiToyActivity.NAPPING -> {
                drawLoafCat(u, t, eyeOpen = 0.14f, gx = gx)
                drawZzz(Offset(22f * u, -32f * u), u, t, count = 1)
            }

            AiToyActivity.SLEEPING -> {
                drawCurledCat(u, t)
                drawZzz(Offset(14f * u, -22f * u), u, t, count = 3)
            }

            AiToyActivity.WORKING -> {
                val tap = max(0f, sin(t * 9f))
                drawLaptop(u, t, accent)
                drawSittingCat(
                    u = u, t = t,
                    eyeOpen = 0.85f * (1f - blink), pupil = 0.22f,
                    gx = 0.75f, gy = 0.55f,
                    headTilt = 6f,
                    nearPawTarget = Offset(19f * u, -6f * u - tap * 2.5f * u),
                    tailSwish = 6f, tailFreq = 1.1f,
                    screenGlow = accent
                )
            }

            AiToyActivity.BUSY_MEETING -> {
                val twitch = if (sin(t * 3.1f) > 0.96f) 22f else 0f
                val meow = max(0f, sin(t * 1.4f) - 0.82f) * 5f
                drawSittingCat(
                    u = u, t = t,
                    eyeOpen = 1f - blink, pupil = 0.34f,
                    gx = gx * 0.6f + 0.2f, gy = gy * 0.5f,
                    headTilt = sin(t * 0.9f) * 8f,
                    earRotRight = twitch,
                    mouthOpen = meow,
                    tailSwish = 12f, tailFreq = 2.2f,
                    headset = accent
                )
            }

            AiToyActivity.TIMER -> {
                val bat = if ((t % 4.5f) < 0.45f) sin(((t % 4.5f) / 0.45f) * PI.toFloat()) else 0f
                drawHourglass(Offset(27f * u, 0f), u, sandProgress, accent)
                drawSittingCat(
                    u = u, t = t,
                    eyeOpen = 1.05f * (1f - blink), pupil = 0.55f,
                    gx = 0.85f, gy = 0.5f + sin(t * 2f) * 0.2f,
                    headTilt = 8f,
                    nearPawTarget = if (bat > 0f) Offset((12f + bat * 9f) * u, (-6f - bat * 7f) * u) else null,
                    tailSwish = 9f, tailFreq = 1.8f
                )
            }

            AiToyActivity.PANDORA_TIMER -> {
                // Cats "slow blink" when relaxed and trusting.
                val slowBlink = ((sin(t * 0.8f) + 1f) / 2f).let { 0.15f + it * 0.3f }
                drawSittingCat(
                    u = u, t = t,
                    eyeOpen = slowBlink, pupil = 0.3f,
                    gx = 0f, gy = 0.1f,
                    headTilt = 0f,
                    tailSwish = 3f, tailFreq = 0.7f
                )
                drawFocusOrbs(Offset(8f * u, -40f * u), u, t, accent)
                drawDoNotDisturbSign(Offset(-30f * u, 0f), u)
            }
        }
    }
    // Ambient lighting: light falls from above (warm dawn, golden hour, cool moonlight, storm grey).
    if (ambientLight.alpha > 0.01f) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(ambientLight, ambientLight.copy(alpha = ambientLight.alpha * 0.35f)),
                startY = layerBounds.top, endY = layerBounds.bottom
            ),
            topLeft = layerBounds.topLeft,
            size = layerBounds.size,
            blendMode = BlendMode.SrcAtop
        )
    }
    drawIntoCanvas { it.restore() }
    return x
}

// ---------------------------------------------------------------------------------------------
// Poses
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawStandingCat(
    u: Float,
    t: Float,
    gaitPhase: Float,
    walk: Float,
    legLen: Float,
    frontDrop: Float = 0f,
    arch: Float = 0f,
    rearWiggle: Float = 0f,
    puffed: Boolean = false,
    headOffset: Offset = Offset.Zero,
    nearFrontPaw: Offset? = null,
    eyeOpen: Float,
    pupil: Float,
    gx: Float,
    gy: Float,
    headTilt: Float = 0f,
    earRot: Float = 0f,
    mouthOpen: Float = 0f,
    tailStart: Float,
    tailCurl: Float,
    tailSwish: Float,
    tailFreq: Float,
    tailWidth: Float = 4.8f * u
) {
    val bob = abs(sin(gaitPhase)) * 0.7f * u * walk
    val cy = -legLen - 8f * u - arch - bob
    val puff = if (puffed) 1.12f else 1f
    val stride = 6f * u * walk
    val lift = 3.2f * u * walk

    val frontHip = Offset(14f * u, cy + frontDrop + 5f * u)
    val backHip = Offset(-13.5f * u + rearWiggle, cy + 5f * u)
    val footY = -1.3f * u

    fun footAt(hip: Offset, phase: Float): Offset {
        val dx = stride * sin(phase)
        val up = max(0f, cos(phase)) * lift
        return Offset(hip.x + dx, footY - up)
    }

    // Diagonal gait: near-front with far-back, far-front with near-back.
    val pNearFront = gaitPhase
    val pFarFront = gaitPhase + PI.toFloat()
    val pNearBack = gaitPhase + PI.toFloat()
    val pFarBack = gaitPhase

    // Far side legs (behind the body, slightly darker)
    drawFrontLeg(frontHip + Offset(-2.5f * u, 0f), footAt(frontHip + Offset(-2.5f * u, 0f), pFarFront), u, far = true)
    drawHindLeg(backHip + Offset(2.5f * u, 0f), footAt(backHip + Offset(2.5f * u, 0f), pFarBack), u, far = true)

    // Tail behind the body
    drawCatTail(
        base = Offset(-21.5f * u + rearWiggle, cy - 3f * u),
        startDeg = tailStart, curlPerSeg = tailCurl,
        segLen = 3.5f * u, segments = 9, width = tailWidth * puff,
        t = t, swishAmp = tailSwish, swishFreq = tailFreq, bristled = puffed
    )

    // Torso: one continuous silhouette (rump, back line, shoulder, chest, belly, haunch).
    val p = puff
    val rw = rearWiggle
    val fd = frontDrop
    val shoulderRoll = sin(gaitPhase) * 1.1f * u * walk
    val body = Path().apply {
        moveTo(-25f * u * p + rw, cy + 0.5f * u)
        // rump rises to the hips
        cubicTo(-26.5f * u * p + rw, cy - 7.5f * u * p, -21.5f * u + rw, cy - 11.5f * u * p - arch * 0.6f, -13f * u, cy - 11f * u * p - arch * 1.2f)
        // gentle dip behind the shoulders (or a high Halloween arch when startled)
        cubicTo(-5f * u, cy - 10.3f * u * p - arch * 2.2f, 6f * u, cy - 9.2f * u * p - arch * 1.4f, 14f * u, cy - 9.8f * u * p + fd * 0.7f - shoulderRoll)
        // shoulder into the front of the neck
        cubicTo(20f * u, cy - 10f * u * p + fd, 25.5f * u, cy - 6.5f * u + fd, 26.8f * u, cy - 1.5f * u + fd)
        // chest
        cubicTo(28f * u, cy + 3.5f * u + fd, 25.5f * u, cy + 9f * u + fd, 19f * u, cy + 9.2f * u + fd)
        // belly tucks up towards the hind legs
        cubicTo(10f * u, cy + 9.6f * u + fd * 0.6f, 0f, cy + 9.8f * u, -9f * u, cy + 7.8f * u)
        // haunch
        cubicTo(-13f * u, cy + 7f * u, -18f * u, cy + 10.5f * u, -21.5f * u + rw, cy + 8f * u)
        cubicTo(-24.5f * u + rw, cy + 6.5f * u, -26f * u * p + rw, cy + 3.5f * u, -25f * u * p + rw, cy + 0.5f * u)
        close()
    }
    val bodyTop = cy - 11.5f * u * puff - arch * 2f
    val bodyBottom = cy + 10f * u + frontDrop
    drawPath(body, furBrush(bodyTop, bodyBottom))
    clipPath(body) {
        // Soft cream underside
        drawOval(
            Brush.verticalGradient(listOf(CatCream.copy(alpha = 0f), CatCream.copy(alpha = 0.85f)), cy + 4f * u, cy + 12f * u),
            topLeft = Offset(-12f * u, cy + 4f * u + frontDrop * 0.5f),
            size = Size(38f * u, 11f * u)
        )
        drawCalicoPatches(Offset(-8f * u, cy - 4f * u), u)
        // Muscle volume: haunch and shoulder blade catch the light
        drawCircle(
            Brush.radialGradient(listOf(CatLight.copy(alpha = 0.3f), Color.Transparent), Offset(-15f * u + rw, cy - 4f * u), 12f * u),
            12f * u, Offset(-15f * u + rw, cy - 4f * u)
        )
        drawCircle(
            Brush.radialGradient(listOf(CatLight.copy(alpha = 0.35f), Color.Transparent), Offset(15f * u, cy - 5f * u + fd - shoulderRoll), 8f * u),
            8f * u, Offset(15f * u, cy - 5f * u + fd - shoulderRoll)
        )
        // Tabby stripes wrapping over the back and fading down the flank
        for (i in 0..7) {
            val x0 = -21f * u + i * 5.6f * u + (if (i < 2) rw * 0.6f else 0f)
            val drop = if (i % 2 == 0) 0f else 2.2f * u
            drawTaperStripe(
                a = Offset(x0 + 1f * u, bodyTop - 1.5f * u),
                ctrl = Offset(x0 - 1.2f * u, cy - 3f * u),
                b = Offset(x0 - 4f * u, cy + 3.5f * u - drop),
                width = 1.5f * u
            )
        }
    }
    shadeFur(body, u, grain = true)
    drawFurAlong(body, 0.04f, 0.34f, u, bristled = puffed)

    // Near side legs (in front of the body)
    drawHindLeg(backHip, footAt(backHip, pNearBack), u, far = false)
    if (nearFrontPaw == null) drawFrontLeg(frontHip, footAt(frontHip, pNearFront), u, far = false)

    // Neck + head
    // Cats keep their head level while the body bobs: cancel most of the bob at the head.
    val headC = Offset(28f * u, cy - 10f * u + frontDrop) + headOffset +
        Offset(0f, bob * 0.75f + sin(gaitPhase * 2f) * 0.25f * u * walk)
    val neck = Path().apply {
        moveTo(16f * u, cy - 6f * u + frontDrop)
        cubicTo(17f * u, headC.y + 2f * u, headC.x - 6f * u, headC.y - 2f * u, headC.x, headC.y)
        cubicTo(headC.x + 4f * u, headC.y + 6f * u, 30f * u, cy + 2f * u + frontDrop, 27f * u, cy + 6f * u + frontDrop)
        close()
    }
    drawPath(neck, furBrush(headC.y, cy + 8f * u + frontDrop))
    shadeFur(neck, u, ao = 0.6f, rim = 0.6f)
    drawCatHead(
        c = headC, r = 11f * u,
        eyeOpen = eyeOpen, pupil = pupil, gx = gx, gy = gy,
        earRotLeft = earRot, earRotRight = earRot,
        mouthOpen = mouthOpen, tilt = headTilt
    )
    // Grooming: paw raised to the mouth, drawn in front of the head.
    if (nearFrontPaw != null) drawFrontLeg(frontHip, nearFrontPaw, u, far = false)
}

private fun DrawScope.drawSittingCat(
    u: Float,
    t: Float,
    eyeOpen: Float,
    pupil: Float,
    gx: Float,
    gy: Float,
    headTilt: Float,
    earRotLeft: Float = 0f,
    earRotRight: Float = 0f,
    mouthOpen: Float = 0f,
    nearPawTarget: Offset? = null,
    tailSwish: Float,
    tailFreq: Float,
    headset: Color? = null,
    screenGlow: Color? = null
) {
    // Tail lies on the floor behind and curls up at the tip.
    drawCatTail(
        base = Offset(-17f * u, -4f * u),
        startDeg = 178f, curlPerSeg = 1f,
        segLen = 3.4f * u, segments = 9, width = 4.6f * u,
        t = t, swishAmp = tailSwish, swishFreq = tailFreq,
        tipCurlDeg = 70f
    )

    // Far front leg
    drawFrontLeg(Offset(10f * u, -16f * u), Offset(12f * u, -1.3f * u), u, far = true)

    // One continuous sitting silhouette: round haunch, back rising to the nape, chest, front.
    val sit = Path().apply {
        moveTo(-19f * u, -0.5f * u)
        cubicTo(-26f * u, -2.5f * u, -27.5f * u, -17f * u, -18.5f * u, -23.5f * u)   // haunch
        cubicTo(-11.5f * u, -29f * u, -6f * u, -32.5f * u, -1.5f * u, -37f * u)       // back to the nape
        cubicTo(3.5f * u, -41f * u, 13.5f * u, -38f * u, 15f * u, -30f * u)          // under the chin
        cubicTo(16.5f * u, -22f * u, 15f * u, -12f * u, 12.8f * u, -4.5f * u)        // chest
        cubicTo(12f * u, -1.5f * u, 8.5f * u, -0.5f * u, 4f * u, -0.5f * u)
        close()
    }
    drawPath(sit, furBrush(-40f * u, 0f))
    clipPath(sit) {
        drawCalicoPatches(Offset(-8f * u, -14f * u), u)
        // Cream chest bib
        drawOval(
            Brush.horizontalGradient(listOf(CatCream.copy(alpha = 0f), CatCream.copy(alpha = 0.9f)), 2f * u, 12f * u),
            topLeft = Offset(3f * u, -34f * u), size = Size(12f * u, 28f * u)
        )
        // Stripes: down the back, then curving around the haunch
        for (i in 0..3) {
            val y = -33f * u + i * 4.6f * u
            val x = -6f * u - i * 3.2f * u
            drawTaperStripe(Offset(x - 2f * u, y - 1f * u), Offset(x + 2f * u, y + 1.5f * u), Offset(x + 6f * u, y + 1f * u), 1.25f * u)
        }
        for (i in 0..3) {
            val a0 = Offset(-24f * u + i * 3.6f * u, -20f * u + i * 1.5f * u)
            drawTaperStripe(a0, a0 + Offset(3f * u, 4f * u), a0 + Offset(4.5f * u, 10f * u), 1.35f * u)
        }
        // Thigh: a soft highlight and a crease where it meets the belly
        drawCircle(
            Brush.radialGradient(listOf(CatLight.copy(alpha = 0.35f), Color.Transparent), Offset(-15f * u, -12f * u), 11f * u),
            11f * u, Offset(-15f * u, -12f * u)
        )
        drawPath(
            Path().apply {
                moveTo(-2f * u, -1f * u)
                cubicTo(-3f * u, -10f * u, -9f * u, -17f * u, -17f * u, -19f * u)
            },
            CatOutline.copy(alpha = 0.28f), style = Stroke(1f * u, cap = StrokeCap.Round)
        )
    }
    shadeFur(sit, u, grain = true)
    // Hind paw
    drawPaw(Offset(-6f * u, -1f * u), u, lerp(CatCream, CatBase, 0.3f), far = false)

    // Near front leg: straight down, or reaching to a target (typing, batting).
    val nearHip = Offset(6f * u, -15f * u)
    drawFrontLeg(nearHip, nearPawTarget ?: Offset(6.5f * u, -1.3f * u), u, far = false)

    // Head
    val headC = Offset(8f * u, -40f * u)
    drawCatHead(
        c = headC, r = 11.5f * u,
        eyeOpen = eyeOpen, pupil = pupil, gx = gx, gy = gy,
        earRotLeft = earRotLeft, earRotRight = earRotRight,
        mouthOpen = mouthOpen, tilt = headTilt
    )
    if (screenGlow != null) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(screenGlow.copy(alpha = 0.18f), Color.Transparent),
                center = headC + Offset(6f * u, 2f * u), radius = 14f * u
            ),
            radius = 14f * u, center = headC + Offset(6f * u, 2f * u)
        )
    }
    if (headset != null) drawHeadset(headC, 11.5f * u, headTilt, headset)
}

private fun DrawScope.drawLoafCat(u: Float, t: Float, eyeOpen: Float, gx: Float) {
    val dome = Path().apply {
        moveTo(-25f * u, -0.5f * u)
        cubicTo(-28f * u, -23f * u, 14f * u, -27f * u, 23f * u, -8f * u)
        cubicTo(25f * u, -3f * u, 21f * u, -0.5f * u, 16f * u, -0.5f * u)
        close()
    }
    drawPath(dome, furBrush(-24f * u, 0f))
    clipPath(dome) {
        drawCalicoPatches(Offset(-4f * u, -12f * u), u)
        for (i in 0..6) {
            val sx = -21f * u + i * 6f * u
            drawTaperStripe(Offset(sx, -26f * u), (Offset(sx, -26f * u) + Offset(sx - 2f * u, -9f * u)) / 2f, Offset(sx - 2f * u, -9f * u), 1.47f * u)
        }
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, CatOutline.copy(alpha = 0.3f)), startY = -7f * u, endY = 0f),
            topLeft = Offset(-28f * u, -7f * u), size = Size(56f * u, 7f * u)
        )
    }
    shadeFur(dome, u, grain = true)
    drawFurTufts(-22f * u, 12f * u, -10f * u, 22f * u, 13f * u, u, bristled = false)
    // Front paws knead slowly ("making biscuits"), alternating left and right.
    val kneadA = max(0f, sin(t * 2.4f)) * 1.1f * u
    val kneadB = max(0f, sin(t * 2.4f + PI.toFloat())) * 1.1f * u
    drawPaw(Offset(15f * u, -1.2f * u - kneadA), u, CatCream, far = false)
    drawPaw(Offset(19.5f * u, -0.9f * u - kneadB), u, lerp(CatCream, CatBase, 0.25f), far = true)
    // Tail wrapped along the side
    drawCatTail(
        base = Offset(-22f * u, -3f * u),
        startDeg = 8f, curlPerSeg = -1.5f,
        segLen = 3.6f * u, segments = 9, width = 4.4f * u,
        t = t, swishAmp = 2.5f, swishFreq = 0.9f
    )
    drawCatHead(
        c = Offset(19f * u, -21f * u), r = 10.5f * u,
        eyeOpen = eyeOpen, pupil = 0.3f, gx = gx * 0.3f, gy = 0.2f,
        earRotLeft = 8f, earRotRight = 8f, mouthOpen = 0f, tilt = -4f
    )
}

private fun DrawScope.drawCurledCat(u: Float, t: Float) {
    val body = Path().apply {
        addOval(Rect(-21f * u, -21f * u, 19f * u, 0f))
        addOval(Rect(-22f * u, -24f * u, 4f * u, -1f * u))
    }
    drawPath(body, furBrush(-24f * u, 0f))
    clipPath(body) {
        drawCalicoPatches(Offset(-4f * u, -12f * u), u)
        for (i in 0..5) {
            val a = (200f + i * 26f) * (PI.toFloat() / 180f)
            val c = Offset(-2f * u, -10f * u)
            drawLine(
                CatStripe,
                c + Offset(cos(a) * 9f * u, sin(a) * 6f * u),
                c + Offset(cos(a) * 22f * u, sin(a) * 14f * u),
                2.1f * u, StrokeCap.Round
            )
        }
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, CatOutline.copy(alpha = 0.3f)), startY = -6f * u, endY = 0f),
            topLeft = Offset(-24f * u, -6f * u), size = Size(48f * u, 6f * u)
        )
    }
    shadeFur(body, u, grain = true)
    drawFurTufts(-19f * u, 12f * u, -10f * u, 20f * u, 13f * u, u, bristled = false)
    // Head resting on the body, eyes closed
    drawCatHead(
        c = Offset(11f * u, -9.5f * u), r = 9.5f * u,
        eyeOpen = 0f, pupil = 0.3f, gx = 0f, gy = 0f,
        earRotLeft = 14f, earRotRight = 10f, mouthOpen = 0f, tilt = -20f
    )
    // Tail wraps around the front, over the chin
    drawCatTail(
        base = Offset(-19f * u, -2.5f * u),
        startDeg = 6f, curlPerSeg = -1.2f,
        segLen = 4.1f * u, segments = 10, width = 4.6f * u,
        t = t, swishAmp = 1.5f, swishFreq = 0.5f
    )
}

// ---------------------------------------------------------------------------------------------
// Body parts
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawFrontLeg(hip: Offset, foot: Offset, u: Float, far: Boolean) {
    val color = if (far) lerp(CatBase, CatFarTint, 0.5f) else CatBase
    val dark = if (far) lerp(CatDark, CatFarTint, 0.4f) else CatDark
    // Elbow sits just behind the straight line; wrist just above the paw.
    val mid = Offset((hip.x + foot.x) / 2f - 1.2f * u, (hip.y + foot.y) / 2f)
    val wrist = Offset(foot.x - 0.2f * u, foot.y - 3f * u)
    val limb = drawLimb(
        listOf(hip, mid, wrist, foot),
        listOf(3.9f * u, 2.9f * u, 2.2f * u, 2.2f * u),
        Brush.horizontalGradient(listOf(lerp(color, CatLight, if (far) 0f else 0.35f), color, dark), hip.x - 4f * u, hip.x + 4f * u)
    )
    clipPath(limb) {
        if (activeMarkings.whiteSocks) {
            drawRect(if (far) lerp(SnowWhite, CatFarTint, 0.3f) else SnowWhite, topLeft = Offset(foot.x - 6f * u, wrist.y - 1f * u), size = Size(12f * u, 6f * u))
        } else if (!far) {
            for (k in 0..1) {
                val y = hip.y + (foot.y - hip.y) * (0.35f + k * 0.22f)
                drawTaperStripe(Offset(hip.x - 4f * u, y), (Offset(hip.x - 4f * u, y) + Offset(hip.x + 4f * u, y + 1f * u)) / 2f, Offset(hip.x + 4f * u, y + 1f * u), 0.91f * u)
            }
        }
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, CatOutline.copy(alpha = 0.25f)), hip.y, hip.y + 4f * u),
            topLeft = Offset(hip.x - 6f * u, hip.y - 4f * u), size = Size(12f * u, 8f * u)
        )
    }
    val pawColor = if (activeMarkings.whiteSocks) SnowWhite else CatCream
    drawPaw(foot, u, if (far) lerp(pawColor, CatFarTint, 0.4f) else pawColor, far)
}

private fun DrawScope.drawHindLeg(hip: Offset, foot: Offset, u: Float, far: Boolean) {
    val color = if (far) lerp(CatBase, CatFarTint, 0.5f) else CatBase
    val dark = if (far) lerp(CatDark, CatFarTint, 0.4f) else CatDark
    // Big thigh, then the hock bends backwards like a real cat's ankle.
    val hock = Offset(foot.x - 3f * u, foot.y - 5.5f * u)
    val knee = Offset((hip.x + hock.x) / 2f + 3f * u, (hip.y + hock.y) / 2f + 0.5f * u)
    val limb = drawLimb(
        listOf(hip, knee, hock, foot),
        listOf(6.2f * u, 3.6f * u, 2.1f * u, 2.2f * u),
        Brush.verticalGradient(listOf(color, color, dark), hip.y - 6f * u, foot.y)
    )
    clipPath(limb) {
        if (activeMarkings.whiteSocks) {
            drawRect(if (far) lerp(SnowWhite, CatFarTint, 0.3f) else SnowWhite, topLeft = Offset(foot.x - 7f * u, hock.y), size = Size(12f * u, 7f * u))
        } else if (!far) {
            for (k in 0..2) {
                val c = hip + (knee - hip) * (0.25f + k * 0.3f)
                drawTaperStripe(c + Offset(-4f * u, -1.5f * u), c, c + Offset(4.5f * u, 2f * u), 0.9f * u)
            }
        }
    }
    drawPaw(foot, u, if (far) lerp(CatCream, CatFarTint, 0.4f) else lerp(CatCream, CatBase, 0.25f), far)
}

/**
 * Tail as a chain of segments. Each segment bends by [curlPerSeg] plus a travelling sine wave,
 * so the swish starts at the base and flows to the tip like a real tail.
 */
private fun DrawScope.drawCatTail(
    base: Offset,
    startDeg: Float,
    curlPerSeg: Float,
    segLen: Float,
    segments: Int,
    width: Float,
    t: Float,
    swishAmp: Float,
    swishFreq: Float,
    tipCurlDeg: Float = 0f,
    bristled: Boolean = false
) {
    val points = ArrayList<Offset>(segments + 1)
    var p = base
    points.add(p)
    for (i in 0 until segments) {
        val k = (i + 1) / segments.toFloat()
        val tipCurl = if (k > 0.65f) tipCurlDeg * (k - 0.65f) / 0.35f / 3f else 0f
        val deg = startDeg + activeTailKick * (1f - k * 0.4f) + curlPerSeg * i + tipCurl * (i - segments * 0.65f).coerceAtLeast(0f) +
            sin(t * swishFreq * 2f - i * 0.55f) * swishAmp * k
        val rad = deg * (PI.toFloat() / 180f)
        p = Offset(p.x + cos(rad) * segLen, p.y + sin(rad) * segLen)
        points.add(p)
    }
    // Tapered, fluffy tail: thick at the base, slimmer towards a rounded tip.
    val radii = List(points.size) { i ->
        val k = i / (points.size - 1f)
        width * 0.5f * (1.05f - 0.4f * k) * (if (k > 0.8f) 1.05f else 1f) * (if (bristled) 1.35f else 1f)
    }
    val tailShape = drawLimb(
        points, radii,
        Brush.linearGradient(listOf(CatLight, CatBase, CatDark), points.first() - Offset(0f, width), points.first() + Offset(0f, width))
    )
    clipPath(tailShape) {
        // Tabby rings, perpendicular to the tail
        for (i in 1 until points.size - 1 step 2) {
            val a = points[i]
            val b = points[i + 1]
            drawLine(CatStripe, a, b, radii[i] * 2.4f, StrokeCap.Butt)
        }
        if (activeMarkings.darkPoints) {
            for (i in points.size / 2 until points.size - 1) drawLine(CatPoint, points[i], points[i + 1], radii[i] * 2.4f, StrokeCap.Round)
        }
        drawLine(CatDark, points[points.size - 2], points.last(), radii.last() * 2.6f, StrokeCap.Round)
    }
    shadeFur(tailShape, width / 4.8f, ao = 0.7f, rim = 0.8f)
    if (bristled) {
        // Raised fur: soft spikes fanning out along both sides, leaning towards the tip.
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val d = b - a
            val l = d.getDistance().coerceAtLeast(0.001f)
            val dir = d / l
            val n = Offset(-dir.y, dir.x)
            for (side in floatArrayOf(-1f, 1f)) {
                val r = radii[i]
                val base1 = b + n * (side * r * 0.7f) - dir * (l * 0.45f)
                val base2 = b + n * (side * r * 0.7f) + dir * (l * 0.45f)
                val tip = b + n * (side * r * 1.55f) + dir * (l * 0.35f)
                drawPath(
                    Path().apply { moveTo(base1.x, base1.y); lineTo(tip.x, tip.y); lineTo(base2.x, base2.y); close() },
                    lerp(CatBase, CatLight, 0.2f)
                )
            }
        }
    }
}

/** Short fur strokes along the top outline of an ellipse for a softer, furry silhouette. */
private fun DrawScope.drawFurTufts(
    fromX: Float, toX: Float, cy: Float, halfW: Float, halfH: Float, u: Float, bristled: Boolean
) {
    if (!bristled) return
    val steps = 14
    for (i in 0..steps) {
        val x = fromX + (toX - fromX) * i / steps
        val nx = (x / halfW).coerceIn(-0.98f, 0.98f)
        val y = cy - halfH * sqrt(1f - nx * nx)
        val len = (if (bristled) 3.2f else 1.6f) * u
        drawLine(
            color = if (bristled) CatBase else lerp(CatLight, CatBase, 0.5f),
            start = Offset(x, y + 0.6f * u),
            end = Offset(x - len * 0.6f, y - len),
            strokeWidth = (if (bristled) 1.4f else 0.9f) * u,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCatHead(
    c: Offset,
    r: Float,
    eyeOpen: Float,
    pupil: Float,
    gx: Float,
    gy: Float,
    earRotLeft: Float,
    earRotRight: Float,
    mouthOpen: Float,
    tilt: Float
) {
    withTransform({ rotate(tilt, pivot = c) }) {
        drawCatEar(c, r, side = -1f, rotDeg = earRotLeft + activeEarFlickL)
        drawCatEar(c, r, side = 1f, rotDeg = earRotRight + activeEarFlickR)

        // Cheek ruff: soft fur tufts poking out past the jowls.
        for (side in floatArrayOf(-1f, 1f)) {
            val ruff = Path().apply {
                moveTo(c.x + side * 0.9f * r, c.y - 0.05f * r)
                lineTo(c.x + side * 1.22f * r, c.y + 0.22f * r)
                lineTo(c.x + side * 0.98f * r, c.y + 0.32f * r)
                lineTo(c.x + side * 1.14f * r, c.y + 0.5f * r)
                lineTo(c.x + side * 0.7f * r, c.y + 0.72f * r)
                close()
            }
            drawPath(ruff, Brush.verticalGradient(listOf(CatBase, CatDark), c.y, c.y + 0.7f * r))
        }

        val head = Path().apply {
            moveTo(c.x, c.y - 0.9f * r)
            cubicTo(c.x + 0.62f * r, c.y - 0.92f * r, c.x + 1.02f * r, c.y - 0.45f * r, c.x + 1.04f * r, c.y + 0.12f * r)
            cubicTo(c.x + 1.12f * r, c.y + 0.55f * r, c.x + 0.62f * r, c.y + 0.92f * r, c.x, c.y + 0.9f * r)
            cubicTo(c.x - 0.62f * r, c.y + 0.92f * r, c.x - 1.12f * r, c.y + 0.55f * r, c.x - 1.04f * r, c.y + 0.12f * r)
            cubicTo(c.x - 1.02f * r, c.y - 0.45f * r, c.x - 0.62f * r, c.y - 0.92f * r, c.x, c.y - 0.9f * r)
            close()
        }
        drawPath(
            head,
            Brush.radialGradient(
                listOf(CatLight, CatBase, CatDark),
                center = Offset(c.x - 0.1f * r, c.y - 0.35f * r),
                radius = 1.55f * r
            )
        )
        clipPath(head) {
            // Classic tabby "M" on the forehead
            for (i in -1..1) {
                val sx = c.x + i * 0.27f * r
                drawLine(
                    CatStripe,
                    Offset(sx, c.y - 0.98f * r),
                    Offset(sx + i * 0.05f * r, c.y - (if (i == 0) 0.4f else 0.55f) * r),
                    0.09f * r, StrokeCap.Round
                )
            }
            // Cheek stripes
            for (side in floatArrayOf(-1f, 1f)) {
                for (k in 0..1) {
                    drawLine(
                        CatStripe,
                        Offset(c.x + side * 1.12f * r, c.y + (0.02f + k * 0.2f) * r),
                        Offset(c.x + side * 0.7f * r, c.y + (0.1f + k * 0.16f) * r),
                        0.07f * r, StrokeCap.Round
                    )
                }
            }
            // Light fur around the eyes
            for (side in floatArrayOf(-1f, 1f)) {
                drawOval(
                    CatCream.copy(alpha = 0.35f),
                    topLeft = Offset(c.x + side * 0.4f * r - 0.32f * r, c.y - 0.32f * r),
                    size = Size(0.64f * r, 0.46f * r)
                )
            }
            // Colour-point face mask (Siamese-style) or a big white tuxedo muzzle
            if (activeMarkings.darkPoints) {
                drawOval(CatPoint.copy(alpha = 0.75f), topLeft = Offset(c.x - 0.6f * r, c.y - 0.05f * r), size = Size(1.2f * r, 0.95f * r))
            }
            if (activeMarkings.tuxedo) {
                val bib = Path().apply {
                    moveTo(c.x, c.y - 0.35f * r)
                    cubicTo(c.x + 0.35f * r, c.y - 0.05f * r, c.x + 0.75f * r, c.y + 0.5f * r, c.x + 0.6f * r, c.y + 1f * r)
                    lineTo(c.x - 0.6f * r, c.y + 1f * r)
                    cubicTo(c.x - 0.75f * r, c.y + 0.5f * r, c.x - 0.35f * r, c.y - 0.05f * r, c.x, c.y - 0.35f * r)
                    close()
                }
                drawPath(bib, SnowWhite)
            }
            // Cream whisker pads and chin
            drawOval(CatCream, topLeft = Offset(c.x - 0.43f * r, c.y + 0.25f * r), size = Size(0.45f * r, 0.35f * r))
            drawOval(CatCream, topLeft = Offset(c.x - 0.02f * r, c.y + 0.25f * r), size = Size(0.45f * r, 0.35f * r))
            drawOval(CatCream.copy(alpha = 0.92f), topLeft = Offset(c.x - 0.26f * r, c.y + 0.55f * r), size = Size(0.52f * r, 0.32f * r))
            // Whisker dots
            for (side in floatArrayOf(-1f, 1f)) {
                for (k in 0..2) {
                    drawCircle(
                        CatDark.copy(alpha = 0.5f), radius = 0.022f * r,
                        center = Offset(c.x + side * (0.14f + k * 0.07f) * r, c.y + (0.4f + (k % 2) * 0.05f) * r)
                    )
                }
            }
        }

        shadeFur(head, r / 11f, ao = 0.45f, rim = 0.9f, grain = true)
        // Brow ridge shadow so the eyes sit in sockets.
        for (side in floatArrayOf(-1f, 1f)) {
            drawOval(
                Brush.verticalGradient(listOf(CatOutline.copy(alpha = 0.22f), Color.Transparent), c.y - 0.42f * r, c.y - 0.12f * r),
                topLeft = Offset(c.x + side * 0.4f * r - 0.34f * r, c.y - 0.42f * r),
                size = Size(0.68f * r, 0.32f * r)
            )
        }
        for (side in floatArrayOf(-1f, 1f)) {
            drawCatEye(Offset(c.x + side * 0.4f * r, c.y - 0.1f * r), r, eyeOpen, pupil, gx, gy, side)
        }
        // Soft highlight on the bridge of the nose.
        drawOval(
            Brush.verticalGradient(listOf(CatLight.copy(alpha = 0.55f), Color.Transparent), c.y - 0.15f * r, c.y + 0.2f * r),
            topLeft = Offset(c.x - 0.09f * r, c.y - 0.15f * r), size = Size(0.18f * r, 0.36f * r)
        )

        // Nose
        val nose = Path().apply {
            moveTo(c.x - 0.12f * r, c.y + 0.23f * r)
            cubicTo(c.x - 0.05f * r, c.y + 0.2f * r, c.x + 0.05f * r, c.y + 0.2f * r, c.x + 0.12f * r, c.y + 0.23f * r)
            cubicTo(c.x + 0.08f * r, c.y + 0.31f * r, c.x + 0.03f * r, c.y + 0.36f * r, c.x, c.y + 0.37f * r)
            cubicTo(c.x - 0.03f * r, c.y + 0.36f * r, c.x - 0.08f * r, c.y + 0.31f * r, c.x - 0.12f * r, c.y + 0.23f * r)
            close()
        }
        drawPath(nose, CatNose)
        drawCircle(Color.White.copy(alpha = 0.4f), radius = 0.03f * r, center = Offset(c.x - 0.04f * r, c.y + 0.25f * r))

        // Mouth
        if (mouthOpen > 0.05f) {
            val mh = 0.26f * r * mouthOpen.coerceAtMost(1f)
            drawOval(Color(0xFF5A1C1C), topLeft = Offset(c.x - 0.13f * r, c.y + 0.42f * r), size = Size(0.26f * r, mh))
            drawOval(Color(0xFFE88A8A), topLeft = Offset(c.x - 0.08f * r, c.y + 0.42f * r + mh * 0.5f), size = Size(0.16f * r, mh * 0.45f))
        }
        val lineW = 0.035f * r
        drawLine(CatOutline, Offset(c.x, c.y + 0.37f * r), Offset(c.x, c.y + 0.45f * r), lineW, StrokeCap.Round)
        drawArc(
            CatOutline, startAngle = 0f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(c.x - 0.16f * r, c.y + 0.37f * r), size = Size(0.16f * r, 0.15f * r),
            style = Stroke(lineW, cap = StrokeCap.Round)
        )
        drawArc(
            CatOutline, startAngle = 0f, sweepAngle = 180f, useCenter = false,
            topLeft = Offset(c.x, c.y + 0.37f * r), size = Size(0.16f * r, 0.15f * r),
            style = Stroke(lineW, cap = StrokeCap.Round)
        )

        // Whiskers
        for (side in floatArrayOf(-1f, 1f)) {
            for (k in 0..2) {
                val start = Offset(c.x + side * 0.3f * r, c.y + (0.38f + k * 0.06f) * r)
                // Alert whiskers fan forward and up; sleepy ones droop. Each one bows slightly.
                val lift = (activeWhiskerAlert * 0.16f + activeWhiskerTwitch) * r
                val end = Offset(
                    c.x + side * (1.5f + activeWhiskerAlert * 0.08f) * r,
                    c.y + (0.2f + k * (0.18f - activeWhiskerAlert * 0.05f)) * r - lift
                )
                val mid = (start + end) / 2f + Offset(0f, -0.06f * r)
                drawPath(
                    Path().apply { moveTo(start.x, start.y); quadraticTo(mid.x, mid.y, end.x, end.y) },
                    Color.White.copy(alpha = 0.75f), style = Stroke(0.022f * r, cap = StrokeCap.Round)
                )
            }
        }
        activeHat?.let {
            drawCatNeckOutfit(it, c, r)
            drawCatHat(it, c, r)
        }
    }
}

/**
 * Festive collar, scarf, sherwani shawl, cape, or bowtie worn around the cat's neck & upper chest
 * for the active festival.
 */
private fun DrawScope.drawCatNeckOutfit(kind: String, c: Offset, r: Float) {
    val neckY = c.y + 0.84f * r
    val corner = androidx.compose.ui.geometry.CornerRadius(0.14f * r, 0.14f * r)
    when (kind.uppercase()) {
        "DIWALI" -> {
            // Royal crimson & gold silk Sherwani collar shawl with marigold & ruby brooch
            val shawl = Path().apply {
                moveTo(c.x - 0.82f * r, neckY - 0.08f * r)
                cubicTo(c.x - 0.55f * r, neckY + 0.42f * r, c.x + 0.55f * r, neckY + 0.42f * r, c.x + 0.82f * r, neckY - 0.08f * r)
                lineTo(c.x + 0.62f * r, neckY - 0.18f * r)
                cubicTo(c.x + 0.3f * r, neckY + 0.14f * r, c.x - 0.3f * r, neckY + 0.14f * r, c.x - 0.62f * r, neckY - 0.18f * r)
                close()
            }
            drawPath(shawl, Color(0xFFB91C1C))
            drawPath(shawl, Color(0xFFFFB703), style = Stroke(width = 0.06f * r))
            // Gold zari embroidery dots along collar
            for (i in -2..2) {
                drawCircle(
                    color = Color(0xFFFFD166),
                    radius = 0.042f * r,
                    center = Offset(c.x + i * 0.24f * r, neckY + (0.14f - abs(i) * 0.03f) * r)
                )
            }
            // Center ruby & gold festive pendant
            drawCircle(Color(0xFFFFB703), radius = 0.14f * r, center = Offset(c.x, neckY + 0.18f * r))
            drawCircle(Color(0xFFE11D48), radius = 0.085f * r, center = Offset(c.x, neckY + 0.18f * r))
        }

        "SANTA" -> {
            // Cozy red-and-emerald striped winter knit scarf + hanging tail + golden jingle bell
            drawRoundRect(
                color = Color(0xFFD62C2C),
                topLeft = Offset(c.x - 0.78f * r, neckY - 0.12f * r),
                size = Size(1.56f * r, 0.30f * r),
                cornerRadius = corner
            )
            // Emerald stripes on scarf
            for (i in -2..2) {
                val sx = c.x + i * 0.26f * r
                drawLine(
                    color = Color(0xFF15803D),
                    start = Offset(sx, neckY - 0.10f * r),
                    end = Offset(sx, neckY + 0.16f * r),
                    strokeWidth = 0.07f * r,
                    cap = StrokeCap.Round
                )
            }
            // Hanging scarf tail on the right
            drawRoundRect(
                color = Color(0xFFD62C2C),
                topLeft = Offset(c.x + 0.22f * r, neckY + 0.06f * r),
                size = Size(0.28f * r, 0.52f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.08f * r)
            )
            drawLine(
                color = Color(0xFFFDE047),
                start = Offset(c.x + 0.25f * r, neckY + 0.52f * r),
                end = Offset(c.x + 0.47f * r, neckY + 0.52f * r),
                strokeWidth = 0.06f * r,
                cap = StrokeCap.Round
            )
            // Golden jingle bell in the center
            drawCircle(Color(0xFFFACC15), radius = 0.13f * r, center = Offset(c.x, neckY + 0.12f * r))
            drawCircle(Color(0xFF713F12), radius = 0.035f * r, center = Offset(c.x, neckY + 0.15f * r))
        }

        "WITCH" -> {
            // Spooky dark purple velvet cape collar with glowing Jack-o'-lantern charm
            val cape = Path().apply {
                moveTo(c.x - 0.88f * r, neckY - 0.15f * r)
                lineTo(c.x - 1.05f * r, neckY + 0.32f * r)
                lineTo(c.x - 0.45f * r, neckY + 0.18f * r)
                lineTo(c.x, neckY + 0.36f * r)
                lineTo(c.x + 0.45f * r, neckY + 0.18f * r)
                lineTo(c.x + 1.05f * r, neckY + 0.32f * r)
                lineTo(c.x + 0.88f * r, neckY - 0.15f * r)
                close()
            }
            drawPath(cape, Color(0xFF2B1E3C))
            drawPath(cape, Color(0xFFF97316).copy(alpha = 0.8f), style = Stroke(width = 0.045f * r))
            // Mini pumpkin charm
            drawOval(
                color = Color(0xFFF97316),
                topLeft = Offset(c.x - 0.15f * r, neckY + 0.02f * r),
                size = Size(0.30f * r, 0.24f * r)
            )
            drawCircle(Color(0xFFFDE047), radius = 0.03f * r, center = Offset(c.x - 0.05f * r, neckY + 0.11f * r))
            drawCircle(Color(0xFFFDE047), radius = 0.03f * r, center = Offset(c.x + 0.05f * r, neckY + 0.11f * r))
        }

        "LUNAR_NEW_YEAR" -> {
            // Crimson & gold silk Tang collar with golden longevity coin & tassel
            drawRoundRect(
                color = Color(0xFFDC2626),
                topLeft = Offset(c.x - 0.74f * r, neckY - 0.08f * r),
                size = Size(1.48f * r, 0.26f * r),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(c.x - 0.74f * r, neckY - 0.08f * r),
                size = Size(1.48f * r, 0.26f * r),
                cornerRadius = corner,
                style = Stroke(width = 0.055f * r)
            )
            // Golden lucky coin with square center
            drawCircle(Color(0xFFFBBF24), radius = 0.14f * r, center = Offset(c.x, neckY + 0.16f * r))
            drawRect(
                color = Color(0xFF991B1B),
                topLeft = Offset(c.x - 0.045f * r, neckY + 0.115f * r),
                size = Size(0.09f * r, 0.09f * r)
            )
            // Red silk tassel below coin
            drawLine(
                color = Color(0xFFEF4444),
                start = Offset(c.x, neckY + 0.30f * r),
                end = Offset(c.x, neckY + 0.48f * r),
                strokeWidth = 0.07f * r,
                cap = StrokeCap.Round
            )
        }

        "VALENTINES" -> {
            // Rose-pink ribbon collar with ruby heart locket
            drawRoundRect(
                color = Color(0xFFF472B6),
                topLeft = Offset(c.x - 0.68f * r, neckY - 0.06f * r),
                size = Size(1.36f * r, 0.20f * r),
                cornerRadius = corner
            )
            val heart = Path().apply {
                val hx = c.x
                val hy = neckY + 0.18f * r
                val hs = 0.16f * r
                moveTo(hx, hy + hs * 0.8f)
                cubicTo(hx - hs * 1.3f, hy, hx - hs * 1.1f, hy - hs, hx, hy - hs * 0.3f)
                cubicTo(hx + hs * 1.1f, hy - hs, hx + hs * 1.3f, hy, hx, hy + hs * 0.8f)
                close()
            }
            drawPath(heart, Color(0xFFE11D48))
            drawPath(heart, Color(0xFFFDE047), style = Stroke(width = 0.035f * r))
        }

        "HOLI" -> {
            // Festive bandana splashed with vibrant Gulal colors + cheek color smudges
            val bandana = Path().apply {
                moveTo(c.x - 0.75f * r, neckY - 0.06f * r)
                lineTo(c.x + 0.75f * r, neckY - 0.06f * r)
                lineTo(c.x, neckY + 0.46f * r)
                close()
            }
            drawPath(bandana, Color(0xFFFFFBEB))
            drawCircle(Color(0xFFEC4899).copy(alpha = 0.85f), radius = 0.13f * r, center = Offset(c.x - 0.22f * r, neckY + 0.08f * r))
            drawCircle(Color(0xFF06B6D4).copy(alpha = 0.85f), radius = 0.12f * r, center = Offset(c.x + 0.20f * r, neckY + 0.09f * r))
            drawCircle(Color(0xFFFACC15).copy(alpha = 0.90f), radius = 0.11f * r, center = Offset(c.x, neckY + 0.22f * r))
            // Soft gulal powder blush on both cheeks
            drawCircle(Color(0xFFEC4899).copy(alpha = 0.48f), radius = 0.19f * r, center = Offset(c.x - 0.62f * r, c.y + 0.22f * r))
            drawCircle(Color(0xFF06B6D4).copy(alpha = 0.48f), radius = 0.19f * r, center = Offset(c.x + 0.62f * r, c.y + 0.22f * r))
        }

        "ST_PATRICKS" -> {
            // Emerald green bow collar with gold shamrock
            drawRoundRect(
                color = Color(0xFF047857),
                topLeft = Offset(c.x - 0.68f * r, neckY - 0.06f * r),
                size = Size(1.36f * r, 0.22f * r),
                cornerRadius = corner
            )
            // Shamrock leaves
            val sc = Offset(c.x, neckY + 0.12f * r)
            drawCircle(Color(0xFF34D399), radius = 0.08f * r, center = sc + Offset(-0.07f * r, -0.03f * r))
            drawCircle(Color(0xFF34D399), radius = 0.08f * r, center = sc + Offset(0.07f * r, -0.03f * r))
            drawCircle(Color(0xFF34D399), radius = 0.08f * r, center = sc + Offset(0f, -0.11f * r))
            drawCircle(Color(0xFFFBBF24), radius = 0.04f * r, center = sc + Offset(0f, -0.04f * r))
        }

        "EASTER" -> {
            // Pastel lavender & mint spring ribbon bow
            val bowLeft = Path().apply {
                moveTo(c.x, neckY + 0.08f * r)
                lineTo(c.x - 0.42f * r, neckY - 0.10f * r)
                lineTo(c.x - 0.42f * r, neckY + 0.26f * r)
                close()
            }
            val bowRight = Path().apply {
                moveTo(c.x, neckY + 0.08f * r)
                lineTo(c.x + 0.42f * r, neckY - 0.10f * r)
                lineTo(c.x + 0.42f * r, neckY + 0.26f * r)
                close()
            }
            drawPath(bowLeft, Color(0xFFC084FC))
            drawPath(bowRight, Color(0xFFC084FC))
            drawOval(
                color = Color(0xFF6EE7B7),
                topLeft = Offset(c.x - 0.11f * r, neckY - 0.04f * r),
                size = Size(0.22f * r, 0.26f * r)
            )
        }

        "EID" -> {
            // Ornate emerald & gold brocade collar sash with crescent & star medallion
            drawRoundRect(
                color = Color(0xFF065F46),
                topLeft = Offset(c.x - 0.74f * r, neckY - 0.08f * r),
                size = Size(1.48f * r, 0.26f * r),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(c.x - 0.74f * r, neckY - 0.08f * r),
                size = Size(1.48f * r, 0.26f * r),
                cornerRadius = corner,
                style = Stroke(width = 0.055f * r)
            )
            drawCircle(Color(0xFFFBBF24), radius = 0.13f * r, center = Offset(c.x, neckY + 0.14f * r))
            drawCircle(Color(0xFF065F46), radius = 0.09f * r, center = Offset(c.x + 0.04f * r, neckY + 0.12f * r))
        }

        "THANKSGIVING" -> {
            // Warm amber, rust & gold harvest knit scarf
            drawRoundRect(
                color = Color(0xFFD97706),
                topLeft = Offset(c.x - 0.76f * r, neckY - 0.10f * r),
                size = Size(1.52f * r, 0.28f * r),
                cornerRadius = corner
            )
            for (i in -2..2) {
                val sx = c.x + i * 0.25f * r
                drawLine(
                    color = Color(0xFF7C2D12),
                    start = Offset(sx, neckY - 0.08f * r),
                    end = Offset(sx, neckY + 0.16f * r),
                    strokeWidth = 0.065f * r,
                    cap = StrokeCap.Round
                )
            }
            drawRoundRect(
                color = Color(0xFFB45309),
                topLeft = Offset(c.x - 0.42f * r, neckY + 0.08f * r),
                size = Size(0.26f * r, 0.44f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.07f * r)
            )
        }

        "HANUKKAH" -> {
            // Royal blue & silver-white winter scarf with silver star charm
            drawRoundRect(
                color = Color(0xFF1D4ED8),
                topLeft = Offset(c.x - 0.76f * r, neckY - 0.10f * r),
                size = Size(1.52f * r, 0.28f * r),
                cornerRadius = corner
            )
            for (i in -2..2) {
                val sx = c.x + i * 0.25f * r
                drawLine(
                    color = Color(0xFFE2E8F0),
                    start = Offset(sx, neckY - 0.08f * r),
                    end = Offset(sx, neckY + 0.16f * r),
                    strokeWidth = 0.06f * r,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(Color(0xFFF8FAFC), radius = 0.11f * r, center = Offset(c.x, neckY + 0.14f * r))
            drawCircle(Color(0xFF38BDF8), radius = 0.06f * r, center = Offset(c.x, neckY + 0.14f * r))
        }

        else -> { // PARTY (New Year / Birthday)
            // Dapper festive magenta-and-gold bowtie at the throat
            val bow = Path().apply {
                moveTo(c.x, neckY + 0.08f * r)
                lineTo(c.x - 0.44f * r, neckY - 0.12f * r)
                lineTo(c.x - 0.44f * r, neckY + 0.28f * r)
                close()
                moveTo(c.x, neckY + 0.08f * r)
                lineTo(c.x + 0.44f * r, neckY - 0.12f * r)
                lineTo(c.x + 0.44f * r, neckY + 0.28f * r)
                close()
            }
            drawPath(bow, Color(0xFFFF5A8A))
            drawPath(bow, Color(0xFFFFD166), style = Stroke(width = 0.045f * r))
            drawCircle(Color(0xFFFFD166), radius = 0.11f * r, center = Offset(c.x, neckY + 0.08f * r))
        }
    }
}

/** Festival headwear sitting between the ears (Santa hat, Diwali Mukut, Witch hat, Party crown, etc.). */
internal fun DrawScope.drawCatHat(kind: String, c: Offset, r: Float) {
    val baseY = c.y - 0.72f * r
    when (kind.uppercase()) {
        "DIWALI" -> {
            // Forehead festive Tilak / Tikka between the eyes
            val tilakY = c.y - 0.42f * r
            drawOval(
                color = Color(0xFFE11D48),
                topLeft = Offset(c.x - 0.055f * r, tilakY - 0.12f * r),
                size = Size(0.11f * r, 0.22f * r)
            )
            drawCircle(Color(0xFFFFD166), radius = 0.042f * r, center = Offset(c.x, tilakY + 0.11f * r))

            // Royal golden & crimson Diwali Mukut / Pagdi crown
            val crown = Path().apply {
                moveTo(c.x - 0.56f * r, baseY + 0.04f * r)
                lineTo(c.x - 0.46f * r, c.y - 1.38f * r)
                lineTo(c.x - 0.18f * r, c.y - 1.18f * r)
                lineTo(c.x, c.y - 1.72f * r)
                lineTo(c.x + 0.18f * r, c.y - 1.18f * r)
                lineTo(c.x + 0.46f * r, c.y - 1.38f * r)
                lineTo(c.x + 0.56f * r, baseY + 0.04f * r)
                close()
            }
            drawPath(
                path = crown,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFE066), Color(0xFFF59E0B), Color(0xFFB45309)),
                    startY = c.y - 1.72f * r,
                    endY = baseY
                )
            )
            // Crimson velvet base band
            drawRoundRect(
                color = Color(0xFFB91C1C),
                topLeft = Offset(c.x - 0.60f * r, baseY - 0.10f * r),
                size = Size(1.20f * r, 0.22f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.10f * r)
            )
            drawRoundRect(
                color = Color(0xFFFFD166),
                topLeft = Offset(c.x - 0.60f * r, baseY - 0.10f * r),
                size = Size(1.20f * r, 0.22f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.10f * r),
                style = Stroke(width = 0.05f * r)
            )
            // Center ruby & glowing aura
            drawCircle(Color(0xFFFFD166).copy(alpha = 0.45f), radius = 0.22f * r, center = Offset(c.x, c.y - 1.22f * r))
            drawCircle(Color(0xFFE11D48), radius = 0.11f * r, center = Offset(c.x, c.y - 1.22f * r))
            drawCircle(Color(0xFFFFFBEB), radius = 0.06f * r, center = Offset(c.x, c.y - 1.74f * r))
        }

        "SANTA" -> {
            val hat = Path().apply {
                moveTo(c.x - 0.55f * r, baseY)
                cubicTo(c.x - 0.4f * r, c.y - 1.5f * r, c.x + 0.5f * r, c.y - 1.7f * r, c.x + 0.95f * r, c.y - 1.2f * r)
                lineTo(c.x + 0.55f * r, baseY)
                close()
            }
            drawPath(hat, Color(0xFFD62C2C))
            drawRoundRect(
                Color(0xFFF7F3EC), topLeft = Offset(c.x - 0.62f * r, baseY - 0.12f * r), size = Size(1.24f * r, 0.26f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.13f * r)
            )
            // Festive holly leaves & red berries on the left side of the Santa hat brim
            val hollyCenter = Offset(c.x - 0.36f * r, baseY - 0.02f * r)
            drawOval(
                color = Color(0xFF15803D),
                topLeft = Offset(hollyCenter.x - 0.16f * r, hollyCenter.y - 0.08f * r),
                size = Size(0.16f * r, 0.09f * r)
            )
            drawOval(
                color = Color(0xFF16A34A),
                topLeft = Offset(hollyCenter.x, hollyCenter.y - 0.08f * r),
                size = Size(0.16f * r, 0.09f * r)
            )
            drawCircle(Color(0xFFDC2626), radius = 0.038f * r, center = hollyCenter)
            drawCircle(Color(0xFFEF4444), radius = 0.032f * r, center = hollyCenter + Offset(-0.04f * r, 0.03f * r))
            drawCircle(Color(0xFFEF4444), radius = 0.032f * r, center = hollyCenter + Offset(0.04f * r, 0.03f * r))
            // Fluffy white pom-pom at hat tip
            drawCircle(Color(0xFFF7F3EC), radius = 0.16f * r, center = Offset(c.x + 0.97f * r, c.y - 1.18f * r))
        }

        "WITCH" -> {
            drawOval(Color(0xFF2B1E3C), topLeft = Offset(c.x - 0.85f * r, baseY - 0.1f * r), size = Size(1.7f * r, 0.28f * r))
            val tip = Offset(c.x + 0.24f * r, c.y - 1.82f * r)
            val cone = Path().apply {
                moveTo(c.x - 0.45f * r, baseY)
                quadraticTo(c.x - 0.10f * r, c.y - 1.65f * r, tip.x, tip.y)
                lineTo(c.x + 0.45f * r, baseY)
                close()
            }
            drawPath(cone, Color(0xFF3A2852))
            drawLine(Color(0xFFF2A623), Offset(c.x - 0.38f * r, baseY - 0.12f * r), Offset(c.x + 0.38f * r, baseY - 0.12f * r), 0.09f * r)
            // Gold buckle on witch hat
            drawRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(c.x - 0.10f * r, baseY - 0.20f * r),
                size = Size(0.20f * r, 0.15f * r),
                style = Stroke(width = 0.04f * r)
            )
            // Spooky dangling mini-spider on a silk thread from the witch hat tip
            val spiderPos = Offset(tip.x + 0.22f * r, tip.y + 0.42f * r)
            drawLine(
                color = Color.White.copy(alpha = 0.65f),
                start = tip,
                end = spiderPos,
                strokeWidth = 0.02f * r
            )
            drawCircle(Color(0xFF18181B), radius = 0.075f * r, center = spiderPos)
            drawCircle(Color(0xFFA855F7), radius = 0.022f * r, center = spiderPos + Offset(-0.025f * r, 0.01f * r))
            drawCircle(Color(0xFFA855F7), radius = 0.022f * r, center = spiderPos + Offset(0.025f * r, 0.01f * r))
        }

        "LUNAR_NEW_YEAR" -> {
            // Traditional crimson & gold silk Mandarin / Lion Dance cap
            val dome = Path().apply {
                moveTo(c.x - 0.56f * r, baseY)
                cubicTo(c.x - 0.52f * r, c.y - 1.42f * r, c.x + 0.52f * r, c.y - 1.42f * r, c.x + 0.56f * r, baseY)
                close()
            }
            drawPath(dome, Color(0xFFDC2626))
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(c.x - 0.58f * r, baseY - 0.10f * r),
                size = Size(1.16f * r, 0.18f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.08f * r)
            )
            // Golden top knot button
            drawCircle(Color(0xFFFBBF24), radius = 0.12f * r, center = Offset(c.x, c.y - 1.32f * r))
        }

        "VALENTINES" -> {
            // Floating glowing Cupid heart crown
            drawArc(
                color = Color(0xFFFBBF24),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(c.x - 0.48f * r, baseY - 0.18f * r),
                size = Size(0.96f * r, 0.36f * r),
                style = Stroke(width = 0.06f * r)
            )
            val hc = Offset(c.x, c.y - 1.35f * r)
            val hs = 0.22f * r
            val heart = Path().apply {
                moveTo(hc.x, hc.y + hs * 0.8f)
                cubicTo(hc.x - hs * 1.3f, hc.y, hc.x - hs * 1.1f, hc.y - hs, hc.x, hc.y - hs * 0.3f)
                cubicTo(hc.x + hs * 1.1f, hc.y - hs, hc.x + hs * 1.3f, hc.y, hc.x, hc.y + hs * 0.8f)
                close()
            }
            drawPath(heart, Color(0xFFFB7185))
            drawPath(heart, Color(0xFFFDE047), style = Stroke(width = 0.04f * r))
        }

        "HOLI" -> {
            // White festive cap splashed with vibrant Gulal bursts
            val cap = Path().apply {
                moveTo(c.x - 0.52f * r, baseY)
                cubicTo(c.x - 0.35f * r, c.y - 1.35f * r, c.x + 0.35f * r, c.y - 1.35f * r, c.x + 0.52f * r, baseY)
                close()
            }
            drawPath(cap, Color(0xFFFFFBEB))
            clipPath(cap) {
                drawCircle(Color(0xFFEC4899), radius = 0.20f * r, center = Offset(c.x - 0.18f * r, c.y - 0.95f * r))
                drawCircle(Color(0xFF06B6D4), radius = 0.18f * r, center = Offset(c.x + 0.20f * r, c.y - 0.92f * r))
                drawCircle(Color(0xFFFACC15), radius = 0.16f * r, center = Offset(c.x, c.y - 1.12f * r))
                drawCircle(Color(0xFF10B981), radius = 0.14f * r, center = Offset(c.x + 0.05f * r, baseY - 0.05f * r))
            }
        }

        "ST_PATRICKS" -> {
            // Emerald Leprechaun top hat with gold buckle
            drawOval(Color(0xFF047857), topLeft = Offset(c.x - 0.72f * r, baseY - 0.10f * r), size = Size(1.44f * r, 0.24f * r))
            drawRoundRect(
                color = Color(0xFF059669),
                topLeft = Offset(c.x - 0.44f * r, c.y - 1.58f * r),
                size = Size(0.88f * r, 0.88f * r),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(0.10f * r)
            )
            drawRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(c.x - 0.44f * r, baseY - 0.22f * r),
                size = Size(0.88f * r, 0.16f * r)
            )
            drawRect(
                color = Color(0xFFFACC15),
                topLeft = Offset(c.x - 0.11f * r, baseY - 0.24f * r),
                size = Size(0.22f * r, 0.20f * r),
                style = Stroke(width = 0.045f * r)
            )
        }

        "EASTER" -> {
            // Upright pastel white-and-pink Bunny Ears headband
            for (side in floatArrayOf(-1f, 1f)) {
                val ex = c.x + side * 0.25f * r
                drawOval(
                    color = Color(0xFFF8FAFC),
                    topLeft = Offset(ex - 0.15f * r, c.y - 1.82f * r),
                    size = Size(0.30f * r, 1.05f * r)
                )
                drawOval(
                    color = Color(0xFFF9A8D4),
                    topLeft = Offset(ex - 0.08f * r, c.y - 1.66f * r),
                    size = Size(0.16f * r, 0.74f * r)
                )
            }
        }

        "EID" -> {
            // Emerald & gold festive crown topped with a glowing golden crescent moon & star
            val cap = Path().apply {
                moveTo(c.x - 0.50f * r, baseY)
                lineTo(c.x - 0.40f * r, c.y - 1.28f * r)
                lineTo(c.x + 0.40f * r, c.y - 1.28f * r)
                lineTo(c.x + 0.50f * r, baseY)
                close()
            }
            drawPath(cap, Color(0xFF065F46))
            drawPath(cap, Color(0xFFFBBF24), style = Stroke(width = 0.055f * r))
            // Crescent moon on top
            val mc = Offset(c.x, c.y - 1.50f * r)
            drawCircle(Color(0xFFFDE047), radius = 0.16f * r, center = mc)
            drawCircle(Color(0xFF0B131E), radius = 0.12f * r, center = mc + Offset(0.06f * r, -0.03f * r))
        }

        "THANKSGIVING" -> {
            // Classic harvest pilgrim hat with brass buckle
            drawOval(Color(0xFF451A03), topLeft = Offset(c.x - 0.76f * r, baseY - 0.10f * r), size = Size(1.52f * r, 0.24f * r))
            val crown = Path().apply {
                moveTo(c.x - 0.46f * r, baseY)
                lineTo(c.x - 0.34f * r, c.y - 1.52f * r)
                lineTo(c.x + 0.34f * r, c.y - 1.52f * r)
                lineTo(c.x + 0.46f * r, baseY)
                close()
            }
            drawPath(crown, Color(0xFF78350F))
            drawLine(Color(0xFFD97706), Offset(c.x - 0.43f * r, baseY - 0.12f * r), Offset(c.x + 0.43f * r, baseY - 0.12f * r), 0.11f * r)
            drawRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(c.x - 0.11f * r, baseY - 0.22f * r),
                size = Size(0.22f * r, 0.18f * r),
                style = Stroke(width = 0.045f * r)
            )
        }

        "HANUKKAH" -> {
            // Royal blue & silver embroidered kippah
            val dome = Path().apply {
                moveTo(c.x - 0.48f * r, baseY)
                cubicTo(c.x - 0.40f * r, c.y - 1.18f * r, c.x + 0.40f * r, c.y - 1.18f * r, c.x + 0.48f * r, baseY)
                close()
            }
            drawPath(dome, Color(0xFF1D4ED8))
            drawPath(dome, Color(0xFFE2E8F0), style = Stroke(width = 0.055f * r))
            drawCircle(Color(0xFF38BDF8), radius = 0.07f * r, center = Offset(c.x, c.y - 0.94f * r))
        }

        else -> { // PARTY
            val cone = Path().apply {
                moveTo(c.x - 0.42f * r, baseY)
                lineTo(c.x + 0.05f * r, c.y - 1.75f * r)
                lineTo(c.x + 0.42f * r, baseY)
                close()
            }
            drawPath(cone, Color(0xFF7B61FF))
            clipPath(cone) {
                for (k in 0..3) {
                    val y = baseY - k * 0.28f * r
                    drawLine(Color(0xFFFFD166), Offset(c.x - 0.6f * r, y), Offset(c.x + 0.6f * r, y - 0.2f * r), 0.08f * r)
                }
            }
            drawCircle(Color(0xFFFF5A8A), radius = 0.13f * r, center = Offset(c.x + 0.05f * r, c.y - 1.78f * r))
        }
    }
}

/** Wellness scenes: the companion "does it first" so the reminder feels friendly. */
private fun DrawScope.drawWellnessCue(cue: String, u: Float, t: Float, blink: Float, accent: Color) {
    when (cue) {
        "WATER" -> {
            val sip = (sin(t * 1.6f) + 1f) / 2f
            val paw = Offset(14f * u, (-30f - sip * 3f) * u)
            drawSittingCat(
                u = u, t = t, eyeOpen = 0.55f * (1f - blink), pupil = 0.3f, gx = 0.4f, gy = 0.5f,
                headTilt = 6f + sip * 4f, nearPawTarget = paw, tailSwish = 5f, tailFreq = 1f
            )
            // Little glass of water held to the mouth
            val cup = Path().apply {
                moveTo(paw.x - 2.6f * u, paw.y - 6.5f * u); lineTo(paw.x + 2.6f * u, paw.y - 6.5f * u)
                lineTo(paw.x + 2f * u, paw.y + 1f * u); lineTo(paw.x - 2f * u, paw.y + 1f * u); close()
            }
            drawPath(cup, Color(0xFFBFE3F7).copy(alpha = 0.45f))
            clipPath(cup) {
                drawRect(Color(0xFF4FA3E0).copy(alpha = 0.75f), topLeft = Offset(paw.x - 3f * u, paw.y - 3.5f * u), size = Size(6f * u, 5f * u))
            }
            drawPath(cup, Color.White.copy(alpha = 0.7f), style = Stroke(0.4f * u))
        }
        "STRETCH" -> {
            val reach = (sin(t * 0.9f) + 1f) / 2f
            drawStandingCat(
                u = u, t = t, gaitPhase = 0f, walk = 0f,
                legLen = (12f + reach) * u, frontDrop = (6.5f - reach) * u,
                headOffset = Offset(0f, 3f * u), eyeOpen = 0.25f, pupil = 0.3f, gx = 0f, gy = 0f,
                headTilt = -6f, mouthOpen = reach * 0.6f,
                tailStart = 245f, tailCurl = 6f, tailSwish = 6f, tailFreq = 1f
            )
        }
        "EYE_REST" -> {
            drawCueWindow(Offset(26f * u, -60f * u), u, t)
            drawSittingCat(
                u = u, t = t, eyeOpen = 0.9f * (1f - blink), pupil = 0.25f, gx = 1f, gy = -0.7f,
                headTilt = -10f, tailSwish = 4f, tailFreq = 0.8f
            )
        }
        "BREATHE" -> {
            val breath = (sin(t * (2f * PI.toFloat() / 8f)) + 1f) / 2f // 8 s cycle
            drawCircle(accent.copy(alpha = 0.12f + 0.12f * breath), radius = (24f + 8f * breath) * u, center = Offset(4f * u, -28f * u))
            drawCircle(accent.copy(alpha = 0.5f), radius = (24f + 8f * breath) * u, center = Offset(4f * u, -28f * u), style = Stroke(0.6f * u))
            withTransform({ scale(1f + 0.04f * breath, 1f + 0.06f * breath, pivot = Offset(0f, 0f)) }) {
                drawSittingCat(
                    u = u, t = t, eyeOpen = 0.12f, pupil = 0.3f, gx = 0f, gy = 0f,
                    headTilt = 0f, tailSwish = 2f, tailFreq = 0.5f
                )
            }
        }
        "WALK" -> {
            drawCircle(Color(0xFFFFD27A).copy(alpha = 0.85f), radius = 5f * u, center = Offset(34f * u, -58f * u))
            drawStandingCat(
                u = u, t = t, gaitPhase = t * 7f, walk = 1f, legLen = 15f * u,
                eyeOpen = 1f - blink, pupil = 0.25f, gx = 0.8f, gy = -0.2f,
                tailStart = 205f, tailCurl = 13f, tailSwish = 8f, tailFreq = 2f
            )
        }
        "END_OF_DAY" -> {
            // Little bag packed and ready
            drawRoundRect(Color(0xFF8A5A33), topLeft = Offset(19f * u, -10f * u), size = Size(14f * u, 10f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u))
            drawArc(Color(0xFF6B4426), 180f, 180f, false, topLeft = Offset(22f * u, -14f * u), size = Size(8f * u, 8f * u), style = Stroke(1.2f * u))
            drawSittingCat(
                u = u, t = t, eyeOpen = 1f - blink, pupil = 0.3f, gx = 0.6f, gy = 0.3f,
                headTilt = 8f, mouthOpen = max(0f, sin(t * 2f) - 0.7f) * 2f, tailSwish = 10f, tailFreq = 2f
            )
        }
        "TOP3" -> {
            // Sticky note with three lines
            drawRect(Color(0xFFFFE27A), topLeft = Offset(18f * u, -22f * u), size = Size(14f * u, 14f * u))
            for (k in 0..2) {
                drawLine(Color(0xFFB08A2E), Offset(20.5f * u, (-18.5f + k * 4f) * u), Offset(29.5f * u, (-18.5f + k * 4f) * u), 0.6f * u)
            }
            drawSittingCat(
                u = u, t = t, eyeOpen = 1f - blink, pupil = 0.35f, gx = 0.8f, gy = 0.5f,
                headTilt = 10f, nearPawTarget = Offset(17f * u, -15f * u), tailSwish = 7f, tailFreq = 1.4f
            )
        }
    }
}

private fun DrawScope.drawCueWindow(topLeft: Offset, u: Float, t: Float) {
    val w = 20f * u
    val h = 17f * u
    drawRect(Color(0xFF8EC9F0).copy(alpha = 0.35f), topLeft = topLeft, size = Size(w, h))
    drawCircle(Color(0xFFFFE3A3).copy(alpha = 0.7f), radius = 2.6f * u, center = topLeft + Offset(w * 0.72f, h * 0.32f))
    drawOval(Color.White.copy(alpha = 0.55f), topLeft = topLeft + Offset(w * 0.1f + sin(t * 0.3f) * u, h * 0.55f), size = Size(7f * u, 2.5f * u))
    drawRect(Color(0xFFD9D2C5), topLeft = topLeft, size = Size(w, h), style = Stroke(1f * u))
    drawLine(Color(0xFFD9D2C5), topLeft + Offset(w / 2f, 0f), topLeft + Offset(w / 2f, h), 0.8f * u)
    drawLine(Color(0xFFD9D2C5), topLeft + Offset(0f, h / 2f), topLeft + Offset(w, h / 2f), 0.8f * u)
}

/** Tiny red "do not disturb" sign on a stand, shown during Focus sessions. */
private fun DrawScope.drawDoNotDisturbSign(base: Offset, u: Float) {
    drawLine(Color(0xFF8A8F98), base, base + Offset(0f, -12f * u), 0.9f * u)
    val c = base + Offset(0f, -15f * u)
    drawCircle(Color(0xFFD64545), radius = 4.2f * u, center = c)
    drawLine(Color.White, c + Offset(-2.4f * u, 0f), c + Offset(2.4f * u, 0f), 1.3f * u, StrokeCap.Round)
}

private fun DrawScope.drawCatEar(c: Offset, r: Float, side: Float, rotDeg: Float) {
    val baseIn = Offset(c.x + side * 0.18f * r, c.y - 0.84f * r)
    val baseOut = Offset(c.x + side * 0.92f * r, c.y - 0.4f * r)
    val tip = Offset(c.x + side * 0.8f * r, c.y - 1.36f * r)
    val pivot = Offset((baseIn.x + baseOut.x) / 2f, (baseIn.y + baseOut.y) / 2f)
    withTransform({ rotate(rotDeg * side, pivot = pivot) }) {
        val ear = Path().apply {
            moveTo(baseIn.x, baseIn.y)
            cubicTo(baseIn.x + (tip.x - baseIn.x) * 0.35f, baseIn.y - 0.3f * r, tip.x - side * 0.1f * r, tip.y + 0.06f * r, tip.x, tip.y)
            cubicTo(tip.x + side * 0.07f * r, tip.y + 0.12f * r, baseOut.x + side * 0.06f * r, baseOut.y - 0.35f * r, baseOut.x, baseOut.y)
            close()
        }
        drawPath(
            ear,
            if (activeMarkings.darkPoints) Brush.verticalGradient(listOf(CatPoint, CatPoint), startY = tip.y, endY = baseOut.y)
            else Brush.verticalGradient(listOf(CatDark, CatBase), startY = tip.y, endY = baseOut.y)
        )
        val centroid = Offset((baseIn.x + baseOut.x + tip.x) / 3f, (baseIn.y + baseOut.y + tip.y) / 3f + 0.06f * r)
        fun shrink(p: Offset) = centroid + (p - centroid) * 0.58f
        val i0 = shrink(baseIn)
        val i1 = shrink(tip)
        val i2 = shrink(baseOut)
        val inner = Path().apply {
            moveTo(i0.x, i0.y)
            cubicTo(i0.x + (i1.x - i0.x) * 0.4f, i0.y - 0.2f * r, i1.x, i1.y + 0.04f * r, i1.x, i1.y)
            cubicTo(i1.x, i1.y + 0.08f * r, i2.x, i2.y - 0.2f * r, i2.x, i2.y)
            close()
        }
        drawPath(inner, Brush.verticalGradient(listOf(CatInnerEar.copy(alpha = 0.55f), CatInnerEar), startY = i1.y, endY = i2.y))
        // Ear fur tufts
        for (k in 0..2) {
            val s = i0 + (i2 - i0) * (0.25f + k * 0.25f)
            drawLine(CatCream.copy(alpha = 0.8f), s, s + (i1 - s) * 0.55f, 0.035f * r, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawCatEye(
    e: Offset, r: Float, open: Float, pupil: Float, gx: Float, gy: Float, side: Float
) {
    val w = 0.27f * r
    val h = 0.215f * r * (open * activeEyeScale).coerceIn(0f, 1.25f)
    if (h < 0.035f * r) {
        // Closed, content eye
        drawArc(
            CatOutline, startAngle = 15f, sweepAngle = 150f, useCenter = false,
            topLeft = Offset(e.x - w, e.y - 0.45f * w), size = Size(2f * w, 0.9f * w),
            style = Stroke(0.055f * r, cap = StrokeCap.Round)
        )
        return
    }
    // Almond shape, outer corner slightly raised
    val outerX = e.x + side * w
    val innerX = e.x - side * w
    val outerY = e.y - 0.05f * r
    val innerY = e.y + 0.03f * r
    val eye = Path().apply {
        moveTo(innerX, innerY)
        cubicTo(innerX + side * 0.3f * w, e.y - h * 1.25f, outerX - side * 0.3f * w, e.y - h * 1.3f, outerX, outerY)
        cubicTo(outerX - side * 0.25f * w, e.y + h * 1.15f, innerX + side * 0.3f * w, e.y + h * 1.1f, innerX, innerY)
        close()
    }
    drawPath(
        eye,
        Brush.radialGradient(
            listOf(CatIrisLight, CatIris, CatIrisEdge),
            center = Offset(e.x, e.y + 0.02f * r), radius = w * 1.15f
        )
    )
    clipPath(eye) {
        val px = e.x + gx * 0.09f * r
        val py = e.y + gy * 0.05f * r
        // Iris fibres radiating from the pupil
        for (k in 0 until 14) {
            val a = k * (2f * PI.toFloat() / 14f)
            drawLine(
                CatIrisEdge.copy(alpha = 0.28f),
                Offset(px + cos(a) * 0.06f * r, py + sin(a) * 0.06f * r),
                Offset(px + cos(a) * 0.26f * r, py + sin(a) * 0.26f * r),
                0.018f * r, StrokeCap.Round
            )
        }
        // The scene's light reflected in the lower iris
        drawOval(
            Brush.verticalGradient(listOf(Color.Transparent, activeRim.copy(alpha = 0.45f)), e.y, e.y + h),
            topLeft = Offset(e.x - w, e.y), size = Size(2f * w, h * 1.2f)
        )
        val pupilW = 2f * w * pupil.coerceIn(0.12f, 0.9f)
        val pupilH = 2.6f * h + 0.1f * r
        drawOval(CatPupil, topLeft = Offset(px - pupilW / 2f, py - pupilH / 2f), size = Size(pupilW, pupilH))
        // Upper-lid shadow gives depth
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.4f), Color.Transparent),
                startY = e.y - h * 1.3f, endY = e.y - h * 0.3f
            ),
            topLeft = Offset(e.x - w * 1.1f, e.y - h * 1.4f),
            size = Size(w * 2.2f, h * 1.2f)
        )
        // Catchlights: a soft window reflection plus a crisp point
        drawOval(
            Color.White.copy(alpha = 0.28f),
            topLeft = Offset(px - 0.16f * r, py - h * 0.85f), size = Size(0.17f * r, 0.1f * r)
        )
        drawCircle(Color.White.copy(alpha = 0.95f), radius = 0.055f * r, center = Offset(px - 0.07f * r, py - h * 0.42f))
        drawCircle(Color.White.copy(alpha = 0.55f), radius = 0.024f * r, center = Offset(px + 0.07f * r, py + h * 0.42f))
    }
    drawPath(eye, CatOutline, style = Stroke(0.06f * r, join = StrokeJoin.Round))
    // Thicker upper lid line, like real cat eyeliner
    drawArc(
        CatOutline, startAngle = 200f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(e.x - w, e.y - h * 1.15f), size = Size(2f * w, h * 2.1f),
        style = Stroke(0.07f * r, cap = StrokeCap.Round)
    )
}

// ---------------------------------------------------------------------------------------------
// Props and effects
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawFoodBowl(u: Float, t: Float) {
    val bowl = Path().apply {
        moveTo(25f * u, -6.5f * u)
        lineTo(46f * u, -6.5f * u)
        cubicTo(45f * u, -2f * u, 43f * u, 0f, 40f * u, 0f)
        lineTo(31f * u, 0f)
        cubicTo(28f * u, 0f, 26f * u, -2f * u, 25f * u, -6.5f * u)
        close()
    }
    // Kibble peeking over the rim
    for (k in 0..5) {
        drawCircle(
            Color(0xFF8B5A2B), radius = 1.1f * u,
            center = Offset((28f + k * 2.8f) * u, (-7.2f + (k % 2) * 0.6f) * u)
        )
    }
    drawPath(bowl, Brush.verticalGradient(listOf(Color(0xFF4C8FD6), Color(0xFF1F4F86)), startY = -6.5f * u, endY = 0f))
    drawOval(Color(0xFF8CC3F2), topLeft = Offset(25f * u, -7.6f * u), size = Size(21f * u, 2.2f * u), style = Stroke(0.8f * u))
    drawLine(Color.White.copy(alpha = 0.35f), Offset(28f * u, -5f * u), Offset(30f * u, -2f * u), 0.9f * u, StrokeCap.Round)
}

private fun DrawScope.drawYarnBall(u: Float, t: Float, kick: Float, accent: Color) {
    val roll = sin(kick * PI.toFloat()) * 7f * u
    val c = Offset(40f * u + roll, -5f * u)
    val r = 5f * u
    // Loose thread
    drawLine(accent.copy(alpha = 0.8f), c + Offset(-r * 0.6f, r * 0.7f), Offset(c.x - 9f * u, -0.4f * u), 0.6f * u, StrokeCap.Round)
    drawCircle(
        Brush.radialGradient(listOf(lerp(accent, Color.White, 0.35f), accent, lerp(accent, Color.Black, 0.35f)), center = c - Offset(r * 0.3f, r * 0.3f), radius = r * 1.4f),
        radius = r, center = c
    )
    val spin = t * 3f + roll / u
    for (k in 0..3) {
        val a = spin + k * 0.8f
        drawArc(
            lerp(accent, Color.Black, 0.3f).copy(alpha = 0.7f),
            startAngle = a * 57.3f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(c.x - r * (0.4f + k * 0.15f), c.y - r * (0.9f - k * 0.1f)),
            size = Size(r * (0.8f + k * 0.3f), r * (1.8f - k * 0.2f)),
            style = Stroke(0.45f * u)
        )
    }
}

private fun DrawScope.drawLaptop(u: Float, t: Float, accent: Color) {
    // Screen
    drawRoundRect(
        color = Color(0xFF1C2330),
        topLeft = Offset(20f * u, -19f * u), size = Size(17f * u, 12f * u),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.2f * u)
    )
    drawRect(accent.copy(alpha = 0.22f), topLeft = Offset(21f * u, -18f * u), size = Size(15f * u, 10f * u))
    for (k in 0..3) {
        val lw = (5f + ((k * 37 + (t * 2f).toInt() * 13) % 8)) * u
        drawLine(accent.copy(alpha = 0.85f), Offset(22.5f * u, (-16.5f + k * 2.3f) * u), Offset(22.5f * u + lw, (-16.5f + k * 2.3f) * u), 0.7f * u, StrokeCap.Round)
    }
    // Keyboard base
    val base = Path().apply {
        moveTo(18f * u, -7f * u); lineTo(39f * u, -7f * u); lineTo(42f * u, -1.5f * u); lineTo(15f * u, -1.5f * u); close()
    }
    drawPath(base, Brush.verticalGradient(listOf(Color(0xFF3A4556), Color(0xFF232B38)), startY = -7f * u, endY = -1.5f * u))
    for (k in 0..4) {
        drawLine(Color(0xFF55627A), Offset((19.5f + k * 4f) * u, -5f * u), Offset((21.5f + k * 4f) * u, -5f * u), 0.7f * u, StrokeCap.Round)
    }
}

private fun DrawScope.drawHourglass(base: Offset, u: Float, progress: Float, accent: Color) {
    val top = base.y - 17f * u
    val bottom = base.y - 1f * u
    val mid = (top + bottom) / 2f
    val half = 4.5f * u
    val wood = Color(0xFF8A5A33)
    drawRoundRect(wood, topLeft = Offset(base.x - half - 1.5f * u, top - 1.5f * u), size = Size(2f * half + 3f * u, 1.6f * u))
    drawRoundRect(wood, topLeft = Offset(base.x - half - 1.5f * u, bottom - 0.2f * u), size = Size(2f * half + 3f * u, 1.6f * u))
    val glass = Path().apply {
        moveTo(base.x - half, top); lineTo(base.x + half, top); lineTo(base.x + 0.5f * u, mid)
        lineTo(base.x + half, bottom); lineTo(base.x - half, bottom); lineTo(base.x - 0.5f * u, mid); close()
    }
    drawPath(glass, Color.White.copy(alpha = 0.12f))
    clipPath(glass) {
        val p = progress.coerceIn(0f, 1f)
        val sand = lerp(Color(0xFFF2C66D), accent, 0.25f)
        drawRect(sand, topLeft = Offset(base.x - half, top + (mid - top) * p), size = Size(2f * half, (mid - top) * (1f - p)))
        drawRect(sand, topLeft = Offset(base.x - half, bottom - (bottom - mid) * p), size = Size(2f * half, (bottom - mid) * p))
        if (p < 0.98f) drawLine(sand, Offset(base.x, mid), Offset(base.x, bottom), 0.5f * u)
    }
    drawPath(glass, Color.White.copy(alpha = 0.45f), style = Stroke(0.5f * u))
}

private fun DrawScope.drawHeadset(c: Offset, r: Float, tilt: Float, accent: Color) {
    withTransform({ rotate(tilt, pivot = c) }) {
        drawArc(
            Color(0xFF2A2F38), startAngle = 200f, sweepAngle = 140f, useCenter = false,
            topLeft = Offset(c.x - 1.05f * r, c.y - 1.05f * r), size = Size(2.1f * r, 1.7f * r),
            style = Stroke(0.12f * r, cap = StrokeCap.Round)
        )
        for (side in floatArrayOf(-1f, 1f)) {
            drawCircle(Color(0xFF2A2F38), radius = 0.24f * r, center = Offset(c.x + side * 1.0f * r, c.y - 0.05f * r))
            drawCircle(accent, radius = 0.1f * r, center = Offset(c.x + side * 1.0f * r, c.y - 0.05f * r))
        }
        drawLine(Color(0xFF2A2F38), Offset(c.x + 1.0f * r, c.y + 0.1f * r), Offset(c.x + 0.42f * r, c.y + 0.62f * r), 0.06f * r, StrokeCap.Round)
        drawCircle(accent, radius = 0.07f * r, center = Offset(c.x + 0.42f * r, c.y + 0.62f * r))
    }
}

internal fun DrawScope.drawZzz(origin: Offset, u: Float, t: Float, count: Int) {
    for (k in 0 until count) {
        val prog = ((t * 0.3f) + k / count.toFloat()) % 1f
        val s = (1.3f + prog * 1.4f) * u
        val p = origin + Offset(prog * 9f * u, -prog * 15f * u)
        val alpha = (1f - prog) * 0.85f
        val z = Path().apply {
            moveTo(p.x - s, p.y - s); lineTo(p.x + s, p.y - s); lineTo(p.x - s, p.y + s); lineTo(p.x + s, p.y + s)
        }
        drawPath(z, Color.White.copy(alpha = alpha), style = Stroke(0.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawAlertBurst(c: Offset, u: Float, t: Float, accent: Color) {
    val pulse = 0.6f + abs(sin(t * 8f)) * 0.4f
    for (k in -1..1) {
        val a = (-90f + k * 28f) * (PI.toFloat() / 180f)
        val start = c + Offset(cos(a) * 4f * u, sin(a) * 4f * u)
        val end = c + Offset(cos(a) * (8f + pulse * 3f) * u, sin(a) * (8f + pulse * 3f) * u)
        drawLine(accent.copy(alpha = pulse), start, end, 1.2f * u, StrokeCap.Round)
    }
}

private fun DrawScope.drawFocusOrbs(center: Offset, u: Float, t: Float, accent: Color) {
    for (k in 0..2) {
        val a = t * 1.1f + k * (2f * PI.toFloat() / 3f)
        val p = center + Offset(cos(a) * 19f * u, sin(a) * 6f * u)
        val depth = (sin(a) + 1f) / 2f
        val r = (1.2f + depth * 0.9f) * u
        drawCircle(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.6f), Color.Transparent), center = p, radius = r * 3.5f),
            radius = r * 3.5f, center = p
        )
        drawCircle(Color.White.copy(alpha = 0.6f + depth * 0.4f), radius = r * 0.55f, center = p)
    }
}

/** Calico / tortie patches in the pet's second colour (only when the markings ask for them). */
private fun DrawScope.drawCalicoPatches(center: Offset, u: Float) {
    if (!activeMarkings.patches) return
    val c = activePalette.patch
    drawOval(c, topLeft = center + Offset(-14f * u, -9f * u), size = Size(13f * u, 9f * u))
    drawOval(c, topLeft = center + Offset(4f * u, -6f * u), size = Size(11f * u, 8f * u))
    drawOval(c.copy(alpha = 0.9f), topLeft = center + Offset(-4f * u, 2f * u), size = Size(8f * u, 6f * u))
}
