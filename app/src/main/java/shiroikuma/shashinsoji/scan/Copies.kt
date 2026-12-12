package shiroikuma.shashinsoji.scan

import android.content.Context
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.Shot
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.diag.Diag

/**
 * Files that are the same, byte for byte: among the photos of the open directory, and between
 * them and the photos of every directory read before. Only files of the same size that also look
 * the same are read through, and what was read of a file is kept.
 */
object Copies {
    /**
     * The sets of copies that hold at least one of [shots]: in each, the copies of the open
     * directory first, then those that lie elsewhere, by path.
     */
    suspend fun find(context: Context, shots: List<Shot>): List<List<Shot>> = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val store = Store.of(context)
        val mine = shots.map { it.path }.toSet()
        fun key(s: Shot) = Triple(s.bytes, s.measured.hash, s.width.toLong() * 100_000 + s.height)
        val alike = HashMap<Triple<Long, Long, Long>, ArrayList<Shot>>()
        shots.forEach { alike.getOrPut(key(it)) { ArrayList() } += it }
        store.others().forEach { other -> if (other.path !in mine) alike[key(other)]?.let { set -> if (File(other.path).isFile) set += other } }
        val candidates = alike.values.filter { it.size >= 2 }
        if (candidates.isEmpty()) return@withContext emptyList()
        val known = store.digests()
        val fresh = ArrayList<Store.Digest>()
        val out = candidates.flatMap { set ->
            ensureActive()
            set.groupBy { s ->
                known[s.path]?.takeIf { it.bytes == s.bytes }?.sum
                    ?: sum(s.path)?.also { fresh += Store.Digest(s.path, s.bytes, it) }
                    // A file that cannot be read is the copy of nothing.
                    ?: ("?" + s.path)
            }.values.filter { same -> same.size >= 2 && same.any { it.path in mine } }
                .map { same -> same.sortedWith(compareBy({ it.path !in mine }, { it.path })) }
        }
        store.putDigests(fresh)
        if (fresh.isNotEmpty() || out.isNotEmpty()) Diag.work(context, "copies: ${candidates.size} sets of files alike in size and look, ${fresh.size} files read through, ${out.size} sets the same byte for byte, ${System.currentTimeMillis() - started} ms")
        out
    }

    /** What the whole content of a file comes to (SHA-256); null where it cannot be read. */
    private fun sum(path: String): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        File(path).inputStream().use { stream ->
            val buffer = ByteArray(1 shl 20)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}
