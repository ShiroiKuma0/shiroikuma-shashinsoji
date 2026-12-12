package shiroikuma.shashinsoji.core

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * What is measured in one photo, from one small picture of it: [luma] holds the brightness of
 * every point (0–255), row after row, and [rgb] the colours (0xRRGGBB) of the same points.
 * Nothing here knows Android; the scan hands the numbers in.
 */
class Picture(val width: Int, val height: Int, val luma: IntArray, val rgb: IntArray) {
    init { require(luma.size == width * height && rgb.size == width * height) { "picture of the wrong size" } }
}

/** Everything the ranking and the grouping read of a photo. */
class Measured(
    /** 64 bits: whether each point of a 9 × 8 grid is brighter than its right neighbour. */
    val hash: Long,
    /** The look of the scene: the colours of a coarse grid and how the colours are spread. */
    val signature: FloatArray,
    /** How much fine detail each tile of a [Measure.TILES] × [Measure.TILES] grid holds, row after row. */
    val tiles: FloatArray,
    /** The share of points burnt out to white, 0–1. */
    val clippedHigh: Float,
    /** The share of points drowned in black, 0–1. */
    val clippedLow: Float,
    /** The mean brightness, 0–255. */
    val mean: Float,
    /** The spread between the dark and the bright end (5th to 95th percentile), 0–255. */
    val contrast: Float,
    /** The grain, as the brightness wobble of the flattest tiles. */
    val noise: Float,
    /** What the scene looks like to the model, as a direction of length one; empty where no model read the photo. */
    val look: FloatArray = FloatArray(0),
    /** Where its animals and its people are and how much detail they hold ([Subjects]); empty where nothing looked for them. */
    val subjects: FloatArray = FloatArray(0),
)

object Measure {
    const val TILES = 8

    /** The grid of the signature and the steps of its colour spread. */
    private const val GRID = 4
    private const val HUES = 12
    private const val LEVELS = 6

    /** The length of a signature. */
    const val SIGNATURE = GRID * GRID * 3 + HUES + LEVELS

    fun of(p: Picture, look: FloatArray = FloatArray(0), subjects: FloatArray = FloatArray(0)): Measured {
        val histogram = IntArray(256)
        var sum = 0L
        for (v in p.luma) { histogram[v.coerceIn(0, 255)]++; sum += v }
        val n = p.luma.size.toFloat()
        var high = 0
        for (v in 250..255) high += histogram[v]
        var low = 0
        for (v in 0..5) low += histogram[v]
        return Measured(
            hash = hash(p),
            signature = signature(p),
            tiles = tiles(p),
            clippedHigh = high / n,
            clippedLow = low / n,
            mean = sum / n,
            contrast = (percentile(histogram, 0.95f) - percentile(histogram, 0.05f)).toFloat(),
            noise = noise(p),
            look = look,
            subjects = subjects,
        )
    }

    private fun percentile(histogram: IntArray, share: Float): Int {
        val target = histogram.sum() * share
        var seen = 0
        for (v in histogram.indices) { seen += histogram[v]; if (seen >= target) return v }
        return 255
    }

    /** The mean brightness of the box of the picture that cell ([cx], [cy]) of a [cols] × [rows] grid covers. */
    private fun cell(p: Picture, cx: Int, cy: Int, cols: Int, rows: Int): Float {
        val x0 = cx * p.width / cols
        val x1 = maxOf(x0 + 1, (cx + 1) * p.width / cols)
        val y0 = cy * p.height / rows
        val y1 = maxOf(y0 + 1, (cy + 1) * p.height / rows)
        var sum = 0L
        for (y in y0 until y1) for (x in x0 until x1) sum += p.luma[y * p.width + x]
        return sum.toFloat() / ((x1 - x0) * (y1 - y0))
    }

