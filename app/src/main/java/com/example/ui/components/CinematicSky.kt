package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.weather.WeatherStationData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Live state of the sky, shared by the far layer ([CinematicSkyBackdrop]) and the layer in front
 * of the companion ([CinematicSkyForeground]). Everything here is read while drawing, so a new
 * frame redraws the canvases without recomposing them.
 */
@Stable
class WeatherScene internal constructor() {
    internal var sunAltitude by mutableFloatStateOf(30f)
    internal var dayFraction by mutableFloatStateOf(0.5f)
    internal var nightFraction by mutableFloatStateOf(0.5f)
    /** Lit part of the moon, 0 new .. 1 full. */
    internal var moonLit = 1f
    internal var cloud by mutableFloatStateOf(0f)
    internal var rain by mutableFloatStateOf(0f)
    internal var snow by mutableFloatStateOf(0f)
    internal var storm by mutableFloatStateOf(0f)
    internal var fog by mutableFloatStateOf(0f)
    internal var wind by mutableFloatStateOf(0.1f)

    internal var time by mutableFloatStateOf(0f)
    internal var driftFar = 0f
    internal var driftMid = 0f
    internal var driftNear = 0f

    /** Brightness of the current lightning flash, 0..1. */
    internal var flash by mutableFloatStateOf(0f)
    internal var boltSeed = 1
    internal var boltX = 0.3f

    internal var cloudsA by mutableStateOf<ImageBitmap?>(null)
    internal var cloudsB by mutableStateOf<ImageBitmap?>(null)
    internal var veil by mutableStateOf<ImageBitmap?>(null)
    internal var moon by mutableStateOf<ImageBitmap?>(null)
    internal var glow by mutableStateOf<ImageBitmap?>(null)
    internal var drop by mutableStateOf<ImageBitmap?>(null)

    internal val rainPts = FloatArray(4 * 220)
    internal val rainPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        strokeCap = android.graphics.Paint.Cap.ROUND
        style = android.graphics.Paint.Style.STROKE
    }

    internal val colors: SkyColors get() = skyColorsFor(sunAltitude, cloud, storm)
    internal val daylight: Float get() = daylightFor(sunAltitude)

    /** Light falling on the companion in this weather. */
    val companionLight: Color
        get() = lerp(companionLightFor(sunAltitude, cloud, storm), Color.White, flash * 0.8f)

    /** Colour of the light source, for floor glow and rim light. */
    val sourceColor: Color
        get() = lerp(lerp(Color(0xFFB9C8F2), Color(0xFFFFC58A), daylight), colors.horizon, 0.45f)
}

/**
 * Follows the live weather and the clock. Weather changes blend in over a few seconds.
 *
 * @param lowPower run at a lower frame rate (night, battery saver)
 * @param reducedMotion draw a still sky, with no lightning flashes
 */
