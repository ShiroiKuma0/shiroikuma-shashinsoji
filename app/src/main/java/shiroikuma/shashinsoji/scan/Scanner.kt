package shiroikuma.shashinsoji.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.FileKey
import shiroikuma.shashinsoji.core.Measure
import shiroikuma.shashinsoji.core.Moves
import shiroikuma.shashinsoji.core.Measured
import shiroikuma.shashinsoji.core.Picture
import shiroikuma.shashinsoji.core.Shot
import shiroikuma.shashinsoji.data.FLAG_PROTECTED
import shiroikuma.shashinsoji.data.FLAG_SETTLED
import shiroikuma.shashinsoji.data.FLAG_UNREADABLE
import shiroikuma.shashinsoji.data.Row
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.data.Tags
import shiroikuma.shashinsoji.diag.Diag

/** How far a scan has come. */
class Progress(val directory: String, val done: Int, val total: Int, val tagging: Boolean = false)

/** What a scan found: the photos that are judged, and what is left alone. */
class Found(
    val directory: String, val shots: List<Shot>,
    /** The photos that were gone through, and when. */
    val settled: Map<String, Long>,
    /** When the app first measured each photo. */
    val seen: Map<String, Long>, val moving: Int, val videos: Int, val unreadable: Int,
    /** What the search finds each photo by, where it was read. */
    val tags: Map<String, Tags> = emptyMap(),
    /** The photos measured before the search read them: [Scanner.tag] reads them after the bundles are shown. */
    val untagged: List<Row> = emptyList())

/**
 * Reads a directory: lists its photos, and measures every one that was not measured before. A
 * photo is read once, as a small picture, and everything is measured from that one picture.
 */
object Scanner {
    /** The longer side of the picture a photo is measured from. */
    private const val LONG_SIDE = 1024
    private val PHOTO = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    private val VIDEO = setOf("mp4", "mov", "mkv", "3gp", "webm", "avi", "m4v")
    private val MOVING_NAME = Regex("^MVIMG_.*|.*\\.MP\\.jpe?g$|.*_MP\\.jpe?g$", RegexOption.IGNORE_CASE)
    private val measuring = Dispatchers.Default.limitedParallelism(3)

    var progress by mutableStateOf<Progress?>(null)
        private set

    /** The files of [directory] — and, with [below], of every directory under it; hidden directories are not entered. */
    fun files(directory: File, below: Boolean): List<File> {
        val out = ArrayList<File>()
        fun walk(dir: File) {
            val children = dir.listFiles() ?: return
            children.forEach { f ->
                if (f.isFile) { if (!f.name.startsWith(".")) out += f }
                else if (below && f.isDirectory && !f.name.startsWith(".")) walk(f)
            }
        }
        walk(directory)
        return out
    }

