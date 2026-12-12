package shiroikuma.shashinsoji.scan

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import shiroikuma.shashinsoji.core.Measure
import shiroikuma.shashinsoji.core.Picture

/** The model itself, run on the PC by the calls the app uses. */
class LookerTest {
    private val model = File("src/main/assets/dinov2-small-int8.onnx")

    private fun picture(file: File, shift: Int = 0): Picture {
        val image = ImageIO.read(file)
        val w = image.width - shift
        val h = image.height
        val rgb = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) rgb[y * w + x] = image.getRGB(x + shift, y) and 0xFFFFFF
        return Picture(w, h, IntArray(w * h), rgb)
    }

    @Test fun theModelLoadsAndTellsScenesApart() {
        assertTrue("the model is not in the assets", model.isFile)
        // Photos to try it on are not part of the tree: -Dsoji.photos names a directory of them.
        val photos = System.getProperty("soji.photos")?.let { File(it).listFiles { f -> f.extension == "jpg" }?.sortedBy { it.name } }.orEmpty()
        val session = OrtEnvironment.getEnvironment().createSession(model.readBytes(), OrtSession.SessionOptions())
        val input = session.inputNames.first()
        val grey = Looker.run(session, input, IntArray(Looker.SIDE * Looker.SIDE) { 0x808080 })
        assertEquals(384, grey.size)
        assertEquals(1.0, grey.sumOf { (it * it).toDouble() }, 1e-3)
        assumeTrue(photos.size >= 2)
        val one = Looker.run(session, input, Measure.shrink(picture(photos[0]), Looker.SIDE))
        val shifted = Looker.run(session, input, Measure.shrink(picture(photos[0], shift = 60), Looker.SIDE))
        val other = Looker.run(session, input, Measure.shrink(picture(photos[1]), Looker.SIDE))
        println("unlike: shifted ${Measure.unlike(one, shifted)}, other scene ${Measure.unlike(one, other)}")
        assertTrue(Measure.unlike(one, shifted) < 0.2f)
        assertTrue(Measure.unlike(one, other) > 0.4f)
    }

    @Test fun theFinderLoadsAndFindsWhatIsThere() {
        val model = File("src/main/assets/yolox-nano.onnx")
        assertTrue("the finder is not in the assets", model.isFile)
        val session = OrtEnvironment.getEnvironment().createSession(model.readBytes(), OrtSession.SessionOptions())
        val input = session.inputNames.first()
        val grey = Picture(640, 480, IntArray(640 * 480) { 128 }, IntArray(640 * 480) { 0x808080 })
        val nothing = Finder.run(session, input, grey)
        assertEquals(shiroikuma.shashinsoji.core.Subjects.SIZE, nothing.size)
        assertTrue(!shiroikuma.shashinsoji.core.Subjects.has(nothing, shiroikuma.shashinsoji.core.Kind.ANIMAL))
        // -Dsoji.subjects names a directory of photos; how many show an animal or people is printed, no photo is named.
        val photos = System.getProperty("soji.subjects")?.takeIf { it.isNotEmpty() }?.let { File(it).listFiles { f -> f.extension.lowercase() == "jpg" }?.sortedBy { it.name }?.take(60) }.orEmpty()
        var animals = 0
        var people = 0
        photos.forEach { f ->
            val image = ImageIO.read(f) ?: return@forEach
            val step = maxOf(1, maxOf(image.width, image.height) / 1024)
            val w = image.width / step
            val h = image.height / step
            val rgb = IntArray(w * h) { image.getRGB((it % w) * step, (it / w) * step) and 0xFFFFFF }
            val found = Finder.run(session, input, Picture(w, h, IntArray(w * h), rgb))
            if (shiroikuma.shashinsoji.core.Subjects.has(found, shiroikuma.shashinsoji.core.Kind.ANIMAL)) animals++
            if (shiroikuma.shashinsoji.core.Subjects.has(found, shiroikuma.shashinsoji.core.Kind.PERSON)) people++
        }
        println("finder: ${photos.size} photos, animals in $animals, people in $people")
    }
}
