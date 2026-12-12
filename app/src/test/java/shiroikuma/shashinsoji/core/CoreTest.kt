package shiroikuma.shashinsoji.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    private val w = 160
    private val h = 120

    /** A scene of coloured blocks on a ground; [seed] chooses the scene, [shift] moves what is in it, [blur] softens it, [lift] brightens it. */
    private fun scene(seed: Int, shift: Int = 0, blur: Int = 0, lift: Int = 0): Picture {
        val random = java.util.Random(seed.toLong())
        val ground = intArrayOf(60 + random.nextInt(120), 60 + random.nextInt(120), 60 + random.nextInt(120))
        var r = IntArray(w * h) { ground[0] }
        var g = IntArray(w * h) { ground[1] }
        var b = IntArray(w * h) { ground[2] }
        repeat(14) {
            val x0 = random.nextInt(w - 30) + shift
            val y0 = random.nextInt(h - 30)
            val cr = random.nextInt(256); val cg = random.nextInt(256); val cb = random.nextInt(256)
            for (y in y0 until y0 + 24) for (x in x0 until x0 + 24) {
                if (x !in 0 until w || y !in 0 until h) continue
                // Stripes inside the block give it fine detail.
                val on = (x / 2 + y / 2) % 2 == 0
                r[y * w + x] = if (on) cr else cr / 2
                g[y * w + x] = if (on) cg else cg / 2
                b[y * w + x] = if (on) cb else cb / 2
            }
        }
        repeat(blur) { r = box(r); g = box(g); b = box(b) }
        val rgb = IntArray(w * h) { i ->
            val rr = (r[i] + lift).coerceIn(0, 255)
            val gg = (g[i] + lift).coerceIn(0, 255)
            val bb = (b[i] + lift).coerceIn(0, 255)
            (rr shl 16) or (gg shl 8) or bb
        }
        val luma = IntArray(w * h) { i -> (((rgb[i] shr 16) and 255) * 299 + ((rgb[i] shr 8) and 255) * 587 + (rgb[i] and 255) * 114) / 1000 }
        return Picture(w, h, luma, rgb)
    }

    private fun box(a: IntArray): IntArray {
        val out = a.copyOf()
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            var s = 0
            for (dy in -1..1) for (dx in -1..1) s += a[(y + dy) * w + x + dx]
            out[y * w + x] = s / 9
        }
        return out
    }

    private fun shot(name: String, taken: Long, picture: Picture, width: Int = 4000, height: Int = 3000) =
        Shot(name, 1_000_000, taken, width, height, 0, Measure.of(picture))

    @Test fun theSamePictureHasTheSameHash() {
        assertEquals(0, Measure.hamming(Measure.hash(scene(1)), Measure.hash(scene(1))))
        assertTrue(Measure.hamming(Measure.hash(scene(1)), Measure.hash(scene(2))) > 8)
    }

    @Test fun aSceneLooksLikeItselfAndUnlikeAnother() {
        val same = Measure.distance(Measure.signature(scene(1)), Measure.signature(scene(1, shift = 6)))
        val other = Measure.distance(Measure.signature(scene(1)), Measure.signature(scene(2)))
        assertTrue("same scene $same", same < 0.08f)
        assertTrue("other scene $other", other > same * 2)
    }

    @Test fun blurLowersTheDetail() {
        val sharp = Ranking.detail(Measure.tiles(scene(3)))
        val soft = Ranking.detail(Measure.tiles(scene(3, blur = 3)))
        assertTrue(soft < sharp * 0.5f)
    }

    @Test fun burntOutPointsAreCounted() {
        val m = Measure.of(scene(4, lift = 200))
        assertTrue(m.clippedHigh > Measure.of(scene(4)).clippedHigh + 0.05f)
    }

    @Test fun shotsOfOneSceneAreBundledAndAnotherSceneIsNot() {
        val shots = listOf(
            shot("a1", 0, scene(5)), shot("a2", 1_500, scene(5, shift = 4)), shot("a3", 3_000, scene(5, shift = 8, blur = 2)),
            shot("b1", 20_000, scene(6)),
            shot("c1", 3_600_000, scene(5)),
        )
        val bundles = Grouping.bundles(shots, GroupRule())
        assertEquals(1, bundles.size)
        assertEquals(listOf("a1", "a2", "a3"), bundles[0].map { it.path })
    }

    @Test fun aPauseEndsTheSession() {
        val shots = (0 until 6).map { shot("p$it", it * 1_000L + if (it >= 3) 600_000 else 0, scene(7)) }
        assertEquals(listOf(3, 3), Grouping.sessions(shots, GroupRule().sessionGap).map { it.size })
    }

    @Test fun theSharpOnesAreKeptAndTheBlurredNamed() {
        val bundle = listOf(shot("soft", 0, scene(8, blur = 4)), shot("sharp", 1_000, scene(8)), shot("sharp-too", 2_000, scene(8, shift = 5)), shot("softer", 3_000, scene(8, blur = 6)))
        val verdict = Ranking.rate(bundle, keep = 2)
        assertEquals(setOf("sharp", "sharp-too"), verdict.keepers.map { it.shot.path }.toSet())
        assertTrue(verdict.rated.joinToString { it.shot.path + " " + it.sharpness + " " + it.defects }, verdict.rejects.all { Defect.BLURRED in it.defects || Defect.SOFT in it.defects } && Defect.BLURRED in verdict.rated.first { it.shot.path == "softer" }.defects)
        assertFalse(verdict.nearTie)
        assertEquals(1, verdict.rated.first().sharpRank)
    }

    @Test fun twoEquallyGoodPhotosAreANearTie() {
        val bundle = listOf(shot("one", 0, scene(9)), shot("two", 1_000, scene(9)), shot("three", 2_000, scene(9)))
        assertTrue(Ranking.rate(bundle, keep = 1).nearTie)
    }

    @Test fun aBurntOutPhotoLosesToASoundOne() {
        val bundle = listOf(shot("burnt", 0, scene(10, lift = 200)), shot("sound", 1_000, scene(10)), shot("sound-too", 2_000, scene(10)))
        val verdict = Ranking.rate(bundle, keep = 2)
        assertFalse(verdict.rated.first { it.shot.path == "burnt" }.keep)
        assertTrue(Defect.BLOWN in verdict.rated.first { it.shot.path == "burnt" }.defects)
    }

    @Test fun keepingMoreThanThereAreKeepsAll() {
        val bundle = listOf(shot("one", 0, scene(11)), shot("two", 1_000, scene(11)))
        assertEquals(2, Ranking.rate(bundle, keep = 5).keepers.size)
    }

    /** A look: a direction of length one, mostly along [axis], leaning [lean] towards the next one. */
    private fun look(axis: Int, lean: Float = 0f): FloatArray {
        val out = FloatArray(8)
        out[axis] = 1f
        out[(axis + 1) % 8] = lean
        val length = kotlin.math.sqrt(1f + lean * lean)
        return FloatArray(8) { out[it] / length }
    }

    @Test fun aBundleFallsApartWhereItsPhotosAreFarthestFromEachOther() {
        fun look(angle: Float) = FloatArray(4).also { it[0] = kotlin.math.cos(angle); it[1] = kotlin.math.sin(angle) }
        // Three poses: two of four shots each, taken a minute apart, and one shot alone.
        val shots = (0 until 4).map { seen("a$it", it * 1_000L, 5, look(0.02f * it)) } +
            (0 until 4).map { seen("b$it", 60_000L + it * 1_000L, 5, look(0.5f + 0.02f * it)) } + seen("c", 120_000L, 5, look(1.0f))
        val parts = Grouping.finer(shots)
        assertEquals(3, parts.proposed)
        assertEquals(listOf(4, 4, 1), parts.cut(3).map { it.size })
        assertEquals(listOf("a0", "a1", "a2", "a3"), parts.cut(3).first().map { it.path })
        assertEquals(1, parts.cut(1).size)
        assertEquals(9, parts.cut(9).size)
        assertEquals(2, parts.cut(2).size)
    }

    @Test fun whereTheAnimalStandsTellsPosesApart() {
        fun dog(name: String, left: Float) = Shot(name, 1_000_000, 0, 4000, 3000, 0, Measure.of(scene(5), FloatArray(0), Subjects.none.also { it[0] = left; it[1] = 0.2f; it[2] = left + 0.3f; it[3] = 0.8f; it[4] = 100f }))
        val parts = Grouping.finer(listOf(dog("l1", 0.05f), dog("l2", 0.06f), dog("r1", 0.6f), dog("r2", 0.62f)))
        assertEquals(2, parts.proposed)
        assertEquals(listOf(setOf("l1", "l2"), setOf("r1", "r2")), parts.cut(2).map { part -> part.map { it.path }.toSet() }.sortedBy { it.first() })
    }

    @Test fun whatWasGoneThroughComesBackOnlyWithANewPhoto() {
        val a = seen("a", 0, 5, FloatArray(0)); val b = seen("b", 1, 5, FloatArray(0)); val c = seen("c", 2, 5, FloatArray(0)); val d = seen("d", 3, 5, FloatArray(0))
        val known = mapOf("a" to 10L, "b" to 10L, "c" to 10L, "d" to 10L)
        // All gone through: no bundle.
        assertEquals(0, Grouping.unsettled(listOf(listOf(a, b)), mapOf("a" to 50L, "b" to 50L), known).size)
        // Photos that were there when the others were gone through do not bring them back.
        assertEquals(listOf(listOf("c", "d")), Grouping.unsettled(listOf(listOf(a, b, c, d)), mapOf("a" to 50L, "b" to 50L), known).map { g -> g.map { it.path } })
        assertEquals(0, Grouping.unsettled(listOf(listOf(a, b, c)), mapOf("a" to 50L, "b" to 50L), known).size)
        // A photo first seen afterwards does.
        assertEquals(listOf(listOf("a", "b", "c")), Grouping.unsettled(listOf(listOf(a, b, c)), mapOf("a" to 50L, "b" to 50L), known + ("c" to 60L)).map { g -> g.map { it.path } })
    }

    private fun seen(name: String, taken: Long, seed: Int, look: FloatArray) = Shot(name, 1_000_000, taken, 4000, 3000, 0, Measure.of(scene(seed), look))

    @Test fun shrinkingKeepsTheMeanColour() {
        val p = scene(3)
        val small = Measure.shrink(p, 16)
        assertEquals(256, small.size)
        val mean = { a: IntArray -> a.map { (it shr 8) and 255 }.average() }
        assertEquals(mean(p.rgb), mean(small), 3.0)
    }

    @Test fun whereTheModelSawBothPhotosItsLookDecides() {
        // The two scenes differ in colours and layout, but look the same to the model, and the other way round.
        val alike = listOf(seen("a", 0, 1, look(0)), seen("b", 60_000, 2, look(0, 0.3f)))
        assertEquals(1, Grouping.bundles(alike, GroupRule()).size)
        val unlike = listOf(seen("a", 0, 1, look(0)), seen("b", 60_000, 1, look(3)))
        assertEquals(0, Grouping.bundles(unlike.map { Shot(it.path, it.bytes, it.taken, it.width, it.height, 0, Measure.of(scene(1, shift = it.taken.toInt() / 20_000), it.measured.look)) }, GroupRule()).size)
    }

    @Test fun aHigherStrictnessPutsLessTogether() {
        val pair = listOf(seen("a", 0, 1, look(0)), seen("b", 60_000, 2, look(0, 0.88f)))
        assertEquals(1, Grouping.bundles(pair, GroupRule(strictness = 20)).size)
        assertEquals(0, Grouping.bundles(pair, GroupRule(strictness = 90)).size)
    }

    @Test fun whatWasPutTogetherByHandStays() {
        val shots = listOf(seen("a", 0, 1, look(0)), seen("b", 1_000, 1, look(0)), seen("c", 2_000, 1, look(0)), seen("d", 3_600_000, 2, look(4)))
        assertEquals(listOf(3), Grouping.bundles(shots, GroupRule()).map { it.size })
        // "c" taken out to stand alone, the rest left to the rule.
        assertEquals(listOf(listOf("a", "b")), Grouping.bundles(shots, GroupRule(), mapOf("c" to "x")).map { g -> g.map { it.path } })
        // "c" put together with a photo of another hour and another scene.
        assertEquals(listOf(listOf("a", "b"), listOf("c", "d")), Grouping.bundles(shots, GroupRule(), mapOf("c" to "x", "d" to "x")).map { g -> g.map { it.path } })
    }

    @Test fun theSpreadCountsEveryPairOfASession() {
        val shots = listOf(seen("a", 0, 1, look(0)), seen("b", 1_000, 1, look(0)), seen("c", 60_000, 1, look(3)), seen("d", 3_600_000, 2, look(4)))
        val (quick, slow) = Grouping.spread(shots, GroupRule())
        assertEquals(1, quick.sum())
        assertEquals(2, slow.sum())
        assertEquals(1, quick[0])
        assertEquals(2, slow[19])
    }

    @Test fun turningUprightMovesEveryPoint() {
        // 3 wide, 2 high: the points are numbered row after row.
        val p = Picture(3, 2, IntArray(6) { it }, IntArray(6) { it })
        assertEquals(listOf(3, 0, 4, 1, 5, 2), Measure.upright(p, 90).luma.toList())
        assertEquals(listOf(5, 4, 3, 2, 1, 0), Measure.upright(p, 180).luma.toList())
        assertEquals(listOf(2, 5, 1, 4, 0, 3), Measure.upright(p, 270).luma.toList())
        assertEquals(2, Measure.upright(p, 90).width)
    }

    @Test fun theFramesOfTheFinderAreRead() {
        val rows = Array(3549) { FloatArray(85) }
        // A place on the coarsest grid (13 × 13, after 52 × 52 and 26 × 26), in its middle: a dog (class 16), 160 points wide.
        val at = 52 * 52 + 26 * 26 + 6 * 13 + 6
        rows[at][0] = 0.5f; rows[at][1] = 0.5f; rows[at][2] = kotlin.math.ln(5f); rows[at][3] = kotlin.math.ln(5f); rows[at][4] = 0.9f; rows[at][5 + 16] = 0.9f
        // And a chair (class 56), which is no subject.
        rows[0][4] = 0.9f; rows[0][5 + 56] = 0.9f; rows[0][2] = 3f; rows[0][3] = 3f
        val found = Subjects.frames(rows, 0.5f, 832, 832)
        assertTrue(Subjects.has(found, Kind.ANIMAL))
        assertTrue(!Subjects.has(found, Kind.PERSON))
        assertEquals(0.5f - 80f / 416f, found[0], 0.01f)
        assertEquals(0.5f + 80f / 416f, found[2], 0.01f)
    }

    @Test fun whereTheBundleShowsAnAnimalSharpnessIsJudgedOnIt() {
        // The same sharp scene three times; what differs is how much detail the animal holds.
        fun dog(name: String, detail: Float?) = Shot(name, 1_000_000, 0, 4000, 3000, 0, Measure.of(scene(5), FloatArray(0), Subjects.none.also { if (detail != null) { it[2] = 0.5f; it[3] = 0.5f; it[4] = detail } }))
        val whole = Ranking.detail(Measure.of(scene(5)).tiles)
        val verdict = Ranking.rate(listOf(dog("soft-dog", whole * 0.2f), dog("sharp-dog", whole * 2f), dog("no-dog", null)), keep = 1)
        assertEquals(Kind.ANIMAL, verdict.subject)
        assertEquals("sharp-dog", verdict.keepers.single().shot.path)
        assertTrue(Defect.BLURRED in verdict.rated.first { it.shot.path == "soft-dog" }.defects)
        assertTrue(verdict.rated.first { it.shot.path == "no-dog" }.unfound)
    }

    @Test fun detailInsideAFrameSeesOnlyTheFrame() {
        val sharp = scene(7)
        val soft = scene(7, blur = 3)
        val a = Measure.detail(sharp, 0.2f, 0.2f, 0.8f, 0.8f)
        val b = Measure.detail(soft, 0.2f, 0.2f, 0.8f, 0.8f)
        assertTrue("$a against $b, picture ${sharp.width} × ${sharp.height}", a > b * 1.5f)
    }

    @Test fun byDefaultOnlyTheSamePoseIsBundledAndAWholeEventOnlyWhenAskedFor() {
        // 0.25 apart: another pose of the same minute. And seconds apart, as a dog at play is.
        val poses = listOf(seen("a", 0, 1, look(0)), seen("b", 2_000, 2, look(0, 0.88f)))
        assertEquals(0, Grouping.bundles(poses, GroupRule()).size)
        assertEquals(1, Grouping.bundles(poses, GroupRule(wide = true)).size)
        // 0.1 apart: the same pose taken again.
        val retake = listOf(seen("a", 0, 1, look(0)), seen("b", 60_000, 2, look(0, 0.5f)))
        assertEquals(1, Grouping.bundles(retake, GroupRule()).size)
    }

    @Test fun aFrameIsFoundAgainInAPhotoThatLiesOnItsSide() {
        // An animal in the upper left of the upright picture.
        val subjects = Subjects.none.also { it[0] = 0.1f; it[1] = 0.2f; it[2] = 0.4f; it[3] = 0.3f; it[4] = 1f }
        assertEquals(listOf(0.1f, 0.2f, 0.4f, 0.3f), Subjects.lying(subjects, Kind.ANIMAL, 0).toList())
        // Turned by 90 degrees to stand upright: in the file it lies in the lower left.
        val lying = Subjects.lying(subjects, Kind.ANIMAL, 90)
        assertEquals(0.2f, lying[0], 1e-5f); assertEquals(0.6f, lying[1], 1e-5f); assertEquals(0.3f, lying[2], 1e-5f); assertEquals(0.9f, lying[3], 1e-5f)
        val back = Subjects.lying(subjects, Kind.ANIMAL, 270)
        assertEquals(0.7f, back[0], 1e-5f); assertEquals(0.1f, back[1], 1e-5f)
    }

    @Test fun theCloserLookDecidesAmongTheSharpest() {
        fun shot(name: String, blur: Int) = Shot(name, 1_000_000, 0, 4000, 3000, 0, Measure.of(scene(5, blur = blur)))
        val bundle = listOf(shot("a", 0), shot("b", 0), shot("soft", 3))
        // Only the two that are about as sharp are looked at more closely.
        assertEquals(setOf("a", "b"), Ranking.finalists(bundle).map { it.shot.path }.toSet())
        val plain = Ranking.rate(bundle, keep = 1)
        assertTrue(!plain.closer)
        // In the larger picture b is clearly the sharper one.
        val verdict = Ranking.rate(bundle, keep = 1, closer = mapOf("a" to 200f, "b" to 1000f))
        assertTrue(verdict.closer)
        assertEquals("b", verdict.keepers.single().shot.path)
        assertTrue(Defect.BLURRED in verdict.rated.first { it.shot.path == "a" }.defects)
        // A closer look that could not read one of them decides nothing.
        assertTrue(!Ranking.rate(bundle, keep = 1, closer = mapOf("a" to -1f, "b" to 1000f)).closer)
    }

    @Test fun theFacesOfTheFinderAreRead() {
        val cls = listOf(FloatArray(6400), FloatArray(1600), FloatArray(400))
        val obj = listOf(FloatArray(6400), FloatArray(1600), FloatArray(400))
        val bbox = listOf(FloatArray(6400 * 4), FloatArray(1600 * 4), FloatArray(400 * 4))
        // One face on the grid of 16 points, named by two neighbouring places; 64 points wide in the square, so 128 in the picture.
        for (at in intArrayOf(20 * 40 + 20, 20 * 40 + 21)) {
            cls[1][at] = 0.9f; obj[1][at] = 0.9f
            bbox[1][at * 4] = if (at % 40 == 20) 0.5f else -0.5f; bbox[1][at * 4 + 1] = 0.5f
            bbox[1][at * 4 + 2] = kotlin.math.ln(4f); bbox[1][at * 4 + 3] = kotlin.math.ln(4f)
        }
        val found = Faces.boxes(cls, obj, bbox, 0.5f)
        assertEquals(1, found.size)
        assertEquals(128f, found[0].x1 - found[0].x0, 0.5f)
        assertEquals(656f, (found[0].x0 + found[0].x1) / 2, 0.5f)
        assertTrue(Faces.closed(0.7f, 0.6f, 0.1f))
        assertTrue(!Faces.closed(0.7f, 0.2f, 0.1f))
        // The narrowed eyes of a laughing face are not closed eyes.
        assertTrue(!Faces.closed(0.55f, 0.6f, 0.9f))
    }

    @Test fun closedEyesCountAgainstAPhotoOfPeople() {
        fun person(name: String) = Shot(name, 1_000_000, 0, 4000, 3000, 0, Measure.of(scene(5), FloatArray(0), Subjects.none.also { it[5] = 0.2f; it[6] = 0.1f; it[7] = 0.8f; it[8] = 0.9f; it[9] = 500f }))
        val bundle = listOf(person("a"), person("b"), person("c"))
        assertEquals(3, Ranking.faceCandidates(bundle).size)
        assertTrue(!Ranking.rate(bundle, keep = 1).faces)
        val verdict = Ranking.rate(bundle, keep = 1, faces = mapOf("a" to FaceRead(1, 1, 0.1f), "b" to FaceRead(1, 0, 0.1f), "c" to FaceRead(1, 0, 0.8f)))
        assertTrue(verdict.faces)
        assertTrue(Defect.EYES in verdict.rated.first { it.shot.path == "a" }.defects)
        assertEquals("c", verdict.keepers.single().shot.path)
        assertTrue(verdict.keepers.single().smiling)
    }

    @Test fun withoutASubjectTheMiddleIsJudged() {
        // Sharp in the middle and soft at the rim, and the other way round.
        fun measured(middle: Float, rim: Float) = Measured(0, FloatArray(Measure.SIGNATURE) { 0.5f }, FloatArray(64) { i -> if (i % 8 in 2..5 && i / 8 in 2..5) middle else rim }, 0f, 0f, 128f, 100f, 1f)
        val region = Salient.region(listOf(measured(900f, 20f), measured(300f, 20f)))!!
        assertEquals(listOf(0.25f, 0.25f, 0.75f, 0.75f), region.toList())
        assertEquals(900f, Salient.detail(measured(900f, 20f).tiles, region), 0.1f)
        assertEquals(20f, Salient.detail(measured(20f, 900f).tiles, region), 0.1f)
        assertTrue(Salient.region(listOf(Measured(0, FloatArray(0), FloatArray(0), 0f, 0f, 0f, 0f, 0f))) == null)
    }

    @Test fun ofFilesThatAreTheSameOneStaysAndWhatShowsNothingIsNamed() {
        fun file(path: String) = Shot(path, 1_000, 0, 100, 100, 0, Measure.of(scene(5)))
        val here = Ranking.copies(listOf(file("/a/1.jpg"), file("/a/2.jpg"), file("/a/3.jpg")), keep = 1)
        assertEquals(listOf("/a/1.jpg"), here.keepers.map { it.shot.path })
        assertTrue(!here.nearTie)
        assertEquals(Sort.COPIES, here.sort)
        // In different directories it is a close call: someone has to look.
        assertTrue(Ranking.copies(listOf(file("/a/1.jpg"), file("/b/1.jpg")), keep = 1).nearTie)
        val black = Picture(160, 120, IntArray(160 * 120) { 2 }, IntArray(160 * 120) { 0x020202 })
        assertTrue(Ranking.isJunk(Measure.of(black)))
        assertTrue(!Ranking.isJunk(Measure.of(scene(5))))
        val junk = Ranking.junk(listOf(Shot("/a/black.jpg", 1_000, 0, 160, 120, 0, Measure.of(black))))
        assertTrue(junk.keepers.isEmpty() && junk.nearTie && Defect.EMPTY in junk.rated.single().defects)
    }

    @Test fun correctionsShiftTheWeightsOnlyWhenThereAreEnough() {
        // In every corrected bundle the better exposed photo was kept and the sharper one cleaned away.
        val bundle = listOf(Choice(0.8f, 1.0f, 1f, 1f, 0f, kept = true), Choice(1.0f, 0.6f, 1f, 1f, 0f, kept = false))
        val set = Weights(60, 20, 10, 10)
        val few = Learning.fit(List(Learning.NEEDED - 1) { bundle }, set)
        assertEquals(60, few.sharpness)
        val learned = Learning.fit(List(40) { bundle }, set)
        assertEquals(100, learned.sharpness + learned.exposure + learned.noise + learned.size)
        assertTrue("${learned.sharpness}/${learned.exposure}", learned.exposure > 20 && learned.sharpness < 60)
        // It stays near where it started: sharpness still counts.
        assertTrue(learned.sharpness >= 30)
        // A bundle of which everything was kept teaches nothing.
        assertEquals(60, Learning.fit(List(40) { listOf(Choice(1f, 1f, 1f, 1f, 0f, true)) }, set).sharpness)
        assertEquals(0.45f, Learning.deducted("BLURRED,DARK,SOFT"), 1e-6f)
    }
}
