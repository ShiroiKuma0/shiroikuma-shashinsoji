package shiroikuma.shashinsoji.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import shiroikuma.shashinsoji.core.Measured
import shiroikuma.shashinsoji.core.Shot

/** A photo that is not judged: a moving picture, whose second half a still photo cannot stand for. */
const val FLAG_PROTECTED = 1

/** A file that could not be read as a picture. */
const val FLAG_UNREADABLE = 2

/** A photo of a bundle that was gone through: it is not proposed again until a new photo joins it. */
const val FLAG_SETTLED = 4

/** A photo as it is remembered: the file it was measured from, and what was measured. */
class Row(
    val shot: Shot, val modified: Long, val flags: Int,
    /** When the app first measured the photo; 0 for one measured before that was written down. */
    val seen: Long = 0,
    /** When the photo was gone through; 0 where it was not. */
    val settledAt: Long = 0,
)

/** A directory that was read before. */
class Place(val path: String, val scanned: Long, val photos: Int, val bundles: Int)

/** A photo in the quarantine. */
class Held(val id: Long, val stored: String, val original: String, val bytes: Long, val moved: Long, val batch: Long)

/**
 * What the app has measured and moved ("soji.db"). A photo is measured once: its row is good for
 * as long as the file keeps its size and its time of change. Photos themselves are never copied.
 */
