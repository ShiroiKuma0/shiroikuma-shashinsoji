package shiroikuma.shashinsoji.core

import kotlin.math.exp

/** What a photo may be of, as far as the app can find it. */
enum class Kind { ANIMAL, PERSON }

/**
 * Where the subjects of a photo are, and how much fine detail they hold. A photo's subjects are
 * ten numbers — for the animals and then for the people: the frame around them (left, top, right,
 * bottom, as shares of the upright picture) and their detail; a detail below zero means none was
 * found.
 */
object Subjects {
    const val SIZE = 10

    /** The side of the square the finder is shown, and the grey its empty part is filled with. */
    const val SIDE = 416
    const val FILL = 0x727272

    /** What the finder must be this sure of, and how small a share of the picture a subject may be. */
    private const val SURE = 0.35f
    private const val SMALLEST = 0.015f

    /** At most this many of a kind count: the surest ones. */
    private const val MOST = 3

    val none: FloatArray get() = FloatArray(SIZE) { if (it % 5 == 4) -1f else 0f }

    fun has(subjects: FloatArray, kind: Kind): Boolean = subjects.size == SIZE && subjects[kind.ordinal * 5 + 4] >= 0f
    fun detail(subjects: FloatArray, kind: Kind): Float = subjects[kind.ordinal * 5 + 4]

    /**
     * The frame around the [kind] of [subjects] as it lies in the file of a photo that has to be
     * turned by [rotation] degrees to stand upright: left, top, right, bottom as shares.
     */
    fun lying(subjects: FloatArray, kind: Kind, rotation: Int): FloatArray {
        val o = kind.ordinal * 5
        val l = subjects[o]; val t = subjects[o + 1]; val r = subjects[o + 2]; val b = subjects[o + 3]
        return when (((rotation % 360) + 360) % 360) {
            90 -> floatArrayOf(t, 1f - r, b, 1f - l)
            180 -> floatArrayOf(1f - r, 1f - b, 1f - l, 1f - t)
            270 -> floatArrayOf(1f - b, l, 1f - t, r)
            else -> floatArrayOf(l, t, r, b)
        }
    }

    /** The kind the finder's class [index] belongs to (the 80 classes of COCO): people, and every animal as one kind. */
    fun kind(index: Int): Kind? = when (index) {
        0 -> Kind.PERSON
        in 14..23 -> Kind.ANIMAL
        else -> null
    }

    /**
     * [p] fitted into a square of [SIDE] from its upper left corner, the rest grey; each point the
     * mean colour of what it covers. The share by which the picture was shrunk comes back with it.
     */
    fun letterbox(p: Picture): Pair<IntArray, Float> {
        val scale = minOf(SIDE.toFloat() / p.width, SIDE.toFloat() / p.height)
        val w = (p.width * scale).toInt().coerceIn(1, SIDE)
        val h = (p.height * scale).toInt().coerceIn(1, SIDE)
        val out = IntArray(SIDE * SIDE) { FILL }
        for (y in 0 until h) {
            val y0 = y * p.height / h
            val y1 = maxOf(y0 + 1, (y + 1) * p.height / h)
            for (x in 0 until w) {
                val x0 = x * p.width / w
                val x1 = maxOf(x0 + 1, (x + 1) * p.width / w)
                var r = 0; var g = 0; var b = 0
                for (yy in y0 until y1) {
                    var i = yy * p.width + x0
                    for (xx in x0 until x1) {
                        val c = p.rgb[i++]
                        r += (c shr 16) and 255; g += (c shr 8) and 255; b += c and 255
                    }
                }
                val n = (y1 - y0) * (x1 - x0)
                out[y * SIDE + x] = ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
        return out to w.toFloat() / p.width
    }

    /**
     * The frames around the animals and the people among the finder's answers [rows] — one row for
     * each place it looked at, on grids of 8, 16 and 32 points: where, how large, how sure that
     * something is there, and how sure of each class. The frames are shares of a picture [width] ×
     * [height] that was shrunk by [scale]; every detail is left at "none found".
     */
    fun frames(rows: Array<FloatArray>, scale: Float, width: Int, height: Int): FloatArray {
        class Box(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val sure: Float)
        val found = Array(Kind.entries.size) { ArrayList<Box>() }
        var at = 0
        for (stride in intArrayOf(8, 16, 32)) {
            val n = SIDE / stride
            for (gy in 0 until n) for (gx in 0 until n) {
                val row = rows[at++]
                val there = row[4]
                if (there < SURE) continue
                var best = -1
                var sure = 0f
                for (c in 5 until row.size) if (row[c] > sure) { sure = row[c]; best = c - 5 }
                sure *= there
                val kind = kind(best) ?: continue
                if (sure < SURE) continue
                val cx = (row[0] + gx) * stride / scale
                val cy = (row[1] + gy) * stride / scale
                val w = exp(row[2]) * stride / scale
                val h = exp(row[3]) * stride / scale
                val box = Box(((cx - w / 2) / width).coerceIn(0f, 1f), ((cy - h / 2) / height).coerceIn(0f, 1f), ((cx + w / 2) / width).coerceIn(0f, 1f), ((cy + h / 2) / height).coerceIn(0f, 1f), sure)
                if ((box.x1 - box.x0) * (box.y1 - box.y0) >= SMALLEST) found[kind.ordinal] += box
            }
        }
        val out = none
        Kind.entries.forEach { kind ->
            // The finder names one subject many times over; the frame around its surest answers holds them all.
            val best = found[kind.ordinal].sortedByDescending { it.sure }.take(MOST * 4)
            if (best.isEmpty()) return@forEach
            val o = kind.ordinal * 5
            out[o] = best.minOf { it.x0 }; out[o + 1] = best.minOf { it.y0 }; out[o + 2] = best.maxOf { it.x1 }; out[o + 3] = best.maxOf { it.y1 }
            out[o + 4] = 0f
        }
        return out
    }

    /** How sure the finder must be of a thing for the search to find the photo by it. */
    private const val SURE_THING = 0.45f

    /**
     * What the finder saw in the photo, for the search only: the classes of COCO ([index] of
     * [kind]) it is sure of among its answers [rows], each once, in the order of their numbers.
     * The judging still knows only animals and people.
     */
    fun things(rows: Array<FloatArray>): IntArray {
        val seen = java.util.TreeSet<Int>()
        rows.forEach { row ->
            val there = row[4]
            if (there < SURE_THING) return@forEach
            var best = -1
            var sure = 0f
            for (c in 5 until row.size) if (row[c] > sure) { sure = row[c]; best = c - 5 }
            if (best >= 0 && sure * there >= SURE_THING) seen += best
        }
        return seen.toIntArray()
    }

    /** [subjects] with the detail of every frame measured in [p], the upright picture they were found in. */
    fun measured(subjects: FloatArray, p: Picture): FloatArray {
        val out = subjects.copyOf()
        Kind.entries.forEach { kind ->
            val o = kind.ordinal * 5
            if (out[o + 4] >= 0f) out[o + 4] = Measure.detail(p, out[o], out[o + 1], out[o + 2], out[o + 3])
        }
        return out
    }
}
