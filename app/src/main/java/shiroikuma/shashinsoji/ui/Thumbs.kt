package shiroikuma.shashinsoji.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkUi

/**
 * Photos as pictures to draw: read from where they lie, at about the size they are shown at, and
 * kept in memory while there is room. Nothing is written to the storage.
 */
object Thumbs {
    private val buckets = intArrayOf(256, 512, 1024, 2048, 4096)
    private val io = Dispatchers.IO.limitedParallelism(4)

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 3).coerceAtMost(192L * 1024 * 1024).toInt() / 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount / 1024
    }

    /** The size a picture is read at for [px] on the screen: the next step up, or one a little under it. */
    fun bucket(px: Int): Int = buckets.firstOrNull { it >= px * 0.75f } ?: buckets.last()

    fun cached(path: String, bucket: Int): Bitmap? = cache.get("$bucket|$path")

    /** What is in memory of the photo and comes nearest to [bucket]: that size, else a finer one, else a coarser one. */
    fun nearest(path: String, bucket: Int): Bitmap? =
        cached(path, bucket) ?: buckets.filter { it > bucket }.firstNotNullOfOrNull { cached(path, it) } ?: buckets.filter { it < bucket }.reversed().firstNotNullOfOrNull { cached(path, it) }

    suspend fun load(path: String, bucket: Int): Bitmap? {
        cached(path, bucket)?.let { return it }
        return withContext(io) {
            // A picture that cannot be read at its size (too little memory) is read at half of it rather than not at all.
            cached(path, bucket)
                ?: (runCatching { decode(path, bucket) }.getOrNull() ?: if (bucket > 512) runCatching { decode(path, bucket / 2) }.getOrNull() else null)
                    ?.also { cache.put("$bucket|$path", it) }
        }
    }

    /**
     * A part of the photo — [part] as shares of the picture as it lies in its file — upright and
     * about [px] on its longer side: only that part is read, however large the photo is.
     */
    suspend fun part(path: String, part: FloatArray, rotation: Int, px: Int): Bitmap? {
        val key = "part|$px|${part.joinToString(",")}|$path"
        cache.get(key)?.let { return it }
        return withContext(io) {
            cache.get(key) ?: runCatching {
                val decoder = if (android.os.Build.VERSION.SDK_INT >= 31) android.graphics.BitmapRegionDecoder.newInstance(path) else @Suppress("DEPRECATION") android.graphics.BitmapRegionDecoder.newInstance(path, false)
                try {
                    val w = decoder.width
                    val h = decoder.height
                    val left = (part[0] * w).toInt().coerceIn(0, w - 1)
                    val top = (part[1] * h).toInt().coerceIn(0, h - 1)
                    val rect = android.graphics.Rect(left, top, (part[2] * w).toInt().coerceIn(left + 1, w), (part[3] * h).toInt().coerceIn(top + 1, h))
                    var sample = 1
                    while (max(rect.width(), rect.height()) / (sample * 2) >= px) sample *= 2
                    val read = decoder.decodeRegion(rect, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    if (read == null || rotation % 360 == 0) read else Bitmap.createBitmap(read, 0, 0, read.width, read.height, android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }, true)
                } finally {
                    decoder.recycle()
                }
            }.getOrNull()?.also { cache.put(key, it) }
        }
    }

    /** The photo upright — the decoder turns it as the photo itself says — and at most [bucket] on its longer side. */
    private fun decode(path: String, bucket: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
            val long = max(info.size.width, info.size.height)
            if (long > bucket) decoder.setTargetSize((info.size.width.toLong() * bucket / long).toInt().coerceAtLeast(1), (info.size.height.toLong() * bucket / long).toInt().coerceAtLeast(1))
        }
}

/**
 * The photo at [path], filling its box ([crop]) or fitted into it. While it is being read, the
 * box shows the placeholder colour, or a smaller picture of the photo that is already there.
 */
@Composable
fun PhotoImage(path: String, px: Int, modifier: Modifier = Modifier, crop: Boolean = true) {
    val bucket = Thumbs.bucket(px)
    val bitmap by produceState(Thumbs.nearest(path, bucket), path, bucket) {
        Thumbs.load(path, bucket)?.let { value = it }
    }
    val shown = bitmap
    if (shown == null) Box(modifier.background(SkUi.color(SkRole.THUMB_PLACEHOLDER)))
    else Image(shown.asImageBitmap(), null, modifier, contentScale = if (crop) ContentScale.Crop else ContentScale.Fit)
}
