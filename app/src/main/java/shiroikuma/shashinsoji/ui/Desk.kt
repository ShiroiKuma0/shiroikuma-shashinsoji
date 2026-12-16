package shiroikuma.shashinsoji.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shiroikuma.shashinsoji.core.Grouping
import shiroikuma.shashinsoji.core.Learning
import shiroikuma.shashinsoji.core.Ranking
import shiroikuma.shashinsoji.core.Rated
import shiroikuma.shashinsoji.core.Shot
import shiroikuma.shashinsoji.core.Sort
import shiroikuma.shashinsoji.core.Verdict
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.data.Place
import shiroikuma.shashinsoji.data.Store
import shiroikuma.shashinsoji.diag.Diag
import shiroikuma.shashinsoji.files.Quarantine
import shiroikuma.shashinsoji.scan.Found
import shiroikuma.shashinsoji.scan.ScanService

/** Shots of one scene, judged, with what was changed by hand. */
class Bundle(val shots: List<Shot>, keep: Int, private val closer: Map<String, Float> = emptyMap(), private val faces: Map<String, shiroikuma.shashinsoji.core.FaceRead> = emptyMap(), val sort: Sort = Sort.SCENE) {
    /** What was read in the faces of the photo at [path], where they were read. */
    fun facesOf(path: String): shiroikuma.shashinsoji.core.FaceRead? = faces[path]

    /** What the bundle is known by: its first photo, and what it is where it is not shots of a scene. */
    val key: String = (if (sort == Sort.SCENE) "" else sort.name + ":") + shots.first().path

    private fun judge(count: Int): Verdict = when (sort) {
        Sort.SCENE -> Ranking.rate(shots, count, AppState.weights, closer, faces)
        Sort.COPIES -> Ranking.copies(shots, count)
        Sort.JUNK -> Ranking.junk(shots)
    }

    var keepCount by mutableIntStateOf(when (sort) { Sort.SCENE -> keep.coerceIn(1, shots.size); Sort.COPIES -> 1; Sort.JUNK -> 0 })
        private set
    var verdict by mutableStateOf(judge(when (sort) { Sort.SCENE -> keep; else -> 1 }))
        private set

    /** What was decided by hand, by path: true keeps a photo, false cleans it away. */
    val chosen = mutableStateMapOf<String, Boolean>()

    fun keeps(rated: Rated): Boolean = chosen[rated.shot.path] ?: rated.keep

    fun toggle(rated: Rated) {
        val next = !keeps(rated)
        if (next == rated.keep) chosen.remove(rated.shot.path) else chosen[rated.shot.path] = next
    }

    fun keep(count: Int) {
        if (sort == Sort.JUNK) return
        keepCount = count.coerceIn(1, shots.size)
        verdict = judge(keepCount)
    }

    /** The photos as they are shown: those proposed to be kept first, then the others, each from the best down. */
    val order: List<Rated> get() = verdict.rated.sortedBy { !it.keep }

    val doomed: List<Rated> get() = verdict.rated.filter { !keeps(it) }
    val gain: Long get() = doomed.sumOf { it.shot.bytes }
    val bytes: Long = shots.sumOf { it.bytes }
    val from: Long = shots.minOf { it.taken }
    val to: Long = shots.maxOf { it.taken }
}

/** Bundles taken in the same year, month or day, under what that time is called; one group without a name where nothing is grouped. */
class Period(val name: String?, val bundles: List<Bundle>)

/**
 * [bundles] as the overview shows them, by how it is set: ordered by what there is to gain or by
 * when they were taken, and grouped by year, month or day. Groups follow one another by time —
 * the newest first, unless the oldest is asked for first.
 */
fun arranged(bundles: List<Bundle>, order: Int = AppState.int(AppState.ORDER), groups: Int = AppState.int(AppState.GROUPS)): List<Period> {
    val sorted = when (order) { 1 -> bundles.sortedBy { it.from }; 2 -> bundles.sortedByDescending { it.from }; else -> bundles }
    val pattern = when (groups) { 1 -> "yyyy"; 2 -> "yyyy-MM"; 3 -> "yyyy-MM-dd"; else -> return listOf(Period(null, sorted)) }
    val named = sorted.groupBy { Words.moment(it.from, pattern) }
    return (if (order == 1) named.keys.sorted() else named.keys.sortedDescending()).map { Period(it, named.getValue(it)) }
}

