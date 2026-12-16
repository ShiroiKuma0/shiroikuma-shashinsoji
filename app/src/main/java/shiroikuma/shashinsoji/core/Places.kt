package shiroikuma.shashinsoji.core

import java.io.BufferedReader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sqrt

/** Where a photo was taken, by name: the place near it, its region, its country (ISO 3166 code). */
class Where(val place: List<String>, val region: List<String>, val country: String)

/**
 * The places of GeoNames (CC BY 4.0), read from the app's asset "places.tsv.gz": every place
 * of 1000 people or more and every region (state, prefecture, kraj), with their names in their
 * own language, in Japanese and in Czech. A photo's position becomes the names of the place
 * nearest to it.
 */
class Places private constructor(
    private val lat: IntArray, private val lon: IntArray, private val country: Array<String>,
    private val region: Array<String>, private val names: Array<List<String>>,
    private val regions: Map<String, List<String>>,
) {
    /** The places of each cell of one degree by one, by the cell's number. */
    private val cells = HashMap<Int, MutableList<Int>>().also { map -> lat.indices.forEach { i -> map.getOrPut(cell(lat[i], lon[i])) { ArrayList() } += i } }

    private fun cell(lat: Int, lon: Int): Int = cellOf(floor(lat / 1e4).toInt(), floor(lon / 1e4).toInt())
    private fun cellOf(la: Int, lo: Int): Int = (la + 90) * 361 + ((lo + 180 + 360) % 360)

    /**
     * The names of where [latitude], [longitude] lies: the nearest place within [NEAR] km, and
     * the region and country of the nearest place within [FAR] km; null where nothing is that near.
     */
    fun at(latitude: Double, longitude: Double): Where? {
        if (latitude.isNaN() || longitude.isNaN() || abs(latitude) > 90 || abs(longitude) > 180) return null
        val la = floor(latitude).toInt()
        val lo = floor(longitude).toInt()
        var best = -1
        var bestKm = Double.MAX_VALUE
        for (dy in -2..2) for (dx in -2..2) {
            val c = la + dy
            if (c < -90 || c > 89) continue
            cells[cellOf(c, lo + dx)]?.forEach { i ->
                val km = km(latitude, longitude, lat[i] / 1e4, lon[i] / 1e4)
                if (km < bestKm) { bestKm = km; best = i }
            }
        }
        if (best < 0 || bestKm > FAR) return null
        return Where(if (bestKm <= NEAR) names[best] else emptyList(), regions[country[best] + "." + region[best]].orEmpty(), country[best])
    }

    companion object {
        /** How far a place may be for a photo to be taken there, and how far for its region and country. */
        const val NEAR = 25.0
        const val FAR = 150.0

        /** The distance in km between two points, close enough for a few hundred km. */
        fun km(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
            val dLo = ((lo2 - lo1 + 540) % 360) - 180
            val x = dLo * cos((la1 + la2) / 2 * PI / 180)
            val y = la2 - la1
            return sqrt(x * x + y * y) * 111.2
        }

        /** Reads the places from [reader], the lines of the asset. */
        fun read(reader: BufferedReader): Places {
            val lat = ArrayList<Int>(180_000); val lon = ArrayList<Int>(180_000)
            val country = ArrayList<String>(180_000); val region = ArrayList<String>(180_000)
            val names = ArrayList<List<String>>(180_000)
            val regions = HashMap<String, List<String>>()
            val shared = HashMap<String, String>()
            reader.forEachLine { line ->
                val c = line.split('\t')
                when {
                    c.size >= 3 && c[0] == "R" -> regions[c[1]] = c[2].split('|')
                    c.size >= 6 && c[0] == "P" -> {
                        lat += c[1].toInt(); lon += c[2].toInt()
                        country += shared.getOrPut(c[3]) { c[3] }; region += shared.getOrPut(c[4]) { c[4] }
                        names += c[5].split('|')
                    }
                }
            }
            return Places(lat.toIntArray(), lon.toIntArray(), country.toTypedArray(), region.toTypedArray(), names.toTypedArray(), regions)
        }
    }
}