    fun hash(p: Picture): Long {
        var bits = 0L
        for (y in 0 until 8) {
            var left = cell(p, 0, y, 9, 8)
            for (x in 1..8) {
                val right = cell(p, x, y, 9, 8)
                bits = (bits shl 1) or (if (left > right) 1L else 0L)
                left = right
            }
        }
        return bits
    }

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /**
     * The look of the scene, so that two shots of it are near each other even when what is in
     * them has moved: the mean colour of each cell of a 4 × 4 grid, then the shares of twelve
     * hues among the coloured points and of six steps of brightness. Every part is 0–1.
     */
    fun signature(p: Picture): FloatArray {
        val out = FloatArray(SIGNATURE)
        val counts = IntArray(GRID * GRID)
        val hues = FloatArray(HUES)
        val levels = FloatArray(LEVELS)
        var coloured = 0f
        for (y in 0 until p.height) {
            val gy = y * GRID / p.height
            for (x in 0 until p.width) {
                val c = p.rgb[y * p.width + x]
                val r = (c shr 16) and 255
                val g = (c shr 8) and 255
                val b = c and 255
                val at = (gy * GRID + x * GRID / p.width)
                out[at * 3] += r; out[at * 3 + 1] += g; out[at * 3 + 2] += b
                counts[at]++
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                levels[(max * LEVELS / 256)]++
                val chroma = max - min
                // A grey point has no hue to speak of.
                if (chroma >= 24) {
                    val hue = when (max) {
                        r -> ((g - b).toFloat() / chroma + 6f) % 6f
                        g -> (b - r).toFloat() / chroma + 2f
                        else -> (r - g).toFloat() / chroma + 4f
                    }
                    hues[(hue / 6f * HUES).toInt().coerceIn(0, HUES - 1)] += chroma / 255f
                    coloured += chroma / 255f
                }
            }
        }
        for (i in counts.indices) if (counts[i] > 0) for (k in 0..2) out[i * 3 + k] = out[i * 3 + k] / counts[i] / 255f
        val base = GRID * GRID * 3
        // A picture with hardly any colour has no hues: they stay 0 rather than magnify a trace.
        val floor = p.luma.size * 0.01f
        for (i in 0 until HUES) out[base + i] = hues[i] / maxOf(coloured, floor)
        for (i in 0 until LEVELS) out[base + HUES + i] = levels[i] / p.luma.size
        return out
    }

    /**
     * How far apart two signatures are, 0 (the same look) to about 1 (nothing in common): the
     * colours of the grid count for half, the spread of hues and of brightness for the other half.
     */
    fun distance(a: FloatArray, b: FloatArray): Float {
        if (a.size != SIGNATURE || b.size != SIGNATURE) return 1f
        val base = GRID * GRID * 3
        var grid = 0f
        for (i in 0 until base) grid += abs(a[i] - b[i])
        grid /= base
        var hue = 0f
        for (i in base until base + HUES) hue += abs(a[i] - b[i])
        var level = 0f
        for (i in base + HUES until SIGNATURE) level += abs(a[i] - b[i])
        // A spread differs by 2 at most; the grid's colours seldom by more than a third on average.
        return (grid * 3f).coerceAtMost(1f) * 0.5f + hue / 2f * 0.25f + level / 2f * 0.25f
    }

    /**
     * Fine detail per tile: the mean squared slope of the brightness (Tenengrad), after the
     * brightness was smoothed once so that grain counts for less than edges.
     */
    fun tiles(p: Picture): FloatArray {
        val w = p.width
        val h = p.height
        val out = FloatArray(TILES * TILES)
        if (w < TILES * 4 || h < TILES * 4) return out
        val soft = smoothed(p)
        val sums = DoubleArray(TILES * TILES)
        val counts = IntArray(TILES * TILES)
        for (y in 1 until h - 1) {
            val ty = y * TILES / h
            for (x in 1 until w - 1) {
                val i = y * w + x
                val gx = soft[i - w + 1] + 2 * soft[i + 1] + soft[i + w + 1] - soft[i - w - 1] - 2 * soft[i - 1] - soft[i + w - 1]
                val gy = soft[i + w - 1] + 2 * soft[i + w] + soft[i + w + 1] - soft[i - w - 1] - 2 * soft[i - w] - soft[i - w + 1]
                val at = ty * TILES + x * TILES / w
                sums[at] += (gx * gx + gy * gy).toDouble()
                counts[at]++
            }
        }
        for (i in out.indices) out[i] = if (counts[i] > 0) (sums[i] / counts[i]).toFloat() else 0f
        return out
    }

