package shiroikuma.shashinsoji.ui

import android.content.Context
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.Facts
import shiroikuma.shashinsoji.core.Lookup
import shiroikuma.shashinsoji.core.Places
import shiroikuma.shashinsoji.core.Subjects
import shiroikuma.shashinsoji.diag.Diag

/**
 * The search of the bundles screen: the words each photo of the open directory can be found by
 * ([Lookup]), made once per photo off the main thread, with the place names of [Places].
 */
object Finding {
    private val lock = Mutex()
    private var places: Places? = null
    private var placesFailed = false

    /** The words of each photo, by path, for the directory they were made for. */
    private var words = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()
    private var made: String? = null

    private val languages = listOf(Locale.ENGLISH, Locale.JAPANESE, Locale.forLanguageTag("cs"))
    private val countries = HashMap<String, List<String>>()

    private fun countryNames(code: String): List<String> = countries.getOrPut(code) {
        val l = Locale.Builder().setRegion(code).build()
        languages.map { l.getDisplayCountry(it) }.filter { it.isNotBlank() && it != code }.distinct()
    }

    private fun places(context: Context): Places? {
        places?.let { return it }
        if (placesFailed) return null
        return try {
            val started = System.currentTimeMillis()
            GZIPInputStream(context.assets.open("places.tsv.gz")).bufferedReader().use { Places.read(it) }.also {
                places = it
                Diag.work(context, "places read in ${System.currentTimeMillis() - started} ms")
            }
        } catch (e: Exception) {
            placesFailed = true
            Diag.work(context, "places not read: ${e.javaClass.simpleName} ${e.message}")
            null
        }
    }

    /** The keys of the bundles of [bundles] that [query] finds; null while the query is empty. */
    suspend fun find(context: Context, directory: String, bundles: List<Bundle>, query: String): Set<String>? {
        val q = Lookup.query(query)
        if (q.isEmpty()) return null
        return withContext(Dispatchers.Default) {
            lock.withLock {
                if (made != directory) { words = java.util.concurrent.ConcurrentHashMap(); made = directory }
                val tags = Desk.tags
                val atlas = if (tags.values.any { it.placed }) places(context.applicationContext) else null
                bundles.filter { b ->
                    b.shots.any { shot ->
                        val w = words.getOrPut(shot.path) {
                            val t = tags[shot.path]
                            val where = if (t != null && t.placed) atlas?.at(t.lat, t.lon) else null
                            Lookup.of(Facts(shot.path, shot.taken, t?.things ?: IntArray(0), shot.measured.subjects.takeIf { it.size == Subjects.SIZE } ?: Subjects.none, shot.measured.signature, b.facesOf(shot.path), where), ::countryNames)
                        }
                        Lookup.matches(q, w)
                    }
                }.mapTo(HashSet()) { it.key }
            }
        }
    }

    /** Lets go of what was made for a directory that was closed. */
    fun forget() { words = java.util.concurrent.ConcurrentHashMap(); made = null }

    /** Lets go of the words of [paths], which were read for the search since. */
    fun renew(paths: Collection<String>) { paths.forEach { words.remove(it) } }
}