class Store private constructor(context: Context) : SQLiteOpenHelper(context, "soji.db", null, VERSION) {
    companion object {
        /** The row of the tally that counts what was removed for good. */
        const val PURGED = ""

        /** Raised with every change of what is measured or how: rows of an older [MEASURE] are measured again. */
        const val MEASURE = 3
        private const val VERSION = 8

        @Volatile private var instance: Store? = null
        fun of(context: Context): Store = instance ?: synchronized(this) { instance ?: Store(context.applicationContext).also { instance = it } }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE photo (path TEXT PRIMARY KEY, dir TEXT NOT NULL, bytes INTEGER, modified INTEGER, taken INTEGER, width INTEGER, height INTEGER, rotation INTEGER, flags INTEGER, measure INTEGER, hash INTEGER, signature BLOB, tiles BLOB, high REAL, low REAL, mean REAL, contrast REAL, noise REAL, look BLOB, subjects BLOB, seen INTEGER NOT NULL DEFAULT 0, settled INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE INDEX photo_dir ON photo (dir)")
        db.execSQL("CREATE TABLE place (path TEXT PRIMARY KEY, scanned INTEGER, photos INTEGER, bundles INTEGER)")
        db.execSQL("CREATE TABLE held (id INTEGER PRIMARY KEY AUTOINCREMENT, stored TEXT NOT NULL, original TEXT NOT NULL, bytes INTEGER, moved INTEGER, batch INTEGER)")
        // Every time the proposal was changed by hand before a bundle was cleaned: what a later build learns from.
        db.execSQL("CREATE TABLE correction (id INTEGER PRIMARY KEY AUTOINCREMENT, at INTEGER, bundle TEXT, path TEXT, proposed INTEGER, chosen INTEGER, sharpness REAL, exposure REAL, noise REAL, size REAL, score REAL, defects TEXT)")
        byHand(db)
        closer(db)
        faces(db)
        digest(db)
        tally(db)
    }

    private fun digest(db: SQLiteDatabase) {
        // What the whole content of a file comes to, for telling files that are the same byte for byte.
        db.execSQL("CREATE TABLE IF NOT EXISTS digest (path TEXT PRIMARY KEY, bytes INTEGER, sum TEXT NOT NULL)")
    }

    class Digest(val path: String, val bytes: Long, val sum: String)

    fun digests(): Map<String, Digest> = readableDatabase.rawQuery("SELECT path, bytes, sum FROM digest", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), Digest(c.getString(0), c.getLong(1), c.getString(2))) }
    }

    fun putDigests(rows: Collection<Digest>) {
        if (rows.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            rows.forEach { db.insertWithOnConflict("digest", null, ContentValues().apply { put("path", it.path); put("bytes", it.bytes); put("sum", it.sum) }, SQLiteDatabase.CONFLICT_REPLACE) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Every photo that was ever measured, in whatever directory, with only what tells copies: its size and its coarse look. */
    fun others(): List<Shot> = readableDatabase.rawQuery("SELECT path, bytes, taken, width, height, rotation, hash FROM photo WHERE measure = ? AND width > 0", arrayOf(MEASURE.toString())).use { c ->
        buildList { while (c.moveToNext()) add(Shot(c.getString(0), c.getLong(1), c.getLong(2), c.getInt(3), c.getInt(4), c.getInt(5), Measured(c.getLong(6), FloatArray(0), FloatArray(0), 0f, 0f, 0f, 0f, 0f))) }
    }

    private fun faces(db: SQLiteDatabase) {
        // What the faces of a photo of people show: which part was read, how many faces, how many with eyes closed or lowered, how much they smile.
        db.execSQL("CREATE TABLE IF NOT EXISTS faces (path TEXT PRIMARY KEY, bytes INTEGER, spec TEXT NOT NULL, seen INTEGER, closed INTEGER, smile REAL)")
    }

    class Faces(val path: String, val bytes: Long, val spec: String, val seen: Int, val closed: Int, val smile: Float)

    fun faces(): Map<String, Faces> = readableDatabase.rawQuery("SELECT path, bytes, spec, seen, closed, smile FROM faces", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), Faces(c.getString(0), c.getLong(1), c.getString(2), c.getInt(3), c.getInt(4), c.getFloat(5))) }
    }

    fun putFaces(rows: Collection<Faces>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            rows.forEach { db.insertWithOnConflict("faces", null, ContentValues().apply { put("path", it.path); put("bytes", it.bytes); put("spec", it.spec); put("seen", it.seen); put("closed", it.closed); put("smile", it.smile) }, SQLiteDatabase.CONFLICT_REPLACE) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun closer(db: SQLiteDatabase) {
        // The closer look at a finalist: which part of it was read, how much reduced, and the detail found there.
        db.execSQL("CREATE TABLE IF NOT EXISTS closer (path TEXT PRIMARY KEY, bytes INTEGER, spec TEXT NOT NULL, detail REAL)")
    }

    class Closer(val path: String, val bytes: Long, val spec: String, val detail: Float)

    fun closer(): Map<String, Closer> = readableDatabase.rawQuery("SELECT path, bytes, spec, detail FROM closer", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), Closer(c.getString(0), c.getLong(1), c.getString(2), c.getFloat(3))) }
    }

    fun putCloser(rows: Collection<Closer>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            rows.forEach { db.insertWithOnConflict("closer", null, ContentValues().apply { put("path", it.path); put("bytes", it.bytes); put("spec", it.spec); put("detail", it.detail) }, SQLiteDatabase.CONFLICT_REPLACE) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun byHand(db: SQLiteDatabase) {
        // What was put together or taken apart by hand: photos with the same label are one bundle, a label alone stands alone.
        db.execSQL("CREATE TABLE IF NOT EXISTS byhand (path TEXT PRIMARY KEY, label TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, from: Int, to: Int) {
        if (from < 2) {
            db.execSQL("ALTER TABLE photo ADD COLUMN look BLOB")
            byHand(db)
        }
        if (from < 3) db.execSQL("ALTER TABLE photo ADD COLUMN subjects BLOB")
        if (from < 4) closer(db)
        if (from < 5) faces(db)
        if (from < 6) digest(db)
        if (from < 7) {
            tally(db)
            // What the quarantine holds was cleaned away before anything was counted: it is counted now, without its bundles.
            val places = db.rawQuery("SELECT path FROM place", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            db.rawQuery("SELECT original, bytes FROM held", null).use { c -> while (c.moveToNext()) add(db, owner(c.getString(0), places), 1, c.getLong(1), 0) }
        }
        if (from < 8) {
            // When a photo was first measured and when it was gone through: what is there now was all there when anything was gone through.
            db.execSQL("ALTER TABLE photo ADD COLUMN seen INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE photo ADD COLUMN settled INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE photo SET settled = ? WHERE flags & $FLAG_SETTLED != 0", arrayOf<Any>(System.currentTimeMillis()))
        }
    }

    /** A look, a direction of length one, kept as one byte for each of its numbers. */
    private fun look(a: FloatArray): ByteArray = ByteArray(a.size) { (a[it] * 127f).toInt().coerceIn(-127, 127).toByte() }
    private fun look(b: ByteArray?): FloatArray {
        if (b == null || b.isEmpty()) return FloatArray(0)
        val out = FloatArray(b.size) { b[it] / 127f }
        var sum = 0f
        for (v in out) sum += v * v
        val length = kotlin.math.sqrt(sum)
        if (length > 0f) for (i in out.indices) out[i] /= length
        return out
    }

    fun byHand(): Map<String, String> = readableDatabase.rawQuery("SELECT path, label FROM byhand", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
    }

    /** Puts [paths] under one [label]. */
    fun tie(paths: Collection<String>, label: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            paths.forEach { db.insertWithOnConflict("byhand", null, ContentValues().apply { put("path", it); put("label", label) }, SQLiteDatabase.CONFLICT_REPLACE) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Forgets what was put together or taken apart by hand among the photos under [directory]. */
    fun untie(directory: String) { writableDatabase.delete("byhand", "path LIKE ? ESCAPE '\\'", arrayOf(directory.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "/%")) }

    private fun floats(a: FloatArray): ByteArray = ByteBuffer.allocate(a.size * 4).apply { asFloatBuffer().put(a) }.array()
    private fun floats(b: ByteArray?): FloatArray = if (b == null) FloatArray(0) else FloatArray(b.size / 4).also { ByteBuffer.wrap(b).asFloatBuffer().get(it) }

    /** The rows of every photo that lies in one of [dirs], by path. */
    fun rows(dirs: Collection<String>): Map<String, Row> {
        val out = HashMap<String, Row>()
        dirs.forEach { dir ->
            readableDatabase.rawQuery("SELECT path, bytes, modified, taken, width, height, rotation, flags, hash, signature, tiles, high, low, mean, contrast, noise, look, subjects, seen, settled FROM photo WHERE dir = ? AND measure = ?", arrayOf(dir, MEASURE.toString())).use { c ->
                while (c.moveToNext()) {
                    val measured = Measured(c.getLong(8), floats(c.getBlob(9)), floats(c.getBlob(10)), c.getFloat(11), c.getFloat(12), c.getFloat(13), c.getFloat(14), c.getFloat(15), look(c.getBlob(16)), floats(c.getBlob(17)))
                    out[c.getString(0)] = Row(Shot(c.getString(0), c.getLong(1), c.getLong(3), c.getInt(4), c.getInt(5), c.getInt(6), measured), c.getLong(2), c.getInt(7), c.getLong(18), c.getLong(19))
                }
            }
        }
        return out
    }

    fun put(rows: List<Row>) {
        if (rows.isEmpty()) return
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            rows.forEach { row ->
                val s = row.shot
                val m = s.measured
                db.insertWithOnConflict("photo", null, ContentValues().apply {
                    put("path", s.path); put("dir", java.io.File(s.path).parent.orEmpty()); put("bytes", s.bytes); put("modified", row.modified); put("taken", s.taken)
                    put("width", s.width); put("height", s.height); put("rotation", s.rotation); put("flags", row.flags); put("measure", MEASURE)
                    put("hash", m.hash); put("signature", floats(m.signature)); put("tiles", floats(m.tiles)); put("high", m.clippedHigh); put("low", m.clippedLow)
                    put("mean", m.mean); put("contrast", m.contrast); put("noise", m.noise); put("look", look(m.look)); put("subjects", floats(m.subjects)); put("seen", if (row.seen > 0) row.seen else now); put("settled", row.settledAt)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Forgets that the photos under [directory] were gone through: their bundles are proposed again. */
    fun unsettle(directory: String) {
        writableDatabase.execSQL("UPDATE photo SET flags = flags & ~$FLAG_SETTLED, settled = 0 WHERE path LIKE ? ESCAPE '\\'", arrayOf(directory.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "/%"))
    }

    /** Marks [paths] as gone through, at the moment [at]. */
    fun settle(paths: Collection<String>, at: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            paths.forEach { db.execSQL("UPDATE photo SET flags = flags | $FLAG_SETTLED, settled = ? WHERE path = ?", arrayOf<Any>(at, it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun forget(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            paths.forEach { db.delete("photo", "path = ?", arrayOf(it)); db.delete("byhand", "path = ?", arrayOf(it)); db.delete("closer", "path = ?", arrayOf(it)); db.delete("faces", "path = ?", arrayOf(it)); db.delete("digest", "path = ?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun tally(db: SQLiteDatabase) {
        // What was cleaned away in each directory that was opened: photos, their bytes, and the bundles gone through.
        db.execSQL("CREATE TABLE IF NOT EXISTS tally (dir TEXT PRIMARY KEY, photos INTEGER NOT NULL, bytes INTEGER NOT NULL, bundles INTEGER NOT NULL)")
    }

    class Tally(val photos: Int, val bytes: Long, val bundles: Int)

    private fun add(db: SQLiteDatabase, dir: String, photos: Int, bytes: Long, bundles: Int) {
        db.execSQL("INSERT OR IGNORE INTO tally (dir, photos, bytes, bundles) VALUES (?, 0, 0, 0)", arrayOf(dir))
        db.execSQL("UPDATE tally SET photos = MAX(0, photos + ?), bytes = MAX(0, bytes + ?), bundles = MAX(0, bundles + ?) WHERE dir = ?", arrayOf<Any>(photos, bytes, bundles, dir))
    }

    /** Adds to what was cleaned away in [dir]; a photo that is brought back takes away from it. [PURGED] counts what was removed for good. */
    fun tally(dir: String, photos: Int, bytes: Long, bundles: Int) = add(writableDatabase, dir, photos, bytes, bundles)

    fun tallies(): Map<String, Tally> = readableDatabase.rawQuery("SELECT dir, photos, bytes, bundles FROM tally", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), Tally(c.getInt(1), c.getLong(2), c.getInt(3))) }
    }

    /** The directory a photo that lay at [original] is counted in: the deepest one on the list that it lay in or below, else its own. */
    fun owner(original: String, places: List<String> = places().map { it.path }): String =
        places.filter { original.startsWith("$it/") }.maxByOrNull { it.length } ?: original.substringBeforeLast('/')

    /** How many bundles of [path] still have something to clean, as of now. */
    fun setBundles(path: String, bundles: Int) { writableDatabase.execSQL("UPDATE place SET bundles = ? WHERE path = ?", arrayOf<Any>(bundles, path)) }

    /** Puts [path] on the list of directories without reading it; it is read when it is opened. */
    fun addPlace(path: String) { writableDatabase.execSQL("INSERT OR IGNORE INTO place (path, scanned, photos, bundles) VALUES (?, 0, 0, 0)", arrayOf(path)) }

    fun places(): List<Place> = readableDatabase.rawQuery("SELECT path, scanned, photos, bundles FROM place ORDER BY scanned DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(Place(c.getString(0), c.getLong(1), c.getInt(2), c.getInt(3))) }
    }

    fun putPlace(place: Place) {
        writableDatabase.insertWithOnConflict("place", null, ContentValues().apply {
            put("path", place.path); put("scanned", place.scanned); put("photos", place.photos); put("bundles", place.bundles)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun forgetPlace(path: String) { writableDatabase.delete("place", "path = ?", arrayOf(path)) }

    fun held(): List<Held> = readableDatabase.rawQuery("SELECT id, stored, original, bytes, moved, batch FROM held ORDER BY batch DESC, id", null).use { c ->
        buildList { while (c.moveToNext()) add(Held(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getLong(4), c.getLong(5))) }
    }

    fun hold(stored: String, original: String, bytes: Long, moved: Long, batch: Long) {
        writableDatabase.insert("held", null, ContentValues().apply { put("stored", stored); put("original", original); put("bytes", bytes); put("moved", moved); put("batch", batch) })
    }

    fun release(ids: Collection<Long>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { db.delete("held", "id = ?", arrayOf(it.toString())) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    class Correction(val path: String, val proposed: Boolean, val chosen: Boolean, val sharpness: Float, val exposure: Float, val noise: Float, val size: Float, val score: Float, val defects: String)

    /**
     * Every bundle of shots of a scene whose proposal was changed by hand at or after [since], each as its
     * photos; bundles of same files and of photos that show nothing are left out — nothing was judged there.
     */
    fun corrections(since: Long): List<List<shiroikuma.shashinsoji.core.Choice>> {
        val out = LinkedHashMap<String, ArrayList<shiroikuma.shashinsoji.core.Choice>>()
        readableDatabase.rawQuery("SELECT at, bundle, chosen, sharpness, exposure, noise, size, defects FROM correction WHERE at >= ? ORDER BY at, id", arrayOf(since.toString())).use { c ->
            while (c.moveToNext()) {
                val bundle = c.getString(1)
                if (bundle.startsWith("COPIES:") || bundle.startsWith("JUNK:")) continue
                out.getOrPut("${c.getLong(0)}|$bundle") { ArrayList() } += shiroikuma.shashinsoji.core.Choice(c.getFloat(3), c.getFloat(4), c.getFloat(5), c.getFloat(6), shiroikuma.shashinsoji.core.Learning.deducted(c.getString(7).orEmpty()), c.getInt(2) != 0)
            }
        }
        return out.values.toList()
    }

    fun correct(bundle: String, at: Long, rows: List<Correction>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            rows.forEach { r ->
                db.insert("correction", null, ContentValues().apply {
                    put("at", at); put("bundle", bundle); put("path", r.path); put("proposed", if (r.proposed) 1 else 0); put("chosen", if (r.chosen) 1 else 0)
                    put("sharpness", r.sharpness); put("exposure", r.exposure); put("noise", r.noise); put("size", r.size); put("score", r.score); put("defects", r.defects)
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