@Composable
fun rememberWeatherScene(
    weather: WeatherStationData?,
    currentTimeMillis: Long,
    lowPower: Boolean,
    reducedMotion: Boolean
): WeatherScene {
    // Keep the last real reading if a refresh fails.
    var lastWeather by remember { mutableStateOf<WeatherStationData?>(null) }
    if (weather != null) lastWeather = weather
    val effective = weather ?: lastWeather
    val minute = currentTimeMillis / 60_000L
    val target = remember(effective, minute) { skyTargetFor(effective, minute * 60_000L) }

    val scene = remember { WeatherScene() }
    @Composable
    fun ease(v: Float) = animateFloatAsState(v, tween(3500, easing = FastOutSlowInEasing), label = "sky").value
    scene.sunAltitude = ease(target.sunAltitude)
    scene.cloud = ease(target.cloud)
    scene.rain = ease(target.rain)
    scene.snow = ease(target.snow)
    scene.storm = ease(target.storm)
    scene.fog = ease(target.fog)
    scene.wind = ease(target.wind)
    scene.dayFraction = target.dayFraction
    scene.nightFraction = target.nightFraction
    scene.moonLit = 0.5f - 0.5f * kotlin.math.cos(target.moonPhase * 2f * PI.toFloat())

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            scene.glow = SkyTextures.glow()
            scene.drop = SkyTextures.drop()
            scene.veil = SkyTextures.veil(11)
        }
    }
    val coverStep = (target.cloud * 5f).roundToInt()
    LaunchedEffect(coverStep) {
        withContext(Dispatchers.Default) {
            val a = SkyTextures.clouds(coverStep / 5f, 3)
            val b = SkyTextures.clouds((coverStep / 5f * 0.9f), 71)
            scene.cloudsA = a
            scene.cloudsB = b
        }
    }
    val moonStep = (target.moonPhase * 60f).roundToInt()
    LaunchedEffect(moonStep) {
        withContext(Dispatchers.Default) { scene.moon = SkyTextures.moon(moonStep / 60f) }
    }

    LaunchedEffect(reducedMotion, lowPower) {
        if (reducedMotion) {
            scene.flash = 0f
            return@LaunchedEffect
        }
        val rnd = Random(System.nanoTime())
        val step = if (lowPower) 1f / 15f else 1f / 30f
        var last = 0L
        var pending = 0f
        var nextFlash = 2.5f
        var flashAge = 10f
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) step else ((now - last) / 1e9f).coerceIn(0f, 0.25f)
                last = now
                pending += dt
                if (pending < step * 0.9f) return@withFrameNanos
                val d = pending
                pending = 0f
                val speed = 0.0016f + scene.wind * 0.022f
                scene.driftFar = (scene.driftFar + d * speed * 0.45f) % 1f
                scene.driftMid = (scene.driftMid + d * speed) % 1f
                scene.driftNear = (scene.driftNear + d * speed * 1.9f) % 1f
                if (scene.storm > 0.3f) {
                    nextFlash -= d
                    if (nextFlash <= 0f) {
                        nextFlash = 5f + rnd.nextFloat() * 9f
                        flashAge = 0f
                        scene.boltSeed = rnd.nextInt()
                        scene.boltX = 0.12f + rnd.nextFloat() * 0.76f
                    }
                }
                flashAge += d
                scene.flash = lightningEnvelope(flashAge) * scene.storm
                scene.time = (scene.time + d) % 3600f
            }
        }
    }
    return scene
}

/** One strike and one weaker return stroke, then an afterglow. Never more than two flashes. */
internal fun lightningEnvelope(age: Float): Float = when {
    age < 0f || age > 1.1f -> 0f
    age < 0.05f -> age / 0.05f
    age < 0.18f -> 1f - (age - 0.05f) / 0.13f * 0.75f
    age < 0.40f -> 0.25f
    age < 0.45f -> 0.25f + (age - 0.40f) / 0.05f * 0.4f
    else -> 0.65f * (1f - (age - 0.45f) / 0.65f)
}

private fun fr(v: Float): Float = v - floor(v)
private fun rnd(i: Int, k: Float): Float = fr(sin(i * k + k) * 43758.547f)

private fun DrawScope.sprite(img: ImageBitmap, cx: Float, cy: Float, rx: Float, ry: Float, alpha: Float, tint: Color? = null, blend: BlendMode = BlendMode.SrcOver) {
    if (alpha <= 0.004f || rx < 0.5f || ry < 0.5f) return
    drawImage(
        image = img,
        dstOffset = IntOffset((cx - rx).roundToInt(), (cy - ry).roundToInt()),
        dstSize = IntSize((rx * 2).roundToInt().coerceAtLeast(1), (ry * 2).roundToInt().coerceAtLeast(1)),
        alpha = alpha.coerceIn(0f, 1f),
        colorFilter = tint?.let { ColorFilter.tint(it) },
        blendMode = blend,
        filterQuality = FilterQuality.Medium
    )
}

/** Draws a horizontally repeating texture band, scrolled by [drift] (0..1 of its width). */
private fun DrawScope.scrollBand(img: ImageBitmap, drift: Float, top: Float, bandW: Float, bandH: Float, alpha: Float, filter: ColorFilter?) {
    if (alpha <= 0.004f) return
    val iw = bandW.roundToInt().coerceAtLeast(1)
    var x = (-drift * iw).roundToInt()
    while (x < size.width) {
        drawImage(
            image = img,
            dstOffset = IntOffset(x, top.roundToInt()),
            dstSize = IntSize(iw, bandH.roundToInt().coerceAtLeast(1)),
            alpha = alpha.coerceIn(0f, 1f),
            colorFilter = filter,
            filterQuality = FilterQuality.Medium
        )
        x += iw
    }
}