/** The directory that is being worked on: its photos, its bundles, and the reading of it. */
object Desk {
    var directory by mutableStateOf<String?>(null)
        private set
    var bundles by mutableStateOf<List<Bundle>>(emptyList())
        private set
    var found by mutableStateOf<Found?>(null)
        private set
    var scanning by mutableStateOf(false)
        private set

    /** How far the closer look at the sharpest candidates is: done and of how many; null when none is running. */
    var looking by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    /** What [looking] counts are the photos whose faces are read. */
    var facing by mutableStateOf(false)
        private set

    /** How far the reading for the search is, done and of how many; null when none is running. */
    var searchReading by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    /** Raised whenever photos were read for the search, so that a search runs again. */
    var tagRound by mutableIntStateOf(0)
        private set

    /** What the search finds each photo of the open directory by, where it was read. */
    val tags = java.util.concurrent.ConcurrentHashMap<String, shiroikuma.shashinsoji.data.Tags>()

    /** The reading for the search of [of] has [done] photos of [total], or ended where [done] is null. */
    fun tagging(of: String, done: Int?, total: Int) { if (of != directory) return; searchReading = done?.let { it to total } }

    /** Photos of [of] read for the search: their words are made anew. */
    fun tagged(of: String, read: Map<String, shiroikuma.shashinsoji.data.Tags>, done: Int, total: Int) {
        if (of != directory) return
        tags.putAll(read)
        Finding.renew(read.keys)
        searchReading = done to total
        tagRound++
    }

    /** Why the last reading ended early; null when it did not. */
    var trouble by mutableStateOf<String?>(null)

    /** Raised when the list of directories read before has changed. */
    var places by mutableIntStateOf(0)
        private set

    fun forgotten() { places++ }

    private var shots: List<Shot> = emptyList()
    private var settled: Map<String, Long> = emptyMap()
    private var seen: Map<String, Long> = emptyMap()

    /** What was gone through is proposed again, for as long as this directory stays open. */
    var again by mutableStateOf(false)
        private set
    private var byHand: Map<String, String> = emptyMap()

    /** Opens [directory] and has it read; [below] says for this reading whether the directories under it are read too, null leaves that to the setting. */
    fun open(context: Context, directory: String, below: Boolean? = null) {
        this.directory = directory
        bundles = emptyList()
        found = null
        shots = emptyList()
        trouble = null
        again = false
        scanning = true
        searchReading = null
        tags.clear()
        ScanService.start(context.applicationContext, directory, below)
    }

    /** The bundle that is shown and holds the photo at [path]. */
    fun bundleOf(path: String): Bundle? = bundles.firstOrNull { b -> b.shots.any { it.path == path } }

    /** Whether the photo at [path] is among those read in the open directory. */
    fun read(path: String): Boolean = shots.any { it.path == path }

    /** Whether the photo at [path] was gone through, and is not shown again for that. */
    fun wentThrough(path: String): Boolean = !again && path in settled

    fun close(context: Context) {
        if (scanning || searchReading != null) ScanService.stop(context.applicationContext)
        searchReading = null
        tags.clear()
        Finding.forget()
        directory = null
        bundles = emptyList()
        found = null
        shots = emptyList()
        again = false
    }

    /** What a finished reading brought. */
    suspend fun take(context: Context, result: Found) {
        if (result.directory != directory) return
        shots = result.shots
        settled = result.settled
        seen = result.seen
        tags.clear()
        tags.putAll(result.tags)
        byHand = withContext(Dispatchers.IO) { Store.of(context).byHand() }
        found = result
        regroup(context)
        if (result.directory != directory) return
        scanning = false
        withContext(Dispatchers.IO) { Store.of(context).putPlace(Place(result.directory, System.currentTimeMillis(), result.shots.size, bundles.count { it.doomed.isNotEmpty() })) }
        places++
    }

    fun scanStopped(of: String) { if (of != directory) return; scanning = false; searchReading = null; if (found == null) directory = null }

    fun scanFailed(of: String, e: Exception) { if (of != directory) return; scanning = false; searchReading = null; trouble = e.message ?: e.javaClass.simpleName; if (found == null) directory = null }