    fun isPhoto(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in PHOTO

    suspend fun scan(context: Context, directory: String, below: Boolean): Found = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val store = Store.of(context)
        val all = files(File(directory), below)
        val photos = all.filter(::isPhoto)
        val videos = all.count { it.extension.lowercase(Locale.ROOT) in VIDEO }
        val dirs = photos.mapNotNull { it.parent }.toSet() + directory
        var known = store.rows(dirs)
        val present = photos.map { it.path }.toSet()
        // A vanished photo keeps its row for a while: it may turn up in another directory.
        store.lose(known.filter { it.key !in present && it.value.gone == 0L }.keys)
        store.found(known.filter { it.key in present && it.value.gone > 0 }.keys)
        fun same(f: File, row: Row?) = row != null && row.shot.bytes == f.length() && row.modified == f.lastModified()

        // A photo moved here from elsewhere — by this app's sister, a file manager or by hand — is the photo it was there.
        val unknown = photos.filter { !same(it, known[it.path]) }.map { FileKey(it.path, it.length(), it.lastModified()) }
        if (unknown.isNotEmpty()) {
            val moves = Moves.match(unknown, store.alike(unknown)) { File(it).exists() }
            if (moves.isNotEmpty()) {
                store.move(moves.map { (to, from) -> from to to })
                known = store.rows(dirs)
                Diag.index(context, "scan: ${moves.size} photos known from where they were before")
            }
        }

        val rows = HashMap<String, Row>()
        val fresh = ArrayList<File>()
        photos.forEach { f ->
            val row = known[f.path]
            if (same(f, row)) rows[f.path] = row!! else fresh += f
        }
        progress = Progress(directory, photos.size - fresh.size, photos.size)
        val done = AtomicInteger(photos.size - fresh.size)
        try {
            // In batches, so that what was measured is kept when the scan is stopped half-way.
            fresh.chunked(24).forEach { batch ->
                ensureActive()
                val measured = coroutineScope {
                    batch.map { f -> async(measuring) { read(context.applicationContext, f).also { progress = Progress(directory, done.incrementAndGet(), photos.size) } } }.awaitAll()
                }
                // First seen now: a photo that joins a bundle gone through earlier brings it back.
                val now = System.currentTimeMillis()
                val stamped = measured.map { Row(it.shot, it.modified, it.flags, now, tags = it.tags) }
                store.put(stamped)
                stamped.forEach { rows[it.shot.path] = it }
            }
        } catch (e: CancellationException) {
            Diag.index(context, "scan stopped: ${done.get()} of ${photos.size} photos read, ${System.currentTimeMillis() - started} ms")
            throw e
        } finally {
            progress = null
        }
        val judged = rows.values.filter { it.flags and (FLAG_PROTECTED or FLAG_UNREADABLE) == 0 }
        val shots = judged.map { it.shot }
        Diag.index(context, "scan: ${photos.size} photos, ${fresh.size} newly measured, ${rows.values.count { it.flags and FLAG_PROTECTED != 0 }} moving pictures, $videos videos, ${rows.values.count { it.flags and FLAG_UNREADABLE != 0 }} unreadable, below=$below, model=${!Looker.failed}, finder=${!Finder.failed}, ${System.currentTimeMillis() - started} ms")
        Found(directory, shots, judged.filter { it.flags and FLAG_SETTLED != 0 }.associate { it.shot.path to it.settledAt }, judged.associate { it.shot.path to it.seen }, rows.values.count { it.flags and FLAG_PROTECTED != 0 }, videos, rows.values.count { it.flags and FLAG_UNREADABLE != 0 },
            judged.mapNotNull { r -> r.tags?.let { r.shot.path to it } }.toMap(),
            if (Finder.failed) emptyList() else judged.filter { it.tags == null })
    }

    /**
     * Reads what the search finds [untagged] by, after the bundles are shown: in batches, each
     * written down at once and handed to [onBatch] with how many are done, so that a stop keeps
     * what was read and the next opening carries on from there.
     */
    suspend fun tag(context: Context, directory: String, untagged: List<Row>, onBatch: (Map<String, Tags>, Int) -> Unit) = withContext(Dispatchers.Default) {
        if (untagged.isEmpty() || Finder.failed) return@withContext
        val started = System.currentTimeMillis()
        val store = Store.of(context)
        val tagged = AtomicInteger(0)
        progress = Progress(directory, 0, untagged.size, tagging = true)
        try {
            untagged.chunked(24).forEach { batch ->
                ensureActive()
                val read = coroutineScope {
                    batch.map { row -> async(measuring) { (row.shot.path to tag(context.applicationContext, row)).also { progress = Progress(directory, tagged.incrementAndGet(), untagged.size, tagging = true) } } }.awaitAll()
                }.toMap()
                store.putTags(read)
                onBatch(read, tagged.get())
            }
            Diag.index(context, "tags: ${untagged.size} photos read for the search, ${System.currentTimeMillis() - started} ms")
        } catch (e: CancellationException) {
            Diag.index(context, "tagging stopped: ${tagged.get()} of ${untagged.size} photos read")
            throw e
        } finally {
            progress = null
        }
    }

    private val empty = Measured(0, FloatArray(0), FloatArray(0), 0f, 0f, 0f, 0f, 0f)