    /** The brightness with every point replaced by the mean of itself and its eight neighbours. */
    private fun smoothed(p: Picture): IntArray {
        val w = p.width
        val h = p.height
        val out = p.luma.copyOf()
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            out[i] = (p.luma[i - w - 1] + p.luma[i - w] + p.luma[i - w + 1] + p.luma[i - 1] + p.luma[i] + p.luma[i + 1] + p.luma[i + w - 1] + p.luma[i + w] + p.luma[i + w + 1]) / 9
        }
        return out
    }

    /**
     * The grain: Immerkær's measure — what is left of the brightness when everything smooth and
     * every straight edge is taken out — over each tile, and of the tiles the quiet fifth, since
     * a tile full of grass says nothing about grain.
     */
    fun noise(p: Picture): Float {
        val w = p.width
        val h = p.height
        if (w < TILES * 4 || h < TILES * 4) return 0f
        val sums = DoubleArray(TILES * TILES)
        val counts = IntArray(TILES * TILES)
        val l = p.luma
        for (y in 1 until h - 1) {
            val ty = y * TILES / h
            for (x in 1 until w - 1) {
                val i = y * w + x
                val v = l[i - w - 1] - 2 * l[i - w] + l[i - w + 1] - 2 * l[i - 1] + 4 * l[i] - 2 * l[i + 1] + l[i + w - 1] - 2 * l[i + w] + l[i + w + 1]
                val at = ty * TILES + x * TILES / w
                sums[at] += abs(v).toDouble()
                counts[at]++
            }
        }
        val perTile = (0 until TILES * TILES).filter { counts[it] > 0 }.map { (sums[it] / counts[it] * sqrt(Math.PI / 2) / 6.0).toFloat() }.sorted()
        if (perTile.isEmpty()) return 0f
        val quiet = perTile.take(maxOf(1, perTile.size / 5))
        return quiet.sum() / quiet.size
    }

    /**
     * [p] squeezed into a square of [side] points, each the mean colour (0xRRGGBB) of the part of
     * the picture it covers: what the model is shown.
     */
    fun shrink(p: Picture, side: Int): IntArray {
        val out = IntArray(side * side)
        for (y in 0 until side) {
            val y0 = y * p.height / side
            val y1 = maxOf(y0 + 1, (y + 1) * p.height / side)
            for (x in 0 until side) {
                val x0 = x * p.width / side
                val x1 = maxOf(x0 + 1, (x + 1) * p.width / side)
                var r = 0; var g = 0; var b = 0
                for (yy in y0 until y1) {
                    var i = yy * p.width + x0
                    for (xx in x0 until x1) {
                        val c = p.rgb[i++]
                        r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255
                    }
                }
                val n = (y1 - y0) * (x1 - x0)
                out[y * side + x] = ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
        return out
    }

    /** How unlike two looks are: 0 for the same, 1 for nothing in common. */
    fun unlike(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return (1f - dot).coerceIn(0f, 2f)
    }

    /** [p] turned by [rotation] degrees clockwise (0, 90, 180 or 270), so that it stands upright. */
    fun upright(p: Picture, rotation: Int): Picture {
        val w = p.width
        val h = p.height
        return when (((rotation % 360) + 360) % 360) {
            90 -> turned(p, h, w) { x, y -> (h - 1 - x) * w + y }
            180 -> turned(p, w, h) { x, y -> (h - 1 - y) * w + (w - 1 - x) }
            270 -> turned(p, h, w) { x, y -> x * w + (w - 1 - y) }
            else -> p
        }
    }

    private inline fun turned(p: Picture, width: Int, height: Int, from: (Int, Int) -> Int): Picture {
        val luma = IntArray(width * height)
        val rgb = IntArray(width * height)
        for (y in 0 until height) for (x in 0 until width) {
            val i = from(x, y)
            luma[y * width + x] = p.luma[i]
            rgb[y * width + x] = p.rgb[i]
        }
        return Picture(width, height, luma, rgb)
    }

    /**
     * The fine detail inside a part of [p], given as shares of its width and height: the part is
     * cut into 4 × 4 tiles and the mean of the sharpest quarter counts, as for a whole photo — a
     * frame around a dog holds grass too, and the grass must not count against the dog.
     */
    fun detail(p: Picture, left: Float, top: Float, right: Float, bottom: Float): Float {
        val x0 = (left * p.width).toInt().coerceIn(1, p.width - 2)
        val y0 = (top * p.height).toInt().coerceIn(1, p.height - 2)
        val x1 = (right * p.width).toInt().coerceIn(x0 + 1, p.width - 1)
        val y1 = (bottom * p.height).toInt().coerceIn(y0 + 1, p.height - 1)
        if (x1 - x0 < 16 || y1 - y0 < 16) return 0f
        val soft = smoothed(p)
        val w = p.width
        val n = 4
        val sums = DoubleArray(n * n)
        val counts = IntArray(n * n)
        for (y in y0 until y1) {
            val ty = (y - y0) * n / (y1 - y0)
            for (x in x0 until x1) {
                val i = y * w + x
                val gx = soft[i - w + 1] + 2 * soft[i + 1] + soft[i + w + 1] - soft[i - w - 1] - 2 * soft[i - 1] - soft[i + w - 1]
                val gy = soft[i + w - 1] + 2 * soft[i + w] + soft[i + w + 1] - soft[i - w - 1] - 2 * soft[i - w] - soft[i - w + 1]
                val at = ty * n + (x - x0) * n / (x1 - x0)
                sums[at] += (gx * gx + gy * gy).toDouble()
                counts[at]++
            }
        }
        val tiles = FloatArray(n * n) { if (counts[it] > 0) (sums[it] / counts[it]).toFloat() else 0f }
        tiles.sortDescending()
        return (tiles[0] + tiles[1] + tiles[2] + tiles[3]) / 4f
    }
}
