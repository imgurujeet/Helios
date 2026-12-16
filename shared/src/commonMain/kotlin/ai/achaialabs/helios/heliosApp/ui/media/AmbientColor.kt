package ai.achaialabs.helios.heliosApp.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import coil3.PlatformContext
import coil3.compose.LocalPlatformContext
import kotlin.math.max
import kotlin.math.min

/**
 * Reads a tiny (48px) copy of the image through the shared Coil loader and returns its pixels
 * as ARGB ints. The source comes from the disk cache, so this costs no extra download.
 */
internal expect suspend fun loadImagePixels(context: PlatformContext, url: String): IntArray?

/** Small process-wide memo so swiping back and forth between prompts doesn't recompute. */
private object AmbientColorCache {
    private const val MAX = 64
    private val map = LinkedHashMap<String, Color>()
    fun get(url: String): Color? = map[url]
    fun put(url: String, color: Color) {
        map.remove(url)
        map[url] = color
        if (map.size > MAX) map.remove(map.keys.first())
    }
}

/**
 * The image's most characteristic vivid colour, for "ambient" backgrounds.
 * Null while loading, on failure, or on platforms without pixel access.
 */
@Composable
fun rememberAmbientColor(url: String?): Color? {
    val context = LocalPlatformContext.current
    var color by remember(url) { mutableStateOf(url?.let(AmbientColorCache::get)) }
    LaunchedEffect(url) {
        if (url.isNullOrBlank() || color != null) return@LaunchedEffect
        val pixels = runCatching { loadImagePixels(context, url) }.getOrNull() ?: return@LaunchedEffect
        pickAmbientColor(pixels)?.let {
            AmbientColorCache.put(url, it)
            color = it
        }
    }
    return color
}

/**
 * Buckets saturated pixels by hue (12 buckets), weights them by saturation x brightness and
 * returns the strongest bucket's average, nudged to a pleasant vivid tone. Falls back to the
 * overall average for black-and-white images.
 */
internal fun pickAmbientColor(pixels: IntArray): Color? {
    if (pixels.isEmpty()) return null
    val buckets = 12
    val weight = DoubleArray(buckets)
    val rSum = DoubleArray(buckets)
    val gSum = DoubleArray(buckets)
    val bSum = DoubleArray(buckets)
    var avgR = 0.0; var avgG = 0.0; var avgB = 0.0; var count = 0

    for (p in pixels) {
        if ((p ushr 24) < 128) continue
        val r = ((p shr 16) and 0xFF) / 255f
        val g = ((p shr 8) and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        avgR += r; avgG += g; avgB += b; count++

        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val delta = mx - mn
        val s = if (mx == 0f) 0f else delta / mx
        if (s < 0.25f || mx < 0.2f) continue
        val h = when (mx) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val i = (h / (360f / buckets)).toInt().coerceIn(0, buckets - 1)
        val w = (s * mx).toDouble()
        weight[i] += w; rSum[i] += r * w; gSum[i] += g * w; bSum[i] += b * w
    }
    if (count == 0) return null

    val best = weight.indices.maxBy { weight[it] }
    val vividShare = weight.sum() / count
    val base = if (weight[best] > 0 && vividShare > 0.04) {
        Color((rSum[best] / weight[best]).toFloat(), (gSum[best] / weight[best]).toFloat(), (bSum[best] / weight[best]).toFloat())
    } else {
        Color((avgR / count).toFloat(), (avgG / count).toFloat(), (avgB / count).toFloat())
    }
    return normalize(base, keepGray = vividShare <= 0.04)
}

/** Keeps the hue but clamps saturation/brightness so the glow is never muddy or neon. */
private fun normalize(c: Color, keepGray: Boolean): Color {
    val mx = max(c.red, max(c.green, c.blue))
    val mn = min(c.red, min(c.green, c.blue))
    val delta = mx - mn
    if (keepGray || delta == 0f) return Color.hsv(0f, 0f, mx.coerceIn(0.35f, 0.75f))
    val h = when (mx) {
        c.red -> 60f * (((c.green - c.blue) / delta) % 6f)
        c.green -> 60f * (((c.blue - c.red) / delta) + 2f)
        else -> 60f * (((c.red - c.green) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = (delta / mx).coerceIn(0.45f, 0.85f)
    val v = mx.coerceIn(0.55f, 0.9f)
    return Color.hsv(h, s, v)
}