/** Far layer: sky, sun or moon, stars, clouds, hills, distant rain and snow. */
@Composable
fun CinematicSkyBackdrop(scene: WeatherScene, modifier: Modifier = Modifier) {
    val hills = remember { arrayOf(Path(), Path(), Path()) }
    val hillSize = remember { floatArrayOf(0f, 0f) }
    val bolt = remember { Path() }
    Canvas(modifier = modifier.testTag("weather_atmosphere_visualizer")) {
        val w = size.width
        val h = size.height
        if (w < 2f || h < 2f) return@Canvas
        val u = min(h / 78f, w / 140f)
        val horizonY = h - 6f * u
        val t = scene.time
        val c = scene.colors
        val day = scene.daylight
        val clear = 1f - scene.cloud * scene.cloud

        drawRect(Brush.verticalGradient(0f to c.top, 0.52f to c.mid, 0.93f to c.horizon, 1f to c.horizon))

        drawStars(scene, w, horizonY, u, t, (1f - day) * clear)
        drawSunAndMoon(scene, w, h, horizonY, c, clear)
        if (scene.flash > 0.01f) drawBolt(scene, bolt, w, horizonY, u)
        drawClouds(scene, w, h, c, day)
        drawHills(scene, hills, hillSize, w, h, horizonY, u, c, day)

        if (scene.fog > 0.02f) scene.veil?.let { v ->
            val f = ColorFilter.tint(lerp(c.horizon, Color.White, 0.12f + 0.25f * day))
            scrollBand(v, scene.driftFar, h * 0.34f, w * 1.5f, h * 0.62f, 0.75f * scene.fog, f)
            scrollBand(v, fr(scene.driftMid + 0.4f), h * 0.50f, w * 1.9f, h * 0.52f, 0.85f * scene.fog, f)
        }
        if (scene.rain > 0.02f) {
            // A grey curtain behind the drops gives heavy rain its depth.
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, c.mid.copy(alpha = 0.38f * scene.rain)), 0f, h),
                size = size
            )
            drawRain(scene, w, h, u, t, (70 + 130 * scene.rain).toInt(), 0.75f, 5.5f, 0.24f, 0.22f * u, 3)
            drawRain(scene, w, h, u, t, (30 + 80 * scene.rain).toInt(), 1.05f, 9f, 0.32f, 0.34f * u, 31)
        }
        if (scene.snow > 0.02f) {
            drawSnow(scene, w, h, u, t, (50 + 90 * scene.snow).toInt(), 0.45f, 0.045f, 0.75f, 5)
            drawSnow(scene, w, h, u, t, (24 + 40 * scene.snow).toInt(), 0.85f, 0.075f, 0.85f, 57)
        }
        if (scene.flash > 0.01f) drawRect(Color(0xFFCAD6FF).copy(alpha = 0.26f * scene.flash))
    }
}

/** Near layer, in front of the companion: close rain, splashes, big soft flakes, drops on the lens. */
@Composable
fun CinematicSkyForeground(scene: WeatherScene, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w < 2f || h < 2f) return@Canvas
        val u = min(h / 78f, w / 140f)
        val floorY = h - 6f * u
        val t = scene.time
        val rain = scene.rain
        if (rain > 0.02f) {
            drawRain(scene, w, h, u, t, (6 + 22 * rain).toInt(), 1.7f, 17f, 0.26f, 0.55f * u, 77)
            // Splash rings on the wet floor.
            val ring = lerp(scene.colors.horizon, Color.White, 0.55f)
            for (i in 0 until (6 + 14 * rain).toInt()) {
                val cycle = t * (1.1f + rnd(i, 5.17f) * 0.8f) + rnd(i, 9.31f)
                val p = fr(cycle)
                val k = i * 131 + floor(cycle).toInt() % 97
                val x = rnd(k, 12.9898f) * w
                val y = floorY + rnd(k, 78.233f) * (h - floorY) * 0.85f
                val r = (0.6f + 3.4f * p) * u
                drawOval(
                    ring.copy(alpha = 0.5f * (1f - p) * (1f - p)),
                    Offset(x - r, y - r * 0.26f), Size(r * 2, r * 0.52f), style = Stroke(0.28f * u)
                )
            }
            scene.drop?.let { d -> drawLensDrops(d, w, h, u, t, rain) }
        }
        if (scene.snow > 0.02f) {
            drawSnow(scene, w, h, u, t, (5 + 12 * scene.snow).toInt(), 2.8f, 0.13f, 0.38f, 91)
        }
        if (scene.fog > 0.5f) scene.veil?.let { v ->
            scrollBand(v, scene.driftNear, h * 0.66f, w * 2.2f, h * 0.46f, 0.4f * scene.fog, ColorFilter.tint(lerp(scene.colors.horizon, Color.White, 0.2f)))
        }
        if (scene.flash > 0.01f) drawRect(Color(0xFFDCE4FF).copy(alpha = 0.10f * scene.flash))
    }
}

