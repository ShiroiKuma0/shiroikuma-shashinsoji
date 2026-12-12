package shiroikuma.shashinsoji.core

import kotlin.math.abs

/** How much each thing counts when the photos of a bundle are compared; any numbers, only their proportion matters. */
class Weights(val sharpness: Int = 60, val exposure: Int = 20, val noise: Int = 10, val size: Int = 10)

/** What is wrong with a photo beside the others of its bundle. Only what was measured is ever named. */
/** What a bundle is: shots of one scene, files that are the same byte for byte, or photos that show nothing. */
enum class Sort { SCENE, COPIES, JUNK }

enum class Defect(val hard: Boolean) {
    /** Nothing to see: black, white, or one even tone. */
    EMPTY(true),
    /** Clearly less sharp than the sharpest of the bundle. */
    BLURRED(true),
    /** Eyes closed or lowered in a face, where another photo of the bundle shows them open. */
    EYES(true),
    /** Somewhat less sharp than the sharpest. */
    SOFT(false),
    /** More burnt out to white than the others. */
    BLOWN(true),
    /** Darker, or more drowned in black, than the others. */
    DARK(true),
    /** More grain than the others. */
    NOISY(false),
    /** Fewer points than the largest. */
    SMALL(false),
}

/** A photo judged within its bundle. Every share is 0–1, and 1 is the best of the bundle. */
class Rated(
    val shot: Shot,
    val sharpness: Float,
    val exposure: Float,
    val noise: Float,
    val size: Float,
    val score: Float,
    val defects: Set<Defect>,
) {
    /** Its place by sharpness alone, 1 the sharpest. */
    var sharpRank = 0
        internal set

    /** Proposed to be kept. */
    var keep = false
        internal set

    /** Kept because it differs from the other keepers, ahead of one with a higher score. */
    var different = false
        internal set

    /** Its exposure is the best of a bundle whose exposures really differ. */
    var bestExposed = false

    /** Its faces smile the most, in a bundle whose smiles really differ. */
    var smiling = false
        internal set

    /** Sharpness was judged on the bundle's subject, and none was found in this photo: it was judged as a whole. */
    var unfound = false
        internal set
}

/** A bundle judged: its photos from the best down, and whether the choice was a close one. */
class Verdict(
    val rated: List<Rated>,
    val nearTie: Boolean,
    /** What sharpness was judged on: the animals or the people of the bundle, or null for the whole picture. */
    val subject: Kind? = null,
    /** The sharpest candidates were compared once more, in a larger picture of the part that counts. */
    val closer: Boolean = false,
    /** The faces of its people were read and compared. */
    val faces: Boolean = false,
    /** Sharpness was judged in the middle of the photos of the bundle. */
    val salient: Boolean = false,
    val sort: Sort = Sort.SCENE,
) {
    val keepers: List<Rated> get() = rated.filter { it.keep }
    val rejects: List<Rated> get() = rated.filter { !it.keep }
}

/** A photo that is looked at more closely, and the part of it that is: left, top, right, bottom as shares of the picture as it lies in its file. */
class Finalist(val shot: Shot, val part: FloatArray)

object Ranking {
    /** In at most this many photos of a bundle the faces are read. */
    private const val FACES = 12

    /** At most this many photos of a bundle are looked at more closely. */
    private const val FINALISTS = 6

    private const val BLURRED_UNDER = 0.50f
    private const val SOFT_UNDER = 0.75f

    // In the closer look every blur weighs far more. Measured on 白い熊's photos (2026-12-12): a blur of
    // 1 point at full size leaves a share of about 0.64, of 1.5 points 0.45, of 2.5 points 0.24.
    private const val CLOSE_BLURRED_UNDER = 0.30f
    private const val CLOSE_SOFT_UNDER = 0.60f
    private const val BLOWN_OVER = 0.04f
    private const val DARK_OVER = 0.08f
    private const val DARKER_BY = 40f
    private const val TIE = 0.04f

    /** Two keepers nearer than this look the same; a different one is preferred. */
    private const val SAME_LOOK = 0.03f
    private const val SAME_SEEN = 0.15f
    private const val DIFFERENT_BONUS = 0.12f

