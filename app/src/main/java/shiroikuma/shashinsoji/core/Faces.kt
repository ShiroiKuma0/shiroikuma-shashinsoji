package shiroikuma.shashinsoji.core

import kotlin.math.exp
import kotlin.math.sqrt

/** What was read in the faces of one photo: how many faces, how many of them with eyes closed or lowered, and how much they smile (0–1, the mean). */
class FaceRead(val seen: Int, val closed: Int, val smile: Float)

/** Finding faces, and what counts as eyes that are closed. */
object Faces {
    /** The side of the square the face finder is shown. */
    const val SIDE = 640

    /** At most this many faces of a photo are read: the surest ones. */
    const val MOST = 4

    /** A face narrower than this many points of the picture it was found in is not read: too small to tell. */
    const val SMALLEST = 56f

    private const val SURE = 0.6f

    class Box(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val sure: Float)

    /**
     * The faces among the finder's answers, on its grids of 8, 16 and 32 points: for every place
     * how sure it is of a face ([cls] and [obj]) and where the face is ([bbox], four numbers a
     * place). The frames are in points of the picture, which was shrunk by [scale].
     */
    fun boxes(cls: List<FloatArray>, obj: List<FloatArray>, bbox: List<FloatArray>, scale: Float): List<Box> {
        val found = ArrayList<Box>()
        intArrayOf(8, 16, 32).forEachIndexed { level, stride ->
            val n = SIDE / stride
            for (i in 0 until n * n) {
                val sure = sqrt(cls[level][i].coerceIn(0f, 1f) * obj[level][i].coerceIn(0f, 1f))
                if (sure < SURE) continue
                val b = bbox[level]
                val cx = (i % n + b[i * 4]) * stride
                val cy = (i / n + b[i * 4 + 1]) * stride
                val w = exp(b[i * 4 + 2]) * stride
                val h = exp(b[i * 4 + 3]) * stride
                found += Box((cx - w / 2) / scale, (cy - h / 2) / scale, (cx + w / 2) / scale, (cy + h / 2) / scale, sure)
            }
        }
        // The finder names one face several times over: of frames that overlap, the surest stays.
        val kept = ArrayList<Box>()
        found.sortedByDescending { it.sure }.forEach { b -> if (kept.none { overlap(it, b) > 0.3f }) kept += b }
        return kept.take(MOST)
    }

    private fun overlap(a: Box, b: Box): Float {
        val w = (minOf(a.x1, b.x1) - maxOf(a.x0, b.x0)).coerceAtLeast(0f)
        val h = (minOf(a.y1, b.y1) - maxOf(a.y0, b.y0)).coerceAtLeast(0f)
        val both = (a.x1 - a.x0) * (a.y1 - a.y0) + (b.x1 - b.x0) * (b.y1 - b.y0) - w * h
        return if (both > 0f) w * h / both else 0f
    }

    /**
     * Whether a face has its eyes closed or lowered, from how far each lid is down and how much
     * the face smiles (each 0–1). Seen on 白い熊's photos (2026-12-12): closed and lowered eyes
     * read 0.5 to 0.8 on both lids, and so do the narrowed eyes of a laughing face — which is
     * therefore left out. Closed and lowered cannot be told apart.
     */
    fun closed(leftLid: Float, rightLid: Float, smile: Float): Boolean = minOf(leftLid, rightLid) >= 0.5f && smile < 0.6f
}
