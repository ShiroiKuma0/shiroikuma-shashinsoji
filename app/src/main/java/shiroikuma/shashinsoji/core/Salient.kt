package shiroikuma.shashinsoji.core

/**
 * The part of the photos of a bundle that sharpness is judged on where the finder saw no animal
 * and no person in them: the middle half of the picture, the same for all its photos.
 *
 * Set by 白い熊's photos (2026-12-12), on 303 bundles in which the finder did see a subject: which
 * rule that does not know the subject puts the photos in the same order as the sharpness on the
 * subject does. Of the pairs with a clear difference: the middle half 77 %, a part found by
 * colour and detail (builds +009 to +011) 73 %, the sharpest quarter of the whole picture 70 %.
 * That part found by colour and detail also lay on the subject less often than the middle does.
 */
object Salient {
    private val MIDDLE = floatArrayOf(0.25f, 0.25f, 0.75f, 0.75f)

    /** The part [photos] are judged on, as left, top, right, bottom in shares of the picture; null where none of them was measured. */
    fun region(photos: List<Measured>): FloatArray? = if (photos.any { it.tiles.size == Measure.TILES * Measure.TILES }) MIDDLE.copyOf() else null

    /** The fine detail of a photo inside [region], from its [tiles]: the mean of the sharpest quarter of the tiles that lie in it. */
    fun detail(tiles: FloatArray, region: FloatArray): Float {
        val n = Measure.TILES
        if (tiles.size != n * n) return 0f
        val x0 = Math.round(region[0] * n).coerceIn(0, n - 1)
        val y0 = Math.round(region[1] * n).coerceIn(0, n - 1)
        val x1 = Math.round(region[2] * n).coerceIn(x0 + 1, n)
        val y1 = Math.round(region[3] * n).coerceIn(y0 + 1, n)
        val inside = ArrayList<Float>()
        for (y in y0 until y1) for (x in x0 until x1) inside += tiles[y * n + x]
        inside.sortDescending()
        val top = maxOf(1, inside.size / 4)
        return inside.take(top).sum() / top
    }
}
