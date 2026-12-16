package shiroikuma.shashinsoji.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesTest {
    private val there = setOf<String>()

    @Test fun movedRowIsAdopted() {
        val got = Moves.match(listOf(FileKey("/b/1.jpg", 100, 5)), listOf(FileKey("/a/1.jpg", 100, 5)), { it in there })
        assertEquals(mapOf("/b/1.jpg" to "/a/1.jpg"), got)
    }

    @Test fun renamedOnTheWayIsAdopted() {
        val got = Moves.match(listOf(FileKey("/b/x.jpg", 100, 5)), listOf(FileKey("/a/1.jpg", 100, 5)), { it in there })
        assertEquals(mapOf("/b/x.jpg" to "/a/1.jpg"), got)
    }

    @Test fun twoCandidatesTakeNone() {
        val got = Moves.match(listOf(FileKey("/b/1.jpg", 100, 5)), listOf(FileKey("/a/1.jpg", 100, 5), FileKey("/c/1.jpg", 100, 5)), { it in there })
        assertTrue(got.isEmpty())
    }

    @Test fun twoFilesForOneRowTakeNone() {
        val got = Moves.match(listOf(FileKey("/b/1.jpg", 100, 5), FileKey("/b/2.jpg", 100, 5)), listOf(FileKey("/a/1.jpg", 100, 5)), { it in there })
        assertTrue(got.isEmpty())
    }

    @Test fun oldPathStillThereTakesNone() {
        val got = Moves.match(listOf(FileKey("/b/1.jpg", 100, 5)), listOf(FileKey("/a/1.jpg", 100, 5)), { it == "/a/1.jpg" })
        assertTrue(got.isEmpty())
    }

    @Test fun differentSizeOrTimeTakesNone() {
        val known = listOf(FileKey("/a/1.jpg", 100, 5))
        assertTrue(Moves.match(listOf(FileKey("/b/1.jpg", 101, 5)), known, { it in there }).isEmpty())
        assertTrue(Moves.match(listOf(FileKey("/b/1.jpg", 100, 6)), known, { it in there }).isEmpty())
    }

    @Test fun ownRowIsNoCandidate() {
        // A file whose own row is out of date is measured again, not adopted from itself.
        val got = Moves.match(listOf(FileKey("/b/1.jpg", 100, 5)), listOf(FileKey("/b/1.jpg", 100, 5)), { false })
        assertTrue(got.isEmpty())
    }
}
