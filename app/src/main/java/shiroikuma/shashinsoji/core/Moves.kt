package shiroikuma.shashinsoji.core

/** A file as a move leaves it: its path, its size and its time of change, which a move keeps. */
class FileKey(val path: String, val bytes: Long, val modified: Long)

/**
 * Which photos were moved here from elsewhere: a file that has no row of its own is the photo of
 * a row whose file is gone, when the two have the same size and the same time of change. Only a
 * match that is one to one is taken — two rows for one file, or two files for one row, and the
 * file is new, as if nothing were known of it.
 */
object Moves {
    /** For each of [fresh], the path of the row it was moved from, where there is exactly one; [exists] says whether a row's file is still there. */
    fun match(fresh: List<FileKey>, known: List<FileKey>, exists: (String) -> Boolean): Map<String, String> {
        val freshPaths = fresh.mapTo(HashSet()) { it.path }
        val rows = known.filter { it.path !in freshPaths && !exists(it.path) }.groupBy { it.bytes to it.modified }
        val files = fresh.groupBy { it.bytes to it.modified }
        val out = HashMap<String, String>()
        files.forEach { (key, same) ->
            val from = rows[key] ?: return@forEach
            if (same.size == 1 && from.size == 1) out[same[0].path] = from[0].path
        }
        return out
    }
}
