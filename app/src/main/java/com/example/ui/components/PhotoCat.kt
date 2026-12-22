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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
    SIT("sit", 463f, 246f, 95f, 18f),
    LIE("lie", 351f, 385f, 96f, 6f),
    NAP("nap", 351f, 392f, 96f, 2f)
}

private const val DIR = "photo_cat"
private const val FRAMES = 72
private const val FPS = 12
private const val FRAME_W = 1000f
private const val FRAME_H = 800f
private const val GROUND_Y = 748f

internal fun photoClipFor(activity: AiToyActivity): PhotoCatClip = when (activity) {
    AiToyActivity.SLEEPING, AiToyActivity.NAPPING -> PhotoCatClip.NAP
    AiToyActivity.PANDORA_TIMER, AiToyActivity.TIMER -> PhotoCatClip.LIE
    else -> PhotoCatClip.SIT
}

@Stable
class PhotoCat internal constructor(private val assets: AssetManager) {
    /** First frame of every clip, so page swipes and cross-fades always have a picture. */
    internal val posters = mutableStateMapOf<PhotoCatClip, ImageBitmap>()
    internal var playing by mutableStateOf<PhotoCatClip?>(null)
    internal var frame by mutableStateOf<ImageBitmap?>(null)

    val isReady: Boolean get() = posters.size == PhotoCatClip.entries.size

    internal fun imageFor(clip: PhotoCatClip): ImageBitmap? =
        frame?.takeIf { playing == clip } ?: posters[clip]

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
    val cat = remember(assets) { PhotoCat(assets) }
    LaunchedEffect(cat) {
        for (c in PhotoCatClip.entries) cat.decode(c, 0)?.let { cat.posters[c] = it }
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
            cat.frame = next
            cat.playing = clip
            i = (i + step) % FRAMES
            delay((frameMs - (System.nanoTime() - started) / 1_000_000L).coerceAtLeast(4L))
        }
    }
    return if (cat.isReady) cat else null
}

/** Draws [clip] standing on [floorY]; [light] multiplies the photo so it matches the sky. */
internal fun DrawScope.drawPhotoCat(
    cat: PhotoCat,
    clip: PhotoCatClip,
    centerX: Float,
    floorY: Float,
    u: Float,
    light: Color = Color.White,
    alpha: Float = 1f,
    hopOffsetPx: Float = 0f,
    squashX: Float = 1f,
    squashY: Float = 1f,
    tiltDeg: Float = 0f,
    hat: String? = null
) {
    val img = cat.imageFor(clip) ?: return
    val k = (if (clip == PhotoCatClip.SIT) 74f else 66f) * u / FRAME_H
    val left = centerX - FRAME_W * k / 2f
    val top = floorY + 2.5f * u - GROUND_Y * k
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
}
