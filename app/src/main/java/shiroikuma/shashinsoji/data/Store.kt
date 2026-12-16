package shiroikuma.shashinsoji.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.nio.ByteBuffer
import shiroikuma.shashinsoji.core.Measured
import shiroikuma.shashinsoji.diag.Diag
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
    /** When its file was found missing; 0 while it is there. */
    val gone: Long = 0,
    /** What the search finds it by; null where that was not read yet, or read by an older [Store.TAGS]. */
    val tags: Tags? = null,
)

/**
 * What the search finds a photo by, besides what is measured for judging it: the classes of
 * COCO the finder is sure of, and where the photo was taken (NaN where the file does not say).
 */
class Tags(val things: IntArray, val lat: Double, val lon: Double) {
    val placed: Boolean get() = !lat.isNaN() && !lon.isNaN()
}

/** A directory that was read before. */
class Place(val path: String, val scanned: Long, val photos: Int, val bundles: Int)

/** A photo in the quarantine. */
class Held(val id: Long, val stored: String, val original: String, val bytes: Long, val moved: Long, val batch: Long)

/**
 * What the app has measured and moved ("soji.db"). A photo is measured once: its row is good for
 * as long as the file keeps its size and its time of change. Photos themselves are never copied.
 */
class Store private constructor(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {
    companion object {
        /** The row of the tally that counts what was removed for good. */
        const val PURGED = ""

        /** Raised with every change of what is measured or how: rows of an older [MEASURE] are measured again. */
        const val MEASURE = 3

        /** Raised with every change of what [Tags] hold or how they are read: older ones are read again. */
        const val TAGS = 1
        const val VERSION = 10
        const val NAME = "soji.db"

        /** A database taken from a backup, waiting for the next start of the app to take the place of [NAME]. */
        private const val RESTORED = "soji-restored.db"

        /** What [NAME] was before the last restore took its place: one, the newest. */
        private const val BEFORE_RESTORE = "soji-before-restore.db"

        /** How long the row of a photo whose file vanished waits for the file to turn up elsewhere. */
        private const val KEEP_GONE = 90L * 24 * 60 * 60 * 1000

        @Volatile private var instance: Store? = null
        fun of(context: Context): Store = instance ?: synchronized(this) { instance ?: context.applicationContext.let { app -> adopt(app); Store(app) }.also { instance = it } }

        /**
         * Whether [file] is a whole database of this app that this build can open: it reads, it
         * passes SQLite's own check, it holds the tables of photos and of the quarantine, and it
         * is not of a later build.
         */
        fun sound(file: File): Boolean = runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.version in 1..VERSION &&
                    db.rawQuery("PRAGMA quick_check", null).use { it.moveToFirst() && it.getString(0) == "ok" } &&
                    db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('photo', 'held')", null).use { it.count == 2 }
            }
        }.getOrDefault(false)

        /** Puts [file], a sound database from a backup, aside to take the place of the database at the next start. */
        fun stage(context: Context, file: File) {
            val staged = context.getDatabasePath(RESTORED)
            SQLiteDatabase.deleteDatabase(staged)
            staged.parentFile?.mkdirs()
            file.copyTo(staged, overwrite = true)
        }

        /**
         * Takes a database put aside by [stage] in place of the live one, before the live one is
         * opened. The quarantine is what lies in it now, not what lay in it when the backup was
         * made: the table of what it holds is carried over from the live database. The live one
         * is kept beside it as it was, once.
         */
        private fun adopt(context: Context) {
            val staged = context.getDatabasePath(RESTORED)
            if (!staged.exists()) return
            val live = context.getDatabasePath(NAME)
            runCatching {
                check(sound(staged)) { "the restored database is not sound" }
                if (live.exists()) {
                    SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                        db.execSQL("ATTACH DATABASE ? AS live", arrayOf(live.path))
                        db.beginTransaction()
                        try {
                            db.execSQL("DELETE FROM held")
                            db.execSQL("INSERT INTO held (id, stored, original, bytes, moved, batch) SELECT id, stored, original, bytes, moved, batch FROM live.held")
                            db.setTransactionSuccessful()
                        } finally {
                            db.endTransaction()
                        }
                        db.execSQL("DETACH DATABASE live")
                    }
                    val before = context.getDatabasePath(BEFORE_RESTORE)
                    SQLiteDatabase.deleteDatabase(before)
                    SQLiteDatabase.openDatabase(live.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.execSQL("VACUUM INTO ?", arrayOf(before.path)) }
                    SQLiteDatabase.deleteDatabase(live)
                }
                check(staged.renameTo(live)) { "the restored database could not take its place" }
                Diag.work(context, "a database from a backup took the place of the one before")
            }.onFailure { Diag.work(context, "a database from a backup was not taken: $it") }
            SQLiteDatabase.deleteDatabase(staged)
        }
    }

    /** A whole and consistent copy of the database into [to], made while it is in use. */
    fun copyTo(to: File) {
        SQLiteDatabase.deleteDatabase(to)
        writableDatabase.execSQL("VACUUM INTO ?", arrayOf(to.path))
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE photo (path TEXT PRIMARY KEY, dir TEXT NOT NULL, bytes INTEGER, modified INTEGER, taken INTEGER, width INTEGER, height INTEGER, rotation INTEGER, flags INTEGER, measure INTEGER, hash INTEGER, signature BLOB, tiles BLOB, high REAL, low REAL, mean REAL, contrast REAL, noise REAL, look BLOB, subjects BLOB, seen INTEGER NOT NULL DEFAULT 0, settled INTEGER NOT NULL DEFAULT 0, gone INTEGER NOT NULL DEFAULT 0, things TEXT, lat REAL, lon REAL, tagged INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE INDEX photo_dir ON photo (dir)")
        db.execSQL("CREATE INDEX photo_file ON photo (bytes, modified)")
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
        if (from < 9) {
            // A photo moved elsewhere is found again by its size and its time of change.
            db.execSQL("ALTER TABLE photo ADD COLUMN gone INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX photo_file ON photo (bytes, modified)")
        }
        if (from < 10) {
            // What the search finds a photo by: read for every photo when its directory is next read.
            db.execSQL("ALTER TABLE photo ADD COLUMN things TEXT")
            db.execSQL("ALTER TABLE photo ADD COLUMN lat REAL")
            db.execSQL("ALTER TABLE photo ADD COLUMN lon REAL")
            db.execSQL("ALTER TABLE photo ADD COLUMN tagged INTEGER NOT NULL DEFAULT 0")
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
            readableDatabase.rawQuery("SELECT path, bytes, modified, taken, width, height, rotation, flags, hash, signature, tiles, high, low, mean, contrast, noise, look, subjects, seen, settled, gone, things, lat, lon, tagged FROM photo WHERE dir = ? AND measure = ?", arrayOf(dir, MEASURE.toString())).use { c ->
                while (c.moveToNext()) {
                    val measured = Measured(c.getLong(8), floats(c.getBlob(9)), floats(c.getBlob(10)), c.getFloat(11), c.getFloat(12), c.getFloat(13), c.getFloat(14), c.getFloat(15), look(c.getBlob(16)), floats(c.getBlob(17)))
                    out[c.getString(0)] = Row(Shot(c.getString(0), c.getLong(1), c.getLong(3), c.getInt(4), c.getInt(5), c.getInt(6), measured), c.getLong(2), c.getInt(7), c.getLong(18), c.getLong(19), c.getLong(20), tags(c, 21))
                }
            }
        }
        return out
    }

    /** The tags in the columns things, lat, lon, tagged from [at] on; null where they are not of this [TAGS]. */
    private fun tags(c: android.database.Cursor, at: Int): Tags? {
        if (c.getInt(at + 3) != TAGS) return null
        val things = c.getString(at).orEmpty().split(',').mapNotNull { it.toIntOrNull() }.toIntArray()
        return Tags(things, if (c.isNull(at + 1)) Double.NaN else c.getDouble(at + 1), if (c.isNull(at + 2)) Double.NaN else c.getDouble(at + 2))
    }

    private fun ContentValues.putTags(tags: Tags?) {
        if (tags == null) { putNull("things"); putNull("lat"); putNull("lon"); put("tagged", 0); return }
        put("things", tags.things.joinToString(","))
        if (tags.placed) { put("lat", tags.lat); put("lon", tags.lon) } else { putNull("lat"); putNull("lon") }
        put("tagged", TAGS)
    }

    /** Writes the tags of photos that have rows, by path. */
    fun putTags(tags: Map<String, Tags>) {
        if (tags.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            tags.forEach { (path, t) -> db.update("photo", ContentValues().apply { putTags(t) }, "path = ?", arrayOf(path)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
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
                    put("mean", m.mean); put("contrast", m.contrast); put("noise", m.noise); put("look", look(m.look)); put("subjects", floats(m.subjects)); put("seen", if (row.seen > 0) row.seen else now); put("settled", row.settledAt); putTags(row.tags)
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

    /** The tables that hold something of a photo under its path. */
    private val ofPhoto = listOf("photo", "byhand", "closer", "faces", "digest")

    /**
     * The files of [paths] are no longer where their rows say. The rows are kept, so that the photo
     * is known again when it turns up in another directory ([alike], [move]); rows that waited
     * longer than [KEEP_GONE] are forgotten.
     */
    fun lose(paths: Collection<String>) {
        val db = writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            paths.forEach { db.execSQL("UPDATE photo SET gone = ? WHERE path = ? AND gone = 0", arrayOf<Any>(now, it)) }
            val stale = db.rawQuery("SELECT path FROM photo WHERE gone > 0 AND gone < ?", arrayOf((now - KEEP_GONE).toString())).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            stale.forEach { path -> ofPhoto.forEach { db.delete(it, "path = ?", arrayOf(path)) } }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** The files of [paths] are there again, where their rows say. */
    fun found(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            paths.forEach { db.execSQL("UPDATE photo SET gone = 0 WHERE path = ?", arrayOf<Any>(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Every row of a file of the same size and time of change as one of [files] — the candidates of a move. */
    fun alike(files: Collection<shiroikuma.shashinsoji.core.FileKey>): List<shiroikuma.shashinsoji.core.FileKey> {
        val db = readableDatabase
        val out = ArrayList<shiroikuma.shashinsoji.core.FileKey>()
        files.map { it.bytes to it.modified }.distinct().forEach { (bytes, modified) ->
            db.rawQuery("SELECT path FROM photo WHERE bytes = ? AND modified = ?", arrayOf(bytes.toString(), modified.toString())).use { c ->
                while (c.moveToNext()) out += shiroikuma.shashinsoji.core.FileKey(c.getString(0), bytes, modified)
            }
        }
        return out
    }

    /**
     * The photos of [moves] (from → to) were moved: their rows follow them, with all that was
     * measured and when they were seen and gone through. A path with no row is left alone; what
     * stood under the new path before is replaced. Returns how many rows moved.
     */
    fun move(moves: List<Pair<String, String>>): Int {
        val db = writableDatabase
        var moved = 0
        db.beginTransaction()
        try {
            moves.forEach { (from, to) ->
                if (from == to) return@forEach
                val known = db.rawQuery("SELECT 1 FROM photo WHERE path = ?", arrayOf(from)).use { it.moveToFirst() }
                if (!known) return@forEach
                ofPhoto.forEach { db.delete(it, "path = ?", arrayOf(to)) }
                db.execSQL("UPDATE photo SET path = ?, dir = ?, gone = 0 WHERE path = ?", arrayOf<Any>(to, java.io.File(to).parent.orEmpty(), from))
                ofPhoto.drop(1).forEach { db.execSQL("UPDATE $it SET path = ? WHERE path = ?", arrayOf<Any>(to, from)) }
                moved++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return moved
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