    /**
     * Fine detail of a whole photo, from its tiles: the mean of the sharpest quarter, the middle of
     * the frame counting somewhat more than its edges. What matters in a photo is seldom spread
     * over all of it, and a blurred background must not count against a sharp subject.
     */
    fun detail(tiles: FloatArray): Float {
        val n = Measure.TILES
        if (tiles.size != n * n) return 0f
        val weighted = FloatArray(tiles.size)
        val mid = (n - 1) / 2f
        for (y in 0 until n) for (x in 0 until n) {
            val off = maxOf(abs(x - mid), abs(y - mid)) / mid
            weighted[y * n + x] = tiles[y * n + x] * (1f - 0.3f * off)
        }
        weighted.sortDescending()
        val top = tiles.size / 4
        var sum = 0f
        for (i in 0 until top) sum += weighted[i]
        return sum / top
    }

    private fun median(values: List<Float>): Float = values.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] }

    /**
     * What sharpness is judged on in [bundle], and the detail of each of its photos there. Where
     * most photos show an animal, or people, it is judged on them; a photo in which none was found
     * is judged as a whole.
     */
    private fun coarse(bundle: List<Shot>): Triple<Kind?, List<Float>, FloatArray?> {
        val subject = Kind.entries.map { kind -> kind to bundle.count { Subjects.has(it.measured.subjects, kind) } }
            .filter { it.second >= 2 && it.second * 2 >= bundle.size }.maxByOrNull { it.second }?.first
        // Where the finder saw neither, the part that stands out in the photos is what they are judged on.
        val region = if (subject == null) Salient.region(bundle.map { it.measured }) else null
        return Triple(subject, bundle.map { shot ->
            if (subject != null && Subjects.has(shot.measured.subjects, subject)) Subjects.detail(shot.measured.subjects, subject)
            else if (region != null) Salient.detail(shot.measured.tiles, region)
            else detail(shot.measured.tiles)
        }, region)
    }

    /**
     * Whether a photo shows nothing: nearly one tone, or nearly all of it black or white. Set by
     * 白い熊's photos (2026-12-12): of 1 200, two were so. Too little detail is not enough — the
     * least detailed of those photos were sunsets, views from a plane and a sleeping child.
     */
    fun isJunk(m: Measured): Boolean = m.tiles.isNotEmpty() && (m.contrast < 12f || m.clippedLow > 0.9f || m.clippedHigh > 0.9f)

    /** Files that are the same: [keep] of them stay, the first ones; a close call where they lie in different directories. */
    fun copies(shots: List<Shot>, keep: Int): Verdict {
        val wanted = keep.coerceIn(1, shots.size)
        val rated = shots.mapIndexed { i, shot -> Rated(shot, 1f, 1f, 1f, 1f, 1f, emptySet()).also { it.keep = i < wanted; it.sharpRank = 1 } }
        return Verdict(rated, shots.map { it.path.substringBeforeLast('/') }.distinct().size > 1, sort = Sort.COPIES)
    }

    /** Photos that show nothing: all are proposed to be cleaned away, and it is always a close call — each stands alone. */
    fun junk(shots: List<Shot>): Verdict = Verdict(shots.map { Rated(it, 0f, 0f, 0f, 0f, 0f, setOf(Defect.EMPTY)) }, true, sort = Sort.JUNK)

    /** The part of a photo its sharpest tiles lie in, as shares of the picture. */
    fun sharpPart(tiles: FloatArray): FloatArray {
        val n = Measure.TILES
        if (tiles.size != n * n) return floatArrayOf(0f, 0f, 1f, 1f)
        val best = tiles.indices.sortedByDescending { tiles[it] }.take(tiles.size / 4)
        return floatArrayOf(best.minOf { it % n } / n.toFloat(), best.minOf { it / n } / n.toFloat(), (best.maxOf { it % n } + 1) / n.toFloat(), (best.maxOf { it / n } + 1) / n.toFloat())
    }

    /**
     * The part of each photo of [bundle] that sharpness is judged on, by path, for showing them
     * beside each other: its own animal or people, or the part the sharpest photo is sharp in —
     * left out where that is nearly the whole picture. As shares of the picture as it lies in its file.
     */
    fun parts(bundle: List<Shot>): Map<String, FloatArray> {
        if (bundle.size < 2) return emptyMap()
        val (subject, detail, region) = coarse(bundle)
        if (subject != null) return bundle.filter { Subjects.has(it.measured.subjects, subject) }.associate { it.path to Subjects.lying(it.measured.subjects, subject, it.rotation) }
        if (region != null) return bundle.associate { it.path to region }
        val part = sharpPart(bundle[detail.indices.maxBy { detail[it] }].measured.tiles)
        if ((part[2] - part[0]) * (part[3] - part[1]) > 0.6f) return emptyMap()
        return bundle.associate { it.path to part }
    }

    /**
     * The photos of [bundle] that are worth a closer look — those not clearly less sharp than the
     * sharpest, where there are two or more — each with the part to look at: its own animal or
     * people where the bundle is judged on them, otherwise the part the sharpest photo is sharp in,
     * the same for all.
     */
    fun finalists(bundle: List<Shot>): List<Finalist> {
        if (bundle.size < 2) return emptyList()
        val (subject, detail, region) = coarse(bundle)
        val sharpest = detail.max()
        if (sharpest <= 0f) return emptyList()
        val order = bundle.indices
            .filter { detail[it] >= SOFT_UNDER * sharpest && (subject == null || Subjects.has(bundle[it].measured.subjects, subject)) }
            .sortedWith(compareByDescending<Int> { detail[it] }.thenBy { bundle[it].path }).take(FINALISTS)
        if (order.size < 2) return emptyList()
        val whole = if (subject == null) region ?: sharpPart(bundle[order.first()].measured.tiles) else null
        return order.map { i -> Finalist(bundle[i], whole ?: Subjects.lying(bundle[i].measured.subjects, subject!!, bundle[i].rotation)) }
    }

    /**
     * The photos of [bundle] whose faces are worth reading — those that show people, where the
     * bundle is judged on its people — each with the part its people are in.
     */
    fun faceCandidates(bundle: List<Shot>): List<Finalist> {
        if (bundle.size < 2) return emptyList()
        val (subject, detail) = coarse(bundle)
        if (subject != Kind.PERSON) return emptyList()
        return bundle.indices.filter { Subjects.has(bundle[it].measured.subjects, Kind.PERSON) }
            .sortedWith(compareByDescending<Int> { detail[it] }.thenBy { bundle[it].path }).take(FACES)
            .map { Finalist(bundle[it], Subjects.lying(bundle[it].measured.subjects, Kind.PERSON, bundle[it].rotation)) }
    }

    /**
     * Judges [bundle] and proposes [keep] of its photos. [closer] holds the detail found by the
     * closer look, by path: where it has all the finalists, they are compared by it. [faces] holds
     * what the faces show, by path: where two or more photos of a bundle of people have faces, eyes
     * closed or lowered count against a photo and the widest smile for it.
     */
    fun rate(bundle: List<Shot>, keep: Int, weights: Weights = Weights(), closer: Map<String, Float> = emptyMap(), faces: Map<String, FaceRead> = emptyMap()): Verdict {
        if (bundle.isEmpty()) return Verdict(emptyList(), false, null)
        val near = if (closer.isEmpty()) emptyList() else finalists(bundle).map { it.shot.path }
        val close = near.isNotEmpty() && near.all { (closer[it] ?: 0f) > 0f }
        val closest = if (close) near.maxOf { closer.getValue(it) } else 1f
        val (subject, detail, region) = coarse(bundle)
        val read = if (subject == Kind.PERSON) bundle.mapNotNull { s -> faces[s.path]?.takeIf { it.seen > 0 }?.let { s.path to it } }.toMap() else emptyMap()
        val judgedFaces = read.size >= 2
        val fewestClosed = read.values.minOfOrNull { it.closed } ?: 0
        val widest = read.values.maxOfOrNull { it.smile } ?: 0f
        val smilesDiffer = judgedFaces && widest - read.values.minOf { it.smile } > 0.3f
        val sharpest = detail.max().coerceAtLeast(1e-6f)
        val highMedian = median(bundle.map { it.measured.clippedHigh })
        val lowMedian = median(bundle.map { it.measured.clippedLow })
        val meanMedian = median(bundle.map { it.measured.mean })
        val noises = bundle.map { it.measured.noise.coerceAtLeast(0.5f) }
        val quietest = noises.min()
        val noiseMedian = median(noises)
        val largest = bundle.maxOf { it.pixels }.coerceAtLeast(1)
        val total = (weights.sharpness + weights.exposure + weights.noise + weights.size).coerceAtLeast(1).toFloat()

        val rated = bundle.mapIndexed { i, shot ->
            val m = shot.measured
            val sharp = if (close && shot.path in near) closer.getValue(shot.path) / closest else detail[i] / sharpest
            val high = (m.clippedHigh - highMedian).coerceAtLeast(0f)
            val low = (m.clippedLow - lowMedian).coerceAtLeast(0f)
            val darker = (meanMedian - m.mean).coerceAtLeast(0f)
            val exposure = (1f - high * 4f - low * 2f - abs(m.mean - meanMedian) / 255f).coerceIn(0f, 1f)
            val noise = quietest / noises[i]
            val size = shot.pixels.toFloat() / largest
            val face = if (judgedFaces) read[shot.path] else null
            val smiling = smilesDiffer && face != null && face.smile >= widest - 0.1f
            val defects = buildSet {
                if (face != null && face.closed > fewestClosed) add(Defect.EYES)
                val looked = close && shot.path in near
                if (sharp < (if (looked) CLOSE_BLURRED_UNDER else BLURRED_UNDER)) add(Defect.BLURRED) else if (sharp < (if (looked) CLOSE_SOFT_UNDER else SOFT_UNDER)) add(Defect.SOFT)
                if (high > BLOWN_OVER) add(Defect.BLOWN)
                if (low > DARK_OVER || darker > DARKER_BY) add(Defect.DARK)
                if (noises[i] > noiseMedian * 1.6f && noises[i] > 2f) add(Defect.NOISY)
                if (size < 0.5f) add(Defect.SMALL)
            }
            var score = (weights.sharpness * sharp + weights.exposure * exposure + weights.noise * noise + weights.size * size) / total
            // What is plainly wrong with a photo counts before everything that is merely better or worse.
            if (Defect.BLURRED in defects) score -= 0.30f
            if (Defect.EYES in defects) score -= 0.30f
            if (smiling) score += 0.05f
            if (Defect.BLOWN in defects) score -= 0.15f
            if (Defect.DARK in defects) score -= 0.15f
            Rated(shot, sharp, exposure, noise, size, score, defects).also { it.unfound = subject != null && !Subjects.has(m.subjects, subject); it.smiling = smiling }
        }.sortedWith(compareByDescending<Rated> { it.score }.thenBy { it.shot.taken }.thenBy { it.shot.path })

        rated.sortedByDescending { it.sharpness }.forEachIndexed { i, r -> r.sharpRank = i + 1 }
        if (rated.maxOf { it.exposure } - rated.minOf { it.exposure } > 0.05f) rated.maxBy { it.exposure }.bestExposed = true

        // The keepers: the best first; then, each time, the one that adds most — its score, and a
        // little for not looking like those already kept, so that two keepers are not one picture twice.
        val wanted = keep.coerceIn(1, rated.size)
        val kept = ArrayList<Rated>()
        while (kept.size < wanted) {
            val left = rated.filter { it !in kept }
            val next = if (kept.isEmpty()) left.first() else left.maxBy { it.score + bonus(it, kept) }
            if (kept.isNotEmpty() && next !== left.first()) next.different = true
            next.keep = true
            kept += next
        }
        val worstKept = kept.minOf { it.score }
        val bestLeft = rated.filter { !it.keep }.maxOfOrNull { it.score }
        return Verdict(rated, bestLeft != null && worstKept - bestLeft < TIE, subject, close, judgedFaces, region != null)
    }

    private fun bonus(candidate: Rated, kept: List<Rated>): Float {
        val look = candidate.shot.measured.look
        // By what the model saw where it read the photos; by colours and layout where it did not.
        if (look.isNotEmpty() && kept.all { it.shot.measured.look.size == look.size }) {
            return DIFFERENT_BONUS * (kept.minOf { Measure.unlike(it.shot.measured.look, look) } / SAME_SEEN).coerceAtMost(1f)
        }
        val nearest = kept.minOf { Measure.distance(it.shot.measured.signature, candidate.shot.measured.signature) }
        return DIFFERENT_BONUS * (nearest / SAME_LOOK).coerceAtMost(1f)
    }
}
