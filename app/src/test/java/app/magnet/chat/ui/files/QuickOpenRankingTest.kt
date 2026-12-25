package app.magnet.chat.ui.files

import org.junit.Assert.*
import org.junit.Test

class QuickOpenRankingTest {
    @Test fun boundedRankingKeepsBestResultsRegardlessOfInputOrder() {
        val paths = (0..499).map { "src/file%04d.kt".format(it) }
        val expected = paths.take(80)
        assertEquals(expected, rankQuickOpen(paths.reversed(), "file"))
        assertEquals(expected, rankQuickOpen(paths.shuffled(kotlin.random.Random(1)), "file"))
    }

    @Test fun exactNameOutranksLongerPrefixes() {
        val paths = (0..499).map { "src/file$it.kt" } + "lib/file"
        assertEquals("lib/file", rankQuickOpen(paths, "file").first())
        assertEquals(listOf("lib/file"), rankQuickOpen(paths, "libfile"))
    }
}
