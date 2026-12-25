package app.magnet.chat.tools

import org.junit.Assert.*
import org.junit.Test

class ShellOutputCompactTest {
    @Test fun smallOutputIsUnchanged() {
        assertEquals("hello", compactShellOutput("hello", 128))
    }

    @Test fun oversizedOutputKeepsHeadAndFailureTailWithinBudget() {
        val text = "BUILD START\n" + "x".repeat(10_000) + "\nFAIL: missing symbol"
        val output = compactShellOutput(text, 512)
        assertEquals(512, output.length)
        assertTrue(output.startsWith("BUILD START"))
        assertTrue(output.endsWith("FAIL: missing symbol"))
        assertTrue(output.contains("[truncated:"))
    }
}
