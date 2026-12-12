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

    /** Why the last reading ended early; null when it did not. */
    var trouble by mutableStateOf<String?>(null)

    /** Raised when the list of directories read before has changed. */
    var places by mutableIntStateOf(0)
        private set

    fun forgotten() { places++ }

    private var shots: List<Shot> = emptyList()
    private var settled: Set<String> = emptySet()
    private var byHand: Map<String, String> = emptyMap()

    fun open(context: Context, directory: String) {
        this.directory = directory
        bundles = emptyList()
        found = null
        shots = emptyList()
        trouble = null
        scanning = true
        ScanService.start(context.applicationContext, directory)
    }

    fun close(context: Context) {
        if (scanning) ScanService.stop(context.applicationContext)
        directory = null
        bundles = emptyList()
        found = null
        shots = emptyList()
    }

    /** What a finished reading brought. */
    suspend fun take(context: Context, result: Found) {
        if (result.directory != directory) return
        shots = result.shots
        settled = result.settled
        byHand = withContext(Dispatchers.IO) { Store.of(context).byHand() }
        found = result
        regroup(context)
        if (result.directory != directory) return
        scanning = false
        withContext(Dispatchers.IO) { Store.of(context).putPlace(Place(result.directory, System.currentTimeMillis(), result.shots.size, bundles.count { it.doomed.isNotEmpty() })) }
        places++
    }

    /** Which directory "Read all directories" is at: its place among them, how many there are, and its path. */
    class Run(val at: Int, val of: Int, val path: String)

    var run by mutableStateOf<Run?>(null)
        private set

    fun runAt(at: Int, of: Int, path: String) { run = Run(at, of, path) }

    fun runEnded() { run = null; looking = null; facing = false; places++ }

    /**
     * What a reading brought of a directory that is not open: its bundles are made and judged as
     * if it were — so that the closer look and the faces are read now and not when it is opened —
     * and how many of them have something to clean is written down.
     */
    suspend fun survey(context: Context, result: Found) {
        val store = Store.of(context)
        val tied = withContext(Dispatchers.IO) { store.byHand() }
        val (junk, sound) = result.shots.partition { Ranking.isJunk(it.measured) }
        val copies = shiroikuma.shashinsoji.scan.Copies.find(context, sound)
        val spare = copies.flatMap { set -> set.drop(1).map { it.path } }.toSet()
        val groups = withContext(Dispatchers.Default) { Grouping.bundles(sound.filter { it.path !in spare }, AppState.rule, tied).filter { group -> group.any { it.path !in result.settled } } }
        try {
            val closer = shiroikuma.shashinsoji.scan.Closer.look(context, groups) { done, total -> looking = if (total == 0) null else done to total }
            facing = true
            val faces = shiroikuma.shashinsoji.scan.Closer.faces(context, groups) { done, total -> looking = if (total == 0) null else done to total }
            val keep = AppState.keep
            val left = withContext(Dispatchers.Default) { groups.count { Bundle(it, keep, closer, faces).doomed.isNotEmpty() } } +
                copies.count { set -> set.any { it.path !in result.settled } } + (if (junk.any { it.path !in result.settled }) 1 else 0)
            withContext(Dispatchers.IO) { store.putPlace(Place(result.directory, System.currentTimeMillis(), result.shots.size, left)) }
            Diag.work(context, "read without opening: ${result.directory}, ${result.shots.size} photos, $left bundles with something to clean")
        } finally {
            looking = null
            facing = false
        }
        places++
    }

    fun scanStopped(of: String) { if (of != directory) return; scanning = false; if (found == null) directory = null }

    fun scanFailed(of: String, e: Exception) { if (of != directory) return; scanning = false; trouble = e.message ?: e.javaClass.simpleName; if (found == null) directory = null }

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
        val gone = settled
        val tied = byHand
        // What shows nothing is in no bundle of a scene; of files that are the same, one is.
        val (junk, sound) = all.partition { Ranking.isJunk(it.measured) }
        val copies = if (context == null) emptyList() else shiroikuma.shashinsoji.scan.Copies.find(context.applicationContext, sound)
        val spare = copies.flatMap { set -> set.drop(1).map { it.path } }.toSet()
        val groups = withContext(Dispatchers.Default) {
            // A bundle that was gone through is not shown again until a new photo joins it.
            Grouping.bundles(sound.filter { it.path !in spare }, rule, tied).filter { group -> group.any { it.path !in gone } }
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

    /** Takes [paths] out of [bundle]: together they are a bundle of their own, a single one stands alone. The bundle the rest is in comes back. */
    suspend fun split(context: Context, bundle: Bundle, paths: Set<String>): Bundle? {
        val rest = bundle.shots.filter { it.path !in paths }
        if (paths.isEmpty() || rest.isEmpty()) return bundle
        val now = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            val store = Store.of(context)
            store.tie(paths, "$now:" + paths.min())
            // The rest stays what it was, whatever the rule would make of it now.
            store.tie(rest.map { it.path }, "$now:" + rest.first().path)
            byHand = store.byHand()
        }
        Diag.work(context, "split by hand: ${paths.size} of ${bundle.shots.size}")
        regroup(context)
        return bundles.firstOrNull { b -> b.shots.any { it.path == rest.first().path } }
    }

    /** Puts [a] and [b] together as one bundle, which comes back. */
    suspend fun merge(context: Context, a: Bundle, b: Bundle): Bundle? {
        val paths = (a.shots + b.shots).map { it.path }
        withContext(Dispatchers.IO) {
            val store = Store.of(context)
            store.tie(paths, "${System.currentTimeMillis()}:" + paths.min())
            byHand = store.byHand()
        }
        Diag.work(context, "merged by hand: ${a.shots.size} + ${b.shots.size}")
        regroup(context)
        return bundles.firstOrNull { made -> made.shots.any { it.path == a.shots.first().path } }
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
        store.settle(kept)
        val gone = doomed.toSet()
        shots = shots.filter { it.path !in gone || java.io.File(it.path).exists() }
        settled = settled + kept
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