    /**
     * Puts the photos together anew, by the rule as it is set now and by what was put together by
     * hand. What was decided in a bundle that stays the same is kept. The comparing runs off the
     * main thread.
     */
    suspend fun regroup(context: Context? = null) {
        val all = shots
        if (all.isEmpty()) { bundles = emptyList(); return }
        val started = System.currentTimeMillis()
        val before = bundles.associateBy { it.key }
        val keep = AppState.keep
        val rule = AppState.rule
        val gone = if (again) emptyMap() else settled
        val known = seen
        val tied = byHand
        // What shows nothing is in no bundle of a scene; of files that are the same, one is.
        val (junk, sound) = all.partition { Ranking.isJunk(it.measured) }
        val copies = if (context == null) emptyList() else shiroikuma.shashinsoji.scan.Copies.find(context.applicationContext, sound)
        val spare = copies.flatMap { set -> set.drop(1).map { it.path } }.toSet()
        val groups = withContext(Dispatchers.Default) {
            // What was gone through is not shown again until a new photo joins it.
            Grouping.unsettled(Grouping.bundles(sound.filter { it.path !in spare }, rule, tied), gone, known)
        }
        val closer = if (context == null) emptyMap() else try {
            shiroikuma.shashinsoji.scan.Closer.look(context.applicationContext, groups) { done, total -> looking = if (total == 0) null else done to total }
        } finally {
            looking = null
        }
        val faces = if (context == null) emptyMap() else try {
            facing = true
            shiroikuma.shashinsoji.scan.Closer.faces(context.applicationContext, groups) { done, total -> looking = if (total == 0) null else done to total }
        } finally {
            looking = null
            facing = false
        }
        val made = withContext(Dispatchers.Default) {
            groups
                .map { group ->
                    Bundle(group, keep, closer, faces).also { made ->
                        before[made.key]?.takeIf { old -> old.shots.size == made.shots.size }?.let { old -> made.chosen.putAll(old.chosen) }
                    }
                }
                .plus(copies.filter { set -> set.any { it.path !in gone } }.map { set -> Bundle(set, 1, sort = Sort.COPIES).also { made -> before[made.key]?.takeIf { old -> old.shots.size == made.shots.size }?.let { old -> made.chosen.putAll(old.chosen) } } })
                .plus(junk.filter { it.path !in gone }.let { left -> if (left.isEmpty()) emptyList() else listOf(Bundle(left, 0, sort = Sort.JUNK).also { made -> before[made.key]?.takeIf { old -> old.shots.size == made.shots.size }?.let { old -> made.chosen.putAll(old.chosen) } }) })
                .sortedByDescending { it.gain }
        }
        if (all !== shots) return
        bundles = made
        if (context != null && Diag.workOn) {
            Diag.work(context, "grouping: ${all.size} photos, ${made.size} bundles, ${tied.size} tied by hand, strictness ${rule.strictness}, ${System.currentTimeMillis() - started} ms")
            val (quick, slow) = withContext(Dispatchers.Default) { Grouping.spread(all, rule) }
            Diag.work(context, "unlikeness in steps of 0.05, quick succession: ${quick.joinToString(" ")}")
            Diag.work(context, "unlikeness in steps of 0.05, further apart: ${slow.joinToString(" ")}")
            Diag.work(context, "sizes of the bundles: ${made.map { it.shots.size }.sortedDescending().joinToString(" ")}")
        }
    }

