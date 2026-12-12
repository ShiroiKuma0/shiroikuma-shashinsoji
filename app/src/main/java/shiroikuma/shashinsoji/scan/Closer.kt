package shiroikuma.shashinsoji.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.os.Build
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.FaceRead
import shiroikuma.shashinsoji.core.Finalist
import shiroikuma.shashinsoji.core.Measure
import shiroikuma.shashinsoji.core.Picture
import shiroikuma.shashinsoji.core.Ranking
import shiroikuma.shashinsoji.core.Shot
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.diag.Diag

/**
 * The closer look: the sharpest candidates of a bundle are read once more, only the part that
 * counts and far larger than the picture every photo is measured from, because a slight blur
 * cannot be seen in a small picture. What was looked at is kept, so each photo is read once.
 */
object Closer {
    /** The longer side of the part that is read, at most. */
    private const val LONG_SIDE = 2048

    /** The same for the part the faces are read in. */
    private const val FACES_LONG_SIDE = 1600
    private val reading = Dispatchers.IO.limitedParallelism(2)

    private class Wanted(val shot: Shot, val part: FloatArray, val sample: Int) {
        val spec: String = String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.3f/%d", part[0], part[1], part[2], part[3], sample)
    }

    /** The fine detail of every finalist of [groups], by path; [progress] hears how far the reading is. */
    suspend fun look(context: Context, groups: List<List<Shot>>, progress: (Int, Int) -> Unit): Map<String, Float> = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val wanted = ArrayList<Wanted>()
        groups.forEach { group ->
            val finalists: List<Finalist> = Ranking.finalists(group)
            if (finalists.isEmpty()) return@forEach
            // One measure for all of a bundle: what is compared is read at the same size.
            val long = finalists.maxOf { f -> maxOf((f.part[2] - f.part[0]) * f.shot.width, (f.part[3] - f.part[1]) * f.shot.height) }
            var sample = 1
            while (long / sample > LONG_SIDE) sample *= 2
            finalists.forEach { wanted += Wanted(it.shot, it.part, sample) }
        }
        if (wanted.isEmpty()) return@withContext emptyMap()
        val store = Store.of(context)
        val known = store.closer()
        val out = HashMap<String, Float>()
        val fresh = ArrayList<Wanted>()
        wanted.forEach { w ->
            val row = known[w.shot.path]
            if (row != null && row.bytes == w.shot.bytes && row.spec == w.spec) out[w.shot.path] = row.detail else fresh += w
        }
        if (fresh.isNotEmpty()) {
            var done = 0
            try {
                fresh.chunked(12).forEach { batch ->
                    ensureActive()
                    progress(done, fresh.size)
                    val read = coroutineScope { batch.map { w -> async(reading) { Store.Closer(w.shot.path, w.shot.bytes, w.spec, measure(w)) } }.awaitAll() }
                    store.putCloser(read)
                    read.forEach { out[it.path] = it.detail }
                    done += batch.size
                }
            } finally {
                progress(0, 0)
            }
            Diag.work(context, "closer look: ${wanted.size} finalists, ${fresh.size} newly read, ${out.values.count { it <= 0f }} not readable, ${System.currentTimeMillis() - started} ms")
        }
        out
    }

    /**
     * What the faces show in every photo of [groups] that is judged on its people, by path;
     * [progress] hears how far the reading is. Where the faces cannot be read at all, nothing
     * comes back and the bundles are judged without them.
     */
    suspend fun faces(context: Context, groups: List<List<Shot>>, progress: (Int, Int) -> Unit): Map<String, FaceRead> = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val wanted = ArrayList<Wanted>()
        groups.forEach { group ->
            Ranking.faceCandidates(group).forEach { f ->
                val long = maxOf((f.part[2] - f.part[0]) * f.shot.width, (f.part[3] - f.part[1]) * f.shot.height)
                var sample = 1
                while (long / sample > FACES_LONG_SIDE) sample *= 2
                wanted += Wanted(f.shot, f.part, sample)
            }
        }
        if (wanted.isEmpty()) return@withContext emptyMap()
        val store = Store.of(context)
        val known = store.faces()
        val out = HashMap<String, FaceRead>()
        val fresh = ArrayList<Wanted>()
        wanted.forEach { w ->
            val row = known[w.shot.path]
            if (row != null && row.bytes == w.shot.bytes && row.spec == w.spec) out[w.shot.path] = FaceRead(row.seen, row.closed, row.smile) else fresh += w
        }
        if (fresh.isNotEmpty() && !FaceReader.failed) {
            var done = 0
            try {
                fresh.chunked(8).forEach { batch ->
                    ensureActive()
                    progress(done, fresh.size)
                    val read = batch.mapNotNull { w ->
                        val picture = decode(w) ?: return@mapNotNull Store.Faces(w.shot.path, w.shot.bytes, w.spec, 0, 0, 0f)
                        val upright = if (w.shot.rotation % 360 == 0) picture else Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, Matrix().apply { postRotate(w.shot.rotation.toFloat()) }, true)
                        FaceReader.read(context, upright)?.let { Store.Faces(w.shot.path, w.shot.bytes, w.spec, it.seen, it.closed, it.smile) }
                    }
                    store.putFaces(read)
                    read.forEach { out[it.path] = FaceRead(it.seen, it.closed, it.smile) }
                    done += batch.size
                    if (FaceReader.failed) return@forEach
                }
            } finally {
                progress(0, 0)
            }
            Diag.work(context, "faces: ${wanted.size} photos of people, ${fresh.size} newly read, faces seen in ${out.values.count { it.seen > 0 }}, eyes closed or lowered in ${out.values.count { it.closed > 0 }}, reader works=${!FaceReader.failed}, ${System.currentTimeMillis() - started} ms")
        }
        out
    }

    /** The part of a photo that is wanted, as a picture; null where it cannot be read. */
    private fun decode(w: Wanted): Bitmap? = try {
        val decoder = if (Build.VERSION.SDK_INT >= 31) BitmapRegionDecoder.newInstance(w.shot.path) else @Suppress("DEPRECATION") BitmapRegionDecoder.newInstance(w.shot.path, false)
        try {
            val width = decoder.width
            val height = decoder.height
            val left = (w.part[0] * width).toInt().coerceIn(0, width - 1)
            val top = (w.part[1] * height).toInt().coerceIn(0, height - 1)
            val rect = Rect(left, top, (w.part[2] * width).toInt().coerceIn(left + 1, width), (w.part[3] * height).toInt().coerceIn(top + 1, height))
            if (rect.width() < 64 || rect.height() < 64) null else decoder.decodeRegion(rect, BitmapFactory.Options().apply { inSampleSize = w.sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
        } finally {
            decoder.recycle()
        }
    } catch (e: Throwable) {
        null
    }

    /** The detail of the part of one photo; below zero where it cannot be read. */
    private fun measure(w: Wanted): Float = try {
        val decoder = if (Build.VERSION.SDK_INT >= 31) BitmapRegionDecoder.newInstance(w.shot.path) else @Suppress("DEPRECATION") BitmapRegionDecoder.newInstance(w.shot.path, false)
        try {
            val width = decoder.width
            val height = decoder.height
            val left = (w.part[0] * width).toInt().coerceIn(0, width - 1)
            val top = (w.part[1] * height).toInt().coerceIn(0, height - 1)
            val rect = Rect(left, top, (w.part[2] * width).toInt().coerceIn(left + 1, width), (w.part[3] * height).toInt().coerceIn(top + 1, height))
            val bitmap = if (rect.width() < 64 || rect.height() < 64) null else decoder.decodeRegion(rect, BitmapFactory.Options().apply { inSampleSize = w.sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
            if (bitmap == null) -1f else {
                val bw = bitmap.width
                val bh = bitmap.height
                val luma = IntArray(bw * bh)
                bitmap.getPixels(luma, 0, bw, 0, 0, bw, bh)
                bitmap.recycle()
                for (i in luma.indices) {
                    val c = luma[i]
                    luma[i] = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
                }
                Measure.detail(Picture(bw, bh, luma, luma), 0f, 0f, 1f, 1f)
            }
        } finally {
            decoder.recycle()
        }
    } catch (e: Throwable) {
        -1f
    }
}
