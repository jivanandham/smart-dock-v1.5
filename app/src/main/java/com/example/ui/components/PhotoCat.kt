package com.example.ui.components

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The owner's real cat, played from short looping photo clips.
 *
 * The frames are private and are not in the repository (see .gitignore). They live in
 * `app/src/main/assets/photo_cat/<clip>_<00..71>.webp`; without them the drawn cat is used.
 *
 * @param headX head centre in the 1000 x 800 frame, for hats
 */
enum class PhotoCatClip(val file: String, val headX: Float, val headY: Float, val headR: Float, val headTilt: Float) {
    /** Sits and looks at you. */
    SIT("sit", 463f, 246f, 95f, 18f),
    /** Sits looking down, paws tapping. */
    LOOK_DOWN("look", 352f, 262f, 92f, 14f),
    /** Sits up straight, wide awake, looking around. */
    ALERT("alert", 538f, 222f, 62f, 0f),
    LIE("lie", 351f, 385f, 96f, 6f),
    /** Lies down and dips its head into a bowl. */
    EAT("low", 395f, 370f, 100f, 10f),
    /** Lies down and swats with a raised paw. */
    PLAY("play", 435f, 350f, 98f, 2f),
    NAP("nap", 351f, 392f, 96f, 2f)
}

/** Rendered objects the cat uses. */
enum class PhotoProp { NONE, LAPTOP, VIDEO_CALL, FOOD, WATER, YARN, CLOCK, ALARM_CLOCK }

/** What the cat is doing: a pose and the object that goes with it. */
data class PhotoScene(val clip: PhotoCatClip, val prop: PhotoProp = PhotoProp.NONE)

/**
 * Picks the scene for an activity. A wellness [cue] comes first, so the cat shows what the
 * reminder is about. While roaming it changes what it does every [IDLE_SCENE_MS].
 */
fun photoSceneFor(activity: AiToyActivity, cue: String? = null, timeMillis: Long = 0L): PhotoScene {
    when (cue) {
        "WATER" -> return PhotoScene(PhotoCatClip.EAT, PhotoProp.WATER)
        "STRETCH", "WALK" -> return PhotoScene(PhotoCatClip.PLAY, PhotoProp.YARN)
        "EYE_REST", "END_OF_DAY" -> return PhotoScene(PhotoCatClip.NAP)
        "BREATHE" -> return PhotoScene(PhotoCatClip.LIE)
        "TOP3" -> return PhotoScene(PhotoCatClip.LOOK_DOWN, PhotoProp.LAPTOP)
    }
    return when (activity) {
        AiToyActivity.WORKING -> PhotoScene(PhotoCatClip.LOOK_DOWN, PhotoProp.LAPTOP)
        AiToyActivity.BUSY_MEETING -> PhotoScene(PhotoCatClip.ALERT, PhotoProp.VIDEO_CALL)
        AiToyActivity.EATING -> PhotoScene(PhotoCatClip.EAT, PhotoProp.FOOD)
        AiToyActivity.GYM -> PhotoScene(PhotoCatClip.PLAY, PhotoProp.YARN)
        AiToyActivity.ALARM -> PhotoScene(PhotoCatClip.ALERT, PhotoProp.ALARM_CLOCK)
        AiToyActivity.TIMER -> PhotoScene(PhotoCatClip.LIE, PhotoProp.CLOCK)
        AiToyActivity.PANDORA_TIMER -> PhotoScene(PhotoCatClip.LIE)
        AiToyActivity.NAPPING, AiToyActivity.SLEEPING -> PhotoScene(PhotoCatClip.NAP)
        AiToyActivity.ROAMING -> IDLE_SCENES[Math.floorMod(timeMillis / IDLE_SCENE_MS, IDLE_SCENES.size.toLong()).toInt()]
    }
}

const val IDLE_SCENE_MS = 40_000L
private val IDLE_SCENES = listOf(
    PhotoScene(PhotoCatClip.SIT),
    PhotoScene(PhotoCatClip.PLAY, PhotoProp.YARN),
    PhotoScene(PhotoCatClip.ALERT),
    PhotoScene(PhotoCatClip.LIE)
)

/** Seconds into the play clip at which the paw comes down on the yarn ball. */
private val SWATS = floatArrayOf(0.86f, 1.76f, 3.66f)

/** How far the ball has rolled away, 0..1, [t] seconds into the play clip. */
internal fun yarnRoll(t: Float): Float {
    val hit = SWATS.lastOrNull { it <= t } ?: return 0f
    val end = SWATS.firstOrNull { it > t }?.let { it - 0.12f } ?: (hit + 1.6f)
    val p = ((t - hit) / (end - hit)).coerceIn(0f, 1f)
    // Quick out, slow back.
    val q = kotlin.math.sqrt(p)
    return kotlin.math.sin(q * Math.PI.toFloat())
}

private const val DIR = "photo_cat"
private const val FRAMES = 72
private const val FPS = 12
private const val FRAME_W = 1000f
private const val FRAME_H = 800f
private const val GROUND_Y = 748f
private val PROP_IMAGES = intArrayOf(
    R.drawable.cat_prop_laptop, R.drawable.cat_prop_bowl, R.drawable.cat_prop_water, R.drawable.cat_prop_yarn, R.drawable.cat_prop_clock
)