    /**
     * Takes [bundle] apart into [parts], each the paths of its photos: every part of two or more
     * is a bundle of its own, a single photo stands alone. They stay as they are put, whatever the
     * rule would make of them. The first bundle among them comes back.
     */
    suspend fun split(context: Context, bundle: Bundle, parts: List<List<String>>): Bundle? {
        val whole = parts.filter { it.isNotEmpty() }
        if (whole.size < 2) return bundle
        val now = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            val store = Store.of(context)
            whole.forEach { part -> store.tie(part, "$now:" + part.min()) }
            byHand = store.byHand()
        }
        Diag.work(context, "split by hand: ${bundle.shots.size} into ${whole.joinToString(" + ") { it.size.toString() }}")
        regroup(context)
        val firsts = whole.filter { it.size >= 2 }.map { it.first() }
        return firsts.firstNotNullOfOrNull { first -> bundles.firstOrNull { b -> b.shots.any { it.path == first } } }
    }

    /** Puts [a] and every bundle of [others] together as one bundle, which comes back. */
    suspend fun merge(context: Context, a: Bundle, others: List<Bundle>): Bundle? {
        val paths = (listOf(a) + others).flatMap { it.shots }.map { it.path }.distinct()
        withContext(Dispatchers.IO) {
            val store = Store.of(context)
            store.tie(paths, "${System.currentTimeMillis()}:" + paths.min())
            byHand = store.byHand()
        }
        Diag.work(context, "merged by hand: ${a.shots.size} + ${others.joinToString(" + ") { it.shots.size.toString() }}")
        regroup(context)
        return bundles.firstOrNull { made -> made.shots.any { it.path == a.shots.first().path } }
    }

    /** How many photos of the open directory were gone through. */
    val goneThrough: Int get() { bundles; return shots.count { it.path in settled } }

    /** Proposes what was gone through again, or no longer — until the directory is closed. Nothing that is remembered changes. */
    suspend fun showAgain(context: Context, on: Boolean) {
        again = on
        Diag.work(context, "what was gone through is shown again: $on")
        regroup(context)
    }

    /** Forgets for good that the photos of the open directory were gone through. */
    suspend fun unsettle(context: Context) {
        val of = directory ?: return
        withContext(Dispatchers.IO) { Store.of(context).unsettle(of) }
        Diag.work(context, "forgot what was gone through: ${settled.size} photos")
        settled = emptyMap()
        again = false
        regroup(context)
        withContext(Dispatchers.IO) { Store.of(context).setBundles(of, bundles.count { it.doomed.isNotEmpty() }) }
        places++
    }

    /** How many photos of the open directory were put together or taken apart by hand. */
    val tiedByHand: Int get() { bundles; return shots.count { it.path in byHand } }

    /** Forgets what was put together or taken apart by hand in the open directory. */
    suspend fun untie(context: Context) {
        val of = directory ?: return
        withContext(Dispatchers.IO) {
            val store = Store.of(context)
            store.untie(of)
            byHand = store.byHand()
        }
        regroup(context)
    }

    /**
     * Learns from the corrections made so far: where there are enough, the weights that fit them
     * are written down for the bundles made from now on. The weights that are set stay as they are.
     */
    suspend fun learn(context: Context) = withContext(Dispatchers.IO) {
        val records = Store.of(context).corrections(AppState.string(AppState.LEARN_SINCE, "0").toLongOrNull() ?: 0L)
        val useful = records.count { b -> b.any { it.kept } && b.any { !it.kept } }
        val set = AppState.setWeights
        val fitted = if (useful >= Learning.NEEDED) Learning.fit(records, set) else null
        AppState.learned(fitted, useful)
        Diag.work(context, "learning: $useful corrected bundles, set ${set.sharpness}/${set.exposure}/${set.noise}/${set.size}, learned ${fitted?.let { "${it.sharpness}/${it.exposure}/${it.noise}/${it.size}" } ?: "nothing yet"}")
    }

    /** Goes through every bundle of [which], one after the other; what was moved in all of them comes back. */
    suspend fun cleanAll(context: Context, which: List<Bundle>): Quarantine.Moved {
        var count = 0
        var bytes = 0L
        var failed = 0
        which.forEach { bundle ->
            val moved = clean(context, bundle)
            count += moved.count; bytes += moved.bytes; failed += moved.failed
        }
        Diag.work(context, "cleaned ${which.size} bundles at once: $count photos moved, $failed not")
        return Quarantine.Moved(count, bytes, failed)
    }

    /**
     * Goes through [bundle]: what is not kept moves to the quarantine, what is kept is marked as
     * gone through. Where the proposal was changed by hand, the change is written down.
     */
    suspend fun clean(context: Context, bundle: Bundle): Quarantine.Moved = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val store = Store.of(app)
        val verdict: Verdict = bundle.verdict
        if (bundle.chosen.isNotEmpty()) {
            store.correct(bundle.key, System.currentTimeMillis(), verdict.rated.map { r ->
                Store.Correction(r.shot.path, r.keep, bundle.keeps(r), r.sharpness, r.exposure, r.noise, r.size, r.score, r.defects.joinToString(",") { it.name })
            })
        }
        val doomed = bundle.doomed.map { it.shot.path }
        val moved = if (doomed.isEmpty()) Quarantine.Moved(0, 0, 0) else Quarantine.move(app, doomed)
        val kept = verdict.rated.filter { bundle.keeps(it) }.map { it.shot.path }
        val now = System.currentTimeMillis()
        store.settle(kept, now)
        val gone = doomed.toSet()
        shots = shots.filter { it.path !in gone || java.io.File(it.path).exists() }
        settled = settled + kept.associateWith { now }
        // A photo may be in two bundles — a copy that is kept, and a shot of a scene: whatever holds a photo that is gone now is put away until the bundles are made anew.
        bundles = bundles.filter { it !== bundle && it.shots.none { shot -> shot.path in gone } }
        directory?.let { of ->
            store.tally(of, moved.count, moved.bytes, 1)
            store.setBundles(of, bundles.count { it.doomed.isNotEmpty() })
        }
        if (bundle.chosen.isNotEmpty() && bundle.sort == Sort.SCENE) runCatching { learn(app) }
        moved
    }
}