private fun DrawScope.drawStars(scene: WeatherScene, w: Float, horizonY: Float, u: Float, t: Float, amount: Float) {
    if (amount < 0.03f) return
    scene.veil?.let { v ->
        withTransform({ rotate(-24f, Offset(w * 0.4f, horizonY * 0.3f)) }) {
            sprite(v, w * 0.4f, horizonY * 0.32f, w * 0.75f, horizonY * 0.34f, 0.16f * amount, Color(0xFF93A5E8))
        }
    }
    for (i in 0 until 150) {
        val big = rnd(i, 3.71f)
        val y = rnd(i, 78.233f)
        val tw = 0.62f + 0.38f * sin(t * (0.7f + big * 1.6f) + i * 1.7f)
        val a = amount * tw * (0.25f + 0.75f * big * big) * (1f - y * 0.75f)
        val r = (0.16f + 0.42f * big * big * big) * u
        val p = Offset(rnd(i, 12.9898f) * w, y * horizonY * 0.86f)
        val col = if (i % 7 == 0) Color(0xFFFFE3C4) else if (i % 5 == 0) Color(0xFFBFD0FF) else Color.White
        drawCircle(col.copy(alpha = a.coerceIn(0f, 1f)), r, p)
        if (big > 0.93f) scene.glow?.let { sprite(it, p.x, p.y, r * 6f, r * 6f, a * 0.45f, col) }
    }
    // A shooting star every half minute or so on clear nights.
    val slot = floor(t / 31f).toInt()
    val p = (t - slot * 31f - 6f) / 0.9f
    if (p in 0f..1f && amount > 0.6f) {
        val a = Offset(w * (0.15f + 0.5f * rnd(slot, 7.7f)), horizonY * (0.08f + 0.22f * rnd(slot, 4.3f)))
        val head = a + Offset(w * 0.22f * p, horizonY * 0.20f * p)
        val tail = head - Offset(w * 0.075f, horizonY * 0.068f) * min(1f, p * 3f)
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = sin(p * PI.toFloat()) * amount)), tail, head),
            tail, head, 0.45f * u, StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSunAndMoon(scene: WeatherScene, w: Float, h: Float, horizonY: Float, c: SkyColors, clear: Float) {
    val g = scene.glow ?: return
    val alt = scene.sunAltitude
    // Kept off centre so the companion never hides it.
    fun arcX(f: Float) = w * (0.10f + 0.80f * f).let { if (abs(it - 0.5f) < 0.2f) (if (it < 0.5f) 0.3f else 0.7f) else it }
    if (alt > -10f) {
        val low = (1f - alt / 22f).coerceIn(0f, 1f)
        val up = ((alt + 10f) / 10f).coerceIn(0f, 1f)
        val x = arcX(scene.dayFraction)
        val y = horizonY - (alt / 55f * 0.60f + 0.15f) * horizonY
        val sun = lerp(Color(0xFFFFF6E2), Color(0xFFFF9A52), low)
        // Hazy light still comes through a closed sky.
        val vis = 0.18f + 0.82f * clear
        sprite(g, x, y, w * 0.62f, h * 0.95f, 0.42f * up * vis, sun)
        if (low > 0f) sprite(g, x, horizonY, w * 0.8f, h * 0.34f, 0.55f * low * up * vis, Color(0xFFFF8A50))
        sprite(g, x, y, h * 0.36f, h * 0.36f, 0.75f * up * vis, sun)
        val r = h * 0.052f * (1f + 0.35f * low)
        drawCircle(
            Brush.radialGradient(0f to Color.White, 0.72f to lerp(Color.White, sun, 0.25f + 0.5f * low), 1f to sun.copy(alpha = 0f), center = Offset(x, y), radius = r),
            r, Offset(x, y), alpha = (up * clear).coerceIn(0f, 1f)
        )
        // Lens ghosts run from the sun through the middle of the frame.
        val flare = clear * clear * up
        if (flare > 0.05f) {
            val d = Offset(w * 0.5f - x, h * 0.5f - y)
            for ((k, s, a) in FLARES) sprite(g, x + d.x * k, y + d.y * k, h * s, h * s, a * flare, if (k < 1f) Color(0xFFFFE0B0) else Color(0xFFA9D4FF))
        }
    }
    val moonUp = ((-alt - 2f) / 8f).coerceIn(0f, 1f)
    if (moonUp > 0f) scene.moon?.let { m ->
        val x = arcX(scene.nightFraction)
        val y = horizonY * (0.70f - 0.48f * sin(scene.nightFraction * PI.toFloat()))
        val r = h * 0.085f
        val lit = 0.08f + 0.92f * scene.moonLit
        val vis = moonUp * (0.12f + 0.88f * clear)
        sprite(g, x, y, r * 8f, r * 8f, 0.34f * vis * lit, Color(0xFFAFC2F5))
        sprite(g, x, y, r * 2.6f, r * 2.6f, 0.40f * vis * lit, Color(0xFFDDE5FF))
        sprite(m, x, y, r, r, vis)
    }
}

