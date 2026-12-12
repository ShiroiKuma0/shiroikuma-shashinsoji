package shiroikuma.shashinsoji.core

/** One photo as the grouping and the ranking see it. */
class Shot(
    val path: String,
    val bytes: Long,
    /** When it was taken, in milliseconds; the file's own time where the photo says nothing. */
    val taken: Long,
    val width: Int,
    val height: Int,
    /** How far the picture has to be turned to stand upright, in degrees. */
    val rotation: Int,
    val measured: Measured,
) {
    val pixels: Long get() = width.toLong() * height
}

/**
 * When two photos count as shots of the same scene. Photos are only ever compared within one
 * session — a run of photos with no pause longer than [sessionGap] — and two taken within
 * [burst] of each other need to look less alike than two taken minutes apart.
 */
class GroupRule(
    /** 0 puts much together, 100 only what is nearly the same. */
    val strictness: Int = 50,
    val sessionGap: Long = 5 * 60_000L,
    val burst: Long = 4_000L,
    /** Whole events as one bundle, where the default is shots of the same pose only. */
    val wide: Boolean = false,
) {
    /** How far apart two photos taken well apart may look. */
    val tight: Float = 0.20f - 0.0016f * strictness.coerceIn(0, 100)

    /** How far apart two photos taken right after each other may look. */
    val loose: Float = tight * 1.6f

    /**
     * The same two bounds for photos the model has read: how unlike their looks may be. Set by
     * 白い熊's own camera photos (22 000 of them, 2026-12-12).
     *
     * By default only shots of the same pose belong together: retakes of one pose were 0.06 to
     * 0.17 apart, other poses of the same minute from 0.22 on, so the bound is 0.20 — and it is
     * not widened for quick succession, because a dog at play changes its pose within a second.
     *
     * With [wide] every photo of one event is put together, for thinning out a long series:
     * neighbours up to about 0.35 apart showed one situation, from 0.45 on mostly another.
     */
    val tightLook: Float = if (wide) 0.55f - 0.004f * strictness.coerceIn(0, 100) else 0.36f - 0.0032f * strictness.coerceIn(0, 100)
    val looseLook: Float = if (wide) minOf(tightLook * 1.3f, 0.65f) else tightLook

    /** The distance allowed between two photos taken [apart] milliseconds from each other. */
    fun allowed(apart: Long): Float = between(apart, tight, loose)

    /** How unlike the looks of two photos taken [apart] milliseconds from each other may be. */
    fun allowedLook(apart: Long): Float = between(apart, tightLook, looseLook)

    private fun between(apart: Long, tight: Float, loose: Float): Float = when {
        apart <= burst -> loose
        apart >= burst * 10 -> tight
        else -> loose + (tight - loose) * (apart - burst) / (burst * 9f)
    }
}

object Grouping {
    /** A session larger than this is cut at its longest pauses, so that comparing every pair stays quick. */
    private const val SESSION_MAX = 400

    /** Two pictures whose hashes differ in no more bits than this are the same picture, whatever the colours say. */
    private const val SAME_BITS = 5

    /**
     * The bundles of [shots]: every group of two or more shots of the same scene, in the order
     * they were taken. A photo that stands alone is in no bundle.
     */
    fun bundles(shots: List<Shot>, rule: GroupRule, byHand: Map<String, String> = emptyMap()): List<List<Shot>> {
        val sorted = shots.sortedWith(compareBy({ it.taken }, { it.path }))
        // What was put together by hand stays as it was put: those photos are not compared at all.
        val (tied, free) = sorted.partition { it.path in byHand }
        val made = tied.groupBy { byHand.getValue(it.path) }.values
        val found = sessions(free, rule.sessionGap).flatMap { cluster(it, rule) }
        return (made + found).filter { it.size >= 2 }.sortedBy { it.first().taken }
    }