@Stable
class PhotoCat internal constructor(private val assets: AssetManager) {
    /** First frame of every clip, so page swipes and cross-fades always have a picture. */
    internal val posters = mutableStateMapOf<PhotoCatClip, ImageBitmap>()
    internal var playing by mutableStateOf<PhotoCatClip?>(null)
    internal var frame by mutableStateOf<ImageBitmap?>(null)

    /** Seconds into the clip that is playing. */
    internal var clipTime by mutableStateOf(0f)

    /** Last frame shown of each clip that stopped, so a dissolve starts from what was on screen. */
    private val held = mutableStateMapOf<PhotoCatClip, ImageBitmap>()
    internal val props = mutableStateMapOf<Int, ImageBitmap>()

    val isReady: Boolean get() = PhotoCatClip.SIT in posters

    internal fun imageFor(clip: PhotoCatClip): ImageBitmap? =
        frame?.takeIf { playing == clip } ?: held[clip] ?: posters[clip] ?: posters[PhotoCatClip.SIT]

    internal fun show(clip: PhotoCatClip, image: ImageBitmap, time: Float) {
        val old = playing
        if (old != clip) {
            frame?.let { if (old != null) held[old] = it }
            held.remove(clip)
        }
        frame = image
        playing = clip
        clipTime = time
    }