private val FLARES = listOf(
    Triple(0.45f, 0.05f, 0.16f), Triple(0.72f, 0.10f, 0.10f), Triple(1.35f, 0.07f, 0.12f), Triple(1.8f, 0.17f, 0.08f)
)

private fun DrawScope.drawClouds(scene: WeatherScene, w: Float, h: Float, c: SkyColors, day: Float) {
    val a = scene.cloudsA ?: return
    val b = scene.cloudsB ?: a
    if (scene.cloud < 0.03f) return
    val golden = (1f - abs(scene.sunAltitude - 2f) / 11f).coerceIn(0f, 1f) * (1f - scene.cloud * 0.55f)
    val white = lerp(Color(0xFF3A466A), Color.White, day)
    val dull = lerp(white, lerp(Color(0xFF2B3446), Color(0xFFA9B2BC), day), scene.cloud * 0.8f)
    val body = lerp(lerp(dull, Color(0xFFFFB58A), golden * 0.7f), Color(0xFF56627A), scene.storm * 0.65f)
    val lit = lerp(body, Color(0xFFE6ECFF), scene.flash * 0.85f)
    fun f(depth: Float) = ColorFilter.lighting(lerp(lit, c.mid, depth), Color.Black)
    val k = (0.35f + scene.cloud).coerceAtMost(1f)
    scrollBand(b, scene.driftFar, -h * 0.06f, w * 1.15f, h * 0.52f, 0.72f * k, f(0.35f))
    scrollBand(a, fr(scene.driftMid + 0.3f), -h * 0.12f, w * 1.6f, h * 0.72f, 0.92f * k, f(0.12f))
    if (scene.cloud > 0.6f) {
        scrollBand(b, fr(scene.driftNear + 0.6f), -h * 0.34f, w * 2.3f, h * 0.80f, (scene.cloud - 0.6f) * 2.2f, f(0f))
    }
}