    /**
     * How unlike the photos of [shots] look to the model, counted over every pair of one session:
     * twenty steps of 0.05, for pairs taken in quick succession and for the others. It names no
     * photo; the diagnostics write it down so that the bounds can be set by what real photos show.
     */
    fun spread(shots: List<Shot>, rule: GroupRule): Pair<IntArray, IntArray> {
        val quick = IntArray(20)
        val slow = IntArray(20)
        sessions(shots.sortedWith(compareBy({ it.taken }, { it.path })), rule.sessionGap).forEach { session ->
            for (i in session.indices) for (j in i + 1 until session.size) {
                val a = session[i]; val b = session[j]
                if (a.measured.look.isEmpty() || a.measured.look.size != b.measured.look.size) continue
                val step = (Measure.unlike(a.measured.look, b.measured.look) / 0.05f).toInt().coerceIn(0, 19)
                if (kotlin.math.abs(a.taken - b.taken) <= rule.burst) quick[step]++ else slow[step]++
            }
        }
        return quick to slow
    }

    /** [sorted] cut wherever the pause is longer than [gap], and further at the longest pauses while a part is too large. */
    fun sessions(sorted: List<Shot>, gap: Long): List<List<Shot>> {
        val out = ArrayList<List<Shot>>()
        var from = 0
        for (i in 1..sorted.size) {
            if (i == sorted.size || sorted[i].taken - sorted[i - 1].taken > gap) {
                if (i > from) out += sorted.subList(from, i)
                from = i
            }
        }
        return out.flatMap(::halved)
    }

    private fun halved(session: List<Shot>): List<List<Shot>> {
        if (session.size <= SESSION_MAX) return listOf(session)
        // Cut at the longest pause that leaves both parts with a fair share.
        val low = session.size / 4
        val high = session.size - low
        var at = session.size / 2
        var longest = -1L
        for (i in low..high) {
            val pause = session[i].taken - session[i - 1].taken
            if (pause > longest) { longest = pause; at = i }
        }
        return halved(session.subList(0, at)) + halved(session.subList(at, session.size))
    }

    /** How far apart two shots are, as a share of what the rule allows them: under 1 they belong together. */
    fun apartness(a: Shot, b: Shot, rule: GroupRule): Float {
        val apart = kotlin.math.abs(a.taken - b.taken)
        val la = a.measured.look
        val lb = b.measured.look
        // By what the model saw where it read both; by colours and layout where it did not.
        val seen = la.isNotEmpty() && la.size == lb.size
        var distance = if (seen) Measure.unlike(la, lb) else Measure.distance(a.measured.signature, b.measured.signature)
        val allowed = if (seen) rule.allowedLook(apart) else rule.allowed(apart)
        if (Measure.hamming(a.measured.hash, b.measured.hash) <= SAME_BITS) distance = minOf(distance, allowed * 0.4f)
        return distance / allowed
    }

    /**
     * The shots of one session put together by average linkage: the two groups that are nearest on
     * average join, until no two groups are near enough. Judging by the average keeps a slow pan
     * across the sky from chaining into one bundle, as joining by the nearest pair would.
     */
    private fun cluster(session: List<Shot>, rule: GroupRule): List<List<Shot>> {
        val n = session.size
        if (n < 2) return emptyList()
        val distance = Array(n) { FloatArray(n) }
        for (i in 0 until n) for (j in i + 1 until n) {
            val d = apartness(session[i], session[j], rule)
            distance[i][j] = d; distance[j][i] = d
        }
        val members = Array<MutableList<Int>?>(n) { mutableListOf(it) }
        while (true) {
            var best = 1f
            var a = -1
            var b = -1
            for (i in 0 until n) {
                if (members[i] == null) continue
                for (j in i + 1 until n) {
                    if (members[j] == null) continue
                    if (distance[i][j] < best) { best = distance[i][j]; a = i; b = j }
                }
            }
            if (a < 0) break
            val na = members[a]!!.size
            val nb = members[b]!!.size
            for (k in 0 until n) {
                if (k == a || k == b || members[k] == null) continue
                val d = (distance[a][k] * na + distance[b][k] * nb) / (na + nb)
                distance[a][k] = d; distance[k][a] = d
            }
            members[a]!!.addAll(members[b]!!)
            members[b] = null
        }
        return members.filterNotNull().map { group -> group.sorted().map { session[it] } }.sortedBy { it.first().taken }
    }
}