    internal suspend fun decode(clip: PhotoCatClip, index: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        try {
            assets.open("$DIR/${clip.file}_${index.toString().padStart(2, '0')}.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap()
        } catch (_: java.io.IOException) {
            null
        }
    }

    companion object {
        fun isAvailable(assets: AssetManager): Boolean = try {
            assets.list(DIR)?.contains("sit_00.webp") == true
        } catch (_: java.io.IOException) {
            false
        }
    }
}

/** Returns the photo cat once it is loaded, or null when it is switched off or its files are absent. */
@Composable
fun rememberPhotoCat(clip: PhotoCatClip, enabled: Boolean, animate: Boolean, lowPower: Boolean = false): PhotoCat? {
    val assets = LocalContext.current.applicationContext.assets
    val available = remember(assets) { PhotoCat.isAvailable(assets) }
    if (!enabled || !available) return null
    val resources = LocalContext.current.resources
    val cat = remember(assets) { PhotoCat(assets) }
    LaunchedEffect(cat) {
        for (c in PhotoCatClip.entries) cat.decode(c, 0)?.let { cat.posters[c] = it }
        for (id in PROP_IMAGES) {
            withContext(Dispatchers.IO) { BitmapFactory.decodeResource(resources, id) }?.let { cat.props[id] = it.asImageBitmap() }
        }
    }
    LaunchedEffect(cat, clip, animate, lowPower) {
        if (!animate) {
            cat.playing = null
            cat.frame = null
            return@LaunchedEffect
        }
        // At night every second frame is skipped, at the same playing speed.
        val step = if (lowPower) 2 else 1
        val frameMs = 1000L * step / FPS
        var i = 0
        while (true) {
            val started = System.nanoTime()
            val next = cat.decode(clip, i) ?: break
            cat.show(clip, next, i / FPS.toFloat())
            i = (i + step) % FRAMES
            delay((frameMs - (System.nanoTime() - started) / 1_000_000L).coerceAtLeast(4L))
        }
    }
    return if (cat.isReady) cat else null
}

/** Draws [scene] standing on [floorY]; [light] multiplies the photo so it matches the sky. */
internal fun DrawScope.drawPhotoCat(
    cat: PhotoCat,
    scene: PhotoScene,
    centerX: Float,
    floorY: Float,
    u: Float,
    light: Color = Color.White,
    alpha: Float = 1f,
    hopOffsetPx: Float = 0f,
    squashX: Float = 1f,
    squashY: Float = 1f,
    tiltDeg: Float = 0f,
    hat: String? = null,
    timeSec: Float = 0f
) {
    val clip = scene.clip
    val img = cat.imageFor(clip) ?: return
    val k = (if (clip == PhotoCatClip.LIE || clip == PhotoCatClip.NAP) 66f else 74f) * u / FRAME_H
    val left = centerX - FRAME_W * k / 2f
    val top = floorY + 2.5f * u - GROUND_Y * k
    val prop = PropPainter(this, cat, left, top, k, light, alpha.coerceIn(0f, 1f))
    prop.behind(scene.prop, timeSec)
    withTransform({
        translate(0f, hopOffsetPx)
        rotate(tiltDeg, Offset(centerX, floorY))
        scale(squashX, squashY, Offset(centerX, floorY))
    }) {
        drawImage(
            image = img,
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize((FRAME_W * k).roundToInt(), (FRAME_H * k).roundToInt()),
            alpha = alpha.coerceIn(0f, 1f),
            colorFilter = ColorFilter.lighting(light, Color.Black),
            filterQuality = FilterQuality.High
        )
        if (hat != null && alpha > 0.6f) {
            val c = Offset(left + clip.headX * k, top + clip.headY * k)
            withTransform({ rotate(clip.headTilt, c) }) { drawCatHat(hat, c, clip.headR * k) }
        }
    }
    prop.inFront(scene.prop, timeSec)
}

/** Places the objects around the cat, in the coordinates of its 1000 x 800 photo frame. */
private class PropPainter(
    private val scope: DrawScope,
    private val cat: PhotoCat,
    private val left: Float,
    private val top: Float,
    private val k: Float,
    private val light: Color,
    private val alpha: Float
) {
    fun behind(prop: PhotoProp, t: Float) {
        when (prop) {
            PhotoProp.FOOD -> put(R.drawable.cat_prop_bowl, 95f, 382f, 0.75f)
            PhotoProp.WATER -> put(R.drawable.cat_prop_water, 95f, 382f, 0.75f)
            PhotoProp.YARN -> {
                val roll = if (cat.playing == PhotoCatClip.PLAY) yarnRoll(cat.clipTime) else 0f
                val r = 88f
                val x = 62f - 170f * roll
                shadow(x, 742f, r * 0.95f)
                put(R.drawable.cat_prop_yarn, x - r * 1.176f, 742f - r * 2.176f, r / 204f, turnDeg = -170f * roll / r * 57.3f)
            }
            PhotoProp.CLOCK -> clock(-10f, 0f)
            PhotoProp.ALARM_CLOCK -> clock(900f, kotlin.math.sin(t * 70f) * 3.2f * (if (t % 1.6f < 1.1f) 1f else 0f))
            else -> Unit
        }
    }

    fun inFront(prop: PhotoProp, t: Float) {
        when (prop) {
            PhotoProp.FOOD -> bowlFront(R.drawable.cat_prop_bowl)
            PhotoProp.WATER -> bowlFront(R.drawable.cat_prop_water)
            PhotoProp.LAPTOP -> laptop(330f, 0.60f, t)
            PhotoProp.VIDEO_CALL -> {
                laptop(800f, 0.52f, t)
                // The little green light that says the camera is on.
                val c = at(805f, 556f)
                scope.drawCircle(Color(0xFF3DF08A).copy(alpha = 0.25f * alpha), 11f * k, c)
                scope.drawCircle(Color(0xFF7BFFB4).copy(alpha = alpha), 4.5f * k, c)
            }
            else -> Unit
        }
    }

    private fun at(x: Float, y: Float) = Offset(left + x * k, top + y * k)

    private fun put(id: Int, x: Float, y: Float, scale: Float, turnDeg: Float = 0f, pivot: Offset? = null) = with(scope) {
        val img = cat.props[id] ?: return@with
        val w = img.width * scale * k
        val h = img.height * scale * k
        val o = at(x, y)
        withTransform({ rotate(turnDeg, pivot ?: Offset(o.x + w / 2f, o.y + h / 2f)) }) {
            drawImage(
                img,
                dstOffset = IntOffset(o.x.roundToInt(), o.y.roundToInt()),
                dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                alpha = alpha, colorFilter = ColorFilter.lighting(light, Color.Black), filterQuality = FilterQuality.High
            )
        }
    }

    private fun shadow(x: Float, y: Float, r: Float) = with(scope) {
        val c = at(x, y)
        withTransform({ scale(1f, 0.16f, c) }) {
            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.5f * alpha), Color.Transparent), c, r * k * 1.25f), r * k * 1.25f, c)
        }
    }

    private fun clock(x: Float, shakeDeg: Float) {
        shadow(x, 738f, 95f)
        put(R.drawable.cat_prop_clock, x - 276f * 0.52f, 742f - 533f * 0.52f, 0.52f, shakeDeg, at(x, 742f))
    }

    private fun laptop(x: Float, scale: Float, t: Float) {
        with(scope) {
            // Screen light on the cat's chest and chin.
            val c = at(x, 520f)
            val glow = (0.17f + 0.02f * kotlin.math.sin(t * 1.7f)) * alpha
            drawCircle(Brush.radialGradient(listOf(Color(0xFFBFE0FF).copy(alpha = glow), Color.Transparent), c, 330f * k), 330f * k, c)
        }
        shadow(x, 750f, 330f * scale)
        put(R.drawable.cat_prop_laptop, x - 389f * scale, 752f - 481f * scale, scale)
    }

    /** The near half of the bowl, so the muzzle goes in behind the rim. */
    private fun bowlFront(id: Int) = with(scope) {
        val s = 0.75f
        val rim = Rect(at(95f + 104f * s, 382f + 78f * s), at(95f + 696f * s, 382f + 188f * s))
        val near = Path().apply {
            moveTo(rim.left - 4f * k, rim.center.y)
            arcTo(rim, 180f, -180f, false)
            lineTo(rim.right + 4f * k, rim.center.y)
            lineTo(rim.right + 4f * k, at(0f, 382f + 480f * s).y)
            lineTo(rim.left - 4f * k, at(0f, 382f + 480f * s).y)
            close()
        }
        shadow(95f + 400f * s, 382f + 436f * s, 235f)
        clipPath(near) { put(id, 95f, 382f, s) }
    }
}