private fun DrawScope.drawHills(
    scene: WeatherScene, paths: Array<Path>, cached: FloatArray, w: Float, h: Float, horizonY: Float, u: Float, c: SkyColors, day: Float
) {
    if (cached[0] != w || cached[1] != h) {
        cached[0] = w
        cached[1] = h
        paths.forEachIndexed { i, p ->
            p.reset()
            p.moveTo(0f, h)
            var x = 0f
            while (x <= w + 8f) {
                val q = x / w * 6.2832f
                val ridge = when (i) {
                    0 -> 0.215f + 0.050f * sin(q * 1.1f + 0.6f) + 0.026f * sin(q * 2.7f + 2f) + 0.010f * sin(q * 7.3f) + 0.006f * sin(q * 17f + 1f) + 0.012f * rnd((x / 8f).toInt() / 3, 3.3f) * rnd((x / 8f).toInt(), 9.1f)
                    1 -> 0.135f + 0.036f * sin(q * 1.6f + 3.4f) + 0.017f * sin(q * 3.9f + 1f) + 0.006f * sin(q * 11f) + 0.010f * rnd((x / 8f).toInt(), 5.7f)
                    else -> 0.060f + 0.022f * sin(q * 1.3f + 5f) + 0.009f * sin(q * 5.1f + 0.4f)
                }
                val y = horizonY - ridge * h
                if (i == 2) {
                    // Pines along the nearest ridge, in loose groups.
                    val n = (x / (1.5f * u)).toInt()
                    val grove = 0.35f + 0.65f * sin(q * 2.3f + 1f).coerceAtLeast(0f)
                    val tall = (0.8f + 4.2f * rnd(n, 7.9f)) * u * grove
                    p.lineTo(x, y)
                    p.lineTo(x + 0.35f * u, y - tall * 0.35f)
                    p.lineTo(x + 0.75f * u, y - tall)
                    p.lineTo(x + 1.15f * u, y - tall * 0.35f)
                    x += 1.5f * u
                } else {
                    p.lineTo(x, y)
                    x += 8f
                }
            }
            p.lineTo(w, h)
            p.close()
        }
    }
    val dark = lerp(Color(0xFF05080F), Color(0xFF22382F), day)
    val haze = 0.35f * (scene.rain * 0.6f + scene.fog).coerceAtMost(1f)
    val white = lerp(Color(0xFF7C89AC), Color(0xFFF2F6FB), day)
    val depth = floatArrayOf(0.70f, 0.40f, 0.12f)
    for (i in 0..2) {
        val base = lerp(dark, c.horizon, (depth[i] + haze).coerceAtMost(0.93f))
        val top = lerp(base, white, 0.75f * scene.snow * (1f - depth[i] * 0.5f))
        val crest = horizonY - floatArrayOf(0.29f, 0.19f, 0.11f)[i] * h
        // Mist pools in the valleys, so each ridge fades towards its foot.
        drawPath(paths[i], Brush.verticalGradient(0f to top, 1f to lerp(base, c.horizon, if (i == 2) 0.05f else 0.55f), startY = crest, endY = horizonY))
    }
    // Polished dark floor that mirrors the sky; wetter means shinier.
    val shine = 0.30f + 0.30f * scene.rain
    val floor = lerp(Color(0xFF070A11), Color(0xFF26323C), day)
    drawRect(
        Brush.verticalGradient(listOf(lerp(floor, lerp(c.horizon, white, scene.snow * 0.8f), shine + 0.35f * scene.snow), lerp(floor, white, 0.4f * scene.snow)), horizonY, h),
        Offset(0f, horizonY), Size(w, h - horizonY)
    )
}

private fun DrawScope.drawRain(
    scene: WeatherScene, w: Float, h: Float, u: Float, t: Float, count: Int, speed: Float, len: Float, alpha: Float, width: Float, seed: Int
) {
    val n = count.coerceAtMost(220)
    val slant = 0.05f + scene.wind * 0.55f
    val span = h + 24f * u
    val pts = scene.rainPts
    for (i in 0 until n) {
        val k = i + seed * 17
        val v = speed * (0.85f + 0.3f * rnd(k, 3.17f))
        val y = fr(rnd(k, 78.233f) + t * v) * span - 12f * u
        val l = len * u * (0.7f + 0.6f * rnd(k, 5.3f))
        val x = rnd(k, 12.9898f) * (w + span * slant) - span * slant + y * slant
        pts[i * 4] = x
        pts[i * 4 + 1] = y
        pts[i * 4 + 2] = x + l * slant
        pts[i * 4 + 3] = y + l
    }
    scene.rainPaint.strokeWidth = width
    scene.rainPaint.color = lerp(scene.colors.horizon, Color.White, 0.6f).copy(alpha = alpha * (0.5f + 0.5f * scene.rain)).toArgb()
    drawIntoCanvas { it.nativeCanvas.drawLines(pts, 0, n * 4, scene.rainPaint) }
}

