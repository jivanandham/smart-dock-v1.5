package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Procedural textures for the sky, generated once off the main thread and then only moved,
 * scaled and tinted, which keeps the per-frame cost low on every Android version.
 */
internal object SkyTextures {
    const val CLOUD_W = 512
    const val CLOUD_H = 256

    private fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }

    /** Smooth noise that repeats every [px] cells horizontally, so clouds can scroll forever. */
    private fun noise(x: Float, y: Float, px: Int, seed: Int): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val fx = x - xi
        val fy = y - yi
        val u = fx * fx * (3f - 2f * fx)
        val v = fy * fy * (3f - 2f * fy)
        val x0 = Math.floorMod(xi, px)
        val x1 = Math.floorMod(xi + 1, px)
        val a = hash(x0, yi, seed)
        val b = hash(x1, yi, seed)
        val c = hash(x0, yi + 1, seed)
        val d = hash(x1, yi + 1, seed)
        return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v
    }

    private fun fbm(x: Float, y: Float, px: Int, seed: Int, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var norm = 0f
        var f = 1
        for (o in 0 until octaves) {
            sum += noise(x * f, y * f, px * f, seed + o) * amp
            norm += amp
            amp *= 0.52f
            f *= 2
        }
        return sum / norm
    }

    private fun smooth(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Cloud bank with light baked in: bright where the cloud faces up, grey underneath.
     * [cover] 0 gives small separate clouds, 1 a closed ceiling.
     */
    fun clouds(cover: Float, seed: Int): ImageBitmap {
        val w = CLOUD_W
        val h = CLOUD_H
        val field = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val nx = x / w.toFloat() * 8f
            val ny = y / h.toFloat() * 2.6f
            val warp = noise(nx * 2f, ny * 2f, 16, seed + 40) - 0.5f
            field[y * w + x] = fbm(nx + warp * 0.3f, ny + warp * 0.3f, 8, seed, 6)
        }
        val lo = 0.60f - 0.34f * cover
        val out = IntArray(w * h)
        for (y in 0 until h) {
            // Open sky above and below the bank unless the sky is closed over.
            val fy = y / (h - 1f)
            val band = smooth(0f, 0.25f, fy) * smooth(1f, 0.62f, fy)
            for (x in 0 until w) {
                val d = field[y * w + x] - (1f - band) * 0.34f
                val a = smooth(lo, lo + 0.17f, d) * smooth(1f, 0.72f, fy) * smooth(0f, 0.06f, fy)
                if (a <= 0f) continue
                val up = field[(y - 14).coerceAtLeast(0) * w + Math.floorMod(x - 4, w)]
                val lit = (0.92f - 0.22f * cover + (d - up) * 3.0f - (d - lo) * 0.9f).coerceIn(0.18f, 1f)
                val g = (255 * (0.46f + 0.54f * lit)).toInt()
                out[y * w + x] = ((a * 255).toInt() shl 24) or (g shl 16) or (g shl 8) or g
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Soft, stretched haze for fog banks and mist. */
    fun veil(seed: Int): ImageBitmap {
        val w = 256
        val h = 128
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val n = fbm(x / w.toFloat() * 3f, y / h.toFloat() * 3f, 3, seed, 4)
            val fy = y / (h - 1f)
            val a = smooth(0.25f, 0.8f, n) * smooth(0f, 0.45f, fy) * smooth(1f, 0.6f, fy)
            out[y * w + x] = ((a * 255).toInt() shl 24) or 0xFFFFFF
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Moon disc with maria, limb darkening and the real phase. */
    fun moon(phase: Float): ImageBitmap {
        val n = 192
        val out = IntArray(n * n)
        val lx = cos(phase * 2f * PI.toFloat()) // terminator position: 1 new, -1 full
        val waxing = phase < 0.5f
        for (y in 0 until n) for (x in 0 until n) {
            val u = (x + 0.5f) / n * 2f - 1f
            val v = (y + 0.5f) / n * 2f - 1f
            val r = sqrt(u * u + v * v)
            if (r > 1f) continue
            val edge = smooth(1f, 0.97f, r)
            val z = sqrt((1f - r * r).coerceAtLeast(0f))
            val halfWidth = sqrt((1f - v * v).coerceAtLeast(0f))
            val side = if (waxing) u else -u
            val lit = smooth(-0.07f, 0.09f, side - lx * halfWidth)
            val maria = smooth(0.42f, 0.66f, fbm(u * 1.7f + 5f, v * 1.7f + 5f, 64, 7, 4))
            val crater = fbm(u * 7f + 20f, v * 7f + 20f, 64, 19, 3)
            val b = (0.98f - 0.30f * maria - 0.14f * crater) * (0.62f + 0.38f * z)
            val shade = b * (0.035f + 0.965f * lit)
            val a = edge * (0.10f + 0.90f * lit)
            val cr = (255 * shade).toInt().coerceIn(0, 255)
            val cg = (250 * shade).toInt().coerceIn(0, 255)
            val cb = (236 * shade).toInt().coerceIn(0, 255)
            out[y * n + x] = ((a * 255).toInt() shl 24) or (cr shl 16) or (cg shl 8) or cb
        }
        return Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** Round glow used for snowflakes, light motes and lens ghosts. */
    fun glow(): ImageBitmap {
        val n = 64
        val out = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val u = (x + 0.5f) / n * 2f - 1f
            val v = (y + 0.5f) / n * 2f - 1f
            val r2 = u * u + v * v
            val a = if (r2 >= 1f) 0f else (exp(-r2 * 3.4f) - 0.033f).coerceAtLeast(0f)
            out[y * n + x] = ((a * 255).toInt() shl 24) or 0xFFFFFF
        }
        return Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    /** A water drop on the lens: it flips the scene, so it is dark on top and bright below. */
    fun drop(): ImageBitmap {
        val n = 64
        val out = IntArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val u = (x + 0.5f) / n * 2f - 1f
            val v = (y + 0.5f) / n * 2f - 1f
            val r = sqrt(u * u + v * v)
            if (r > 0.96f) continue
            val rim = smooth(0.55f, 0.95f, r)
            val low = smooth(-0.5f, 0.9f, v)
            val spec = exp(-((u + 0.34f) * (u + 0.34f) + (v + 0.4f) * (v + 0.4f)) * 38f)
            val g = (40 + 190 * low * (1f - rim * 0.45f) + 215 * spec).toInt().coerceIn(0, 255)
            val a = (0.16f + 0.42f * rim + 0.25f * low + 0.8f * spec).coerceAtMost(0.92f) * smooth(0.96f, 0.86f, r)
            out[y * n + x] = ((a * 255).toInt() shl 24) or (g shl 16) or (g shl 8) or (g + (255 - g) / 8)
        }
        return Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}
