package shiroikuma.shashinsoji.core

import kotlin.math.exp

/** One photo of a bundle whose proposal was changed by hand: its shares, what was deducted for its faults, and whether it was kept in the end. */
class Choice(val sharpness: Float, val exposure: Float, val noise: Float, val size: Float, val deducted: Float, val kept: Boolean)

/**
 * Learning from corrections: how much sharpness, exposure, grain and size should count, so that
 * in the bundles that were corrected by hand the photos that were kept come out ahead of those
 * that were cleaned away. It stays near the weights that are set — they are where it starts, and
 * a handful of corrections moves it little.
 */
object Learning {
    /** Corrected bundles it takes before anything is learned. */
    const val NEEDED = 20

    /** How hard the weights that are set hold on: as much as this many corrected bundles. */
    private const val HOLD = 40f

    /** How steeply a wrong order counts. Scores lie between 0 and 1, so a tenth apart is a clear order. */
    private const val STEEP = 12f

    /** What the faults named in [defects] (as written down with a correction) take off a photo's score. */
    fun deducted(defects: String): Float {
        var sum = 0f
        defects.split(',').forEach {
            when (it.trim()) {
                "BLURRED", "EYES" -> sum += 0.30f
                "BLOWN", "DARK" -> sum += 0.15f
            }
        }
        return sum
    }

    /**
     * The weights that fit [bundles] — each the photos of one corrected bundle — best, starting
     * from [set]; [set] itself where there are fewer than [NEEDED] bundles that have both a photo
     * kept and one cleaned away.
     */
    fun fit(bundles: List<List<Choice>>, set: Weights): Weights {
        val useful = bundles.filter { b -> b.any { it.kept } && b.any { !it.kept } }
        if (useful.size < NEEDED) return set
        val total = (set.sharpness + set.exposure + set.noise + set.size).toFloat()
        val start = if (total <= 0f) FloatArray(4) { 0.25f } else floatArrayOf(set.sharpness / total, set.exposure / total, set.noise / total, set.size / total)
        val w = start.copyOf()
        fun shares(c: Choice) = floatArrayOf(c.sharpness, c.exposure, c.noise, c.size)
        val step = 0.5f / (useful.size + HOLD)
        repeat(400) {
            val pull = FloatArray(4)
            useful.forEach { bundle ->
                val kept = bundle.filter { it.kept }
                val gone = bundle.filter { !it.kept }
                val each = 1f / (kept.size * gone.size)
                for (k in kept) for (g in gone) {
                    val a = shares(k)
                    val b = shares(g)
                    var ahead = g.deducted - k.deducted
                    for (i in 0 until 4) ahead += w[i] * (a[i] - b[i])
                    // How wrong the order is: near 1 where the photo that was cleaned away is far ahead, near 0 where the kept one is.
                    val wrong = 1f / (1f + exp(STEEP * ahead))
                    for (i in 0 until 4) pull[i] += each * STEEP * wrong * (a[i] - b[i])
                }
            }
            var sum = 0f
            for (i in 0 until 4) {
                w[i] = (w[i] + step * (pull[i] - 2f * HOLD * (w[i] - start[i]))).coerceAtLeast(0.02f)
                sum += w[i]
            }
            for (i in 0 until 4) w[i] /= sum
        }
        val out = IntArray(4) { Math.round(w[it] * 100f) }
        // Rounded, they still come to a hundred: what is over or short goes to the largest.
        out[out.indices.maxBy { out[it] }] += 100 - out.sum()
        return Weights(out[0], out[1], out[2], out[3])
    }
}