private fun DrawScope.drawSnow(scene: WeatherScene, w: Float, h: Float, u: Float, t: Float, count: Int, r: Float, speed: Float, alpha: Float, seed: Int) {
    val g = scene.glow ?: return
    val tint = lerp(Color(0xFFB9C5E6), Color.White, scene.daylight)
    for (i in 0 until count) {
        val k = i + seed * 13
        val z = 0.6f + 0.8f * rnd(k, 6.1f)
        val y = fr(rnd(k, 78.233f) + t * speed * z) * (h + 10f * u) - 5f * u
        val sway = sin(t * (0.5f + rnd(k, 2.3f)) + i) * 3f * u
        val x = fr(rnd(k, 12.9898f) + t * scene.wind * speed * 1.6f) * (w + 20f * u) - 10f * u + sway
        sprite(g, x, y, r * z * u * 1.7f, r * z * u * 1.7f, alpha * (0.7f + 0.3f * z), tint)
    }
}

/** Drops that gather on the lens, hang, then run down and leave. */
private fun DrawScope.drawLensDrops(img: ImageBitmap, w: Float, h: Float, u: Float, t: Float, rain: Float) {
    for (i in 0 until (10 + 26 * rain).toInt()) {
        val life = 7f + 9f * rnd(i, 4.7f)
        val c = t / life + rnd(i, 8.13f)
        val k = i * 97 + floor(c).toInt() % 89
        val p = fr(c)
        val big = rnd(k, 6.6f)
        val r = (0.55f + 1.5f * big * big) * u * min(1f, p * 6f)
        val run = if (big > 0.6f) ((p - 0.55f) / 0.45f).coerceIn(0f, 1f) else 0f
        val y0 = rnd(k, 78.233f) * h * 0.85f
        val y = y0 + run * run * h * 0.8f
        val x = rnd(k, 12.9898f) * w + sin(y * 0.03f + i) * 0.7f * u * run
        val a = 0.62f * min(1f, (1f - p) * 8f)
        sprite(img, x, y, r * (1f - 0.15f * run), r * (1.12f + 0.7f * run), a)
    }
}

private fun DrawScope.drawBolt(scene: WeatherScene, path: Path, w: Float, horizonY: Float, u: Float) {
    val r = Random(scene.boltSeed)
    path.reset()
    fun branch(x0: Float, y0: Float, y1: Float, spread: Float, level: Int) {
        var x = x0
        var y = y0
        path.moveTo(x, y)
        while (y < y1) {
            y += (1.2f + r.nextFloat() * 2.6f) * u
            x += (r.nextFloat() - 0.5f) * spread * u
            path.lineTo(x, y)
            if (level < 2 && r.nextFloat() < 0.10f) {
                branch(x, y, y + (y1 - y) * (0.25f + 0.3f * r.nextFloat()), spread * 1.5f, level + 1)
                path.moveTo(x, y)
            }
        }
    }
    branch(w * scene.boltX, horizonY * 0.12f, horizonY * 0.86f, 5f, 0)
    val a = scene.flash.coerceIn(0f, 1f)
    val join = StrokeJoin.Round
    drawPath(path, Color(0xFF8FA6FF).copy(alpha = 0.13f * a), style = Stroke(2.6f * u, cap = StrokeCap.Round, join = join))
    drawPath(path, Color(0xFFC3D0FF).copy(alpha = 0.40f * a), style = Stroke(0.9f * u, cap = StrokeCap.Round, join = join))
    drawPath(path, Color.White.copy(alpha = 0.95f * a), style = Stroke(max(1f, 0.3f * u), cap = StrokeCap.Round, join = join))
    scene.glow?.let { sprite(it, w * scene.boltX, horizonY * 0.15f, w * 0.35f, horizonY * 0.45f, 0.5f * a, Color(0xFFB9C7FF)) }
}