    /** Where the file says the photo was taken: latitude and longitude, NaN where it does not. */
    private fun position(exif: ExifInterface?): Pair<Double, Double> {
        val at = FloatArray(2)
        return if (exif != null && runCatching { exif.getLatLong(at) }.getOrDefault(false) && !(at[0] == 0f && at[1] == 0f)) at[0].toDouble() to at[1].toDouble() else Double.NaN to Double.NaN
    }

    /** The tags of a photo measured before they were read: its position, and what the finder sees in it. */
    private fun tag(context: Context, row: Row): Tags {
        val file = File(row.shot.path)
        val (lat, lon) = position(runCatching { ExifInterface(file.path) }.getOrNull())
        val picture = runCatching { picture(file, row.shot.width, row.shot.height) }.getOrNull()
        val things = picture?.let { Finder.see(context, Measure.upright(it, row.shot.rotation))?.things } ?: IntArray(0)
        return Tags(things, lat, lon)
    }

    private fun read(context: Context, file: File): Row {
        val bytes = file.length()
        val modified = file.lastModified()
        var taken = modified
        var rotation = 0
        var moving = MOVING_NAME.matches(file.name)
        var where = Double.NaN to Double.NaN
        runCatching {
            val exif = ExifInterface(file.path)
            where = position(exif)
            (exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif.getAttribute(ExifInterface.TAG_DATETIME))?.let { text ->
                // The wall clock of where the photo was taken, counted as if it showed UTC: only the distance between two photos matters.
                val format = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
                runCatching { format.parse(text) }.getOrNull()?.let { date ->
                    val fraction = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL)?.trim()?.take(3)?.padEnd(3, '0')?.toIntOrNull() ?: 0
                    taken = date.time + fraction
                }
            }
            rotation = when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)) {
                ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
                ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
                ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
                else -> 0
            }
            if (!moving) {
                val xmp = exif.getAttribute(ExifInterface.TAG_XMP).orEmpty()
                moving = xmp.contains("MotionPhoto=\"1\"") || xmp.contains("MicroVideo=\"1\"") || xmp.contains("GCamera:MotionPhoto>1")
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)
        val none = Tags(IntArray(0), where.first, where.second)
        if (moving) return Row(Shot(file.path, bytes, taken, width, height, rotation, empty), modified, FLAG_PROTECTED, tags = none)
        val picture = runCatching { picture(file, width, height) }.getOrNull()
            ?: return Row(Shot(file.path, bytes, taken, width, height, rotation, empty), modified, FLAG_UNREADABLE, tags = none)
        val seen = Finder.see(context, Measure.upright(picture, rotation))
        val tags = if (seen != null) Tags(seen.things, where.first, where.second) else null
        return Row(Shot(file.path, bytes, taken, width, height, rotation, Measure.of(picture, Looker.look(context, Measure.shrink(picture, Looker.SIDE)), seen?.subjects ?: FloatArray(0))), modified, 0, tags = tags)
    }

    /** The photo as a picture of [LONG_SIDE] on its longer side, or as it is where it is smaller. */
    private fun picture(file: File, width: Int, height: Int): Picture? {
        if (width <= 0 || height <= 0) return null
        var sample = 1
        while (max(width, height) / (sample * 2) >= LONG_SIDE) sample *= 2
        val read = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }) ?: return null
        val long = max(read.width, read.height)
        val bitmap = if (long > LONG_SIDE) Bitmap.createScaledBitmap(read, (read.width.toLong() * LONG_SIDE / long).toInt().coerceAtLeast(1), (read.height.toLong() * LONG_SIDE / long).toInt().coerceAtLeast(1), true).also { if (it !== read) read.recycle() } else read
        val w = bitmap.width
        val h = bitmap.height
        val rgb = IntArray(w * h)
        bitmap.getPixels(rgb, 0, w, 0, 0, w, h)
        bitmap.recycle()
        val luma = IntArray(w * h)
        for (i in rgb.indices) {
            val c = rgb[i]
            luma[i] = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
            rgb[i] = c and 0xFFFFFF
        }
        return Picture(w, h, luma, rgb)
    }
}
